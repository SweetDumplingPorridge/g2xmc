package dev.g2xmc.talent;

import java.util.HashMap;
import java.util.List;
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
		ROW_LIMIT,
		PREREQUISITE,
		/** Layer 11: handed out by the 51-point threshold, never bought. */
		AUTO_NODE
	}

	private TalentProgression() {
	}

	/** talent id -> category, computed once for the layer thresholds. */
	private static final Map<String, String> CATEGORY_OF = buildCategories();

	/** talent id -> layer, so the spend count can skip granted auto nodes. */
	private static final Map<String, Integer> LAYER_OF = buildLayers();

	private static Map<String, String> buildCategories() {
		Map<String, String> out = new HashMap<>();
		for (TalentDefinition def : GameplayData.talents().values()) {
			out.put(def.id(), def.category());
		}
		return Map.copyOf(out);
	}

	private static Map<String, Integer> buildLayers() {
		Map<String, Integer> out = new HashMap<>();
		for (TalentDefinition def : GameplayData.talents().values()) {
			out.put(def.id(), def.layer());
		}
		return Map.copyOf(out);
	}

	/** Points spent across every category (diagnostics and the screen header). */
	public static int categoryPoints(CharacterState state) {
		return TalentRules.categoryPoints(state.talents, null, CATEGORY_OF, LAYER_OF::get);
	}

	/** Points spent in one category. Delegates to the one pure implementation. */
	public static int categoryPoints(CharacterState state, String category) {
		return TalentRules.categoryPoints(state.talents, category, CATEGORY_OF, LAYER_OF::get);
	}

	/**
	 * The single refusal decision for a node, shared by the server spend path, the
	 * command listing and the client screen.
	 */
	public static TalentRules.Refusal refusal(CharacterState state, TalentDefinition def) {
		return new TalentAllocation(state.talents).refusal(def, state.talentLevel(def.id()),
				state.skillPoints, categoryPoints(state, def.category()), prerequisiteMet(state, def));
	}

	/** Whether the player could spend a point on this talent right now (UI hint + server check). */
	public static boolean canSpend(CharacterState state, TalentDefinition def) {
		return refusal(state, def) == TalentRules.Refusal.ALLOWED;
	}

	/**
	 * Hands out every layer-11 node whose category has reached the 51-point
	 * threshold.
	 *
	 * <p>Idempotent by construction: the level is only written when it is still 0,
	 * so a join, a character switch and a spend all running this in one session
	 * hand out exactly one level, and no point is ever deducted. Granting does not
	 * raise {@link #categoryPoints} either, because auto nodes are excluded from
	 * the spend count.
	 *
	 * @return the nodes granted by <em>this</em> call, empty when there was
	 *         nothing left to hand out
	 */
	public static List<TalentDefinition> grantAutoNodes(CharacterState state) {
		List<TalentDefinition> granted = new java.util.ArrayList<>();
		for (TalentDefinition def : GameplayData.talents().values()) {
			if (def.layer() < TalentRules.LAYERS) {
				continue;
			}
			if (!TalentRules.shouldGrantAuto(def.layer(), state.talentLevel(def.id()),
					categoryPoints(state, def.category()))) {
				continue;
			}
			state.talents.put(def.id(), 1);
			granted.add(def);
		}
		granted.sort(java.util.Comparator.comparingInt(TalentDefinition::number));
		return granted;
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
		Result result = toResult(refusal(state, def));
		if (result != Result.SPENT) {
			return result;
		}

		state.skillPoints -= def.costPerLevel();
		state.talents.put(talentId, state.talentLevel(talentId) + 1);
		if (def.number() == 105) TalentActions.chargeFloatingShield(player, state.talentLevel(talentId));
		// Attribute channels (movement speed, melee damage) are recomputed and both
		// client snapshots are refreshed by the one publish entry, so a spend that
		// crosses 51 points also hands out the layer-11 node in the same step.
		dev.g2xmc.player.Progression.publish(player);
		if (talentId.equals("special_001")) dev.g2xmc.event.G2Events.reportThreat(player);
		return Result.SPENT;
	}

	private static Result toResult(TalentRules.Refusal refusal) {
		return switch (refusal) {
			case ALLOWED -> Result.SPENT;
			case MAXED -> Result.MAXED;
			case AUTO_NODE -> Result.AUTO_NODE;
			case NO_POINTS -> Result.NO_POINTS;
			case LAYER_LOCKED -> Result.LAYER_LOCKED;
			case ROW_LIMIT -> Result.ROW_LIMIT;
			case PREREQUISITE -> Result.PREREQUISITE;
		};
	}

	/** Short reason for the command listing, so a refusal is readable without a UI. */
	public static String describeRefusal(TalentRules.Refusal refusal) {
		return switch (refusal) {
			case ALLOWED -> "可提升";
			case MAXED -> "已满级";
			case AUTO_NODE -> "自动获得";
			case NO_POINTS -> "点数不足";
			case LAYER_LOCKED -> "该层未解锁";
			case ROW_LIMIT -> "本层已满";
			case PREREQUISITE -> "前置未满";
		};
	}

	/** Human-readable refusal, used by the command and the screen. */
	public static String describe(Result result, String talentName) {
		return switch (result) {
			case SPENT -> "已提升天赋：" + talentName;
			case UNKNOWN_TALENT -> "未知天赋";
			case NO_POINTS -> "技能点不足";
			case MAXED -> "该天赋已满级";
			case LAYER_LOCKED -> "该层尚未解锁（需要先在前面层级投入点数）";
			case ROW_LIMIT -> "每层最多 10 点，特殊 1 点，战斗、生存、辅助各 6 点";
			case PREREQUISITE -> "需要先点满前置天赋";
			case AUTO_NODE -> "该天赋在本类别投入 51 点后自动获得，无需花费";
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
