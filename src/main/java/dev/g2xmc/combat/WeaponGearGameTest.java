package dev.g2xmc.combat;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.equipment.GearBonus;
import dev.g2xmc.equipment.GearBonuses;
import dev.g2xmc.equipment.GearSlots;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class WeaponGearGameTest {
	private static final String GUN = "light_pistol";

	private record Grant(List<Integer> members, double bonus) {
	}

	@GameTest(maxTicks = 80)
	public void gearChannelsScaleFireRateRangeMagazineAndReserve(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getAbilities().instabuild = false;
		try {
			WeaponDefinition def = GameplayData.weapon(GUN);
			ItemStack gun = new ItemStack(G2Items.LIGHT_PISTOL);
			int baseMagazine = def.mc().magazine();
			AttachmentEffects effects = AttachmentEffects.resolve(def.id(), WeaponAttachments.of(gun));

			Grant fireRate = equipGranting(helper, player, AttachmentEffects.GEAR_FIRE_RATE_CHANNEL);
			helper.assertTrue(Math.abs(effects.fireRateWithGear(player) - scale(fireRate.bonus())) < 1e-9,
					"channel 2 must scale fire rate, got " + effects.fireRateWithGear(player));

			Grant range = equipGranting(helper, player, AttachmentEffects.GEAR_RANGE_CHANNEL);
			helper.assertTrue(Math.abs(effects.rangeScaleWithGear(player) - scale(range.bonus())) < 1e-9,
					"channel 3 must scale range, got " + effects.rangeScaleWithGear(player));

			Grant magazine = equipGranting(helper, player, AttachmentEffects.GEAR_MAGAZINE_CHANNEL);
			int expectedMagazine = Math.max(1, (int)Math.round(baseMagazine * scale(magazine.bonus())));
			helper.assertTrue(effects.magazineCapacity(player, baseMagazine) == expectedMagazine,
					"channel 8 must scale magazine capacity, got "
							+ effects.magazineCapacity(player, baseMagazine));

			Grant reserve = equipGranting(helper, player, AttachmentEffects.GEAR_RESERVE_CHANNEL);
			int expectedReserve = (int)Math.round(WeaponReserve.capacity(def) * scale(reserve.bonus()));
			helper.assertTrue(WeaponReserve.capacity(player, def, gun) == expectedReserve,
					"channel 9 must scale reserve capacity, got "
							+ WeaponReserve.capacity(player, def, gun));
		} finally {
			clearGear(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void shrinkingGearKeepsStoredAmmoAndOnlyLimitsLoading(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getAbilities().instabuild = false;
		ServerLevel level = helper.getLevel();
		try {
			WeaponDefinition def = GameplayData.weapon(GUN);
			int baseMagazine = def.mc().magazine();

			Grant magazineGear = equipGranting(helper, player, AttachmentEffects.GEAR_MAGAZINE_CHANNEL);
			int boostedMagazine = Math.max(1, (int)Math.round(baseMagazine * scale(magazineGear.bonus())));
			helper.assertTrue(boostedMagazine > baseMagazine,
					"fixture set must increase magazine capacity");

			ItemStack gun = new ItemStack(G2Items.LIGHT_PISTOL);
			gun.set(G2Components.MAGAZINE, boostedMagazine);
			int stuffedReserve = Math.max(
					WeaponReserve.capacity(player, def, gun), WeaponReserve.capacity(def));
			WeaponReserve.set(gun, stuffedReserve);

			clearGear(player);
			int shrunkMagazine = AttachmentEffects.resolve(def.id(), WeaponAttachments.of(gun))
					.magazineCapacity(player, baseMagazine);
			helper.assertTrue(shrunkMagazine < boostedMagazine,
					"removing gear must lower magazine capacity below stored rounds");
			helper.assertTrue(WeaponActions.normalizeMagazine(player, gun, def),
					"over-capacity magazine must not block firing");
			helper.assertTrue(gun.getOrDefault(G2Components.MAGAZINE, -1) == boostedMagazine,
					"normalize must not swallow magazine rounds");
			helper.assertTrue(WeaponReserve.of(gun) == stuffedReserve,
					"normalize must not move rounds when the reserve is full");
			helper.assertFalse(WeaponActions.reload(level, player, gun, def, -1),
					"reload must be refused until magazine rounds fit capacity");
			helper.assertTrue(gun.getOrDefault(G2Components.MAGAZINE, -1) == boostedMagazine,
					"refused reload must not change magazine");
			helper.assertTrue(WeaponReserve.of(gun) == stuffedReserve,
					"refused reload must not change reserve");

			Grant reserveGear = equipGranting(helper, player, AttachmentEffects.GEAR_RESERVE_CHANNEL);
			ItemStack reserveGun = new ItemStack(G2Items.LIGHT_PISTOL);
			int boostedReserve = WeaponReserve.capacity(player, def, reserveGun);
			helper.assertTrue(boostedReserve > WeaponReserve.capacity(def),
					"fixture set must increase reserve capacity");
			WeaponReserve.set(reserveGun, boostedReserve);

			clearGear(player);
			helper.assertTrue(WeaponReserve.capacity(player, def, reserveGun) < boostedReserve,
					"removing gear must lower reserve capacity");
			helper.assertTrue(WeaponReserve.add(player, reserveGun, def, 1) == 0,
					"over-capacity reserve must refuse new rounds");
			helper.assertTrue(WeaponReserve.of(reserveGun) == boostedReserve,
					"failed reserve load must not swallow stored rounds");
		} finally {
			clearGear(player);
		}
		helper.succeed();
	}

	private static Grant equipGranting(GameTestHelper helper, ServerPlayer player, int channel) {
		Grant grant = bestSetGranting(channel);
		helper.assertTrue(grant != null, "no formal set grants positive channel " + channel);
		clearGear(player);
		helper.assertTrue(equip(player, grant.members()),
				"fixture set could not be worn for channel " + channel);
		double actual = GearBonus.value(player, channel);
		helper.assertTrue(Math.abs(actual - grant.bonus()) < 1e-9,
				"GearBonus channel " + channel + " expected " + grant.bonus() + ", got " + actual);
		return grant;
	}

	private static Grant bestSetGranting(int channel) {
		Map<Integer, List<Integer>> sets = new TreeMap<>();
		for (int id = 1; id <= 666; id++) {
			var def = GameplayData.items().get(id);
			if (def == null || def.suitId() <= 0 || G2Items.catalogueItem(id) == null) continue;
			sets.computeIfAbsent(def.suitId(), ignored -> new ArrayList<>()).add(id);
		}
		Grant best = null;
		for (List<Integer> members : sets.values()) {
			for (int count = 2; count <= Math.min(4, members.size()); count++) {
				List<Integer> chosen = List.copyOf(members.subList(0, count));
				double bonus = GearBonuses.active(chosen).getOrDefault(channel, 0.0);
				if (bonus > 0.0 && (best == null || bonus > best.bonus())) {
					best = new Grant(chosen, bonus);
				}
			}
		}
		return best;
	}

	private static boolean equip(ServerPlayer player, List<Integer> ids) {
		for (int id : ids) {
			var def = GameplayData.items().get(id);
			Item item = G2Items.catalogueItem(id);
			if (def == null || item == null) return false;
			ItemStack stack = new ItemStack(item);
			EquipmentSlot vanilla = GearSlots.vanilla(def);
			if (vanilla != null) {
				player.setItemSlot(vanilla, stack);
			} else {
				int custom = GearSlots.custom(def);
				if (custom < 0 || !GearSlots.replace(player, custom, stack)) return false;
			}
		}
		return true;
	}

	private static void clearGear(ServerPlayer player) {
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			player.setItemSlot(slot, ItemStack.EMPTY);
		}
		player.setAttached(GearSlots.ATTACHMENT, GearSlots.empty());
		player.getInventory().clearContent();
	}

	private static double scale(double bonus) {
		return Math.max(AttachmentEffects.MIN_SCALE,
				Math.min(AttachmentEffects.MAX_SCALE, 1.0 + bonus));
	}
}
