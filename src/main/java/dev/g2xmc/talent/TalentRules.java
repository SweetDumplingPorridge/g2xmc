package dev.g2xmc.talent;

/**
 * Talent-tree unlock rules, as pure functions.
 *
 * <p>Source: {@code 内容清单-v0.1.md} §4.
 * <ul>
 *   <li>4 categories x 11 layers, 3 nodes per layer;</li>
 *   <li>each level costs 1 point, up to {@code max_level} (3);</li>
 *   <li>layer N is reachable once earlier rows have at least as many points
 *       as the layers below it demand;</li>
 *   <li>spending 51 points in one category auto-grants that category's layer-11
 *       node.</li>
 * </ul>
 *
 * <p>Deliberately Minecraft-free so every rule is unit-testable. The server is
 * the only caller that writes; the client UI just asks these methods to grey out
 * nodes, and the server re-checks on every request.
 */
public final class TalentRules {
	public static final int LAYERS = 11;
	public static final int NODES_PER_LAYER = 3;
	public static final int LAYER_11_POINTS = 51;
	public static final int MAX_LEVEL = 3;

	private TalentRules() {
	}

	/** Points spent to unlock a node in {@code layer}: 3 nodes per earlier layer, 1 point each. */
	public static int pointsRequiredForLayer(int layer) {
		if (layer <= 1) {
			return 0;
		}
		if (layer >= LAYERS) {
			return LAYER_11_POINTS;
		}
		return (layer - 1) * NODES_PER_LAYER;
	}

	public static boolean layerUnlocked(int layer, int pointsSpentInCategory) {
		return pointsSpentInCategory >= pointsRequiredForLayer(layer);
	}

	/** Layer 11 and later are automatic tiers, never bought. */
	public static boolean isAutoLayer(int layer) {
		return layer >= LAYERS;
	}

	/** Layer 11 is granted automatically by the 51-point threshold, never bought. */
	public static boolean isAutoNode(int layer, int pointsSpentInCategory) {
		return isAutoLayer(layer) && pointsSpentInCategory >= LAYER_11_POINTS;
	}

	/**
	 * Whether the auto node at {@code layer} still has to be handed out.
	 *
	 * <p>Granting is idempotent: once the level is recorded the threshold no
	 * longer grants anything, so a save/load round trip cannot hand out a second
	 * copy and cannot charge a point for the first one.
	 */
	public static boolean shouldGrantAuto(int layer, int currentLevel, int pointsSpentInCategory) {
		return currentLevel <= 0 && isAutoNode(layer, pointsSpentInCategory);
	}

	/**
	 * The single reason a node cannot be levelled right now.
	 *
	 * <p>Both the server ({@code TalentProgression.spend}) and the client screen
	 * resolve this through the same function, so "greyed out" and "refused" can no
	 * longer disagree — before this existed the screen ignored prerequisites and
	 * painted a node green that the server would reject.
	 */
	public enum Refusal {
		ALLOWED,
		MAXED,
		/** Layer 11: granted at 51 points, never bought. */
		AUTO_NODE,
		NO_POINTS,
		LAYER_LOCKED,
		ROW_LIMIT,
		PREREQUISITE
	}

	/**
	 * Why a node cannot be levelled, or {@link Refusal#ALLOWED}.
	 *
	 * <p>Order matters and is the server's historical order: maxed first, then the
	 * auto node, then affordability, then reachability, then the prerequisite.
	 *
	 * @param currentLevel          levels already bought
	 * @param currentPoints         points available to spend
	 * @param pointsSpentInCategory points already spent in this node's category
	 * @param prerequisiteMet       whether the declared prerequisite is satisfied
	 */
	public static Refusal refusal(int layer, int maxLevel, int currentLevel, int currentPoints,
			int pointsSpentInCategory, boolean prerequisiteMet) {
		if (currentLevel >= maxLevel) {
			return Refusal.MAXED;
		}
		if (isAutoNode(layer, pointsSpentInCategory)) {
			return Refusal.AUTO_NODE;
		}
		if (currentPoints < minCost()) {
			return Refusal.NO_POINTS;
		}
		if (!layerUnlocked(layer, pointsSpentInCategory)) {
			return Refusal.LAYER_LOCKED;
		}
		if (!prerequisiteMet) {
			return Refusal.PREREQUISITE;
		}
		return Refusal.ALLOWED;
	}

	/**
	 * Whether a node can be levelled one more time.
	 *
	 * @param currentLevel         level already bought
	 * @param currentPoints        points available to spend
	 * @param pointsSpentInCategory points already spent in this node's category
	 */
	public static boolean canLevelUp(int layer, int maxLevel, int currentLevel, int currentPoints,
			int pointsSpentInCategory) {
		return refusal(layer, maxLevel, currentLevel, currentPoints, pointsSpentInCategory,
				true) == Refusal.ALLOWED;
	}

	/** Every decoded talent costs 1 point per level; kept as a named constant. */
	public static int minCost() {
		return 1;
	}

	/** Whether a decoded node has only one rank. */
	public static boolean isSingleLevel(int maxLevel) {
		return maxLevel == 1;
	}

	/**
	 * Whether the required base talent has reached its required level.
	 *
	 * <p>6 original talents gate on another talent at level 3 (decoded from
	 * {@code spell_need_spell}). The caller resolves the id to a level; this keeps
	 * the rule pure.
	 */
	public static boolean prerequisiteMet(String prerequisiteTalent, int requiredLevel,
			java.util.function.ToIntFunction<String> levelOf) {
		if (prerequisiteTalent == null) {
			return true;
		}
		return levelOf.applyAsInt(prerequisiteTalent) >= requiredLevel;
	}

	/**
	 * Points actually spent in one category, for the layer/auto-node thresholds.
	 *
	 * <p>Layer-11 nodes are <em>excluded</em>: they are granted by the 51-point
	 * threshold, not paid for. Counting them would make the total read 52 right
	 * after the grant, and a later threshold would then be off by one per granted
	 * node.
	 *
	 * <p>This is the only implementation of the count. It used to exist twice —
	 * once here and once as a hand-written loop in {@code TalentProgression} — and
	 * the two could drift apart silently (the reverse-verification for this change
	 * only broke the copy nothing called).
	 *
	 * @param category {@code null} to sum every category
	 */
	public static int categoryPoints(java.util.Map<String, Integer> levels, String category,
			java.util.Map<String, String> categoryOf, java.util.function.ToIntFunction<String> layerOf) {
		int total = 0;
		for (java.util.Map.Entry<String, Integer> entry : levels.entrySet()) {
			Integer level = entry.getValue();
			if (level == null || level <= 0) {
				continue;
			}
			// Unknown nodes survive version changes. Never unbox their absent layer.
			String nodeCategory = categoryOf.get(entry.getKey());
			if (nodeCategory == null || layerOf.applyAsInt(entry.getKey()) >= LAYERS) {
				continue;
			}
			if (category != null && !category.equals(nodeCategory)) {
				continue;
			}
			total += level;
		}
		return total;
	}
}
