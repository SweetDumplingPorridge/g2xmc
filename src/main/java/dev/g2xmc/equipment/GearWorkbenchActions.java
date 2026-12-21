package dev.g2xmc.equipment;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import dev.g2xmc.command.G2Permissions;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.registry.G2Items;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Menu-facing adapter shared by the weapon bench and the armour bench.
 *
 * <p>Both benches expose the same audited gear operations: upgrade with an
 * upgrade part in the off hand, clear upgrades, reroll values, reroll types and
 * reroll everything. The mutation itself stays in {@link GearFactory}, which
 * owns the decoded tables and the compatibility checks.
 *
 * <p>The benches are deliberately not split by item category: {@link GearFactory}
 * already rejects an incompatible part, and it exposes no public category that
 * this adapter could use to filter weapons from armour without inventing one.
 * The armour bench's durability repair is a separate action wired by the main
 * workstation router; it is not implemented here.
 */
public final class GearWorkbenchActions {
	private static final String RESOURCE =
			"/data/g2xmc/gameplay/gear_workshop_materials.json";
	private static final String EQUIPMENT_SECTION = "equipment";
	private static final int ROWS = 5;

	public static final int ROW_UPGRADE = 0;
	public static final int ROW_CLEAR = 1;
	public static final int ROW_REROLL_VALUES = 2;
	public static final int ROW_REROLL_TYPES = 3;
	public static final int ROW_REROLL_FULL = 4;

	private static volatile Config config = Config.load();

	private GearWorkbenchActions() {
	}

	/** The two independent workstations that share these actions. */
	public enum Bench {
		WEAPON(3, "武器台"),
		ARMOR(4, "护甲台");

		private final int id;
		private final String title;

		Bench(int id, String title) {
			this.id = id;
			this.title = title;
		}

		public int id() {
			return id;
		}

		public String title() {
			return title;
		}

		public static Bench byId(int id) {
			for (Bench bench : values()) {
				if (bench.id == id) {
					return bench;
				}
			}
			return null;
		}
	}

	/** Loads and validates the material table after the item registry is ready. */
	public static void init() {
		config = Config.load();
	}

	public static int size(ServerPlayer player) {
		return ROWS;
	}

	public static Component label(ServerPlayer player, Bench bench, int index) {
		if (player == null || bench == null) {
			return Component.empty();
		}
		String benchName = bench.title();
		ItemStack gear = player.getMainHandItem();
		if (!isFormalGear(gear)) {
			return Component.literal(benchName + "：请把正式装备拿在主手");
		}
		ItemStack material = player.getOffhandItem();
		Config current = config;
		String gearName = gear.getHoverName().getString();
		if (index == ROW_UPGRADE) {
			int partId = partId(material, current);
			String materialName = material.isEmpty()
					? "空" : material.getHoverName().getString();
			String hint = partId == 0
					? "需放强化件" : "识别为强化件 #" + partId;
			return Component.literal(benchName + " · 强化 " + gearName
					+ "：副手 " + materialName + "（" + hint + "）");
		}
		Operation operation = operationFor(index);
		if (operation == null) {
			return Component.literal(benchName + "：未知操作");
		}
		Item required = current.operationItems.get(operation);
		if (required == null) {
			return Component.literal(benchName + " · " + operation.title
					+ "：未配置材料");
		}
		String requiredName = new ItemStack(required).getHoverName().getString();
		boolean ready = !material.isEmpty() && material.is(required);
		return Component.literal(benchName + " · " + operation.title
				+ "：副手" + (ready ? "已放 " : "需放 ") + requiredName);
	}

