package dev.g2xmc.data;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Character action table for the D188 one-active/one-ultimate layout.
 *
 * <p>Every character declares exactly two actions: {@code <id>_active} in slot
 * 0 and {@code <id>_ultimate} in slot 1. The action id is also its effect id,
 * so {@code skills.json} and this table can be cross-checked without a
 * compatibility template layer.
 */
public final class CharacterActions {
	public static final String RESOURCE = "data/g2xmc/gameplay/character_actions.json";
	public static final int SCHEMA = 2;
	public static final int LAYOUT_SLOTS = 2;

	public static final List<String> CHARACTER_IDS = List.of("aya", "mmj", "nue", "res", "ten", "yuk");
	public static final Set<String> EFFECT_IDS = Set.of(
			"aya_active", "aya_ultimate",
			"mmj_active", "mmj_ultimate",
			"nue_active", "nue_ultimate",
			"res_active", "res_ultimate",
			"ten_active", "ten_ultimate",
			"yuk_active", "yuk_ultimate");
	public static final Set<String> PASSIVE_CHANNELS = Set.of(
			"movement_speed_percent", "max_health_flat", "armor_flat");
	public static final Set<String> DISPLAY_ORIGINS = Set.of("decoded", "id_fallback");
	public static final Map<String, Integer> SLOT_COUNTS = Map.of(
			"aya", 2, "mmj", 2, "nue", 2, "res", 2, "ten", 2, "yuk", 2);

	public enum Origin {
		LEGACY_RUNTIME("legacy_runtime"),
		DECODED_ASSET_ADAPTED("decoded_asset_adapted"),
		MC_ADAPTATION("mc_adaptation"),
		UI_TABLE_ABILITY("ui_table_ability");

		private final String id;

		Origin(String id) {
			this.id = id;
		}

		public String id() {
			return id;
		}

		public static Origin of(String value, String context) {
			for (Origin origin : values()) {
				if (origin.id.equals(value)) {
					return origin;
				}
			}
			throw new IllegalStateException(context + " has unknown origin '" + value + "'");
		}
	}

	public record LayoutSlot(int slot, String key, boolean legacy) {
		public LayoutSlot {
			if (slot < 0 || slot >= LAYOUT_SLOTS) {
				throw new IllegalStateException("layout slot must be 0.." + (LAYOUT_SLOTS - 1) + ", was " + slot);
			}
			key = requireText(key, "layout slot key");
			String expected = slot == 0 ? "Q" : "G";
			if (!key.equals(expected)) {
				throw new IllegalStateException("layout slot " + slot + " must be '" + expected + "', was '" + key + "'");
			}
			if (legacy) {
				throw new IllegalStateException("layout slot " + slot + " cannot be legacy");
			}
		}
	}

	public record Layout(String ownerDecision, List<LayoutSlot> slots, String compatibility,
			String otherCharacters) {
		public Layout {
			ownerDecision = requireText(ownerDecision, "layout owner_decision");
			if (slots == null || slots.size() != LAYOUT_SLOTS) {
				throw new IllegalStateException("layout must declare exactly " + LAYOUT_SLOTS + " slots");
			}
			slots = List.copyOf(slots);
			for (int index = 0; index < slots.size(); index++) {
				if (slots.get(index).slot() != index) {
					throw new IllegalStateException("layout slot at index " + index + " must be " + index);
				}
			}
			compatibility = requireText(compatibility, "layout compatibility");
			otherCharacters = requireText(otherCharacters, "layout other_characters");
		}
	}

	public record PassiveEffect(String channel, double value) {
		public PassiveEffect {
			if (channel == null || !PASSIVE_CHANNELS.contains(channel)) {
				throw new IllegalStateException("passive effect has unknown channel '" + channel + "'");
			}
			if (!Double.isFinite(value) || value <= 0.0) {
				throw new IllegalStateException("passive effect " + channel + " must be finite and > 0");
			}
		}
	}

