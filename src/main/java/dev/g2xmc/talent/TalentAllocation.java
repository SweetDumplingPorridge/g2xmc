package dev.g2xmc.talent;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.TalentDefinition;
import java.util.Map;

/** Paid ranks only. Keep the same per-row ledger for the server and the growth screen. */
public final class TalentAllocation {
	public static final int ROW_CAP = 10;
	private final int[][] used = new int[TalentRules.LAYERS][4];
	private final int[] total = new int[TalentRules.LAYERS];

	private static int column(String category) {
		return switch (category) {
			case "special" -> 0;
			case "battle" -> 1;
			case "survival" -> 2;
			case "support" -> 3;
			default -> -1;
		};
	}

	public TalentAllocation(Map<String, Integer> levels) {
		levels.forEach((id, level) -> {
			TalentDefinition node = GameplayData.talent(id);
			if (node == null || node.layer() < 1 || TalentRules.isAutoLayer(node.layer())) return;
			int col = column(node.category());
			if (col < 0) return;
			int row = node.layer();
			int paid = Math.clamp(level, 0, node.maxLevel());
			used[row][col] = Math.min(col == 0 ? 1 : 6, used[row][col] + paid);
		});
		for (int i = 1; i < total.length; i++) {
			for (int n : used[i]) total[i] += n;
			total[i] = Math.min(total[i], ROW_CAP);
		}
	}

	public int row(int layer) {
		return total[layer];
	}

	public int through(int layer) {
		int sum = 0;
		for (int i = 1; i <= Math.min(layer, total.length - 1); i++) sum += total[i];
		return sum;
	}

	public int progress(int rank) {
		return through(3 * rank);
	}

	public TalentRules.Refusal refusal(TalentDefinition def, int current, int points,
			int categoryPoints, boolean prerequisite) {
		int layer = def.layer();
		boolean auto = TalentRules.isAutoLayer(layer);
		// MC adaptation: earlier rows contribute to regular access across columns.
		// Specialization still depends on the selected category alone.
		var reason = TalentRules.refusal(layer, def.maxLevel(), current, points,
				auto ? categoryPoints : through(layer - 1), prerequisite);
		if (auto || reason != TalentRules.Refusal.ALLOWED && reason != TalentRules.Refusal.PREREQUISITE) return reason;
		int col = column(def.category());
		if (row(layer) >= ROW_CAP || col < 0 || used[layer][col] >= (col == 0 ? 1 : 6)) {
			return TalentRules.Refusal.ROW_LIMIT;
		}
		return reason;
	}
}
