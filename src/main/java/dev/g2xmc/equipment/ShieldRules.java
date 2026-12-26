package dev.g2xmc.equipment;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.g2xmc.registry.G2Items;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Per-generator shield policy read from {@code gameplay/gear_adaptation.json}.
 *
 * <p>Only the dedicated generator slot is read; hand, inventory and vanilla
 * offhand stacks are not generators here. A missing {@code rechargeDelaySeconds}
 * keeps the server's base delay so the existing attributes and talents apply.
 * An explicit zero bypasses both the 0.5 second floor and every modifier.
 */
public final class ShieldRules {
	private static final String RESOURCE = "/data/g2xmc/gameplay/gear_adaptation.json";

	public record Rule(boolean breakProtection, Double rechargeDelaySeconds) {
		public Rule {
			if (rechargeDelaySeconds != null
					&& (!Double.isFinite(rechargeDelaySeconds) || rechargeDelaySeconds < 0.0)) {
				throw new IllegalArgumentException(
						"rechargeDelaySeconds must be finite and non-negative: " + rechargeDelaySeconds);
			}
		}
	}

	public static final Rule DEFAULT = new Rule(true, null);

	private static final Map<Integer, Rule> GENERATORS = load();

	private ShieldRules() {
	}

	public static Rule ruleFor(Player player) {
		if (player == null) {
			return DEFAULT;
		}
		int id = ShieldGenerator.installedModelId(player);
		return dev.g2xmc.config.ServerConfig.current().generators().getOrDefault(id, ruleForId(id));
	}

	public static Rule ruleFor(ItemStack stack) {
		if (stack == null || stack.isEmpty() || stack.getCount() != 1) {
			return DEFAULT;
		}
		return ruleForId(G2Items.catalogueId(stack.getItem()));
	}

	public static Rule ruleForId(int globalId) {
		return GENERATORS.getOrDefault(globalId, DEFAULT);
	}

	private static Map<Integer, Rule> load() {
		try (InputStream stream = ShieldRules.class.getResourceAsStream(RESOURCE)) {
			if (stream == null) {
				throw new IllegalStateException("Missing " + RESOURCE);
			}
			JsonObject root = JsonParser.parseReader(
					new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
			JsonElement generators = root.get("generators");
			if (generators == null || generators.isJsonNull()) {
				return Map.of();
			}
			if (!generators.isJsonObject()) {
				throw new IllegalStateException("gear_adaptation generators must be an object");
			}
			return parse(generators.getAsJsonObject());
		} catch (IOException error) {
			throw new IllegalStateException("Cannot read " + RESOURCE, error);
		}
	}

	public static Map<Integer, Rule> parse(JsonObject generators) {
		Map<Integer, Rule> result = new LinkedHashMap<>();
		for (Map.Entry<String, JsonElement> entry : generators.entrySet()) {
			int id;
			try {
				id = Integer.parseInt(entry.getKey());
			} catch (NumberFormatException failure) {
				throw new IllegalStateException("Invalid generator id " + entry.getKey(), failure);
			}
			if (id < 1 || id > 666 || !entry.getValue().isJsonObject()) {
				throw new IllegalStateException("Invalid generator rule " + entry.getKey());
			}
			JsonObject row = entry.getValue().getAsJsonObject();
			JsonElement protection = row.get("breakProtection");
			if (protection == null || !protection.isJsonPrimitive()
					|| !protection.getAsJsonPrimitive().isBoolean()) {
				throw new IllegalStateException("Generator " + id + " is missing breakProtection");
			}
			Double delay = null;
			JsonElement delayElement = row.get("rechargeDelaySeconds");
			if (delayElement != null && !delayElement.isJsonNull()) {
				if (!delayElement.isJsonPrimitive()
						|| !delayElement.getAsJsonPrimitive().isNumber()) {
					throw new IllegalStateException(
							"Generator " + id + " has invalid rechargeDelaySeconds");
				}
				delay = delayElement.getAsDouble();
			}
			result.put(id, new Rule(protection.getAsBoolean(), delay));
		}
		return Map.copyOf(result);
	}
}
