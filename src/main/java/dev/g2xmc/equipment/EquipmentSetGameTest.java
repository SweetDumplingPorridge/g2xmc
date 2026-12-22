package dev.g2xmc.equipment;

import java.util.Map;

import dev.g2xmc.combat.CriticalHit;
import dev.g2xmc.combat.DamageKind;
import dev.g2xmc.combat.DamagePipeline;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.StatRecompute;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.stats.StatChannel;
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
import net.minecraft.world.phys.Vec3;

/** D118: field set 2/3-piece cumulative bonus, one apply per change, withdraw on unequip. */
public final class EquipmentSetGameTest {
	@GameTest(maxTicks = 60)
	public void fieldSetBonusUsesHighestCumulativeTierOnceAndWithdraws(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		var state = Profiles.get(player).current();
		state.stats.clear();
		StatRecompute.clear(player.getUUID());
		StatRecompute.force(player);
		double bareSpeed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);

		ItemStack jacket = new ItemStack(G2Items.FIELD_JACKET);
		ItemStack pants = new ItemStack(G2Items.FIELD_PANTS);
		ItemStack boots = new ItemStack(G2Items.FIELD_BOOTS);
		helper.assertTrue(EquipmentSet.of(jacket).map(set -> set.equals(EquipmentSet.FIELD)).orElse(false),
				"the field jacket must carry the set 1 component");
		helper.assertTrue(EquipmentSet.of(pants).map(set -> set.equals(EquipmentSet.FIELD)).orElse(false),
				"the field pants must carry the set 1 component");
		helper.assertTrue(EquipmentSet.of(boots).map(set -> set.equals(EquipmentSet.FIELD)).orElse(false),
				"the field boots must carry the set 1 component");

		player.setItemSlot(EquipmentSlot.CHEST, jacket);
		helper.assertTrue(EquipmentSetBonuses.active(player).isEmpty(),
				"one piece must not unlock a 2-piece bonus");
		helper.assertTrue(CriticalHit.critChance(player, false) == 0.0,
				"one piece must not change crit chance");

