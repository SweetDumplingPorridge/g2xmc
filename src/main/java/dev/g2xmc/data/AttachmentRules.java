package dev.g2xmc.data;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.attachment.Attachments;
import net.minecraft.resources.Identifier;

/**
 * Runtime view of {@code attachment_rules.json}.
 *
 * <p>Only active rows are loaded. A row applies only when its canonical
 * source attachment number is mounted in the declared slot of a compatible
 * weapon. Numeric effects are additive across the eight slots; the stacking
 * rule, clamps and Minecraft mappings are documented in
 * {@code AttachmentEffects}.
 */
public final class AttachmentRules {
	private static final String RESOURCE = "/data/g2xmc/gameplay/attachment_rules.json";
	private static double dropChance;
	public static double dropChance() { return dropChance; }
	private static final AttachmentRules LOADED = load();

	public record Gain(String key, double value, String unit) {
	}

	public record Entry(int attachId, AttachmentSlot slot, List<String> weapons, List<Gain> gains, String displayName, String description, int techPrice) {
		public Entry {
			weapons = List.copyOf(weapons);
			gains = List.copyOf(gains);
		}
	}

	private record Key(String weapon, AttachmentSlot slot, int attachId) {
	}

	private final Map<Key, Entry> byKey;
	private final List<Entry> entries;

	private AttachmentRules(Map<Key, Entry> byKey, List<Entry> entries) {
		this.byKey = Map.copyOf(byKey);
		this.entries = List.copyOf(entries);
	}

	/** Forces table loading so a broken resource fails during startup. */
	public static void init() {
		if (LOADED.entries.isEmpty()) {
			throw new IllegalStateException("attachment_rules.json has no active attachments");
		}
	}

	/** All active rows, in source order. */
	public static List<Entry> entries() {
		return LOADED.entries;
	}

	/**
	 * Gains for one mounted attachment. Unknown ids, legacy named ids and
	 * incompatible weapon/slot combinations return an empty list.
	 */
	public static List<Gain> gainsFor(String weaponId, AttachmentSlot slot, Identifier attachmentId) {
		if (weaponId == null || weaponId.isBlank() || slot == null || attachmentId == null) {
			return List.of();
		}
		OptionalInt number = Attachments.originalNumber(attachmentId);
		if (number.isEmpty()) {
			return List.of();
		}
		Entry entry = LOADED.byKey.get(new Key(weaponId, slot, number.getAsInt()));
		return entry == null ? List.of() : entry.gains;
	}

	public static boolean matches(String weapon, AttachmentSlot slot, int id) {
		return LOADED.byKey.containsKey(new Key(weapon, slot, id));
	}

	private static AttachmentRules load() {
		JsonObject root;
		try (InputStream in = AttachmentRules.class.getResourceAsStream(RESOURCE)) {
			if (in == null) {
				throw new IllegalStateException("missing classpath resource " + RESOURCE);
			}
			try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
				root = object(JsonParser.parseReader(reader), RESOURCE);
			}
		} catch (IOException e) {
			throw new IllegalStateException("could not read " + RESOURCE, e);
		}

		if (integer(root, "schema", RESOURCE) != 1) {
			throw new IllegalStateException("attachment_rules.json schema must be 1");
		}

		dropChance = number(root, "mc_field_site_probability", RESOURCE);
		if (!(dropChance >= 0 && dropChance <= 1)) throw new IllegalArgumentException("field site probability");
		JsonArray rows = array(root, "attachments", RESOURCE);
		Map<Key, Entry> byKey = new LinkedHashMap<>();
		List<Entry> entries = new ArrayList<>();

