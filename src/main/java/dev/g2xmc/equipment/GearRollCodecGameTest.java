package dev.g2xmc.equipment;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;

import dev.g2xmc.equipment.GearRolls.Point;
import dev.g2xmc.equipment.GearRolls.State;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

/** WP4 B2: gear roll states persist and sync on real equipment without touching other components. */
public final class GearRollCodecGameTest {
	@GameTest(maxTicks = 40)
	public void gearRollSurvivesEquipmentPersistenceAndSync(GameTestHelper helper) {
		ItemStack jacket = new ItemStack(G2Items.FIELD_JACKET);
		EquipmentQuality.GOOD.setOn(jacket);
		new EquipmentAffix(2).setOn(jacket);
		EquipmentSet.FIELD.setOn(jacket);
		Map<String, Integer> stats = jacket.get(G2Components.STAT_POINTS);
		helper.assertTrue(stats != null && !stats.isEmpty(),
				"the jacket fixture must carry stat points");

		State state = new State(
				List.of(
						new Point(GearRolls.MIN_CHANNEL, 0, -1.5),
						new Point(7, 2, 0.125),
						new Point(GearRolls.MAX_CHANNEL, GearRollCodec.MAX_RANGE_INDEX, 999.75)),
				List.of(GearRolls.MIN_PART_ID, GearRolls.MAX_PART_ID),
				12);
		jacket.set(G2Components.GEAR_ROLL, state);
		assertComponents(helper, jacket, state, stats, "after setting the gear roll");

		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		Tag saved = ItemStack.CODEC.encodeStart(ops, jacket).getOrThrow();
		ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
		assertComponents(helper, loaded, state, stats, "after item persistence");

		RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(),
				helper.getLevel().registryAccess());
		ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, jacket);
		ItemStack synced = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
		assertComponents(helper, synced, state, stats, "after item network sync");

		ItemStack plain = new ItemStack(G2Items.FIELD_JACKET);
		helper.assertFalse(plain.has(G2Components.GEAR_ROLL),
				"a fresh jacket must not gain a gear roll component");
		Tag plainSaved = ItemStack.CODEC.encodeStart(ops, plain).getOrThrow();
		helper.assertFalse(ItemStack.CODEC.parse(ops, plainSaved).getOrThrow().has(G2Components.GEAR_ROLL),
				"persistence must not add an absent gear roll component");
		RegistryFriendlyByteBuf plainBuffer = new RegistryFriendlyByteBuf(Unpooled.buffer(),
				helper.getLevel().registryAccess());
		ItemStack.OPTIONAL_STREAM_CODEC.encode(plainBuffer, plain);
		helper.assertFalse(ItemStack.OPTIONAL_STREAM_CODEC.decode(plainBuffer).has(G2Components.GEAR_ROLL),
				"network sync must not add an absent gear roll component");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void gearRollCodecEnforcesBoundsAndRejectsBadInput(GameTestHelper helper) {
		List<Point> boundaryPoints = new ArrayList<>();
		List<JsonObject> boundaryJson = new ArrayList<>();
		double[] values = {-123.5, 0.0, 456.75, Double.MAX_VALUE, -Double.MAX_VALUE};
		for (int index = 0; index < GearRollCodec.MAX_POINTS; index++) {
			int channel = index % 2 == 0 ? GearRolls.MIN_CHANNEL : GearRolls.MAX_CHANNEL;
			int rangeIndex = index % 2 == 0 ? 0 : GearRollCodec.MAX_RANGE_INDEX;
			double value = values[index % values.length];
			boundaryPoints.add(new Point(channel, rangeIndex, value));
			boundaryJson.add(point(channel, rangeIndex, value));
		}
		State boundary = new State(boundaryPoints,
				List.of(GearRolls.MIN_PART_ID, GearRolls.MAX_PART_ID),
				GearRollCodec.MAX_REROLLS);
		assertDecodes(helper,
				stateJson(GearRollCodec.MAX_REROLLS, boundaryJson,
						List.of(GearRolls.MIN_PART_ID, GearRolls.MAX_PART_ID)),
				boundary,
				"all upper and lower shape bounds");
		assertDecodes(helper, stateJson(0, List.of(), List.of()), State.empty(), "empty state");
		assertWireRoundTrip(helper, State.empty(), "empty state");
		assertWireRoundTrip(helper, boundary, "boundary state");

		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		Tag tag = GearRollCodec.CODEC.encodeStart(ops, boundary).getOrThrow();
		State fromTag = GearRollCodec.CODEC.parse(ops, tag).getOrThrow();
		helper.assertTrue(boundary.equals(fromTag),
				"the boundary state must round-trip through NBT, got " + fromTag);

		List<JsonObject> seventeen = new ArrayList<>();
		for (int index = 0; index < GearRollCodec.MAX_POINTS + 1; index++) {
			seventeen.add(point(GearRolls.MIN_CHANNEL, 0, index));
		}
		assertRejected(helper, stateJson(0, seventeen, List.of()), "more than 16 points");
		assertRejected(helper, stateJson(0, List.of(point(1, 0, 1.0)),
				List.of(1440, 1441, 1442)), "more than 2 upgrade parts");
		assertRejected(helper, stateJson(0, List.of(point(GearRolls.MIN_CHANNEL - 1, 0, 1.0)),
				List.of()), "channel below 1");
		assertRejected(helper, stateJson(0, List.of(point(GearRolls.MAX_CHANNEL + 1, 0, 1.0)),
				List.of()), "channel above 55");
		assertRejected(helper, stateJson(0, List.of(point(1, -1, 1.0)), List.of()),
				"range index below 0");
		assertRejected(helper, stateJson(0, List.of(point(1, GearRollCodec.MAX_RANGE_INDEX + 1, 1.0)),
				List.of()), "range index above 3");
		assertRejected(helper, stateJson(0, List.of(point(1, 0, Double.NaN)), List.of()), "NaN value");
		assertRejected(helper, stateJson(0, List.of(point(1, 0, Double.POSITIVE_INFINITY)),
				List.of()), "positive infinity value");
		assertRejected(helper, stateJson(0, List.of(point(1, 0, Double.NEGATIVE_INFINITY)),
				List.of()), "negative infinity value");
		assertRejected(helper, stateJson(0, List.of(point(1, 0, 1.0)),
				List.of(GearRolls.MIN_PART_ID - 1)), "upgrade part id below 1440");
		assertRejected(helper, stateJson(0, List.of(point(1, 0, 1.0)),
				List.of(GearRolls.MAX_PART_ID + 1)), "upgrade part id above 1515");
		assertRejected(helper, stateJson(-1, List.of(point(1, 0, 1.0)), List.of()),
				"negative reroll count");
		assertRejected(helper, stateJson(GearRollCodec.MAX_REROLLS + 1, List.of(), List.of()),
				"reroll count above the cap");

		JsonObject missingPoints = new JsonObject();
		missingPoints.add("upgrade_parts", new JsonArray());
		missingPoints.addProperty("rerolls", 0);
		assertRejected(helper, missingPoints, "missing points field");

		List<Point> seventeenPoints = new ArrayList<>(boundaryPoints);
		seventeenPoints.add(new Point(1, 0, 1.0));
		assertWireRejected(helper, new State(seventeenPoints, List.of(), 0),
				"17 points on the wire");
		assertWireRejected(helper,
				new State(List.of(new Point(1, 0, 1.0)), List.of(1440, 1441, 1442), 0),
				"3 upgrade parts on the wire");
		assertWireRejected(helper,
				new State(List.of(new Point(1, GearRollCodec.MAX_RANGE_INDEX + 1, 1.0)),
						List.of(), 0),
				"range index 4 on the wire");
		assertWireRejected(helper,
				new State(List.of(), List.of(), GearRollCodec.MAX_REROLLS + 1),
				"reroll count over the cap on the wire");
		helper.succeed();
	}

	private static void assertComponents(GameTestHelper helper, ItemStack stack, State state,
			Map<String, Integer> stats, String route) {
		helper.assertTrue(state.equals(stack.get(G2Components.GEAR_ROLL)),
				route + ": the gear roll state must survive, was " + stack.get(G2Components.GEAR_ROLL));
		helper.assertTrue(EquipmentQuality.of(stack).orElse(null) == EquipmentQuality.GOOD,
				route + ": quality must be preserved");
		helper.assertTrue(EquipmentAffix.of(stack).map(affix -> affix.vitality() == 2).orElse(false),
				route + ": the VIT affix must be preserved");
		helper.assertTrue(EquipmentSet.of(stack).map(set -> set.equals(EquipmentSet.FIELD)).orElse(false),
				route + ": the equipment set must be preserved");
		helper.assertTrue(Objects.equals(stack.get(G2Components.STAT_POINTS), stats),
				route + ": stat points must be preserved");
	}

	private static JsonObject point(int channel, int rangeIndex, double value) {
		JsonObject point = new JsonObject();
		point.addProperty("channel", channel);
		point.addProperty("range_index", rangeIndex);
		point.add("value", new JsonPrimitive(value));
		return point;
	}

	private static JsonObject stateJson(int rerolls, List<JsonObject> points, List<Integer> upgrades) {
		JsonObject root = new JsonObject();
		JsonArray pointArray = new JsonArray();
		for (JsonObject point : points) {
			pointArray.add(point);
		}
		JsonArray upgradeArray = new JsonArray();
		for (int upgrade : upgrades) {
			upgradeArray.add(new JsonPrimitive(upgrade));
		}
		root.add("points", pointArray);
		root.add("upgrade_parts", upgradeArray);
		root.addProperty("rerolls", rerolls);
		return root;
	}

	private static void assertDecodes(GameTestHelper helper, JsonObject encoded, State expected, String what) {
		DataResult<State> result = GearRollCodec.CODEC.parse(JsonOps.INSTANCE, encoded);
		helper.assertTrue(result.result().isPresent() && expected.equals(result.result().get()),
				what + " must decode to " + expected + ", got " + result);
	}

	private static void assertRejected(GameTestHelper helper, JsonObject encoded, String what) {
		DataResult<State> result;
		try {
			result = GearRollCodec.CODEC.parse(JsonOps.INSTANCE, encoded);
		} catch (RuntimeException thrown) {
			helper.fail(what + " must be rejected through DataResult, but threw " + thrown);
			return;
		}
		helper.assertTrue(result.error().isPresent(),
				what + " must be rejected, decoded " + result.result());
	}

	private static void assertWireRoundTrip(GameTestHelper helper, State state, String what) {
		ByteBuf buffer = Unpooled.buffer();
		GearRollCodec.STREAM_CODEC.encode(buffer, state);
		State decoded = GearRollCodec.STREAM_CODEC.decode(buffer);
		helper.assertTrue(state.equals(decoded),
				what + " must round-trip on the wire, got " + decoded);
	}

	private static void assertWireRejected(GameTestHelper helper, State invalid, String what) {
		ByteBuf buffer = Unpooled.buffer();
		GearRollCodec.STREAM_CODEC.encode(buffer, invalid);
		try {
			GearRollCodec.STREAM_CODEC.decode(buffer);
			helper.fail(what + " must be rejected by the network codec");
		} catch (DecoderException expected) {
			// StreamCodec has no DataResult channel; the codec error is raised as DecoderException.
		}
	}
}