	/** Applies one menu row. Returns false without consuming anything on refusal. */
	public static boolean apply(ServerPlayer player, Bench bench, int index) {
		if (player == null || bench == null
				|| !G2Permissions.admin(player.createCommandSourceStack())) {
			return false;
		}
		ItemStack gear = player.getMainHandItem();
		if (!isFormalGear(gear)) {
			return false;
		}
		ItemStack material = player.getOffhandItem();
		if (material.isEmpty()) {
			return false;
		}
		Config current = config;
		boolean changed;
		if (index == ROW_UPGRADE) {
			int partId = partId(material, current);
			if (partId == 0) {
				return false;
			}
			changed = GearFactory.upgrade(gear, partId);
		} else {
			Operation operation = operationFor(index);
			if (operation == null
					|| current.operations.get(material.getItem()) != operation) {
				return false;
			}
			long seed = ThreadLocalRandom.current().nextLong();
			changed = switch (operation) {
				case CLEAR -> GearFactory.clear(gear);
				case REROLL_VALUES ->
						GearFactory.reroll(gear, GearRolls.Mode.VALUES, seed);
				case REROLL_TYPES ->
						GearFactory.reroll(gear, GearRolls.Mode.TYPES, seed);
				case REROLL_FULL ->
						GearFactory.reroll(gear, GearRolls.Mode.FULL, seed);
			};
		}
		if (!changed) {
			return false;
		}
		material.shrink(1);
		player.level().playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE,
				SoundSource.PLAYERS, 0.8f, 1.3f);
		return true;
	}

	public static Component label(ServerPlayer player, int benchId, int index) {
		return label(player, Bench.byId(benchId), index);
	}

	public static boolean apply(ServerPlayer player, int benchId, int index) {
		return apply(player, Bench.byId(benchId), index);
	}

	/** Test hook: the first configured material item for one operation. */
	static Item operationMaterial(Operation operation) {
		return config.operationItems.get(operation);
	}

	private static Operation operationFor(int index) {
		return switch (index) {
			case ROW_CLEAR -> Operation.CLEAR;
			case ROW_REROLL_VALUES -> Operation.REROLL_VALUES;
			case ROW_REROLL_TYPES -> Operation.REROLL_TYPES;
			case ROW_REROLL_FULL -> Operation.REROLL_FULL;
			default -> null;
		};
	}

	private static boolean isFormalGear(ItemStack stack) {
		if (stack == null || stack.isEmpty() || stack.getCount() != 1) {
			return false;
		}
		int globalId = G2Items.catalogueId(stack.getItem());
		if (globalId <= 0) {
			return false;
		}
		var definition = GameplayData.items().get(globalId);
		return definition != null && EQUIPMENT_SECTION.equals(definition.section());
	}

	private static int partId(ItemStack stack, Config current) {
		if (stack == null || stack.isEmpty()) {
			return 0;
		}
		Integer configured = current.upgradeParts.get(stack.getItem());
		if (configured != null) {
			return configured;
		}
		int globalId = G2Items.catalogueId(stack.getItem());
		return globalId >= GearRolls.MIN_PART_ID && globalId <= GearRolls.MAX_PART_ID
				? globalId : 0;
	}

	/** Package-private operation rows, keyed by the JSON operation names. */
	enum Operation {
		CLEAR("clear", "清空强化"),
		REROLL_VALUES("reroll_values", "重掷数值"),
		REROLL_TYPES("reroll_types", "重掷词条类型"),
		REROLL_FULL("reroll_full", "完整重掷");

		private final String key;
		private final String title;

		Operation(String key, String title) {
			this.key = key;
			this.title = title;
		}

		static Operation byKey(String key) {
			for (Operation operation : values()) {
				if (operation.key.equals(key)) {
					return operation;
				}
			}
			return null;
		}
	}

	private static final class Config {
		private final Map<Item, Integer> upgradeParts;
		private final Map<Item, Operation> operations;
		private final Map<Operation, Item> operationItems;

		private Config(Map<Item, Integer> upgradeParts, Map<Item, Operation> operations,
				Map<Operation, Item> operationItems) {
			this.upgradeParts = Collections.unmodifiableMap(
					new IdentityHashMap<>(upgradeParts));
			this.operations = Collections.unmodifiableMap(
					new IdentityHashMap<>(operations));
			EnumMap<Operation, Item> items = new EnumMap<>(Operation.class);
			items.putAll(operationItems);
			this.operationItems = Collections.unmodifiableMap(items);
		}

		private static Config load() {
			try (InputStream in =
					GearWorkbenchActions.class.getResourceAsStream(RESOURCE)) {
				if (in == null) {
					throw new IllegalStateException(
							"missing classpath resource " + RESOURCE);
				}
				JsonElement parsed = JsonParser.parseReader(
						new InputStreamReader(in, StandardCharsets.UTF_8));
				if (!parsed.isJsonObject()) {
					throw new IllegalStateException(
							RESOURCE + " must contain a JSON object");
				}
				return parse(parsed.getAsJsonObject());
			} catch (IOException error) {
				throw new IllegalStateException("could not read " + RESOURCE, error);
			}
		}

		private static Config parse(JsonObject root) {
			JsonElement schema = root.get("schema");
			if (schema == null || !schema.isJsonPrimitive()
					|| !schema.getAsJsonPrimitive().isNumber()
					|| schema.getAsInt() != 1) {
				throw new IllegalStateException(RESOURCE + " schema must be 1");
			}

			Map<Item, Integer> parts = new IdentityHashMap<>();
			JsonElement partsElement = root.get("upgrade_parts");
			if (partsElement != null) {
				if (!partsElement.isJsonObject()) {
					throw new IllegalStateException(
							RESOURCE + " upgrade_parts must be an object");
				}
				for (Map.Entry<String, JsonElement> entry :
						partsElement.getAsJsonObject().entrySet()) {
					int partId;
					try {
						partId = Integer.parseInt(entry.getKey());
					} catch (NumberFormatException error) {
						throw new IllegalStateException(
								RESOURCE + " upgrade part key is not an integer: "
										+ entry.getKey(), error);
					}
					if (partId < GearRolls.MIN_PART_ID
							|| partId > GearRolls.MAX_PART_ID) {
						throw new IllegalStateException(
								RESOURCE + " upgrade part must be in ["
										+ GearRolls.MIN_PART_ID + ", "
										+ GearRolls.MAX_PART_ID + "], was " + partId);
					}
					for (Item item : itemArray(entry.getValue(),
							"upgrade part " + partId)) {
						int nativeId = G2Items.catalogueId(item);
						if (nativeId >= GearRolls.MIN_PART_ID
								&& nativeId <= GearRolls.MAX_PART_ID) {
							throw new IllegalStateException(
									RESOURCE + " must not remap native upgrade part item "
											+ item);
						}
						if (parts.put(item, partId) != null) {
							throw new IllegalStateException(
									RESOURCE + " repeats upgrade material item " + item);
						}
					}
				}
			}

			Map<Item, Operation> operations = new IdentityHashMap<>();
			Map<Operation, Item> operationItems = new EnumMap<>(Operation.class);
			JsonElement operationsElement = root.get("operations");
			if (operationsElement == null || !operationsElement.isJsonObject()) {
				throw new IllegalStateException(
						RESOURCE + " operations must be an object");
			}
			for (Map.Entry<String, JsonElement> entry :
					operationsElement.getAsJsonObject().entrySet()) {
				Operation operation = Operation.byKey(entry.getKey());
				if (operation == null) {
					throw new IllegalStateException(
							RESOURCE + " has unknown bench operation '"
									+ entry.getKey() + "'");
				}
				for (Item item : itemArray(entry.getValue(),
						"operation " + operation.key)) {
					int nativeId = G2Items.catalogueId(item);
					if (nativeId >= GearRolls.MIN_PART_ID
							&& nativeId <= GearRolls.MAX_PART_ID) {
						throw new IllegalStateException(
								RESOURCE + " operation material must not be a native "
										+ "upgrade part: " + item);
					}
					if (parts.containsKey(item)
							|| operations.put(item, operation) != null) {
						throw new IllegalStateException(
								RESOURCE + " material item has more than one bench role: "
										+ item);
					}
					operationItems.putIfAbsent(operation, item);
				}
			}
			for (Operation operation : Operation.values()) {
				if (!operationItems.containsKey(operation)) {
					throw new IllegalStateException(
							RESOURCE + " has no material for operation "
									+ operation.key);
				}
			}
			return new Config(parts, operations, operationItems);
		}

		private static Item[] itemArray(JsonElement element, String label) {
			if (element == null || !element.isJsonArray()) {
				throw new IllegalStateException(
						RESOURCE + " " + label + " must be an item array");
			}
			JsonArray array = element.getAsJsonArray();
			if (array.isEmpty()) {
				throw new IllegalStateException(
						RESOURCE + " " + label + " must not be empty");
			}
			Item[] items = new Item[array.size()];
			for (int index = 0; index < items.length; index++) {
				JsonElement value = array.get(index);
				if (value == null || !value.isJsonPrimitive()
						|| !value.getAsJsonPrimitive().isString()) {
					throw new IllegalStateException(
							RESOURCE + " " + label + " item id must be a string");
				}
				Identifier id = Identifier.tryParse(value.getAsString());
				if (id == null) {
					throw new IllegalStateException(
							RESOURCE + " " + label + " has invalid item id "
									+ value.getAsString());
				}
				Item item = BuiltInRegistries.ITEM.getValue(id);
				if (item == null || item == Items.AIR) {
					throw new IllegalStateException(
							RESOURCE + " " + label + " refers to unknown item " + id);
				}
				items[index] = item;
			}
			return items;
		}
	}
}
