package dev.g2xmc.equipment;

import dev.g2xmc.character.Characters;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.StatRecompute;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import io.netty.buffer.Unpooled;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/** D115: one VIT affix goes through EffectiveStats/StatRecompute and is withdrawn on unequip. */
public final class EquipmentAffixGameTest {
	@GameTest(maxTicks = 60)
	public void vitAffixAppliesOnceOnEquipAndWithdrawsOnUnequip(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		var state = Profiles.get(player).current();
		state.stats.clear();
		StatRecompute.clear(player.getUUID());

		ItemStack jacket = new ItemStack(G2Items.FIELD_JACKET);
		new EquipmentAffix(2).setOn(jacket);
		StatRecompute.force(player);
		player.setItemSlot(EquipmentSlot.MAINHAND, jacket.copy());
		player.setItemSlot(EquipmentSlot.OFFHAND, jacket.copy());
		helper.assertTrue(EffectiveStats.equipmentPoints(player).isEmpty(),
				"a non-catalogue affixed jacket in either hand must not grant points");
		helper.assertTrue(EquipmentSetBonuses.fieldPieceCount(player) == 0,
				"held field jackets must not count as set pieces");
		helper.assertFalse(StatRecompute.tick(player),
				"holding the affixed jacket must not trigger a recompute");
		player.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.CHEST, jacket);

		var equipped = EffectiveStats.equipmentPoints(player);
		helper.assertTrue(equipped.getOrDefault("vit", 0) == 5,
				"field jacket (3 VIT) + affix (2 VIT) must total 5, was "
						+ equipped.getOrDefault("vit", 0));
		helper.assertTrue(StatRecompute.tick(player),
				"the first tick after equipping must apply the affix points once");
		helper.assertFalse(StatRecompute.tick(player),
				"a second tick with the same equipment must not re-apply");
		double dressedHealth = player.getAttributeValue(Attributes.MAX_HEALTH);

		player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		helper.assertTrue(StatRecompute.tick(player),
				"unequipping must trigger one recompute");
		helper.assertTrue(EffectiveStats.equipmentPoints(player).getOrDefault("vit", 0) == 0,
				"the affix and base VIT points must be withdrawn on unequip");
		helper.assertFalse(StatRecompute.tick(player),
				"the withdrawn state must settle after one recompute");
		Characters.applyStats(player);
		double bareHealth = player.getAttributeValue(Attributes.MAX_HEALTH);
		helper.assertTrue(bareHealth < dressedHealth,
				"the affix VIT must have reached max health before being removed");

		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		Tag saved = ItemStack.CODEC.encodeStart(ops, jacket).getOrThrow();
		ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
		helper.assertTrue(EquipmentAffix.of(loaded).orElse(null) == null
				? false : EquipmentAffix.of(loaded).get().vitality() == 2,
				"the affix must survive the item stack persistence codec");
		RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(),
				helper.getLevel().registryAccess());
		ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, jacket);
		ItemStack synced = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
		helper.assertTrue(EquipmentAffix.of(synced).orElse(null) == null
				? false : EquipmentAffix.of(synced).get().vitality() == 2,
				"the affix must survive the item stack network codec");
		helper.assertTrue(EquipmentAffix.of(new ItemStack(G2Items.FIELD_JACKET)).isEmpty(),
				"an unmarked stack must keep the old no-affix behaviour");
		helper.assertTrue(jacket.get(G2Components.STAT_POINTS) == null
						|| jacket.get(G2Components.STAT_POINTS).getOrDefault("vit", 0) == 3,
				"the affix must not rewrite the base STAT_POINTS component");
		StatRecompute.clear(player.getUUID());
		helper.succeed();
	}
}
