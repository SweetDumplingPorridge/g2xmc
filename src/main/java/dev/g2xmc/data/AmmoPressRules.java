package dev.g2xmc.data;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import dev.g2xmc.combat.AmmoKind;
import com.google.gson.JsonObject;

/** Exact hundredths, additive per-level bonus and ceil costs. No floating point currency. */
public final class AmmoPressRules {
	private static final JsonObject DATA = GameplayData.read("/data/g2xmc/gameplay/ammo_conversion.json");
	private static final JsonObject UPGRADE = DATA.getAsJsonObject("original_rules").getAsJsonObject("upgrade");
	public static final int CAP = UPGRADE.get("max_level").getAsInt();
	public static final int TECH = UPGRADE.get("cost_tech").getAsInt();
	private static final int BONUS = UPGRADE.get("conversion_bonus_percent").getAsInt();
	private static final Map<String, Map<AmmoKind,Integer>> RATES = new HashMap<>();
	private static final Map<AmmoKind, Float> DAMAGE = new EnumMap<>(AmmoKind.class);

	static {
		for (var row : DATA.getAsJsonArray("guns")) {
			var gun = row.getAsJsonObject();
			var map = new EnumMap<AmmoKind,Integer>(AmmoKind.class);
			gun.getAsJsonObject("rates").entrySet().forEach(e -> {
				int rate = e.getValue().getAsBigDecimal().movePointRight(2).intValueExact();
				if (rate < 0 || rate > 200) throw new IllegalArgumentException(e.getKey());
				map.put(AmmoKind.byId(e.getKey()), rate);
			});
			if (map.size() != 8 || RATES.put(gun.get("id").getAsString(), map) != null)
				throw new IllegalArgumentException("invalid ammunition row");
		}
		DATA.getAsJsonObject("mc_damage").entrySet().forEach(e -> {
			float factor = e.getValue().getAsFloat();
			if (!(factor > 0 && factor <= 4)) throw new IllegalArgumentException(e.getKey());
			DAMAGE.put(AmmoKind.byId(e.getKey()), factor);
		});
		if (!RATES.keySet().equals(GameplayData.weapons().keySet()) || DAMAGE.size() != 8
				|| CAP != 4 || TECH != 3500 || BONUS != 5) throw new IllegalArgumentException("ammo table");
	}

	private AmmoPressRules() {}
	public static void init() {}
	public static float damage(AmmoKind kind) { return DAMAGE.get(kind); }

	public static int cost(String id, AmmoKind kind, int rounds, int level) {
		if (level < 0 || level > CAP || rounds <= 0) throw new IllegalArgumentException();
		int scale = RATES.get(id).get(kind) * (100 + BONUS * level);
		return scale == 0 ? 0 : Math.toIntExact(Math.ceilDiv(10000L * rounds, scale));
	}

	// Loose rounds can move between guns and owners. Value them at the best
	// possible yield, including the separate 3:6 MC anchor, to prevent arbitrage.
	public static int refund(AmmoKind kind, int rounds) {
		int rate = RATES.values().stream().mapToInt(row -> row.get(kind)).max().orElseThrow();
		int scale = Math.max(20000, rate * (100 + CAP * BONUS));
		int worth = (int) (10000L * rounds / scale);
		return Math.max(0, worth - dev.g2xmc.combat.WeaponReserve.unloadLoss(worth));
	}
}
