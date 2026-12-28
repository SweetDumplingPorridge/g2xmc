package dev.g2xmc.combat;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.Vec3;
import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

/** Minimal GameTest coverage for character melee profiles and roll passives. */
public final class CharacterMeleeRollGameTest {
	private static final double EPS = 1.0E-6;

	private static ServerPlayer freshPlayer(GameTestHelper helper, String id) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.setOnGround(true);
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
					GunState.create("light_pistol")), "res must equip a selectable sidearm");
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
			GunState pistol = GunState.create("light_pistol");
			pistol.setMagazine(1);
			WeaponReserve.set(pistol, 20);
			var profile = Profiles.get(player);
			profile.loadout = profile.loadout.with(WeaponLoadout.MAIN_FIRST, pistol);
			WeaponSwap.equip(player, WeaponLoadout.MAIN_FIRST);
			CombatResources.refillFresh(player);

			helper.assertTrue(CombatRoll.act(player, false), "aya roll must succeed");
			helper.assertTrue(Math.abs(player.getDeltaMovement().horizontalDistance()
					- ServerConfig.current().combat().roll().speed()) < EPS,
					"aya roll uses the shared roll speed");
			GunState rolled = profile.loadout.get(WeaponLoadout.MAIN_FIRST);
			int rollGain = rolled.magazine() - 1;
			helper.assertTrue(rollGain > 0 && rollGain <= 5,
					"aya roll must refill up to 5 rounds from reserve, got " + rollGain);
			helper.assertTrue(WeaponReserve.of(rolled) == 20 - rollGain,
					"roll refill must come from reserve");

			CombatRoll.clear(player.getUUID());
			GunState reset = rolled.copy();
			reset.setMagazine(1);
			WeaponReserve.set(reset, 20);
			profile.loadout = profile.loadout.with(WeaponLoadout.MAIN_FIRST, reset);
			player.setSprinting(true);
			helper.assertTrue(CombatRoll.act(player, true), "aya slide must succeed");
			helper.assertTrue(Math.abs(player.getDeltaMovement().horizontalDistance()
					- ServerConfig.current().combat().roll().slideSpeed()) < EPS,
					"aya slide uses the shared slide speed");
			helper.assertTrue(SlideMotion.actionTicks(player, true)
					> ServerConfig.current().combat().roll().slideTicks(),
					"aya slide must last longer than the base slide");
			GunState slid = profile.loadout.get(WeaponLoadout.MAIN_FIRST);
			int slideGain = slid.magazine() - 1;
			helper.assertTrue(slideGain > 0 && slideGain <= 5,
					"aya slide must refill up to 5 rounds, got " + slideGain);
		} finally {
			player.setSprinting(false);
			cleanup(player);
		}
		helper.succeed();
	}

	private static ServerPlayer arenaPlayer(GameTestHelper helper, String id, Block floor) {
		ServerPlayer player = freshPlayer(helper, id);
		for (int x = 1; x <= 4; x++) {
			for (int z = 1; z <= 4; z++) {
				helper.setBlock(x, 1, z, floor);
				for (int y = 2; y <= 4; y++) {
					helper.setBlock(x, y, z, Blocks.AIR);
				}
			}
		}
		BlockPos corner = helper.absolutePos(new BlockPos(2, 2, 2));
		player.setPos(corner.getX() + 0.5, corner.getY(), corner.getZ() + 0.5);
		player.setYRot(0.0f);
		player.setYHeadRot(0.0f);
		player.setXRot(0.0f);
		player.setOnGround(true);
		player.setDeltaMovement(Vec3.ZERO);
		return player;
	}

	private static void faceForward(boolean sprint) {
		// no-op placeholder to keep call sites readable
	}

	@GameTest(maxTicks = 60)
	public void rollProtectionFollowsWorldTickNotVanillaCounter(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "mmj");
		WeaponSlots.setCombat(player, true);
		ServerLevelData data = (ServerLevelData) player.level().getLevelData();
		long saved = data.getGameTime();
		try {
			CombatResources.refillFresh(player);
			player.setYRot(0.0f);
			player.setXRot(0.0f);
			player.invulnerableTime = 0;
			helper.assertTrue(CombatRoll.act(player, false), "roll must start");
			helper.assertTrue(player.invulnerableTime == 0,
					"roll must not write the vanilla hurt counter");
			helper.assertTrue(CombatRoll.isProtected(player), "first tick must be protected");
			int ticks = ServerConfig.current().combat().roll().invulnerableTicks();
			data.setGameTime(saved + ticks - 1);
			helper.assertTrue(CombatRoll.isProtected(player), "last tick must stay protected");
			data.setGameTime(saved + ticks);
			helper.assertFalse(CombatRoll.isProtected(player), "first expired tick must end protection");
		} finally {
			data.setGameTime(saved);
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void rollDirectionUsesLastMovementInput(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "mmj");
		WeaponSlots.setCombat(player, true);
		try {
			CombatResources.refillFresh(player);
			player.setYRot(0.0f);
			player.setXRot(0.0f);
			player.setLastClientInput(new Input(true, false, false, true, false, false, false));
			helper.assertTrue(CombatRoll.act(player, false), "roll must start");
			Vec3 motion = player.getDeltaMovement();
			double speed = Math.hypot(motion.x, motion.z);
			double expected = 1.0 / Math.sqrt(2.0);
			helper.assertTrue(speed > 0.0, "roll must move");
			helper.assertTrue(Math.abs(motion.x / speed + expected) < 1e-6
					&& Math.abs(motion.z / speed - expected) < 1e-6,
					"forward+right must roll diagonally, got " + motion);
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void airborneRollAndSlideAreRefused(GameTestHelper helper) {
		ServerPlayer player = freshPlayer(helper, "mmj");
		WeaponSlots.setCombat(player, true);
		try {
			CombatResources.refillFresh(player);
			BlockPos corner = helper.absolutePos(new BlockPos(2, 2, 2));
			player.setPos(corner.getX() + 0.5, corner.getY() + 4.0, corner.getZ() + 0.5);
			player.setOnGround(false);
			player.setDeltaMovement(Vec3.ZERO);
			double before = CombatResources.stamina(player);
			helper.assertFalse(CombatRoll.act(player, false), "air roll must be refused");
			player.setSprinting(true);
			helper.assertFalse(CombatRoll.act(player, true), "air slide must be refused");
			helper.assertTrue(Math.abs(CombatResources.stamina(player) - before) < EPS,
					"refused action must not spend stamina");
		} finally {
			player.setSprinting(false);
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void slideOnIceIsSpeedCapped(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, "mmj", Blocks.ICE);
		WeaponSlots.setCombat(player, true);
		try {
			CombatResources.refillFresh(player);
			player.setSprinting(true);
			player.setLastClientInput(new Input(true, false, false, false, false, false, false));
			helper.assertTrue(CombatRoll.act(player, true), "grounded slide must start");
			double cap = ServerConfig.current().combat().roll().slideSpeed();
			Vec3 motion = player.getDeltaMovement();
			double speed = Math.hypot(motion.x, motion.z);
			player.setDeltaMovement(motion.x / speed * cap * 2.0, motion.y,
					motion.z / speed * cap * 2.0);
			CombatRoll.tick(player);
			double after = Math.hypot(player.getDeltaMovement().x, player.getDeltaMovement().z);
			helper.assertTrue(after <= cap + 1e-6, "ice must not exceed slide speed, was " + after);
			helper.assertTrue(SlideState.sliding(player), "slide should still be active");
			helper.assertTrue(player.getPose() == Pose.SWIMMING, "slide must use the low pose");
			helper.assertTrue(player.getBoundingBox().getYsize() < 1.0,
					"low pose must shrink the real hitbox");
		} finally {
			player.setSprinting(false);
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void slideStopsAtWallWithoutResettingCooldown(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, "mmj", Blocks.STONE);
		WeaponSlots.setCombat(player, true);
		try {
			helper.setBlock(2, 2, 3, Blocks.STONE);
			CombatResources.refillFresh(player);
			player.setSprinting(true);
			player.setLastClientInput(new Input(true, false, false, false, false, false, false));
			helper.assertTrue(CombatRoll.act(player, true), "slide must start");
			helper.assertTrue(CombatRoll.remaining(player.getUUID(), player.level().getGameTime()) > 0,
					"cooldown must be running");
			CombatRoll.tick(player);
			helper.assertFalse(SlideState.sliding(player), "wall must stop the slide");
			helper.assertTrue(Math.hypot(player.getDeltaMovement().x, player.getDeltaMovement().z) < 1e-9,
					"wall must stop horizontal movement");
			helper.assertTrue(CombatRoll.remaining(player.getUUID(), player.level().getGameTime()) > 0,
					"wall must not reset the cooldown");
		} finally {
			player.setSprinting(false);
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void lowCeilingKeepsSlideProneUntilHeadroom(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, "mmj", Blocks.STONE);
		WeaponSlots.setCombat(player, true);
		try {
			helper.setBlock(2, 3, 2, Blocks.STONE);
			helper.setBlock(2, 2, 3, Blocks.STONE);
			CombatResources.refillFresh(player);
			player.setSprinting(true);
			player.setLastClientInput(new Input(true, false, false, false, false, false, false));
			helper.assertTrue(CombatRoll.act(player, true), "slide must start under the low gap");
			helper.assertTrue(player.getPose() == Pose.SWIMMING, "slide must use the low pose");
			helper.assertTrue(player.getEyeHeight() < 1.0, "slide must lower the eye height");
			CombatRoll.tick(player);
			helper.assertTrue(SlideState.prone(player), "low ceiling must keep the body prone");
			helper.assertTrue(player.getPose() == Pose.SWIMMING, "prone must keep the low hitbox");
			helper.setBlock(2, 3, 2, Blocks.AIR);
			CombatRoll.tick(player);
			helper.assertFalse(SlideState.prone(player), "headroom must release the prone pose");
			helper.assertTrue(player.getPose() == Pose.STANDING, "standing pose must return");
			helper.assertTrue(player.getBoundingBox().getYsize() > 1.5, "standing hitbox must return");
		} finally {
			player.setSprinting(false);
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void clearingActionRestoresPoseAndProtection(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, "mmj", Blocks.STONE);
		WeaponSlots.setCombat(player, true);
		try {
			CombatResources.refillFresh(player);
			player.setSprinting(true);
			player.setLastClientInput(new Input(true, false, false, false, false, false, false));
			helper.assertTrue(CombatRoll.act(player, true), "slide must start");
			helper.assertTrue(player.getPose() == Pose.SWIMMING, "slide must lower the pose");
			helper.assertTrue(CombatRoll.isProtected(player), "slide begins protected");
			CombatRoll.clear(player.getUUID());
			helper.assertFalse(CombatRoll.isProtected(player), "clear must drop protection");
			helper.assertTrue(player.getPose() == Pose.STANDING, "clear must restore the pose");
			helper.assertTrue(player.getBoundingBox().getYsize() > 1.5,
					"clear must restore the standing hitbox");
		} finally {
			player.setSprinting(false);
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void rollCarriesMomentumOverAnEdgeWithoutExtendingImmunity(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, "nue", Blocks.STONE);
		try {
			WeaponSlots.setCombat(player, true);
			CombatResources.refillFresh(player);
			helper.assertTrue(CombatRoll.act(player, false), "ground roll starts");
			var velocity = player.getDeltaMovement();
			var protection = CombatRoll.protectionRemaining(player);
			player.setOnGround(false);
			player.setPos(player.getX(), player.getY() + 3, player.getZ());
			player.setDeltaMovement(velocity.x, -0.3, velocity.z);
			CombatRoll.tick(player);
			helper.assertTrue(player.getDeltaMovement().z > 0.01 && player.getDeltaMovement().y == -0.3,
					"going over a ledge must carry forward momentum and preserve gravity");
			helper.assertTrue(CombatRoll.protectionRemaining(player) <= protection, "no extra immunity");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void mmjAutomaticRollStrikeOnlyHitsHostileMobs(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, "mmj", Blocks.STONE);
		try {
			WeaponSlots.setCombat(player, true);
			CombatResources.refillFresh(player);
			var zombie = helper.spawn(EntityTypes.ZOMBIE, 2, 2, 5);
			var safe = java.util.List.of(helper.spawn(EntityTypes.PIGLIN, 1, 2, 3),
					helper.spawn(EntityTypes.ZOMBIFIED_PIGLIN, 2, 2, 3),
					helper.spawn(EntityTypes.ENDERMAN, 3, 2, 3),
					helper.spawn(EntityTypes.COW, 1, 2, 4),
					helper.spawn(EntityTypes.SPIDER, 3, 2, 4));
			for (var mob : safe) mob.setHealth(mob.getMaxHealth());
			helper.assertTrue(CombatRoll.act(player, false), "Momiji roll starts");
			double stamina = CombatResources.stamina(player);
			CombatRoll.tick(player);
			helper.assertTrue(zombie.getHealth() < zombie.getMaxHealth(), "roll must automatically hit the zombie");
			float hit = zombie.getHealth();
			zombie.invulnerableTime = 0;
			CombatRoll.tick(player);
			helper.assertTrue(hit == zombie.getHealth() && CombatResources.stamina(player) == stamina,
					"exactly one strike at no additional stamina cost");
			for (var mob : safe) helper.assertTrue(mob.getHealth() == mob.getMaxHealth(),
					"automatic sweep must leave alone " + mob.getType());
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 50)
	public void yuukaThornsStayOnGroundAndRejectAlliesAndWalls(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, "yuk", Blocks.STONE);
		ServerPlayer friend = freshPlayer(helper, "aya");
		try {
			WeaponSlots.setCombat(player, true);
			CombatResources.refillFresh(player);
			Vec3 origin = player.position();
			friend.setPos(origin.add(0, 0, 1.5));
			var cow = helper.spawn(EntityTypes.COW, 3, 2, 4);
			var mob = helper.spawn(EntityTypes.ZOMBIE, 2, 2, 5);
			var late = helper.spawn(EntityTypes.ZOMBIE, 2, 2, 1);
			float hp = player.getHealth(), ally = friend.getHealth();
			helper.assertTrue(QuickMelee.attack(player), "F plants a thicket");
			helper.assertTrue(mob.getHealth() == mob.getMaxHealth(), "no thorns before the casting gesture");
			QuickMelee.tick(player, player.level().getGameTime() + 10);
			helper.assertTrue(mob.getHealth() < mob.getMaxHealth() && mob.getDeltaMovement().z > 0,
					"thorns hurt and push away on contact");
			float after = mob.getHealth();
			mob.invulnerableTime = 0;
			dev.g2xmc.skill.YukKit.plant(player, origin.add(0, .02, 2));
			helper.assertTrue(mob.getHealth() == after, "overlapping thickets share the same contact cooldown");
			helper.assertTrue(friend.getHealth() == ally && cow.getHealth() == cow.getMaxHealth(),
					"players and non-hostiles are never melee targets");
			player.setPos(origin.add(0, 0, 2));
			late.setPos(origin.add(0, 0, 2.4));
			dev.g2xmc.skill.YukKit.tick(player);
			helper.assertTrue(late.getHealth() < late.getMaxHealth(), "a late entry contacts the original patch");
			helper.assertTrue(player.getHealth() == hp, "caster can stand inside their own vines");
			var blocked = helper.spawn(EntityTypes.ZOMBIE, 2, 2, 5);
			helper.setBlock(2, 2, 4, Blocks.STONE);
			helper.setBlock(2, 3, 4, Blocks.STONE);
			dev.g2xmc.skill.YukKit.tick(player);
			helper.assertTrue(blocked.getHealth() == blocked.getMaxHealth(), "solid block shields the other side");
			dev.g2xmc.skill.YukKit.clear(player);
			helper.setBlock(2, 2, 4, Blocks.AIR);
			helper.setBlock(2, 3, 4, Blocks.AIR);
			dev.g2xmc.skill.YukKit.tick(player);
			helper.assertTrue(blocked.getHealth() == blocked.getMaxHealth(), "clearing the kit removes the field");
		} finally {
			dev.g2xmc.skill.YukKit.clear(player);
			cleanup(friend);
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 140)
	public void yuukaThornsExpireEvenIfTheOwnerStaysInBattle(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, "yuk", Blocks.STONE);
		WeaponSlots.setCombat(player, true);
		CombatResources.refillFresh(player);
		helper.assertTrue(QuickMelee.attack(player), "planting does not require an immediate victim");
		QuickMelee.tick(player, player.level().getGameTime() + 10);
		helper.runAfterDelay(101, () -> {
			try {
				var zombie = helper.spawn(EntityTypes.ZOMBIE, 2, 2, 4);
				dev.g2xmc.skill.YukKit.tick(player);
				helper.assertTrue(zombie.getHealth() == zombie.getMaxHealth(), "expired patches never hit new arrivals");
			} finally {
				dev.g2xmc.skill.YukKit.clear(player);
				cleanup(player);
			}
			helper.succeed();
		});
	}

	@GameTest
	public void heightAloneCannotCritOnManualOrRollSweeps(GameTestHelper h) {
		var p = freshPlayer(h, "mmj");
		try {
			WeaponSlots.setCombat(p, true);
			CombatResources.refillFresh(p);
			for (boolean automatic : new boolean[]{false, true}) {
				for (boolean baby : new boolean[]{false, true}) {
					var enemy = h.spawn(EntityTypes.ZOMBIE, 3, 2, 5);
					enemy.setNoAi(true);
					enemy.setBaby(baby);
					enemy.getAttribute(Attributes.ARMOR).setBaseValue(0);
					enemy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
					enemy.setHealth(100);
					enemy.yBodyRot = 180;
					p.setPos(enemy.getX(), enemy.getY(), enemy.getZ()-2);
					p.setYRot(0);
					p.setXRot(0);
					QuickMelee.clear(p.getUUID());
					if (!automatic) h.assertTrue(QuickMelee.attack(p), "swing requested");
					p.getRandom().setSeed(13);
					if (automatic) QuickMelee.rollStrike(p);
					else QuickMelee.tick(p, p.level().getGameTime()+10);
					h.assertTrue(Math.abs(100 - enemy.getHealth() - QuickMelee.attackDamage(p)) < .01,
							"standing sweep baby=" + baby + " roll=" + automatic + " loss=" + (100-enemy.getHealth()));
					enemy.discard();
				}
			}
		} finally {
			cleanup(p);
		}
		h.succeed();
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

	@GameTest(maxTicks = 60)
	public void windupSamplesAtImpactAndGuardCancelsPendingHit(GameTestHelper helper) {
		var player = arenaPlayer(helper, "mmj", Blocks.STONE);
		try {
			WeaponSlots.setCombat(player, true);
			CombatResources.refillFresh(player);
			var enemy = helper.spawn(EntityTypes.ZOMBIE, 2, 2, 4);
			float hp = enemy.getHealth();
			Vec3 front = enemy.position();
			long now = player.level().getGameTime();
			helper.assertTrue(QuickMelee.attack(player), "windup");
			enemy.setPos(player.position().add(0, 0, -2));
			QuickMelee.tick(player, now + 10);
			helper.assertTrue(enemy.getHealth() == hp, "enemy walked out of cone during windup");
			QuickMelee.clear(player.getUUID());
			enemy.setPos(front);
			helper.assertTrue(QuickMelee.attack(player), "windup before guard");
			helper.assertTrue(dev.g2xmc.skill.MmjKit.cast(player, false), "guard before impact");
			QuickMelee.tick(player, now + 1);
			dev.g2xmc.skill.MmjKit.clear(player);
			QuickMelee.tick(player, now + 10);
			helper.assertTrue(enemy.getHealth() == hp, "no deferred hit after guard ends");
		} finally {
			cleanup(player);
		}
		helper.succeed();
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
			QuickMelee.tick(player, player.level().getGameTime() + 1);
			helper.assertTrue(left.getHealth() == left.getMaxHealth() && right.getHealth() == right.getMaxHealth(),
					"the sword must wind up first");
			QuickMelee.tick(player, player.level().getGameTime() + 10);
			helper.assertTrue(left.getHealth() < left.getMaxHealth() && right.getHealth() < right.getMaxHealth(),
					"both targets in the cone must take damage");
			helper.assertTrue(left.getDeltaMovement().equals(motion), "Momiji must not push the target");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}
}
