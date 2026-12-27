package dev.g2xmc.data;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Server-owned MC adaptation values for the workstation batch (D173, D183).
 * Missing or invalid entries fall back to the previously shipped defaults;
 * prices, rewards and experience must fit within a positive signed int.
 */
public final class WorkstationRules {
	private static final JsonObject ROOT =
			GameplayData.read("/data/g2xmc/gameplay/workstation_rules.json");

	public record CommissionTier(int required, long credits, long tech, double exp) {}

	public record Commission(long rerollCost, long baseDailyTech, long completionTech,
			int enemyCredits, int lootCredits, int targetKills, int eliteKills,
			CommissionTier simple, CommissionTier normal, CommissionTier hard) {}

	public record Armor(long levelCostTech) {}

	public static final Commission COMMISSION = readCommission();
	public static final Armor ARMOR = readArmor();

	private WorkstationRules() {}

	private static Commission readCommission() {
		JsonObject c = object(ROOT, "commission");
		return new Commission(
				positiveLong(c, "rerollCost", 200L, Integer.MAX_VALUE),
				positiveLong(c, "baseDailyTech", 200L, Integer.MAX_VALUE),
				positiveLong(c, "completionTech", 500L, Integer.MAX_VALUE),
				(int) positiveLong(c, "enemyCredits", 20, Integer.MAX_VALUE),
				(int) positiveLong(c, "lootCredits", 30, Integer.MAX_VALUE),
				(int) positiveLong(c, "targetKills", 3, Integer.MAX_VALUE),
				(int) positiveLong(c, "eliteKills", 3, Integer.MAX_VALUE),
				tier(object(c, "simple"), 5, 300L, 30L, 200.0),
				tier(object(c, "normal"), 12, 700L, 60L, 500.0),
				tier(object(c, "hard"), 25, 1500L, 120L, 1200.0));
	}

	private static Armor readArmor() {
		JsonObject a = object(ROOT, "armor");
		return new Armor(positiveLong(a, "levelCostTech", 100L, Integer.MAX_VALUE));
	}

	private static CommissionTier tier(JsonObject o, int required, long credits, long tech, double exp) {
		return new CommissionTier(
				(int) positiveLong(o, "required", required, Integer.MAX_VALUE),
				positiveLong(o, "credits", credits, Integer.MAX_VALUE),
				positiveLong(o, "tech", tech, Integer.MAX_VALUE),
				positiveDouble(o, "exp", exp));
	}

	private static JsonObject object(JsonObject parent, String key) {
		JsonElement e = parent == null ? null : parent.get(key);
		return e != null && e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
	}

	private static long positiveLong(JsonObject o, String key, long fallback, long max) {
		JsonElement e = o == null ? null : o.get(key);
		if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) return fallback;
		double raw = e.getAsDouble();
		if (!Double.isFinite(raw) || raw != Math.rint(raw) || raw < 1.0 || raw > max) return fallback;
		return (long) raw;
	}

	private static double positiveDouble(JsonObject o, String key, double fallback) {
		JsonElement e = o == null ? null : o.get(key);
		if (e == null || !e.isJsonPrimitive() || !e.getAsJsonPrimitive().isNumber()) return fallback;
		double raw = e.getAsDouble();
		return Double.isFinite(raw) && raw > 0.0 && raw <= Integer.MAX_VALUE ? raw : fallback;
	}
}
