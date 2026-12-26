package dev.g2xmc.player;

import java.util.List;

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

		// force() applies the attributes *and* records the fingerprint; calling
		// Characters.applyStats separately would just do the same work twice.
		StatRecompute.force(player);
		ProfileSync.send(player);
		TalentSyncPayload.send(player);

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
	 * Grants exp, handles the rebirth step and publishes once.
	 *
	 * @return levels gained by this call (0 when the exp did not fill the bar)
	 */
	public static int awardExp(ServerPlayer player, double amount) {
		PlayerProfile profile = Profiles.get(player);
		CharacterState state = profile.current();
		int levels = LevelCurve.addExp(state, amount);
		if (state.level >= LevelCurve.MAX_LEVEL && LevelCurve.rebirth(state)) {
			profile.ascension = Math.min(LevelCurve.ASCENSION_MAX, profile.ascension + 1);
			player.sendSystemMessage(Component.literal("扬升 Lv." + profile.ascension));
		}
		if (levels <= 0) {
			return 0;
		}
		player.sendSystemMessage(Component.literal(
				"等级提升 → Lv." + state.level + "（技能点 +" + levels + "）"));
		publish(player);
		return levels;
	}
}
