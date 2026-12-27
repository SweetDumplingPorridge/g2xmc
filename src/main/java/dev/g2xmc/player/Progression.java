package dev.g2xmc.player;

import java.util.List;
import java.util.Map;

import dev.g2xmc.character.CharacterSwitch;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.talent.TalentRules;

import dev.g2xmc.data.TalentDefinition;
import dev.g2xmc.net.ProfileSync;
import dev.g2xmc.net.TalentSyncPayload;
import dev.g2xmc.progression.LevelCurve;
import dev.g2xmc.skill.SkillProgression;
import dev.g2xmc.talent.TalentProgression;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * The one entry point that publishes a character's progression state.
 *
 * <p>Before this existed, every path that changed progression did its own subset
 * of the work: a level-up re-applied attributes but sent no snapshot, a skill
 * unlock sent {@code ProfileSync} but not {@code TalentSync}, a talent spend sent
 * {@code TalentSync} but not {@code ProfileSync}, a character switch sent all
 * three. The visible symptom was a stale talent screen: after a level-up the
 * client still believed it had the old number of points, so it greyed out nodes
 * the server would happily have sold.
 *
 * <p>Publishing therefore always does the same four things, in this order:
 * <ol>
 *   <li>normalise the save (hand out any layer-11 node the 51-point threshold
 *       already earned — idempotent, so join/switch/spend cannot double-grant);</li>
 *   <li>re-apply attributes from the current state;</li>
 *   <li>record the applied fingerprint so the throttled poll does not redo it;</li>
 *   <li>send both client snapshots.</li>
 * </ol>
 *
 * <p>Combat state is deliberately <em>not</em> published here: it is session
 * state with its own lifecycle ({@code CombatLifecycle}), not progression.
 */
public final class Progression {
	private Progression() {
	}

	/**
	 * What one publish produced.
	 *
	 * @param points       skill points left after normalisation
	 * @param talentLevels how many nodes the character now has at level &gt; 0
	 * @param granted      ids of the auto nodes handed out by <em>this</em> call
	 */
	public record Snapshot(int points, int talentLevels, List<String> granted) {
	}

	/** Normalises, recomputes attributes and sends both snapshots. */
	public static Snapshot publish(ServerPlayer player) {
		PlayerProfile profile = Profiles.get(player);
		SkillProgression.syncCampSkills(profile);
		CharacterState state = profile.current();

		List<TalentDefinition> granted = TalentProgression.grantAutoNodes(state);
		// A reset can revoke the second matching gun. Stow it with its own parts and refund its rounds.
		var rack = profile.loadout;
		if (state.talentLevel("special_098") == 0 && !rack.get(0).isEmpty()
				&& rack.get(0).model().equals(rack.get(1).model())) rack.store(1);

		// force() applies the attributes *and* records the fingerprint; calling
		// Characters.applyStats separately would just do the same work twice.
		StatRecompute.force(player);
		ProfileSync.send(player);
		if (dev.g2xmc.combat.CombatState.isActive(player.getUUID())) {
			dev.g2xmc.net.WeaponHudPayload.sendIfChanged(player, true);
		}
		TalentSyncPayload.send(player);
		dev.g2xmc.block.CommissionBoard.onBuildChanged(player);

		if (!granted.isEmpty()) {
			StringBuilder names = new StringBuilder();
			for (TalentDefinition def : granted) {
				if (names.length() > 0) {
					names.append('、');
				}
				names.append(def.name());
			}
			player.sendSystemMessage(Component.literal(
					"天赋自动解锁（本类别已投入 " + dev.g2xmc.talent.TalentRules.LAYER_11_POINTS + " 点）：" + names));
		}

		return new Snapshot(state.skillPoints, state.talents.size(),
				granted.stream().map(TalentDefinition::id).toList());
	}

	/**
	 * Grants exp, advances ascension without resetting the character and publishes once.
	 *
	 * @return levels gained by this call (0 when the exp did not fill the bar)
	 */
	public static int awardExp(ServerPlayer player, double amount) {
		PlayerProfile profile = Profiles.get(player);
		CharacterState state = profile.current();
		int levels = LevelCurve.addExp(state, amount);
		int ranks = LevelCurve.ascend(state, profile.ascension);
		if (ranks > 0) {
			profile.ascension += ranks;
			player.sendSystemMessage(Component.literal("扬升 Lv." + profile.ascension));
		}
		share(profile, state);
		if (levels > 0) {
			player.sendSystemMessage(Component.literal(
					"等级提升 → Lv." + state.level + "（天赋点 +" + levels + "）"));
		}
		if (levels > 0 || ranks > 0) publish(player);
		else if (dev.g2xmc.combat.CombatState.isActive(player.getUUID())) {
			dev.g2xmc.net.WeaponHudPayload.sendIfChanged(player, true);
		}
		return levels;
	}

	/** Level/experience advance once per player. The character codecs also carry a
	 * snapshot for existing stat/loot readers. Never copy another build's allocations. */
	static void share(PlayerProfile profile, CharacterState source) {
		for (String id : dev.g2xmc.character.Characters.ids()) {
			var other = profile.characters.get(id);
			if (other == null || other == source) continue;
			if (other.level != source.level) setLevel(other, source.level);
			other.exp = source.exp;
		}
	}

	/** A test world may contain different levels. Keep the highest earned bar once. */
	static void restoreProgress(PlayerProfile profile) {
		var best = profile.current();
		for (String id : dev.g2xmc.character.Characters.ids()) {
			var other = profile.characters.get(id);
			if (other.level > best.level || (other.level == best.level && other.exp > best.exp)) best = other;
		}
		share(profile, best);
	}

	public static void setLevel(PlayerProfile profile, int level, boolean exact) {
		var state = profile.current();
		setLevel(state, level);
		if (exact) state.exp = 0;
		share(profile, state);
	}

	/** Debug level changes cannot mint points by bouncing across a threshold. */
	public static void setLevel(CharacterState state, int level) {
		if (level < state.level) {
			state.stats.clear();
			state.talents.clear();
			state.skills.clear();
			state.paid.clear();
		}
		state.level = level;
		state.statePoints = Math.max(0, LevelCurve.statsAt(level) - allocatedStats(state));
		state.skillPoints = Math.max(0, LevelCurve.talentsAt(level) - allocatedTalents(state));
	}

	public static int allocatedStats(CharacterState state) {
		long total = 0;
		for (Integer value : state.stats.values()) {
			if (value != null && value > 0) {
				total = addSaturated(total, value);
			}
		}
		return cap(total);
	}

	public static int allocatedTalents(CharacterState state) {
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

	private static long addSaturated(long left, long right) {
		if (right > 0 && left > Long.MAX_VALUE - right) {
			return Long.MAX_VALUE;
		}
		return left + right;
	}

	private static int cap(long value) {
		return value > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) value;
	}
}
