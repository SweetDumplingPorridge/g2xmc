package dev.g2xmc.skill;

import java.util.LinkedHashMap;
import java.util.Map;

/** Skill catalogue of the slice. Cooldowns are in ticks. */
public final class Skills {
	public record Def(String id, String name, int cooldownTicks, String owner) {
	}

	private static final Map<String, Def> ALL = new LinkedHashMap<>();

	static {
		ALL.put("wind_dash", new Def("wind_dash", "疾风突进", 160, "aya"));
		ALL.put("wind_blade", new Def("wind_blade", "风刃", 120, "aya"));
		ALL.put("iron_wall", new Def("iron_wall", "铁壁", 400, "mmj"));
		ALL.put("shield_bash", new Def("shield_bash", "盾击", 200, "mmj"));
	}

	private Skills() {
	}

	public static Def of(String id) {
		return ALL.get(id);
	}

	public static Map<String, Def> all() {
		return ALL;
	}
}
