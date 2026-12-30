package dev.g2xmc.data;

import java.util.List;
import java.util.Map;
import java.util.Set;
import dev.g2xmc.entity.Variant;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Server-owned MC adaptation values for the workstation batch (D173, D183).
 * Daily definitions fail closed instead of paying a fallback job.
 */
public final class WorkstationRules {
	private static final JsonObject ROOT =
			GameplayData.read("/data/g2xmc/gameplay/workstation_rules.json");

	public record Reward(int exp, long credits, long tech, long scrap, int item, int count) {}
	public record Job(int id, String name, int level, int stars, int required, List<Reward> rewards) {
		public static int advance(int current, int required, long credited) {
			if (credited <= 0 || current >= required) return current;
			return current + (int) Math.min(credited, (long) required - current);
		}

		public Reward reward(int difficulty) {
			if (difficulty < 1 || difficulty > 3) throw new IllegalArgumentException("difficulty");
			return rewards.get(rewards.size() == 1 ? 0 : difficulty-1);
		}
	}
	public record Commission(long rerollCost, long baseDailyTech, long completionTech,
			Set<Variant> hunt, Map<Integer,Job> jobs) {}

	public record Armor(long levelCostTech) {}

	public static final Commission COMMISSION = readCommission();
	public static final Armor ARMOR = readArmor();

	private WorkstationRules() {}

	private static Commission readCommission() {
		JsonObject c = object(ROOT, "commission");
		var jobs = new java.util.LinkedHashMap<Integer,Job>();
		var allowed = Set.of(4101,4201,4401,4501,4502,4503,4801,4802,4803,4901,4902,4903);
		for (var element : c.getAsJsonArray("jobs")) {
			var row = element.getAsJsonObject();
			int id = number(row,"id",1,99999);
			var rewards = new java.util.ArrayList<Reward>();
			for (var r : row.getAsJsonArray("rewards")) {
				var pay = r.getAsJsonObject();
				rewards.add(new Reward(amount(pay,"exp"), amount(pay,"credits"), amount(pay,"tech"),
						amount(pay,"scrap"),number(pay,"item",1,4),number(pay,"count",1,3)));
			}
			String name = row.get("name").getAsString();
			if (!allowed.contains(id) || jobs.containsKey(id) || name.isBlank() || rewards.size() != (id < 4500 ? 3 : 1))
				throw new IllegalArgumentException("Invalid commission " + id);
			jobs.put(id,new Job(id,name,number(row,"level",1,100),number(row,"stars",1,3),
					number(row,"required",1,Integer.MAX_VALUE),List.copyOf(rewards)));
		}
		if (!jobs.keySet().equals(allowed)) throw new IllegalArgumentException("Incomplete daily table");
		var hunt = java.util.EnumSet.noneOf(Variant.class);
		for (var v : c.getAsJsonArray("hunt")) hunt.add(Variant.valueOf(v.getAsString()));
		if (hunt.isEmpty()) throw new IllegalArgumentException("Empty daily hunt");
		return new Commission(
				positiveLong(c, "rerollCost", 200L, Integer.MAX_VALUE),
				positiveLong(c, "baseDailyTech", 200L, Integer.MAX_VALUE),
				positiveLong(c, "completionTech", 500L, Integer.MAX_VALUE),
				Set.copyOf(hunt),java.util.Collections.unmodifiableMap(jobs));
	}

	private static Armor readArmor() {
		JsonObject a = object(ROOT, "armor");
		return new Armor(positiveLong(a, "levelCostTech", 100L, Integer.MAX_VALUE));
	}

	private static int number(JsonObject o, String key, int min, int max) {
		var e = o.getAsJsonPrimitive(key);
		if (e == null || !e.isNumber()) throw new IllegalArgumentException(key);
		int number = e.getAsBigDecimal().intValueExact();
		if (number < min || number > max) throw new IllegalArgumentException(key);
		return number;
	}

	private static int amount(JsonObject o, String key) {
		return number(o,key,0,Integer.MAX_VALUE);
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

}