		player.setItemSlot(EquipmentSlot.LEGS, pants);
		Map<StatChannel, Double> two = EquipmentSetBonuses.active(player);
		helper.assertTrue(two.getOrDefault(StatChannel.GUN_CRIT_CHANCE_PERCENT, 0.0) == 0.06
						&& two.getOrDefault(StatChannel.MELEE_CRIT_CHANCE_PERCENT, 0.0) == 0.06,
				"two pieces must unlock the LV1 cumulative crit +6%, was " + two);
		helper.assertTrue(two.getOrDefault(StatChannel.MOVEMENT_SPEED_PERCENT, 0.0) == 0.0,
				"two pieces must not include the LV2 movement speed");
		helper.assertTrue(CriticalHit.critChance(player, false) == 0.06
						&& CriticalHit.critChance(player, true) == 0.06,
				"two pieces must feed both crit channels once");
		helper.assertTrue(StatRecompute.tick(player), "equipping the second piece must recompute once");
		helper.assertFalse(StatRecompute.tick(player), "the same two-piece state must not re-apply");
		double twoPieceSpeed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);

		player.setItemSlot(EquipmentSlot.FEET, boots);
		Map<StatChannel, Double> three = EquipmentSetBonuses.active(player);
		helper.assertTrue(three.getOrDefault(StatChannel.GUN_CRIT_CHANCE_PERCENT, 0.0) == 0.06
						&& three.getOrDefault(StatChannel.MELEE_CRIT_CHANCE_PERCENT, 0.0) == 0.06,
				"three pieces must keep the cumulative LV2 crit at +6%, not add LV1 again: " + three);
		helper.assertTrue(three.getOrDefault(StatChannel.MOVEMENT_SPEED_PERCENT, 0.0) == 0.075,
				"three pieces must add the LV2 movement speed +7.5%, was " + three);
		helper.assertTrue(EquipmentSetBonuses.critChance(player, false) == 0.06,
				"the set crit must not double-count the cumulative tiers");
		helper.assertTrue(StatRecompute.tick(player), "equipping the third piece must recompute once");
		helper.assertFalse(StatRecompute.tick(player), "the same three-piece state must not re-apply");
		double threePieceSpeed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
		helper.assertTrue(threePieceSpeed > twoPieceSpeed,
				"the LV2 movement speed bonus must reach the vanilla attribute ("
						+ twoPieceSpeed + " -> " + threePieceSpeed + ")");

		player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
		helper.assertTrue(EquipmentSetBonuses.active(player).getOrDefault(
				StatChannel.MOVEMENT_SPEED_PERCENT, 0.0) == 0.0,
				"removing the third piece must withdraw the movement speed bonus");
		helper.assertTrue(StatRecompute.tick(player), "unequipping the third piece must recompute once");
		helper.assertFalse(StatRecompute.tick(player), "the two-piece state must settle after one recompute");
		helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED) - twoPieceSpeed) < 1e-6,
				"movement speed must return to the two-piece value after removing the third piece");

		player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
		helper.assertTrue(EquipmentSetBonuses.active(player).isEmpty(),
				"one piece must not keep the 2-piece bonus after unequip");
		helper.assertTrue(CriticalHit.critChance(player, false) == 0.0,
				"the crit bonus must withdraw with the second piece");
		helper.assertTrue(StatRecompute.tick(player), "unequipping the second piece must recompute once");
		player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		StatRecompute.tick(player);
		helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.MOVEMENT_SPEED) - bareSpeed) < 1e-6,
				"movement speed must return to bare after all pieces are removed");

		ItemStack oldJacket = new ItemStack(G2Items.FIELD_JACKET);
		ItemStack oldPants = new ItemStack(G2Items.FIELD_PANTS);
		oldJacket.remove(G2Components.EQUIPMENT_SET);
		oldPants.remove(G2Components.EQUIPMENT_SET);
		player.setItemSlot(EquipmentSlot.CHEST, oldJacket);
		player.setItemSlot(EquipmentSlot.LEGS, oldPants);
		helper.assertTrue(EquipmentSetBonuses.active(player).isEmpty(),
				"old stacks without the component must keep the no-set behaviour");
		player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
		player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);

		var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
		Tag saved = ItemStack.CODEC.encodeStart(ops, jacket).getOrThrow();
		ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
		helper.assertTrue(EquipmentSet.of(loaded).map(set -> set.id() == EquipmentSet.FIELD_ID).orElse(false),
				"the set component must survive item stack persistence");
		RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(),
				helper.getLevel().registryAccess());
		ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, jacket);
		ItemStack synced = ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer);
		helper.assertTrue(EquipmentSet.of(synced).map(set -> set.id() == EquipmentSet.FIELD_ID).orElse(false),
				"the set component must survive item stack network sync");
		helper.assertTrue(EquipmentSet.of(pants).isPresent(),
				"the test fixture must still have its set component");
		helper.assertTrue(EffectiveStats.equipmentPoints(player).isEmpty(),
				"no equipped points should remain after cleanup");
		StatRecompute.clear(player.getUUID());
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void fourthPieceUnlocksDodgeAndWithdrawsOnUnequip(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).active = "res";
		player.getInventory().clearContent();
		var state = Profiles.get(player).current();
		state.stats.clear();
		StatRecompute.clear(player.getUUID());
		StatRecompute.force(player);

		ItemStack charm = new ItemStack(G2Items.LUCKY_CHARM);
		helper.assertTrue(EquipmentSet.of(charm).map(set -> set.equals(EquipmentSet.FIELD)).orElse(false),
				"the lucky charm must be the fourth set 1 anchor");
		helper.assertTrue(charm.get(G2Components.STAT_POINTS) != null
						&& charm.get(G2Components.STAT_POINTS).getOrDefault("vit", 0) == 4,
				"the charm must keep its 4 VIT points");

		player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(G2Items.FIELD_JACKET));
		player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(G2Items.FIELD_PANTS));
		player.setItemSlot(EquipmentSlot.FEET, new ItemStack(G2Items.FIELD_BOOTS));
		helper.assertTrue(EquipmentSetBonuses.fieldPieceCount(player) == 3,
				"three field armour pieces must count as three");
		helper.assertTrue(EquipmentSetBonuses.dodgeChance(player) == 0.0,
				"three pieces must not grant the four-piece dodge");
		Vec3 front = player.position().add(player.getLookAngle().scale(5.0));
		helper.assertFalse(DamagePipeline.resolve(player, DamageKind.RANGED, 10.0, 0.05, front, false)
						.dodged(),
				"without the fourth piece a 5% roll must not dodge");

		int beforeCharm = EffectiveStats.equipmentPoints(player).getOrDefault("vit", 0);
		for (EquipmentSlot hand : new EquipmentSlot[] {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
			player.setItemSlot(hand, charm);
			helper.assertTrue(EquipmentSetBonuses.fieldPieceCount(player) == 3
							&& EffectiveStats.equipmentPoints(player).getOrDefault("vit", 0) == beforeCharm,
					"holding the charm must not grant VIT or complete the field set: " + hand);
			player.setItemSlot(hand, ItemStack.EMPTY);
		}
		helper.assertTrue(GearSlots.replace(player, GearSlots.CHARM, charm), "equip in slot twelve");
		helper.assertTrue(EffectiveStats.equipmentPoints(player).getOrDefault("vit", 0) == beforeCharm + 4,
				"the dedicated charm slot must grant four VIT exactly once");
		helper.assertTrue(EquipmentSetBonuses.fieldPieceCount(player) == 4,
				"the equipped charm must count as the fourth piece");
		Map<StatChannel, Double> four = EquipmentSetBonuses.active(player);
		helper.assertTrue(four.getOrDefault(StatChannel.GUN_CRIT_CHANCE_PERCENT, 0.0) == 0.06
						&& four.getOrDefault(StatChannel.MELEE_CRIT_CHANCE_PERCENT, 0.0) == 0.06
						&& four.getOrDefault(StatChannel.MOVEMENT_SPEED_PERCENT, 0.0) == 0.075
						&& four.getOrDefault(StatChannel.DODGE_CHANCE_PERCENT, 0.0) == 0.10,
				"four pieces must keep the LV3 snapshot and add dodge +10%: " + four);
		helper.assertTrue(EquipmentSetBonuses.dodgeChance(player) == 0.10,
				"the four-piece dodge channel must be 10%, was "
						+ EquipmentSetBonuses.dodgeChance(player));
		helper.assertTrue(StatRecompute.tick(player), "equipping the fourth piece must recompute once");
		helper.assertFalse(StatRecompute.tick(player), "the four-piece state must settle after one recompute");
		var dodged = DamagePipeline.resolve(player, DamageKind.RANGED, 10.0, 0.05, front, false);
		helper.assertTrue(dodged.dodged() && dodged.healthDamage() == 0.0,
				"the four-piece dodge must be used by the damage pipeline, got " + dodged);

		helper.assertTrue(GearSlots.replace(player, GearSlots.CHARM, ItemStack.EMPTY), "unequip charm");
		helper.assertTrue(EquipmentSetBonuses.fieldPieceCount(player) == 3,
				"removing the charm must return to three pieces");
		helper.assertTrue(EffectiveStats.equipmentPoints(player).getOrDefault("vit", 0) == beforeCharm,
				"unequipping the charm must withdraw the entire VIT bonus");
		helper.assertTrue(EquipmentSetBonuses.dodgeChance(player) == 0.0
						&& EquipmentSetBonuses.active(player).getOrDefault(
								StatChannel.DODGE_CHANCE_PERCENT, 0.0) == 0.0,
				"removing the fourth piece must withdraw the dodge channel");
		helper.assertTrue(StatRecompute.tick(player), "unequipping the fourth piece must recompute once");
		helper.assertFalse(StatRecompute.tick(player), "the three-piece state must settle after one recompute");
		helper.assertFalse(DamagePipeline.resolve(player, DamageKind.RANGED, 10.0, 0.05, front, false)
						.dodged(),
				"after removing the fourth piece a 5% roll must not dodge");

		player.getInventory().clearContent();
		StatRecompute.clear(player.getUUID());
		helper.succeed();
	}
}
