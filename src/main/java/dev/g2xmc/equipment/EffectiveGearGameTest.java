package dev.g2xmc.equipment;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.ItemDefinitions;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** WP4b: WornGear is the single numeric source for the strict twelve slots. */
public final class EffectiveGearGameTest {
	private static final long SEED = 0x5EED_1234L;
	private static final double EPSILON = 1e-7;
	private static final int[] CUSTOM_ITEMS = { 1, 53, 468, 422, 598, 168, 112, 296 };
	private static final String[] CUSTOM_KINDS = {
			"NewEnumerator0", "NewEnumerator3", "NewEnumerator11", "NewEnumerator10",
			"NewEnumerator13", "NewEnumerator4", "NewEnumerator5", "NewEnumerator8"
	};
	private static final EquipmentSlot[] VANILLA_SLOTS = {
			EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
	};
	private static final String[] VANILLA_KINDS = {
			"NewEnumerator6", "NewEnumerator9", "NewEnumerator12", "NewEnumerator7"
	};
	private static final Set<String> ATTRIBUTE_KEYS =
			Set.of("STR", "VIT", "INT", "POW", "DEX", "AGI");
	private static final List<StatChannel> SET_CHANNELS = List.of(
			StatChannel.GUN_CRIT_CHANCE_PERCENT,
			StatChannel.MELEE_CRIT_CHANCE_PERCENT,
			StatChannel.MOVEMENT_SPEED_PERCENT,
			StatChannel.DODGE_CHANCE_PERCENT);

