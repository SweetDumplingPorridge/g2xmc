package dev.g2xmc.talent;

/**
 * Talent-tree unlock rules, as pure functions.
 *
 * <p>Source: {@code 内容清单-v0.1.md} §4.
 * <ul>
 *   <li>4 categories x 11 layers, 3 nodes per layer;</li>
 *   <li>each level costs 1 point, up to {@code max_level} (3);</li>
 *   <li>layer N is reachable once the category has spent at least as many points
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

	/** Layer 11 is granted automatically by the 51-point threshold, never bought. */
	public static boolean isAutoNode(int layer, int pointsSpentInCategory) {
		return layer >= LAYERS && pointsSpentInCategory >= LAYER_11_POINTS;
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
		if (isAutoNode(layer, pointsSpentInCategory)) {
			return false;
		}
		if (currentLevel >= maxLevel) {
			return false;
		}
		if (currentPoints < minCost()) {
			return false;
		}
		return layerUnlocked(layer, pointsSpentInCategory);
	}

	/** Every decoded talent costs 1 point per level; kept as a named constant. */
	public static int minCost() {
		return 1;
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

	/** Points spent in one category, for the layer/auto-node thresholds. */
	public static int categoryPoints(java.util.Map<String, Integer> levels,
			java.util.Map<String, String> categoryOf) {
		int total = 0;
		for (java.util.Map.Entry<String, Integer> entry : levels.entrySet()) {
			Integer level = entry.getValue();
			if (level == null || level <= 0) {
				continue;
			}
			String category = categoryOf.get(entry.getKey());
			if (category != null) {
				total += level;
			}
		}
		return total;
	}
}
