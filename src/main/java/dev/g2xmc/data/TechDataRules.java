package dev.g2xmc.data;

import java.util.HashMap;
import java.util.Map;

/** table_Misc_info.item_price_tech_point_36 keyed by item_index_state_2.
 * The two items called 月兔的手雷 have different values. Never join by display name.
 */
public final class TechDataRules {
	private static final Map<Integer, Integer> POINTS = load();

	private TechDataRules() {}

	private static Map<Integer, Integer> load() {
		var root = GameplayData.read("/data/g2xmc/gameplay/tech_data_points.json");
		if (root.size() != 53) {
			throw new IllegalStateException("expected exactly 53 tech documents");
		}
		var result = new HashMap<Integer, Integer>();
		for (int id = 1387; id <= 1439; id++) {
			var value = root.get(Integer.toString(id));
			if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
				throw new IllegalStateException("missing tech value for " + id);
			}
			int points = value.getAsBigDecimal().intValueExact();
			if (points < 250 || points > 3000) {
				throw new IllegalStateException("invalid tech value for " + id);
			}
			result.put(id, points);
		}
		return Map.copyOf(result);
	}

	public static int points(int globalId) {
		return POINTS.getOrDefault(globalId, 0);
	}
}
