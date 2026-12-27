package dev.g2xmc.combat;

import dev.g2xmc.block.DisassemblyMachineBlockEntity;
import dev.g2xmc.character.Characters;
import dev.g2xmc.equipment.ArmorPlates;
import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.equipment.GearBonus;
import dev.g2xmc.equipment.GearChannelMath;
import dev.g2xmc.equipment.GearFactory;
import dev.g2xmc.equipment.GearSlots;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import dev.g2xmc.talent.TalentModifiers;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Actual-worn-gear regression for decoded raw channels 23 (max health),
 * 25 (healing received) and 32 (roll invulnerability seconds).
 */
public final class EquippedBonusesGameTest {
	private static final long SEED = 1L;
	private static final double EPS = 1e-5;

	private static boolean wearChannel(ServerPlayer player, int channel) {
		// Each fixture has its tested channel in the required pool. 355 is
		// footwear, so use the same vanilla slot mapping as the server menu.
		int id = switch (channel) {
			case GearChannelMath.HEALTH -> 21;
			case GearChannelMath.HEALING_RECEIVED -> 50;
			case GearChannelMath.ROLL_INVULNERABILITY -> 355;
			default -> throw new IllegalArgumentException("channel " + channel);
		};
		ItemStack stack = GearFactory.create(id, SEED);
		var definition = dev.g2xmc.data.GameplayData.items().get(id);
		var vanilla = GearSlots.vanilla(definition);
		if (vanilla != null) {
			player.setItemSlot(vanilla, stack);
		} else if (!GearSlots.replace(player, GearSlots.custom(definition), stack)) {
			return false;
		}
		return GearBonus.value(player, channel) != 0.0;
	}

	@GameTest(maxTicks = 80)
	public void wornChannel23ScalesMaxHealthOnce(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.assertTrue(wearChannel(player, GearChannelMath.HEALTH),
				"no worn gear exposes channel 23 at fixed seed");
		double raw = GearBonus.value(player, GearChannelMath.HEALTH);
		double baseHealth = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).getBaseValue();
		var state = Profiles.get(player).current();
		var stats = EffectiveStats.of(player, state);
		Characters.applyStats(player);

		double flat = StatMath.channel(stats, StatChannel.MAX_HEALTH_FLAT)
				+ TalentModifiers.value(state, StatChannel.MAX_HEALTH_FLAT);
		double talentPercent = TalentModifiers.value(state, StatChannel.MAX_HEALTH_PERCENT);
		double gearPercent = GearChannelMath.healthMultiplier(raw) - 1.0;
		double expected = (baseHealth + flat)
				* Math.max(0.0, (1.0 + talentPercent) * (1.0 + gearPercent));