	public record Passive(String id, String name, Origin origin, boolean configurable,
			List<PassiveEffect> effects, String note) {
		public Passive {
			id = requireId(id, "passive id");
			name = requireText(name, "passive name");
			Objects.requireNonNull(origin, "passive origin");
			note = requireText(note, "passive note");
			if (effects == null) {
				throw new IllegalStateException("passive " + id + " is missing effects");
			}
			effects = List.copyOf(effects);
		}
	}

	public record Action(String id, int slot, String name, Origin origin, boolean configurable,
			String effect, int cooldownTicks, List<String> sourceAssets, String note) {
		public Action {
			id = requireId(id, "action id");
			if (slot < 0 || slot >= LAYOUT_SLOTS) {
				throw new IllegalStateException("action " + id + " has invalid slot " + slot);
			}
			name = requireText(name, "action name");
			Objects.requireNonNull(origin, "action origin");
			if (effect == null || !effect.equals(id)) {
				throw new IllegalStateException("action " + id + " effect must equal its id, was '" + effect + "'");
			}
			if (cooldownTicks < 0) {
				throw new IllegalStateException("action " + id + " must not have a negative cooldown");
			}
			note = requireText(note, "action note");
			if (sourceAssets == null) {
				throw new IllegalStateException("action " + id + " is missing source_assets");
			}
			sourceAssets = List.copyOf(sourceAssets);
			for (String asset : sourceAssets) {
				requireText(asset, "source asset");
			}
		}
	}

	public record CharacterEntry(String id, String display, String displayOrigin, Passive passive,
			List<Action> actions, List<String> unmappedAssets, String note) {
		public CharacterEntry {
			if (id == null || !CHARACTER_IDS.contains(id)) {
				throw new IllegalStateException("unknown character id '" + id + "'");
			}
			display = requireText(display, "character display");
			if (!DISPLAY_ORIGINS.contains(displayOrigin)) {
				throw new IllegalStateException("character " + id + " has unknown display_origin '" + displayOrigin + "'");
			}
			if ("id_fallback".equals(displayOrigin) && !display.equals(id)) {
				throw new IllegalStateException("character " + id + " uses id_fallback but display is '" + display + "'");
			}
			Objects.requireNonNull(passive, "passive");
			if (!passive.id().equals(id + "_passive")) {
				throw new IllegalStateException("character " + id + " passive must be " + id + "_passive, got "
						+ passive.id());
			}
			note = requireText(note, "character note");
			if (actions == null) {
				throw new IllegalStateException("character " + id + " is missing actions");
			}
			actions = List.copyOf(actions);
			Integer expected = SLOT_COUNTS.get(id);
			if (expected == null || actions.size() != expected) {
				throw new IllegalStateException("character " + id + " must have " + expected + " actions, got "
						+ actions.size());
			}
			for (int index = 0; index < actions.size(); index++) {
				Action action = actions.get(index);
				if (action.slot() != index) {
					throw new IllegalStateException("character " + id + " action at index " + index
							+ " has slot " + action.slot());
				}
				String expectedId = id + (index == 0 ? "_active" : "_ultimate");
				if (!action.id().equals(expectedId)) {
					throw new IllegalStateException("character " + id + " slot " + index
							+ " must be " + expectedId + ", got " + action.id());
				}
			}
			if (unmappedAssets == null) {
				throw new IllegalStateException("character " + id + " is missing unmapped_assets");
			}
			unmappedAssets = List.copyOf(unmappedAssets);
			for (String asset : unmappedAssets) {
				requireText(asset, "unmapped asset");
			}
		}

		public Action action(int slot) {
			if (slot < 0 || slot >= actions.size()) {
				throw new IllegalArgumentException("no action in slot " + slot + " for " + id);
			}
			return actions.get(slot);
		}
	}

	private static final CharacterActions DEFAULT = loadResource();

