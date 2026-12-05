package dev.g2xmc.talent;

import java.util.HashMap;
import java.util.Map;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.TalentDefinition;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server-authoritative talent spending.
 *
 * <p>The client only sends "spend one point on talent X". Every check runs here:
 * the talent exists, the point budget allows it, the layer is reachable, and the
 * node still has levels left. Anything the client renders as "clickable" is
 * re-verified, so a tampered UI cannot buy a locked node.
 *
 * <p>Spending uses {@code skillPoints} (the levelling pool) — the six-stat points
 * are a separate track and must not unlock talents
 * ({@code 详细设计-属性与装备-v0.1.md} §3).
 */
public final class TalentProgression {
	public enum Result {
		SPENT,
		UNKNOWN_TALENT,
		NO_POINTS,
		MAXED,
		LAYER_LOCKED,
		PREREQUISITE
	}

	private TalentProgression() {
	}

	/** talent id -> category, computed once for the layer thresholds. */
	private static final Map<String, String> CATEGORY_OF = buildCategories();

	private static Map<String, String> buildCategories() {
		Map<String, String> out = new HashMap<>();
		for (TalentDefinition def : GameplayData.talents().values()) {
			out.put(def.id(), def.category());
		}
		return Map.copyOf(out);
	}

	public static int categoryPoints(CharacterState state) {
		return TalentRules.categoryPoints(state.talents, CATEGORY_OF);
	}

	public static int categoryPoints(CharacterState state, String category) {
		int total = 0;
		for (Map.Entry<String, Integer> entry : state.talents.entrySet()) {
			if (!category.equals(CATEGORY_OF.get(entry.getKey()))) {
				continue;
			}
			Integer level = entry.getValue();
			total += level == null ? 0 : Math.max(0, level);
		}
		return total;
	}

	/** Whether the player could spend a point on this talent right now (UI hint + server check). */
	public static boolean canSpend(CharacterState state, TalentDefinition def) {
		int level = state.talentLevel(def.id());
		int spent = categoryPoints(state, def.category());
		if (!TalentRules.canLevelUp(def.layer(), def.maxLevel(), level, state.skillPoints, spent)) {
			return false;
		}
		return prerequisiteMet(state, def);
	}

	/** Resolves a talent's prerequisite against the character's recorded levels. */
	public static boolean prerequisiteMet(CharacterState state, TalentDefinition def) {
		TalentDefinition.Prerequisite prereq = def.prerequisite();
		if (prereq == null) {
			return true;
		}
		return TalentRules.prerequisiteMet(prereq.talentId(), prereq.level(), state::talentLevel);
	}

	public static Result spend(ServerPlayer player, String talentId) {
		TalentDefinition def = GameplayData.talent(talentId);
		if (def == null) {
			return Result.UNKNOWN_TALENT;
		}
		PlayerProfile profile = Profiles.get(player);
		CharacterState state = profile.current();
		int level = state.talentLevel(talentId);
		if (level >= def.maxLevel()) {
			return Result.MAXED;
		}
		if (state.skillPoints < def.costPerLevel()) {
			return Result.NO_POINTS;
		}
		if (!TalentRules.layerUnlocked(def.layer(), categoryPoints(state, def.category()))) {
			return Result.LAYER_LOCKED;
		}
		if (!prerequisiteMet(state, def)) {
			return Result.PREREQUISITE;
		}

		state.skillPoints -= def.costPerLevel();
		state.talents.put(talentId, level + 1);
		// Attribute channels (movement speed, melee damage) are recomputed now so
		// the effect is live without a relog.
		dev.g2xmc.character.Characters.applyStats(player);
		dev.g2xmc.net.TalentSyncPayload.send(player);
		return Result.SPENT;
	}

	/** Human-readable refusal, used by the command and the screen. */
	public static String describe(Result result, String talentName) {
		return switch (result) {
			case SPENT -> "已提升天赋：" + talentName;
			case UNKNOWN_TALENT -> "未知天赋";
			case NO_POINTS -> "技能点不足";
			case MAXED -> "该天赋已满级";
			case LAYER_LOCKED -> "该层尚未解锁（需要先在本类别投入点数）";
			case PREREQUISITE -> "需要先点满前置天赋";
		};
	}

	public static void notify(ServerPlayer player, Result result, String talentName) {
		Component text = Component.literal(describe(result, talentName));
		if (result == Result.SPENT) {
			player.sendOverlayMessage(text);
		} else {
			player.sendSystemMessage(text);
		}
	}
}
