package dev.g2xmc.combat;

import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/** Minimal GameTest coverage for character melee profiles and roll passives. */
public final class CharacterMeleeRollGameTest {
	private static final double EPS = 1.0E-6;

	private static ServerPlayer freshPlayer(GameTestHelper helper, String id) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.getInventory().clearContent();
		Profiles.get(player).active = id;
		Profiles.get(player).loadout = WeaponLoadout.empty();
		return player;
	}

	@GameTest(maxTicks = 80)
	public void sixCharactersKeepTheirMeleeTraits(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "aya");
		WeaponSlots.setCombat(player, true);
		try {
			double baseDamage = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
			double baseDelay = player.getCurrentItemAttackStrengthDelay();

			helper.assertTrue(QuickMelee.reach(player) >= 4.0, "aya must have large melee reach");
			helper.assertTrue(QuickMelee.attackDamage(player) < baseDamage, "aya melee must be low damage");
			helper.assertTrue(QuickMelee.knockback(player) >= 0.5, "aya melee must have strong knockback");

			Profiles.get(player).active = "mmj";
			helper.assertTrue(QuickMelee.reach(player) >= 4.0, "mmj melee must be large");
			helper.assertTrue(QuickMelee.attackDamage(player) > QuickMelee.damage(player) - EPS,
					"mmj melee must use at least full weapon damage");
			helper.assertTrue(QuickMelee.knockback(player) == 0.0, "mmj melee has no knockback");

			Profiles.get(player).active = "nue";
			helper.assertTrue(QuickMelee.reach(player) < 3.0, "nue melee must be narrow");
			helper.assertTrue(QuickMelee.attackDamage(player) > QuickMelee.damage(player),
					"nue melee must be high damage");
			helper.assertTrue(QuickMelee.cooldownTicks(player) > baseDelay,
					"nue melee must be slow");
			helper.assertTrue(QuickMelee.knockback(player) == 0.0, "nue melee has no knockback");

			Profiles.get(player).active = "res";
			helper.assertTrue(QuickMelee.reach(player) < 3.0, "res melee must be small");
			helper.assertTrue(QuickMelee.attackDamage(player) < baseDamage, "res melee must be low damage");
			helper.assertTrue(QuickMelee.cooldownTicks(player) < baseDelay, "res melee must be fast");
			double bareKnockback = QuickMelee.knockback(player);
			helper.assertTrue(bareKnockback > 0.0 && bareKnockback < 0.5, "res empty-hand knockback is light");
			helper.assertTrue(WeaponSlots.assign(player, WeaponLoadout.SIDEARM,
					new ItemStack(G2Items.LIGHT_PISTOL)), "res must equip a selectable sidearm");
			WeaponSwap.equip(player, WeaponLoadout.SIDEARM);
			helper.assertTrue(QuickMelee.knockback(player) > bareKnockback,
					"res must gain stronger knockback while holding a gun");

			Profiles.get(player).active = "ten";
			helper.assertTrue(QuickMelee.reach(player) >= 4.0, "ten melee must be long range");
			helper.assertTrue(QuickMelee.cooldownTicks(player) < baseDelay, "ten melee must be fast");
			helper.assertTrue(QuickMelee.knockback(player) > 0.0, "ten melee has slight knockback");

			Profiles.get(player).active = "yuk";
			helper.assertTrue(QuickMelee.reach(player) >= 3.25, "yuk melee must be medium range");
			helper.assertTrue(QuickMelee.cooldownTicks(player) > baseDelay, "yuk melee must be slow");
			helper.assertTrue(QuickMelee.knockback(player) > 0.0, "yuk melee has slight knockback");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void mmjRollGrantsOneFreeMelee(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "mmj");
		WeaponSlots.setCombat(player, true);
		try {
			CombatResources.refillFresh(player);
			helper.assertTrue(CombatRoll.act(player, false), "mmj roll must succeed");
			double afterRoll = CombatResources.stamina(player);
			helper.assertTrue(QuickMelee.attack(player), "mmj free melee must swing");
			helper.assertTrue(Math.abs(CombatResources.stamina(player) - afterRoll) < EPS,
					"mmj roll must make the next melee free");

			QuickMelee.clear(player.getUUID());
			double beforeSecond = CombatResources.stamina(player);
			helper.assertTrue(QuickMelee.attack(player), "the next mmj melee must swing");
			helper.assertTrue(beforeSecond - CombatResources.stamina(player) > EPS,
					"the free melee must be consumed exactly once");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void tenStepSpendsScaledStaminaAndUsesKitInvulnerability(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "ten");
		try {
			var origin = helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2));
			player.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
			player.setYRot(0);
			player.setXRot(0);
			var start = player.position();
			WeaponSlots.setCombat(player, true);
			CombatResources.refillFresh(player);
			player.invulnerableTime = 0;
			double before = CombatResources.stamina(player);
			helper.assertTrue(CombatRoll.act(player, false), "ten step must succeed");
			helper.assertTrue(Math.abs((before - CombatResources.stamina(player))
					- CombatRoll.TEN_STEP_STAMINA_COST * dev.g2xmc.skill.KitTools.tune("staminaScale", 0.1)) < EPS,
					"ten step must cost the adapted 20 stamina");
			helper.assertTrue(player.position().distanceToSqr(start) > 1, "ten must blink forward");
			helper.assertTrue(dev.g2xmc.skill.TenKit.invulnerable(player) && player.invulnerableTime == 0,
					"blink immunity belongs to the kit, not vanilla damage frames");
			helper.assertFalse(CombatRoll.act(player, false), "blink uses the roll cooldown");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void ayaRollAndSlideRefillCurrentGunFromReserve(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "aya");
		WeaponSlots.setCombat(player, true);
		try {
			ItemStack pistol = new ItemStack(G2Items.LIGHT_PISTOL);
			pistol.set(G2Components.MAGAZINE, 1);
			WeaponReserve.set(pistol, 20);
			var profile = Profiles.get(player);
			profile.loadout = profile.loadout.with(WeaponLoadout.MAIN_FIRST, pistol);
			WeaponSwap.equip(player, WeaponLoadout.MAIN_FIRST);
			CombatResources.refillFresh(player);

			helper.assertTrue(CombatRoll.act(player, false), "aya roll must succeed");
			helper.assertTrue(Math.abs(player.getDeltaMovement().horizontalDistance() - dev.g2xmc.skill.AyaKit.rollSpeed(
					player, ServerConfig.current().combat().roll().speed())) < EPS, "aya roll speed");
			ItemStack rolled = profile.loadout.get(WeaponLoadout.MAIN_FIRST);
			int rollGain = rolled.getOrDefault(G2Components.MAGAZINE, 0) - 1;
			helper.assertTrue(rollGain > 0 && rollGain <= 5,
					"aya roll must refill up to 5 rounds from reserve, got " + rollGain);
			helper.assertTrue(WeaponReserve.of(rolled) == 20 - rollGain,
					"aya roll refill must come from reserve");

			CombatRoll.clear(player.getUUID());
			ItemStack reset = rolled.copy();
			reset.set(G2Components.MAGAZINE, 1);
			WeaponReserve.set(reset, 20);
			profile.loadout = profile.loadout.with(WeaponLoadout.MAIN_FIRST, reset);
			player.setSprinting(true);
			helper.assertTrue(CombatRoll.act(player, true), "aya slide must succeed");
			helper.assertTrue(Math.abs(player.getDeltaMovement().horizontalDistance() - dev.g2xmc.skill.AyaKit.rollSpeed(
					player, ServerConfig.current().combat().roll().slideSpeed())) < EPS, "aya slide speed");
			ItemStack slid = profile.loadout.get(WeaponLoadout.MAIN_FIRST);
			int slideGain = slid.getOrDefault(G2Components.MAGAZINE, 0) - 1;
			helper.assertTrue(slideGain > 0 && slideGain <= 5,
					"aya slide must refill up to 5 rounds, got " + slideGain);
		} finally {
			player.setSprinting(false);
			cleanup(player);
		}
		helper.succeed();
	}

	private static void cleanup(ServerPlayer player) {
		QuickMelee.clear(player.getUUID());
		CombatRoll.clear(player.getUUID());
		WeaponSlots.setCombat(player, false);
		CombatResources.clear(player.getUUID());
		dev.g2xmc.skill.MmjKit.clear(player);
		dev.g2xmc.skill.TenKit.clear(player);
		Profiles.set(player, new dev.g2xmc.player.PlayerProfile());
		player.discard();
	}

	@GameTest(maxTicks = 80)
	public void guardBlocksMeleeAndNormalSweepPreservesMotion(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "mmj");
		try {
			WeaponSlots.setCombat(player, true);
			CombatResources.refillFresh(player);
			var left = helper.spawn(net.minecraft.world.entity.EntityTypes.ZOMBIE, 2, 2, 5);
			var right = helper.spawn(net.minecraft.world.entity.EntityTypes.ZOMBIE, 4, 2, 5);
			player.setPos(left.getX() + 1, left.getY(), left.getZ() - 3);
			player.setYRot(0);
			player.setXRot(0);
			var motion = left.getDeltaMovement();
			helper.assertTrue(dev.g2xmc.skill.MmjKit.cast(player, false), "guard must start");
			double before = CombatResources.stamina(player);
			helper.assertFalse(QuickMelee.attack(player), "guard forbids swinging");
			helper.assertTrue(CombatResources.stamina(player) == before, "guard refusal costs nothing");
			dev.g2xmc.skill.MmjKit.clear(player);
			helper.assertTrue(QuickMelee.attack(player), "normal sweep must succeed");
			helper.assertTrue(left.getHealth() < left.getMaxHealth() && right.getHealth() < right.getMaxHealth(),
					"both targets in the cone must take damage");
			helper.assertTrue(left.getDeltaMovement().equals(motion), "Momiji must not push the target");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}
}
