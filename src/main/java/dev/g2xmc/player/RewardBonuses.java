package dev.g2xmc.player;

import dev.g2xmc.character.CharacterPassives;
import dev.g2xmc.command.G2Permissions;
import dev.g2xmc.equipment.GearBonus;
import net.minecraft.server.level.ServerPlayer;

/**
 * Experimental reward-only use of decoded economy affixes.
 *
 * <p>Only admins receive the bonus until the owner promotes it beyond the
 * trial. This class is deliberately not used by commission claims, shop
 * transactions, refunds, fixed-exp purchases or other balance movements.
 */
public final class RewardBonuses {
	private RewardBonuses() {
	}

	static double multiplierForBonus(double bonus) {
		if (!Double.isFinite(bonus)) {
			return 1.0;
		}
		double multiplier = 1.0 + bonus;
		return Double.isFinite(multiplier) ? Math.max(0.0, multiplier) : 1.0;
	}

	/** Admin-gated multiplier for one reward channel; channels are decoded fractions. */
	public static double multiplier(ServerPlayer player, int channel) {
		if (player == null) {
			return 1.0;
		}
		double characterBonus = channel == 46 ? CharacterPassives.itemDropGain(player) : 0.0;
		if (!G2Permissions.admin(player.createCommandSourceStack())) {
			return multiplierForBonus(characterBonus);
		}
		double bonus = GearBonus.value(player, channel);
		if (channel == 46) bonus += dev.g2xmc.talent.TalentModifiers.effect(player, "S16_item_loot_rate_gain%");
		return multiplierForBonus(bonus + characterBonus);
	}

	/** Scales integer credits, rounding down and saturating at the balance cap. */
	public static long scaled(long base, double multiplier) {
		if (base <= 0L || !(multiplier > 0.0)) {
			return 0L;
		}
		double scaled = base * multiplier;
		if (!Double.isFinite(scaled) || scaled >= Long.MAX_VALUE) {
			return Long.MAX_VALUE;
		}
		return (long) Math.floor(scaled);
	}
}