		for (JsonElement element : rows) {
			JsonObject row = object(element, "attachment_rules.json row");
			boolean active = bool(row, "active", "attachment_rules.json row");
			if (!active) {
				continue;
			}

			int attachId = integer(row, "attach_id", "active attachment");
			if (attachId <= 0) {
				throw new IllegalStateException("active attachment has non-positive attach_id " + attachId);
			}

			String sourceSlot = string(row, "slot", "attachment " + attachId);
			AttachmentSlot slot = attachmentSlot(sourceSlot, attachId);
			String label = "attachment " + attachId;

			List<String> weapons = new ArrayList<>();
			for (JsonElement weapon : array(row, "compatible_weapons", label)) {
				if (!weapon.isJsonPrimitive() || !weapon.getAsJsonPrimitive().isString()) {
					throw new IllegalStateException(label + " has a non-string compatible weapon");
				}
				String weaponId = weapon.getAsString();
				if (weaponId.isBlank() || weapons.contains(weaponId)) {
					throw new IllegalStateException(label + " has a blank or duplicate compatible weapon");
				}
				weapons.add(weaponId);
			}
			if (weapons.isEmpty()) {
				throw new IllegalStateException(label + " is active but compatible with no weapon");
			}

			List<Gain> gains = new ArrayList<>();
			for (JsonElement gainElement : array(row, "gains", label)) {
				JsonObject gain = object(gainElement, label + " gain");
				String key = string(gain, "source_key", label + " gain");
				double value = number(gain, "value", label + " gain " + key);
				String unit = string(gain, "unit", label + " gain " + key);
				if (key.endsWith("%") && !"ratio".equals(unit)) {
					throw new IllegalStateException(label + " " + key + " must use ratio units");
				}
				if ("mag_max_gain".equals(key) && !"count".equals(unit)) {
					throw new IllegalStateException(label + " " + key + " must use count units");
				}
				if ("mag_max_gain".equals(key) && Math.rint(value) != value) {
					throw new IllegalStateException(label + " " + key + " must be integral");
				}
				gains.add(new Gain(key, value, unit));
			}

			Entry entry = new Entry(attachId, slot, weapons, gains, string(row, "name", label),
					string(row, "description", label), integer(row, "research_cost_raw", label));
			entries.add(entry);
			for (String weaponId : weapons) {
				Key key = new Key(weaponId, slot, attachId);
				if (byKey.put(key, entry) != null) {
					throw new IllegalStateException("duplicate active attachment rule for "
							+ weaponId + " " + slot.key() + " " + attachId);
				}
			}
		}

		if (entries.isEmpty()) {
			throw new IllegalStateException("attachment_rules.json has no active attachment rows");
		}
		return new AttachmentRules(byKey, entries);
	}

	private static AttachmentSlot attachmentSlot(String source, int attachId) {
		if ("scope".equals(source)) {
			return AttachmentSlot.OPTIC;
		}
		for (AttachmentSlot slot : AttachmentSlot.values()) {
			if (slot.key().equals(source)) {
				return slot;
			}
		}
		throw new IllegalStateException("attachment " + attachId + " has unknown slot '" + source + "'");
	}

	private static JsonObject object(JsonElement element, String where) {
		if (element == null || !element.isJsonObject()) {
			throw new IllegalStateException(where + " must be a JSON object");
		}
		return element.getAsJsonObject();
	}

	private static JsonArray array(JsonObject object, String name, String where) {
		JsonElement element = object.get(name);
		if (element == null || !element.isJsonArray()) {
			throw new IllegalStateException(where + "." + name + " must be a JSON array");
		}
		return element.getAsJsonArray();
	}

	private static String string(JsonObject object, String name, String where) {
		JsonElement element = object.get(name);
		if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
			throw new IllegalStateException(where + "." + name + " must be a string");
		}
		return element.getAsString();
	}

	private static int integer(JsonObject object, String name, String where) {
		JsonElement element = object.get(name);
		if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException(where + "." + name + " must be an integer");
		}
		try {
			return new BigDecimal(element.getAsString()).intValueExact();
		} catch (ArithmeticException | NumberFormatException e) {
			throw new IllegalStateException(where + "." + name + " must be an integer", e);
		}
	}

	private static double number(JsonObject object, String name, String where) {
		JsonElement element = object.get(name);
		if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException(where + "." + name + " must be numeric");
		}
		double value = element.getAsDouble();
		if (!Double.isFinite(value)) {
			throw new IllegalStateException(where + "." + name + " must be finite");
		}
		return value;
	}

	private static boolean bool(JsonObject object, String name, String where) {
		JsonElement element = object.get(name);
		if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isBoolean()) {
			throw new IllegalStateException(where + "." + name + " must be a boolean");
		}
		return element.getAsBoolean();
	}
}