	private final Layout layout;
	private final List<CharacterEntry> characters;
	private final Map<String, CharacterEntry> byId;
	private final Map<String, Action> actionsById;

	private CharacterActions(Layout layout, List<CharacterEntry> characters) {
		this.layout = Objects.requireNonNull(layout, "layout");
		this.characters = List.copyOf(characters);
		Map<String, CharacterEntry> byCharacter = new LinkedHashMap<>();
		Map<String, Action> byAction = new LinkedHashMap<>();
		for (CharacterEntry character : characters) {
			byCharacter.put(character.id(), character);
			for (Action action : character.actions()) {
				byAction.put(action.id(), action);
			}
		}
		this.byId = Collections.unmodifiableMap(byCharacter);
		this.actionsById = Collections.unmodifiableMap(byAction);
	}

	public static CharacterActions current() {
		return DEFAULT;
	}

	public Layout layout() {
		return layout;
	}

	public List<CharacterEntry> characters() {
		return characters;
	}

	public CharacterEntry character(String id) {
		return byId.get(id);
	}

	public List<Action> actionsOf(String id) {
		CharacterEntry character = byId.get(id);
		return character == null ? List.of() : character.actions();
	}

	public Action action(String id) {
		return actionsById.get(id);
	}

	private static CharacterActions loadResource() {
		InputStream stream = CharacterActions.class.getClassLoader().getResourceAsStream(RESOURCE);
		if (stream == null) {
			throw new IllegalStateException("missing character action resource " + RESOURCE);
		}
		try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
			return parse(JsonParser.parseReader(reader).getAsJsonObject());
		} catch (IOException failure) {
			throw new IllegalStateException("cannot read character action resource " + RESOURCE, failure);
		}
	}

	/** Strict parser; exposed so tests can feed mutated documents without touching disk. */
	public static CharacterActions parse(JsonObject root) {
		Objects.requireNonNull(root, "root");
		only(root, "character_actions.json", "schema", "source", "layout", "characters");
		int schema = requiredInt(root, "schema", "character_actions.json");
		if (schema != SCHEMA) {
			throw new IllegalStateException("unsupported character_actions.json schema " + schema);
		}

		parseSource(obj(root, "source", "character_actions.json"));
		Layout layout = parseLayout(obj(root, "layout", "character_actions.json"));

		JsonArray rows = requiredArray(root, "characters", "character_actions.json");
		if (rows.size() != CHARACTER_IDS.size()) {
			throw new IllegalStateException("character_actions.json must declare exactly "
					+ CHARACTER_IDS.size() + " characters, got " + rows.size());
		}
		List<CharacterEntry> characters = new ArrayList<>();
		for (int index = 0; index < rows.size(); index++) {
			CharacterEntry entry = parseCharacter(rows.get(index), index);
			if (!entry.id().equals(CHARACTER_IDS.get(index))) {
				throw new IllegalStateException("character order must match " + CHARACTER_IDS
						+ " at index " + index + ", got " + entry.id());
			}
			characters.add(entry);
		}

		Set<String> passiveIds = new LinkedHashSet<>();
		Set<String> actionIds = new LinkedHashSet<>();
		for (CharacterEntry character : characters) {
			if (!passiveIds.add(character.passive().id())) {
				throw new IllegalStateException("duplicate passive id " + character.passive().id());
			}
			for (Action action : character.actions()) {
				if (!actionIds.add(action.id())) {
					throw new IllegalStateException("duplicate action id " + action.id());
				}
			}
		}
		return new CharacterActions(layout, characters);
	}

	private static void parseSource(JsonObject source) {
		only(source, "source", "table", "rows", "note");
		requireText(requiredString(source, "table", "source"), "source.table");
		if (requiredInt(source, "rows", "source") <= 0) {
			throw new IllegalStateException("source.rows must be positive");
		}
		requireText(requiredString(source, "note", "source"), "source.note");
	}

	private static Layout parseLayout(JsonObject row) {
		only(row, "layout", "owner_decision", "slots", "compatibility", "other_characters");
		String ownerDecision = requiredString(row, "owner_decision", "layout");
		JsonArray slots = requiredArray(row, "slots", "layout");
		List<LayoutSlot> parsed = new ArrayList<>();
		for (int index = 0; index < slots.size(); index++) {
			JsonObject slot = objectAt(slots, index, "layout.slots");
			only(slot, "layout.slots[" + index + "]", "slot", "key", "legacy");
			parsed.add(new LayoutSlot(
					requiredInt(slot, "slot", "layout slot"),
					requiredString(slot, "key", "layout slot"),
					requiredBoolean(slot, "legacy", "layout slot")));
		}
		return new Layout(ownerDecision, parsed,
				requiredString(row, "compatibility", "layout"),
				requiredString(row, "other_characters", "layout"));
	}

	private static CharacterEntry parseCharacter(JsonElement element, int index) {
		if (element == null || !element.isJsonObject()) {
			throw new IllegalStateException("characters[" + index + "] must be an object");
		}
		JsonObject row = element.getAsJsonObject();
		String context = "characters[" + index + "]";
		only(row, context, "id", "display", "display_origin", "passive", "actions",
				"unmapped_assets", "note");
		Passive passive = parsePassive(obj(row, "passive", context));
		JsonArray actionRows = requiredArray(row, "actions", context);
		List<Action> actions = new ArrayList<>();
		for (int actionIndex = 0; actionIndex < actionRows.size(); actionIndex++) {
			actions.add(parseAction(objectAt(actionRows, actionIndex, context + ".actions")));
		}
		return new CharacterEntry(
				requiredString(row, "id", context),
				requiredString(row, "display", context),
				requiredString(row, "display_origin", context),
				passive,
				actions,
				strings(requiredArray(row, "unmapped_assets", context),
						context + ".unmapped_assets"),
				requiredString(row, "note", context));
	}

	private static Passive parsePassive(JsonObject row) {
		only(row, "passive", "id", "name", "origin", "configurable", "effects", "note");
		JsonArray effects = requiredArray(row, "effects", "passive");
		List<PassiveEffect> parsed = new ArrayList<>();
		for (int index = 0; index < effects.size(); index++) {
			JsonObject effect = objectAt(effects, index, "passive.effects");
			only(effect, "passive.effects[" + index + "]", "channel", "value");
			parsed.add(new PassiveEffect(
					requiredString(effect, "channel", "passive effect"),
					requiredDouble(effect, "value", "passive effect")));
		}
		return new Passive(
				requiredString(row, "id", "passive"),
				requiredString(row, "name", "passive"),
				Origin.of(requiredString(row, "origin", "passive"), "passive"),
				requiredBoolean(row, "configurable", "passive"),
				parsed,
				requiredString(row, "note", "passive"));
	}

	private static Action parseAction(JsonObject row) {
		only(row, "action", "id", "slot", "name", "origin", "configurable", "effect",
				"cooldown_ticks", "source_assets", "note");
		return new Action(
				requiredString(row, "id", "action"),
				requiredInt(row, "slot", "action"),
				requiredString(row, "name", "action"),
				Origin.of(requiredString(row, "origin", "action"), "action"),
				requiredBoolean(row, "configurable", "action"),
				requiredString(row, "effect", "action"),
				requiredInt(row, "cooldown_ticks", "action"),
				strings(requiredArray(row, "source_assets", "action"), "action.source_assets"),
				requiredString(row, "note", "action"));
	}

	private static void only(JsonObject row, String context, String... allowed) {
		only(row, context, Arrays.asList(allowed));
	}

	private static void only(JsonObject row, String context, Collection<String> allowed) {
		for (String key : row.keySet()) {
			if (!allowed.contains(key)) {
				throw new IllegalStateException(context + " has unknown key '" + key + "'");
			}
		}
	}

	private static JsonObject obj(JsonObject row, String key, String context) {
		JsonElement value = row.get(key);
		if (value == null || value.isJsonNull() || !value.isJsonObject()) {
			throw new IllegalStateException(context + " is missing object '" + key + "'");
		}
		return value.getAsJsonObject();
	}

	private static JsonArray requiredArray(JsonObject row, String key, String context) {
		JsonElement value = row.get(key);
		if (value == null || value.isJsonNull() || !value.isJsonArray()) {
			throw new IllegalStateException(context + " is missing array '" + key + "'");
		}
		return value.getAsJsonArray();
	}

	private static String requiredString(JsonObject row, String key, String context) {
		JsonElement value = row.get(key);
		if (value == null || value.isJsonNull() || !value.isJsonPrimitive()
				|| !value.getAsJsonPrimitive().isString()) {
			throw new IllegalStateException(context + " is missing string '" + key + "'");
		}
		return value.getAsString();
	}

	private static int requiredInt(JsonObject row, String key, String context) {
		JsonElement value = row.get(key);
		if (value == null || value.isJsonNull() || !value.isJsonPrimitive()
				|| !value.getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException(context + " is missing integer '" + key + "'");
		}
		try {
			return value.getAsJsonPrimitive().getAsBigDecimal().intValueExact();
		} catch (ArithmeticException | NumberFormatException failure) {
			throw new IllegalStateException(context + " has invalid integer '" + key + "'", failure);
		}
	}

	private static double requiredDouble(JsonObject row, String key, String context) {
		JsonElement value = row.get(key);
		if (value == null || value.isJsonNull() || !value.isJsonPrimitive()
				|| !value.getAsJsonPrimitive().isNumber()) {
			throw new IllegalStateException(context + " is missing number '" + key + "'");
		}
		double parsed = value.getAsDouble();
		if (!Double.isFinite(parsed)) {
			throw new IllegalStateException(context + " has non-finite number '" + key + "'");
		}
		return parsed;
	}

	private static boolean requiredBoolean(JsonObject row, String key, String context) {
		JsonElement value = row.get(key);
		if (value == null || value.isJsonNull() || !value.isJsonPrimitive()
				|| !value.getAsJsonPrimitive().isBoolean()) {
			throw new IllegalStateException(context + " is missing boolean '" + key + "'");
		}
		return value.getAsBoolean();
	}

	private static JsonObject objectAt(JsonArray array, int index, String context) {
		JsonElement element = array.get(index);
		if (element == null || !element.isJsonObject()) {
			throw new IllegalStateException(context + "[" + index + "] must be an object");
		}
		return element.getAsJsonObject();
	}

	private static List<String> strings(JsonArray array, String context) {
		List<String> out = new ArrayList<>();
		for (int index = 0; index < array.size(); index++) {
			JsonElement element = array.get(index);
			if (element == null || element.isJsonNull() || !element.isJsonPrimitive()
					|| !element.getAsJsonPrimitive().isString()) {
				throw new IllegalStateException(context + "[" + index + "] must be a string");
			}
			out.add(requireText(element.getAsString(), context + "[" + index + "]"));
		}
		return List.copyOf(out);
	}

	private static String requireId(String value, String context) {
		String text = requireText(value, context);
		if (text.charAt(0) < 'a' || text.charAt(0) > 'z') {
			throw new IllegalStateException(context + " must start with a lowercase letter: '" + text + "'");
		}
		for (int index = 1; index < text.length(); index++) {
			char character = text.charAt(index);
			boolean valid = (character >= 'a' && character <= 'z')
					|| (character >= '0' && character <= '9') || character == '_';
			if (!valid) {
				throw new IllegalStateException(context + " has invalid character '" + character + "'");
			}
		}
		return text;
	}

	private static String requireText(String value, String context) {
		if (value == null || value.isBlank()) {
			throw new IllegalStateException(context + " must not be blank");
		}
		return value;
	}
}