		helper.assertTrue(Math.abs(player.getMaxHealth() - expected) <= EPS,
				"channel 23 or talent health applied more than once");
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void wornChannel25ScalesIncomingHealingOnce(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.assertTrue(wearChannel(player, GearChannelMath.HEALING_RECEIVED),
				"no worn gear exposes channel 25 at fixed seed");
		double raw = GearBonus.value(player, GearChannelMath.HEALING_RECEIVED);
		double base = 10.0;
		double expected = Math.max(0.0, base) * Math.max(0.0, 1.0 + raw);

		helper.assertTrue(
				Math.abs(GearChannelMath.incomingHealing(base, raw) - expected) <= EPS,
				"channel 25 must scale healing once");
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void wornChannel32AddsRollInvulnerabilityOnce(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.assertTrue(wearChannel(player, GearChannelMath.ROLL_INVULNERABILITY),
				"no worn gear exposes channel 32 at fixed seed");
		double raw = GearBonus.value(player, GearChannelMath.ROLL_INVULNERABILITY);
		int base = ServerConfig.current().combat().roll().invulnerableTicks();
		int expected = Math.max(0, base + (int) Math.round(raw * 20.0));

		helper.assertTrue(
				GearChannelMath.rollInvulnerableTicks(base, raw) == expected,
				"channel 32 must add roll invulnerability seconds once");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void rollAndMeleeUseOnlyTheirOwnStaminaTalent(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		WeaponSlots.setCombat(player, true);
		try {
			var state = Profiles.get(player).current();
			state.talents.put("battle_004", 3);
			state.talents.put("survival_019", 1);
			var config = ServerConfig.current().combat();
			double before = CombatResources.stamina(player);
			helper.assertTrue(QuickMelee.attack(player), "swing");
			double after = CombatResources.stamina(player);
			helper.assertTrue(Math.abs(before - after - config.melee().staminaCost() * 0.85) < EPS,
					"melee must use the 15% discount");
			player.setOnGround(true);
			helper.assertTrue(CombatRoll.act(player, false), "roll");
			helper.assertTrue(Math.abs(after - CombatResources.stamina(player)
					- config.resources().rollCost() * 0.95) < EPS, "roll must use only the 5% discount");
		} finally {
			WeaponSlots.setCombat(player, false);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void typedDefenseAndBackpackGainsFollowTheCurrentEquipment(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		var profile = Profiles.get(player);
		var state = profile.current();
		double melee = G2Armor.shieldEfficiency(player, DamageKind.MELEE);
		double ranged = G2Armor.shieldEfficiency(player, DamageKind.RANGED);
		state.talents.put("survival_043", 1);
		helper.assertTrue(G2Armor.shieldEfficiency(player, DamageKind.MELEE) > melee
				&& G2Armor.shieldEfficiency(player, DamageKind.RANGED) == ranged,
				"melee-only defense must never apply to projectiles");
		state.talents.put("survival_020", 3);
		helper.assertTrue(Math.abs(G2Armor.backstabMultiplier(player) - 0.85) < EPS, "back-hit mitigation");
		state.talents.put("support_036", 3);
		state.talents.put("survival_122", 1);
		helper.assertTrue(dev.g2xmc.player.BackpackStorage.capacity(player) == 5,
				"only unconditional slots apply without a bag");
		helper.assertTrue(GearSlots.replace(player, GearSlots.BACK, GearFactory.create(422, SEED)), "equip bag");
		int equipped = dev.g2xmc.player.BackpackStorage.capacity(player);
		helper.assertTrue(equipped == Math.min(54, (int) GearBonus.value(player, 49) + 14),
				"worn bag must unlock nine conditional slots");
		helper.assertTrue(GearSlots.replace(player, GearSlots.BACK, ItemStack.EMPTY)
				&& dev.g2xmc.player.BackpackStorage.capacity(player) == 5, "remove the conditional gain");
		helper.assertTrue(GearSlots.replace(player, GearSlots.GENERATOR, GearFactory.create(296, SEED)), "generator");
		double noBag = CombatResources.shieldCapacity(player);
		state.talents.put("survival_091", 1);
		helper.assertTrue(noBag > 0 && CombatResources.shieldCapacity(player) == noBag, "no shield bonus without bag");
		helper.assertTrue(GearSlots.replace(player, GearSlots.BACK, GearFactory.create(422, SEED)), "reequip bag");
		double withTalent = CombatResources.shieldCapacity(player);
		helper.assertTrue(dev.g2xmc.player.BackpackStorage.capacity(player) == equipped - 2, "cost two bag slots");
		state.talents.remove("survival_091");
		helper.assertTrue(withTalent > CombatResources.shieldCapacity(player), "bag talent must raise shield capacity");
		GearSlots.replace(player, GearSlots.BACK, ItemStack.EMPTY);
		profile.active = "mmj";
		helper.assertTrue(dev.g2xmc.player.BackpackStorage.capacity(player) == 0
				&& G2Armor.backstabMultiplier(player) == 1, "switching characters must drop the old bonuses");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void rangedTalentsDoNotChangeUnrelatedActions(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		var state = Profiles.get(player).current();
		state.talents.put("special_085", 1);
		state.talents.put("support_012", 3);
		state.talents.put("support_082", 3);
		state.talents.put("support_046", 3);
		helper.assertTrue(AttachmentEffects.NONE.magazineCapacity(player, 10) == 11
				&& AttachmentEffects.reserveCapacity(player, 200) == 219,
				"magazine and reserve get distinct signed bonuses");
		helper.assertTrue(Math.abs(AttachmentEffects.NONE.fireRateWithGear(player) - 1.09) < EPS,
				"positive firing speed is a higher rate");
		helper.assertTrue(Math.abs(WeaponActions.ammoDamage(player, AmmoKind.HP) - 1.325) < EPS
				&& Math.abs(WeaponActions.ammoDamage(player, AmmoKind.FIRE) - 0.9) < EPS,
				"scale only the beneficial damage increment");
		state.talents.put("survival_031", 3);
		state.talents.put("survival_093", 1);
		state.talents.put("survival_021", 2);
		player.setShiftKeyDown(true);
		helper.assertTrue(Math.abs(dev.g2xmc.equipment.GearAwareness.noiseMultiplier(player,
				dev.g2xmc.noise.NoiseKind.FIRE, 0.5) - 0.38) < EPS, "suppressor after signed reductions");
		helper.assertTrue(Math.abs(dev.g2xmc.equipment.GearAwareness.noiseMultiplier(player,
				dev.g2xmc.noise.NoiseKind.MOVE, 1.0) - 0.91) < EPS, "movement excludes gun noise reduction");
		helper.assertTrue(Math.abs(dev.g2xmc.equipment.GearAwareness.visionFactor(player) - 0.8) < EPS,
				"concealment reduces visual range");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void aimingSpeedEndsWhenWeaponChangesOrCombatEnds(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).current().talents.put("battle_076", 1);
		WeaponSlots.setCombat(player, true);
		player.setInvulnerable(true);
		var speed = net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED;
		double base = player.getAttributeValue(speed);
		try {
			helper.assertTrue(AimState.setAiming(player, 0, true)
					&& Math.abs(player.getAttributeValue(speed) - base * 1.3) < EPS, "aim speed");
			WeaponSwap.equip(player, 1);
			helper.assertTrue(Math.abs(player.getAttributeValue(speed) - base) < EPS, "swap must end aim speed");
			helper.assertTrue(AimState.setAiming(player, 1, true), "aim again");
		} finally {
			WeaponSlots.setCombat(player, false);
		}
		helper.assertTrue(Math.abs(player.getAttributeValue(speed) - base) < EPS, "exit must end aim speed");
		helper.assertTrue(player.isInvulnerable(), "normal combat exit must preserve external invulnerability");
		player.setInvulnerable(false);
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void plateTalentsRequireWornArmorAndRespectWear(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		var state = Profiles.get(player).current();
		var chest = net.minecraft.world.entity.EquipmentSlot.CHEST;
		player.setItemSlot(chest, GearFactory.create(302, SEED));
		double full = ArmorPlates.maximum(player);
		helper.assertTrue(full > 0 && ArmorPlates.consume(player, full / 2) > 0, "wear a real plate");
		state.talents.put("special_062", 1);
		state.talents.put("special_073", 1);
		ArmorPlates.clamp(player);
		helper.assertTrue(Math.abs(ArmorPlates.maximum(player) - full * 0.8) < EPS
				&& Math.abs(ArmorPlates.remaining(player) - full * 0.4) < EPS, "keep half wear on resize");
		helper.assertTrue(Math.abs(TalentModifiers.equippedValue(player, state, StatChannel.MAX_HEALTH_PERCENT) + 0.12) < EPS
				&& Math.abs(TalentModifiers.equippedValue(player, state, StatChannel.STAMINA_COST_PERCENT) + 0.15) < EPS,
				"apply both trade-offs");
		player.setItemSlot(chest, new ItemStack(net.minecraft.world.item.Items.IRON_CHESTPLATE));
		helper.assertTrue(TalentModifiers.equippedValue(player, state, StatChannel.MAX_HEALTH_PERCENT) == 0
				&& TalentModifiers.equippedValue(player, state, StatChannel.STAMINA_COST_PERCENT) == 0,
				"vanilla chestplate must not activate either talent");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void bulletMaterialPenaltyAppliesToRealScrapOnly(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		var state = Profiles.get(player).current();
		state.talents.put("support_060", 3);
		state.talents.put("support_083", 3);
		var stack = GearFactory.create(302, SEED);
		helper.assertTrue(DisassemblyMachineBlockEntity.scrapWithGear(player, stack, 100) == 64
				&& DisassemblyMachineBlockEntity.scrapWithGear(player, stack, 1) == 1
				&& DisassemblyMachineBlockEntity.scrapWithGear(player, stack, 0) == 0,
				"add the two penalties once and keep a positive minimum only for recyclables");
		helper.succeed();
	}
}
