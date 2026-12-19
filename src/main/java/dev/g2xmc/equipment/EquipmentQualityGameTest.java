package dev.g2xmc.equipment;

import com.mojang.serialization.DataResult;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.item.ItemStack;

/** D114: one field jacket with one known quality tier survives save and sync. */
public final class EquipmentQualityGameTest {
	@GameTest(maxTicks = 40)
	public void fieldJacketQualitySurvivesSaveAndSyncAndUnmarkedStacksStayOld(GameTestHelper helper) {
		ItemStack jacket = new ItemStack(G2Items.FIELD_JACKET);
		EquipmentQuality.GOOD.setOn(jacket);
		helper.assertTrue(EquipmentQuality.of(jacket).orElse(null) == EquipmentQuality.GOOD,
				"the component must be readable on the server stack");

		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		Tag saved = ItemStack.CODEC.encodeStart(ops, jacket).getOrThrow();
		ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
		helper.assertTrue(EquipmentQuality.of(loaded).orElse(null) == EquipmentQuality.GOOD,
				"quality must survive the item stack persistence codec");
		helper.assertTrue(java.util.Objects.equals(loaded.get(G2Components.STAT_POINTS),
						jacket.get(G2Components.STAT_POINTS)),
				"adding quality must not change the field jacket's stat points");

		RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(),
				helper.getLevel().registryAccess());
		ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, jacket);
		ItemStack synced = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
		helper.assertTrue(EquipmentQuality.of(synced).orElse(null) == EquipmentQuality.GOOD,
				"quality must survive the item stack network codec");

		ItemStack plain = new ItemStack(G2Items.FIELD_JACKET);
		helper.assertTrue(EquipmentQuality.of(plain).isEmpty(),
				"a stack without the component must keep the old behaviour");
		Tag plainSaved = ItemStack.CODEC.encodeStart(ops, plain).getOrThrow();
		helper.assertTrue(EquipmentQuality.of(ItemStack.CODEC.parse(ops, plainSaved).getOrThrow()).isEmpty(),
				"a plain stack must not gain a quality on save/load");

		DataResult<EquipmentQuality> unknown = EquipmentQuality.CODEC.parse(
				ops, net.minecraft.nbt.StringTag.valueOf("not_a_tier"));
		helper.assertTrue(unknown.error().isPresent(),
				"an unknown quality id must be rejected by the persistence codec");
		DataResult<EquipmentQuality> roundTrip = EquipmentQuality.CODEC.parse(
				ops, net.minecraft.nbt.StringTag.valueOf(EquipmentQuality.GOOD.id()));
		helper.assertTrue(roundTrip.result().orElse(null) == EquipmentQuality.GOOD,
				"the known tier id must round-trip");
		int[] decodedColors = {0xCCCCCC, 0x0ECC0F, 0x0841CC, 0xCC1A7D, 0xCC6108, 0xCC0909};
		for (int code = 0; code < decodedColors.length; code++) {
			EquipmentQuality quality = EquipmentQuality.byCode(code);
			helper.assertTrue(quality != null && quality.color() == decodedColors[code],
					"quality code " + code + " must use its decoded RGB color, got "
							+ (quality == null ? null : Integer.toHexString(quality.color())));
		}
		helper.succeed();
	}
}
