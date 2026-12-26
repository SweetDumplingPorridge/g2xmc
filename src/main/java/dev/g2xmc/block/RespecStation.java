package dev.g2xmc.block;

import java.util.Map;

import dev.g2xmc.character.CharacterSwitch;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.TalentDefinition;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.Economy;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.Progression;
import dev.g2xmc.talent.TalentRules;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server-authoritative respec operations for the unified workstation menu.
 *
 * <p>Row {@link #STATS} refunds allocated stat points at 200 tech per point.
 * Row {@link #TALENTS} refunds manually paid talent levels and learned active
 * skills at 100 tech per refundable entry. Automatic layer-11 talents and
 * entries with no recorded cost are preserved and never refunded or billed.
 *
 * <p>Every operation validates the complete refund and cost before spending,
 * mutates only after the charge succeeds, and publishes through
 * {@link Progression#publish(ServerPlayer)} so points, attributes and both
 * client snapshots stay in step. Repeating a completed respec refunds zero and
 * returns {@code false}.
 */
public final class RespecStation {
	public static final int STATS = 0;
	public static final int TALENTS = 1;

	private static final int ROWS = 2;
	private static final long STAT_TECH_PER_POINT = 200L;
	private static final long ENTRY_TECH_PER_ENTRY = 100L;

	private RespecStation() {
	}

	/** Number of rows the unified menu should render. */
	public static int size(ServerPlayer player) {
		return ROWS;
	}

	/** Current label for one row, including refund, cost and affordability. */
	public static Component label(ServerPlayer player, int index) {
		if (player == null) {
			return Component.empty();
		}
		PlayerProfile profile = Profiles.get(player);
		CharacterState state = profile.current();
		if (index == STATS) {
			int refund = statPoints(state);
			if (refund <= 0) {
				return Component.literal("属性洗点：暂无可退属性点");
			}
			long cost = multiplyCost(refund, STAT_TECH_PER_POINT);
			return Component.literal("属性洗点：返还 " + refund + " 属性点，消耗科研点 " + cost
					+ (profile.tech < cost ? "（科研点不足）" : ""));
		}
		if (index == TALENTS) {
			int refund = talentSkillRefund(state);
			if (refund <= 0) {
				return Component.literal("天赋/技能洗点：暂无可退点数");
			}
			long cost = multiplyCost(billableEntries(state), ENTRY_TECH_PER_ENTRY);
			return Component.literal("天赋/技能洗点：返还 " + refund + " 技能点，消耗科研点 " + cost
					+ (profile.tech < cost ? "（科研点不足）" : ""));
		}
		return Component.literal("");
	}

	/** Executes one row. A refused or repeated operation changes nothing. */
	public static boolean apply(ServerPlayer player, int index) {
		if (player == null) {
			return false;
		}
		PlayerProfile profile = Profiles.get(player);
		CharacterState state = profile.current();
		if (index == STATS) {
			return respecStats(player, profile, state);
		}
		if (index == TALENTS) {
			return respecTalentsAndSkills(player, profile, state);
		}
		return false;
	}

	private static boolean respecStats(ServerPlayer player, PlayerProfile profile, CharacterState state) {
		int refund = statPoints(state);
		if (refund <= 0) {
			return false;
		}
		long cost = multiplyCost(refund, STAT_TECH_PER_POINT);
		if (!Economy.spend(profile, EconomyRules.Currency.TECH, cost)) {
			return false;
		}
		state.stats.clear();
		state.statePoints = addPoints(state.statePoints, refund);
		Progression.publish(player);
		return true;
	}

	private static boolean respecTalentsAndSkills(ServerPlayer player, PlayerProfile profile,
			CharacterState state) {
		int refund = talentSkillRefund(state);
		if (refund <= 0) {
			return false;
		}
		long cost = multiplyCost(billableEntries(state), ENTRY_TECH_PER_ENTRY);
		if (!Economy.spend(profile, EconomyRules.Currency.TECH, cost)) {
			return false;
		}
		state.skills.clear();
		state.paid.clear();
		state.talents.entrySet().removeIf(entry -> {
			TalentDefinition def = GameplayData.talent(entry.getKey());
			return def != null && def.layer() < TalentRules.LAYERS;
		});
		state.skillPoints = addPoints(state.skillPoints, refund);
		Progression.publish(player);
		return true;
	}

	private static int statPoints(CharacterState state) {
		long total = 0;
		for (Integer value : state.stats.values()) {
			if (value != null && value > 0) {
				total = addSaturated(total, value);
			}
		}
		return cap(total);
	}

	private static int talentSkillRefund(CharacterState state) {
		long total = CharacterSwitch.spentSkillPoints(state.skills, state.paid);
		for (Map.Entry<String, Integer> entry : state.talents.entrySet()) {
			Integer level = entry.getValue();
			if (level == null || level <= 0) {
				continue;
			}
			TalentDefinition def = GameplayData.talent(entry.getKey());
			if (def == null || def.layer() >= TalentRules.LAYERS) {
				continue;
			}
			int perLevel = Math.max(0, def.costPerLevel());
			total = addSaturated(total, (long) level * perLevel);
		}
		return cap(total);
	}

	private static int billableEntries(CharacterState state) {
		long entries = 0;
		for (Map.Entry<String, Integer> entry : state.skills.entrySet()) {
			Integer level = entry.getValue();
			Integer paid = state.paid.get(entry.getKey());
			if (level != null && level > 0 && (paid == null || paid > 0)) {
				entries++;
			}
		}
		for (Map.Entry<String, Integer> entry : state.talents.entrySet()) {
			Integer level = entry.getValue();
			if (level == null || level <= 0) {
				continue;
			}
			TalentDefinition def = GameplayData.talent(entry.getKey());
			if (def != null && def.layer() < TalentRules.LAYERS) {
				entries++;
			}
		}
		return cap(entries);
	}

	private static long multiplyCost(long units, long perUnit) {
		if (units <= 0 || perUnit <= 0) {
			return 0L;
		}
		if (units > Long.MAX_VALUE / perUnit) {
			return Long.MAX_VALUE;
		}
		return units * perUnit;
	}

	private static long addSaturated(long left, long right) {
		if (right > 0 && left > Long.MAX_VALUE - right) {
			return Long.MAX_VALUE;
		}
		return left + right;
	}

	private static int addPoints(int current, int refund) {
		long next = (long) current + refund;
		return next > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) next;
	}

	private static int cap(long value) {
		return value > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) value;
	}
}