	@GameTest(maxTicks = 100)
	public void strictTwelveSlotsEquipUnequipNetZeroAndHeldGearDoesNotCount(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		clearGear(player);
		Profiles.get(player).current().stats.clear();

		Map<StatChannel, Double> beforeStats = Map.copyOf(WornGear.stats(player));
		Map<String, Double> beforeAttributes = Map.copyOf(WornGear.attributes(player));

		int jacketId = firstOfKind(helper, "NewEnumerator6");
		player.setItemSlot(EquipmentSlot.MAINHAND, GearFactory.create(112, SEED));
		player.setItemSlot(EquipmentSlot.OFFHAND, GearFactory.create(296, SEED + 1L));
		player.setItemSlot(EquipmentSlot.HEAD, GearFactory.create(468, SEED + 2L));
		helper.assertTrue(Objects.equals(beforeStats, WornGear.stats(player)),
				"held knife/generator and a paint in the helmet slot must not count in channels");
		helper.assertTrue(Objects.equals(beforeAttributes, WornGear.attributes(player)),
				"held knife/generator and a paint in the helmet slot must not count in attributes");
		player.setItemSlot(EquipmentSlot.MAINHAND, GearFactory.create(jacketId, SEED + 3L));
		helper.assertTrue(Objects.equals(beforeStats, WornGear.stats(player))
						&& Objects.equals(beforeAttributes, WornGear.attributes(player)),
				"a formal jacket held in the main hand must not count");
		clearGear(player);

		for (int slot = 0; slot < GearSlots.SIZE; slot++) {
			ItemStack stack = GearFactory.create(CUSTOM_ITEMS[slot], SEED + 10L + slot);
			ItemDefinitions.Entry def = GameplayData.items().get(CUSTOM_ITEMS[slot]);
			helper.assertTrue(def != null && CUSTOM_KINDS[slot].equals(def.kindEnum()),
					"custom fixture " + CUSTOM_ITEMS[slot] + " must have kind " + CUSTOM_KINDS[slot]);
			helper.assertTrue(GearSlots.accepts(slot, stack),
					"custom slot " + slot + " must accept its formal item");
			helper.assertTrue(GearSlots.replace(player, slot, stack),
					"custom slot " + slot + " must store its item");
		}
		for (int index = 0; index < VANILLA_SLOTS.length; index++) {
			int id = firstOfKind(helper, VANILLA_KINDS[index]);
			ItemStack stack = GearFactory.create(id, SEED + 20L + index);
			player.setItemSlot(VANILLA_SLOTS[index], stack);
			helper.assertTrue(player.getItemBySlot(VANILLA_SLOTS[index]).is(stack.getItem()),
					VANILLA_SLOTS[index] + " must hold kind " + VANILLA_KINDS[index]);
		}

		Map<StatChannel, Double> dressedStats = Map.copyOf(WornGear.stats(player));
		Map<String, Double> dressedAttributes = Map.copyOf(WornGear.attributes(player));
		helper.assertTrue(!dressedStats.isEmpty() || !dressedAttributes.isEmpty(),
				"wearing all twelve strict slots must produce gear output");
		helper.assertTrue(!Objects.equals(beforeStats, dressedStats)
						|| !Objects.equals(beforeAttributes, dressedAttributes),
				"wearing all twelve strict slots must change gear output");
		for (Map.Entry<String, Double> entry : dressedAttributes.entrySet()) {
			helper.assertTrue(ATTRIBUTE_KEYS.contains(entry.getKey()),
					"WornGear.attributes key must be one of " + ATTRIBUTE_KEYS
							+ ", got " + entry.getKey());
			helper.assertTrue(Double.isFinite(entry.getValue()),
					"WornGear.attributes value must be finite for " + entry.getKey());
		}
		helper.assertTrue(EffectiveStats.equipmentPoints(player).isEmpty(),
				"formal catalogue gear must not also feed the legacy STAT_POINTS/AFFIX path");

		Map<String, Integer> expectedPoints = attributePoints(dressedAttributes);
		Map<String, Integer> effectivePoints = EffectiveStats.of(player, Profiles.get(player).current());
		helper.assertTrue(Objects.equals(Map.copyOf(effectivePoints), expectedPoints),
				"EffectiveStats points must come from WornGear.attributes, got " + effectivePoints);
		for (StatChannel channel : StatChannel.values()) {
			double expected = StatMath.channel(expectedPoints, channel)
					+ dressedStats.getOrDefault(channel, 0.0);
			assertClose(helper, StatMath.channel(effectivePoints, channel), expected,
					"WornGear channel wiring for " + channel);
		}

		clearGear(player);
		helper.assertTrue(Objects.equals(beforeStats, Map.copyOf(WornGear.stats(player))),
				"unequipping all twelve slots must restore channels exactly");
		helper.assertTrue(Objects.equals(beforeAttributes, Map.copyOf(WornGear.attributes(player))),
				"unequipping all twelve slots must restore attributes exactly");
		helper.assertTrue(EffectiveStats.equipmentPoints(player).isEmpty(),
				"legacy equipment points must stay empty after unequip");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void realGearPenaltyCannotMakeSkillStatsNegative(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		clearGear(player);
		var state = Profiles.get(player).current();
		state.stats.clear();
		var gloves = GearFactory.create(1, 1);
		helper.assertTrue(GearSlots.replace(player, GearSlots.GLOVES, gloves), "equip test gloves");
		helper.assertTrue(WornGear.attributes(player).getOrDefault("INT", 0.0) == -1, "lost signed penalty");
		for (int base = 0; base <= 2; base++) {
			state.stats.put("int", base);
			int expected = Math.max(0, base - 1);
			helper.assertTrue(EffectiveStats.of(player, state).getOrDefault("int", 0) == expected
					&& dev.g2xmc.skill.KitTools.stat(player, "int") == expected, "incorrect INT at " + base);
		}
		clearGear(player);
		helper.assertTrue(dev.g2xmc.skill.KitTools.stat(player, "int") == 2, "penalty persisted after removal");
		helper.succeed();
	}

	@GameTest(maxTicks = 140)
	public void formalSetOneIsCalculatedByWornGearAndLegacyPrototypeCannotDuplicate(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		clearGear(player);
		Profiles.get(player).current().stats.clear();

		Map<StatChannel, Double> beforeStats = Map.copyOf(WornGear.stats(player));
		Map<String, Double> beforeAttributes = Map.copyOf(WornGear.attributes(player));
		List<Integer> members = new ArrayList<>();
		for (int id = 1; id <= 666; id++) {
			ItemDefinitions.Entry def = GameplayData.items().get(id);
			if (def != null && def.suitId() == 1) {
				members.add(id);
			}
		}
		helper.assertTrue(members.size() == 4,
				"original suit 1 must have four members, got " + members);

		List<Integer> equippedIds = new ArrayList<>();
		List<ItemStack> wornStacks = new ArrayList<>();
		for (int index = 0; index < members.size(); index++) {
			int id = members.get(index);
			ItemStack stack = GearFactory.create(id, SEED + 100L + index);
			EquipmentSet.FIELD.setOn(stack);
			equip(helper, player, id, stack);
			equippedIds.add(id);
			wornStacks.add(stack);

			Map<StatChannel, Double> affix = new EnumMap<>(StatChannel.class);
			for (ItemStack worn : wornStacks) {
				addAll(affix, GearChannels.mapped(GearFactory.raw(worn)));
			}
			Map<Integer, Double> gains = GearBonuses.active(equippedIds);
			Map<StatChannel, Double> setBonuses = GearChannels.mapped(gains);
			Map<StatChannel, Double> actual = WornGear.stats(player);
			int pieces = equippedIds.size();
			for (StatChannel channel : SET_CHANNELS) {
				assertClose(helper, actual.getOrDefault(channel, 0.0),
						affix.getOrDefault(channel, 0.0) + setBonuses.getOrDefault(channel, 0.0),
						"set 1 piece count " + pieces + " channel " + channel);
			}
			if (pieces == 1) {
				helper.assertTrue(gains.isEmpty(), "one piece must not unlock set 1");
			} else if (pieces == 2) {
				assertClose(helper, setBonuses.getOrDefault(
						StatChannel.GUN_CRIT_CHANCE_PERCENT, 0.0), 0.06, "two-piece gun crit");
				assertClose(helper, setBonuses.getOrDefault(
						StatChannel.MELEE_CRIT_CHANCE_PERCENT, 0.0), 0.06, "two-piece melee crit");
				assertClose(helper, setBonuses.getOrDefault(
						StatChannel.MOVEMENT_SPEED_PERCENT, 0.0), 0.0, "two-piece movement speed");
				assertClose(helper, setBonuses.getOrDefault(
						StatChannel.DODGE_CHANCE_PERCENT, 0.0), 0.0, "two-piece dodge");
			} else if (pieces == 3) {
				assertClose(helper, setBonuses.getOrDefault(
						StatChannel.GUN_CRIT_CHANCE_PERCENT, 0.0), 0.06, "three-piece gun crit cumulative once");
				assertClose(helper, setBonuses.getOrDefault(
						StatChannel.MELEE_CRIT_CHANCE_PERCENT, 0.0), 0.06, "three-piece melee crit cumulative once");
				assertClose(helper, setBonuses.getOrDefault(
						StatChannel.MOVEMENT_SPEED_PERCENT, 0.0), 0.075, "three-piece movement speed");
				assertClose(helper, setBonuses.getOrDefault(
						StatChannel.DODGE_CHANCE_PERCENT, 0.0), 0.0, "three-piece dodge");
			} else if (pieces == 4) {
				assertClose(helper, setBonuses.getOrDefault(
						StatChannel.GUN_CRIT_CHANCE_PERCENT, 0.0), 0.06, "four-piece gun crit cumulative once");
				assertClose(helper, setBonuses.getOrDefault(
						StatChannel.MELEE_CRIT_CHANCE_PERCENT, 0.0), 0.06, "four-piece melee crit cumulative once");
				assertClose(helper, setBonuses.getOrDefault(
						StatChannel.MOVEMENT_SPEED_PERCENT, 0.0), 0.075, "four-piece movement speed");
				assertClose(helper, setBonuses.getOrDefault(
						StatChannel.DODGE_CHANCE_PERCENT, 0.0), 0.10, "four-piece dodge");
			}
			helper.assertTrue(EquipmentSetBonuses.fieldPieceCount(player) == 0
							&& EquipmentSetBonuses.active(player).isEmpty(),
					"legacy field/lucky_charm prototype must not count formal catalogue set 1 pieces");
			helper.assertTrue(EffectiveStats.equipmentPoints(player).isEmpty(),
					"legacy STAT_POINTS/AFFIX path must not count formal catalogue set 1 pieces");
		}

		Map<String, Integer> points = attributePoints(WornGear.attributes(player));
		Map<String, Integer> effective = EffectiveStats.of(player, Profiles.get(player).current());
		assertClose(helper,
				StatMath.channel(effective, StatChannel.GUN_CRIT_CHANCE_PERCENT),
				StatMath.channel(points, StatChannel.GUN_CRIT_CHANCE_PERCENT)
						+ WornGear.stats(player).getOrDefault(
								StatChannel.GUN_CRIT_CHANCE_PERCENT, 0.0),
				"four-piece set crit must reach effective stats exactly once");

		clearGear(player);
		helper.assertTrue(Objects.equals(beforeStats, Map.copyOf(WornGear.stats(player))),
				"unequipping set 1 must restore channels exactly");
		helper.assertTrue(Objects.equals(beforeAttributes, Map.copyOf(WornGear.attributes(player))),
				"unequipping set 1 must restore attributes exactly");
		helper.succeed();
	}

	private static void clearGear(ServerPlayer player) {
		player.getInventory().clearContent();
		player.setAttached(GearSlots.ATTACHMENT, GearSlots.empty());
		for (EquipmentSlot slot : new EquipmentSlot[] {
				EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
				EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND
		}) {
			player.setItemSlot(slot, ItemStack.EMPTY);
		}
	}

	private static int firstOfKind(GameTestHelper helper, String kind) {
		for (int id = 1; id <= 666; id++) {
			ItemDefinitions.Entry def = GameplayData.items().get(id);
			if (def != null && kind.equals(def.kindEnum())) {
				return id;
			}
		}
		helper.fail("missing catalogue kind " + kind);
		return 0;
	}

	private static void equip(GameTestHelper helper, ServerPlayer player, int id, ItemStack stack) {
		ItemDefinitions.Entry def = GameplayData.items().get(id);
		helper.assertTrue(def != null, "missing definition for catalogue item " + id);
		int custom = GearSlots.custom(def);
		if (custom >= 0) {
			helper.assertTrue(GearSlots.accepts(custom, stack),
					"custom slot " + custom + " must accept item " + id);
			helper.assertTrue(GearSlots.replace(player, custom, stack),
					"custom slot " + custom + " must store item " + id);
			return;
		}
		EquipmentSlot vanilla = GearSlots.vanilla(def);
		helper.assertTrue(vanilla != null,
				"catalogue item " + id + " must map to one strict slot");
		player.setItemSlot(vanilla, stack);
		helper.assertTrue(player.getItemBySlot(vanilla).is(stack.getItem()),
				"item " + id + " must be stored in " + vanilla);
	}

	private static Map<String, Integer> attributePoints(Map<String, Double> attributes) {
		Map<String, Integer> out = new LinkedHashMap<>();
		for (Map.Entry<String, Double> entry : attributes.entrySet()) {
			int points = StatMath.clampStat((int) Math.round(entry.getValue()));
			out.merge(entry.getKey().toLowerCase(Locale.ROOT), points, Integer::sum);
		}
		return out;
	}

	private static void addAll(Map<StatChannel, Double> target, Map<StatChannel, Double> extra) {
		for (Map.Entry<StatChannel, Double> entry : extra.entrySet()) {
			target.merge(entry.getKey(), entry.getValue(), Double::sum);
		}
	}

	private static void assertClose(GameTestHelper helper, double actual, double expected,
			String what) {
		helper.assertTrue(Math.abs(actual - expected) <= EPSILON,
				what + ": expected " + expected + ", got " + actual);
	}
}
