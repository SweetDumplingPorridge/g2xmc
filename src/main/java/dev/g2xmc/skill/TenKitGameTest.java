package dev.g2xmc.skill;

import dev.g2xmc.character.Characters;
import dev.g2xmc.combat.CombatResources;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.Downed;
import dev.g2xmc.combat.G2Armor;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.combat.WeaponSwap;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Server-authoritative tests for 比那名居天子 (ten). */
public final class TenKitGameTest {
	private static final double EPS = 1.0E-6;
	private static final float DAMAGE_EPS = 0.05F;
	private static final String REVOLVER = "revolve";

	private static ServerPlayer ten(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		profile.active = "ten";
		profile.current().stats.put("str", 10);
		profile.current().stats.put("int", 10);
		profile.current().stats.put("vit", 300);
		player.setGameMode(GameType.SURVIVAL);
		player.getAbilities().invulnerable = false;
		player.setInvulnerable(false);
		player.invulnerableTime = 0;
		CombatState.set(player.getUUID(), true);
		return player;
	}

	private static Vec3 place(GameTestHelper helper, ServerPlayer player, int x, int y, int z) {
		BlockPos pos = helper.absolutePos(new BlockPos(x, y, z));
		Vec3 at = new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
		player.setGameMode(GameType.SURVIVAL);
		player.getAbilities().invulnerable = false;
		player.setInvulnerable(false);
		player.invulnerableTime = 0;
		new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket().handle(player.connection);
		player.teleportTo(at.x, at.y, at.z);
		player.setYRot(0.0f);
		player.setXRot(0.0f);
		return at;
	}

	private static LivingEntity cow(GameTestHelper helper, int x, int y, int z, double maxHealth) {
		LivingEntity cow = helper.spawn(EntityTypes.COW, x, y, z);
		cow.setNoGravity(true);
		cow.setDeltaMovement(Vec3.ZERO);
		cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1.0);
		cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(maxHealth);
		cow.setHealth((float) maxHealth);
		cow.setInvulnerable(false);
		cow.invulnerableTime = 0;
		return cow;
	}

	private static void setRank(GameTestHelper helper, ServerPlayer player, int rank) {
		PlayerProfile profile = Profiles.get(player);
		boolean any = false;
		for (String skillId : Characters.of("ten").skills()) {
			profile.current().skills.put(skillId, rank);
			any = true;
		}
		helper.assertTrue(any, "ten must expose action ids so KitTools.rank has a skill level to read");
	}

	private static void equipRevolver(ServerPlayer player, int magazine) {
		GunState gun = GunState.create(REVOLVER, GunState.Origin.EXCLUSIVE);
		gun.setMagazine(magazine);
		PlayerProfile profile = Profiles.get(player);
		profile.loadout = profile.loadout.with(WeaponLoadout.SIDEARM, gun);
	}

	private static int revolverMagazine(ServerPlayer player) {
		return Profiles.get(player).loadout.get(WeaponLoadout.SIDEARM).magazine();
	}

	private static int revolverCapacity() {
		return GameplayData.weapon(REVOLVER).mc().magazine();
	}

	private static void cleanup(ServerPlayer player) {
		if (player == null) {
			return;
		}
		TenKit.clear(player);
		Downed.clear(player.getUUID());
		Downed.unrestrict(player);
		CombatState.clear(player.getUUID());
		CombatResources.clear(player.getUUID());
		G2Armor.clear(player.getUUID());
		WeaponSwap.clear(player.getUUID());
		Profiles.set(player, new PlayerProfile());
		player.discard();
	}

	private static void runAt(GameTestHelper helper, ServerPlayer player, long targetTick, Runnable action) {
		long delay = Math.max(1L, targetTick - KitTools.now(player));
		helper.runAfterDelay((int) Math.min(Integer.MAX_VALUE, delay), action);
	}

	@GameTest(maxTicks = 80)
	public void activeQHitsWithinRadiusTriplesFinalSegmentAndKeepsOwnInvulnerability(GameTestHelper helper) {
		ServerPlayer player = ten(helper);
		boolean scheduled = false;
		try {
			place(helper, player, 4, 2, 1);
			LivingEntity cow = cow(helper, 4, 2, 3, 100_000.0);
			double raw = 150.0 + 1.5 * (KitTools.stat(player, "str") + KitTools.stat(player, "int"));
			float perSegment = KitTools.damage(player, raw, false);
			float finalSegment = KitTools.damage(player, raw * 3.0, false);
			helper.assertTrue(perSegment > 0.0F, "Q segment damage must be positive");
			long start = KitTools.now(player);
			float before = cow.getHealth();
			helper.assertTrue(TenKit.cast(player, false), "ten Q cast must execute");
			float afterFirst = cow.getHealth();
			helper.assertTrue(Math.abs((before - afterFirst) - perSegment) < DAMAGE_EPS,
					"first Q segment must deal " + perSegment + ", dealt " + (before - afterFirst));
			helper.assertTrue(TenKit.invulnerable(player), "Q must be invulnerable during its segments");
			helper.assertFalse(player.isInvulnerable(),
					"TenKit must not write vanilla invulnerability");
			helper.assertTrue(TenKit.openSky(player), "Q opens with the spinning stage");
			runAt(helper, player, start + 2L, () -> {
				TenKit.tick(player);
				helper.assertTrue(TenKit.openSky(player) && cow.getHealth() == afterFirst,
						"a sweep may not hit twice before its four-tick interval");
			});
			float[] beforeFinal = { afterFirst };
			for (int n = 1; n <= 10; n++) {
				int count = n + 1;
				runAt(helper, player, start + n * 4L + 1, () -> {
					TenKit.tick(player);
					if (count == 11) beforeFinal[0] = cow.getHealth();
					helper.assertTrue(Math.abs(before - cow.getHealth() - count * perSegment) < .01f,
							"every regular pulse must land, expected " + count + " got " + (before - cow.getHealth()));
					helper.assertTrue(TenKit.invulnerable(player) && TenKit.openSky(player),
							"Q must remain invulnerable until the final segment");
				});
			}
			runAt(helper, player, start + 45L, () -> {
				try {
					TenKit.tick(player);
					helper.assertTrue(Math.abs(before - cow.getHealth() - 11 * perSegment - finalSegment) < .01f,
							"Q must land eleven regular pulses and a triple finisher");
					helper.assertTrue(Math.abs(beforeFinal[0] - cow.getHealth() - finalSegment) < DAMAGE_EPS,
							"final Q segment must triple");
					helper.assertFalse(TenKit.invulnerable(player), "Q immunity must end after the final hit");
				} finally {
					cleanup(player);
				}
				helper.succeed();
			});
			scheduled = true;
		} finally {
			if (!scheduled) {
				cleanup(player);
			}
		}
	}

	@GameTest(maxTicks = 450)
	public void ultimateBaseBuffsGatesAndExpires(GameTestHelper helper) {
		ServerPlayer player = ten(helper);
		boolean scheduled = false;
		try {
			setRank(helper, player, 1);
			place(helper, player, 4, 2, 1);
			equipRevolver(player, revolverCapacity());
			WeaponSwap.equip(player, WeaponLoadout.SIDEARM);
			AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
			AttributeInstance attack = player.getAttribute(Attributes.ATTACK_DAMAGE);
			dev.g2xmc.player.StatRecompute.force(player);
			double speedRatioBefore = speed.getValue() / speed.getBaseValue();
			double attackRatioBefore = attack.getValue() / attack.getBaseValue();
			long start = KitTools.now(player);

			helper.assertTrue(TenKit.cast(player, true), "ten G cast must execute");
			helper.assertTrue(TenKit.ultimateActive(player), "G must be active after cast");
			helper.assertTrue(TenKit.unlimited(player),
					"G must make the active sidearm revolver magazine unlimited");
			helper.assertTrue(TenKit.ignoresPain(player), "G must suppress pain accrual");
			helper.assertTrue(TenKit.keepsStaminaFull(player), "G must keep stamina full");
			helper.assertTrue(TenKit.blocksAim(player), "Ten must block shoulder aim");
			helper.assertTrue(TenKit.blocksReload(player, WeaponLoadout.SIDEARM),
					"sidearm revolver active reload must be blocked");
			helper.assertFalse(TenKit.blocksReload(player, 0),
					"main weapon slot reload must not be blocked");
			helper.assertTrue(TenKit.intro(player) && TenKit.invulnerable(player),
					"G must protect its opening animation");
			runAt(helper, player, start + TenKit.introTicks(), () -> {
				helper.assertFalse(TenKit.intro(player) || TenKit.invulnerable(player),
						"G must not grant invulnerability during the sustained buff");
				helper.assertTrue(TenKit.ultimateActive(player) && TenKit.unlimited(player),
						"ending the introduction must not end the revolver buff");
			});
			helper.assertTrue(speed.getValue() / speed.getBaseValue() - speedRatioBefore > 0.39,
					"G must add +40% movement speed");
			helper.assertTrue(attack.getValue() / attack.getBaseValue() - attackRatioBefore > 0.99,
					"G must add +100% melee damage");

			runAt(helper, player, start + 401L, () -> {
				try {
					TenKit.tick(player);
					helper.assertFalse(TenKit.ultimateActive(player), "G must expire after 20 seconds");
					helper.assertFalse(TenKit.unlimited(player), "expired G must not keep ammo free");
					helper.assertFalse(TenKit.ignoresPain(player), "expired G must not suppress pain");
					helper.assertFalse(TenKit.keepsStaminaFull(player),
							"expired G must not keep stamina full");
					helper.assertTrue(Math.abs(speed.getValue() / speed.getBaseValue() - speedRatioBefore) < EPS,
							"G movement speed modifier must be removed");
					helper.assertTrue(Math.abs(attack.getValue() / attack.getBaseValue() - attackRatioBefore) < EPS,
							"G melee damage modifier must be removed");
					helper.assertFalse(player.isInvulnerable(),
							"TenKit must never write vanilla invulnerability");
				} finally {
					cleanup(player);
				}
				helper.succeed();
			});
			scheduled = true;
		} finally {
			if (!scheduled) {
				cleanup(player);
			}
		}
	}

	@GameTest(maxTicks = 40)
	public void ultimateRankTwoExtendsDurationAndHealsOnBulletHit(GameTestHelper helper) {
		ServerPlayer player = ten(helper);
		try {
			setRank(helper, player, 2);
			place(helper, player, 4, 2, 1);
			double strInt = KitTools.stat(player, "str") + KitTools.stat(player, "int");
			long expectedDuration = 400L + Math.round((5.0 + 0.04 * strInt) * 20.0);
			helper.assertTrue(TenKit.cast(player, true), "ten G rank II cast must execute");
			long remaining = TenKit.ultimateRemainingTicks(player);
			helper.assertTrue(Math.abs(remaining - expectedDuration) <= 1L,
					"rank II must extend G to " + expectedDuration + " ticks, got " + remaining);
			player.setHealth(10.0F);
			TenKit.onBulletHit(player);
			helper.assertTrue(Math.abs(player.getHealth() - 12.0F) < DAMAGE_EPS,
					"rank II bullet hit must heal 2 health, health was " + player.getHealth());

			TenKit.clear(player);
			setRank(helper, player, 1);
			player.setHealth(10.0F);
			helper.assertTrue(TenKit.cast(player, true), "ten G rank I recast must execute");
			TenKit.onBulletHit(player);
			helper.assertTrue(Math.abs(player.getHealth() - 10.0F) < 1.0E-4F,
					"rank I must not heal on bullet hit");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void ultimateRankThreeKeystonesDealAreaMeleeAndExtendPerHittingStone(GameTestHelper helper) {
		ServerPlayer player = ten(helper);
		try {
			setRank(helper, player, 3);
			place(helper, player, 4, 2, 1);
			LivingEntity cow = cow(helper, 4, 2, 3, 100_000.0);
			double strInt = KitTools.stat(player, "str") + KitTools.stat(player, "int");
			long expectedDuration = 400L
					+ Math.round((5.0 + 0.04 * strInt) * 20.0)
					+ 4L * 40L;
			float before = cow.getHealth();
			helper.assertTrue(TenKit.cast(player, true), "ten G rank III cast must execute");
			float stoneDamage = KitTools.damage(player, 1000.0, true);
			float dealt = before - cow.getHealth();
			helper.assertTrue(Math.abs(dealt - stoneDamage * 4.0F) < 0.1F,
					"four keystones must deal four area melee hits of " + stoneDamage + ", dealt " + dealt);
			long remaining = TenKit.ultimateRemainingTicks(player);
			helper.assertTrue(Math.abs(remaining - expectedDuration) <= 1L,
					"four hitting keystones must extend G to " + expectedDuration + " ticks, got " + remaining);
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void autoRefillUsesAloneIntervalAndCritBonusAndBlocksOnlyRevolverReload(GameTestHelper helper) {
		ServerPlayer player = ten(helper);
		ServerPlayer teammate = null;
		try {
			place(helper, player, 4, 80, 1);
			int capacity = revolverCapacity();
			equipRevolver(player, capacity - 3);
			helper.assertTrue(TenKit.alone(player), "fresh Ten fixture must be alone");
			helper.assertTrue(Math.abs(TenKit.critChanceBonus(player) - 0.10) < EPS,
					"alone Ten must get +10% crit chance");

			for (int i = 0; i < 9; i++) {
				TenKit.tick(player);
			}
			helper.assertTrue(revolverMagazine(player) == capacity - 3,
					"9 ticks must not refill before the 10-tick solo interval");
			TenKit.tick(player);
			helper.assertTrue(revolverMagazine(player) == capacity - 2,
					"solo Ten must refill one revolver round every 10 ticks");

			teammate = helper.makeMockServerPlayerInLevel();
			place(helper, teammate, 5, 80, 1);
			helper.assertFalse(TenKit.alone(player), "a live nearby teammate must break solitude");
			helper.assertTrue(Math.abs(TenKit.critChanceBonus(player)) < EPS,
					"non-alone Ten must not get the crit bonus");

			for (int i = 0; i < 19; i++) {
				TenKit.tick(player);
			}
			helper.assertTrue(revolverMagazine(player) == capacity - 2,
					"19 ticks must not refill before the 20-tick group interval");
			TenKit.tick(player);
			helper.assertTrue(revolverMagazine(player) == capacity - 1,
					"non-alone Ten must refill one revolver round every 20 ticks");

			Downed.enter(teammate);
			helper.assertTrue(TenKit.alone(player),
					"a downed ally must not break Ten's solitude condition");
		} finally {
			cleanup(teammate);
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void passiveHooksAndGatesMatchTenIdentity(GameTestHelper helper) {
		ServerPlayer player = ten(helper);
		ServerPlayer other = null;
		try {
			place(helper, player, 4, 2, 1);
			helper.assertTrue(TenKit.blocksAim(player), "Ten must block shoulder aim");
			helper.assertTrue(Math.abs(TenKit.fleshEfficiencyBonus(player) - 0.4) < EPS,
					"Ten flesh efficiency bonus must be +40%");
			helper.assertTrue(Math.abs(TenKit.lootRateMultiplier(player) - 1.25) < EPS,
					"Ten loot rate multiplier must be +25%");
			helper.assertTrue(Math.abs(TenKit.movementSpreadPenaltyScale(player) - 0.5) < EPS,
					"Ten must halve the moving spread penalty");
			helper.assertTrue(Math.abs(TenKit.meleeReachMultiplier(player) - 1.5) < EPS,
					"Ten melee reach default must be 1.5x");
			helper.assertTrue(Math.abs(TenKit.meleeDamageMultiplier(player) - 1.0) < EPS,
					"Ten melee damage default must stay medium");
			helper.assertTrue(Math.abs(TenKit.meleeCooldownMultiplier(player) - 0.5) < EPS,
					"Ten melee combo default must be 0.5x cooldown");
			helper.assertTrue(Math.abs(TenKit.meleeKnockback(player) - 0.3) < EPS,
					"Ten melee default knockback must be light");
			equipRevolver(player, 4);
			helper.assertTrue(TenKit.blocksReload(player, WeaponLoadout.SIDEARM),
					"revolver sidearm reload must be blocked");
			helper.assertFalse(TenKit.blocksReload(player, 0),
					"main weapon slot reload must not be blocked");
			WeaponSwap.equip(player, WeaponLoadout.SIDEARM);
			helper.assertTrue(TenKit.blocksReload(player),
					"active revolver sidearm reload must be blocked");

			other = helper.makeMockServerPlayerInLevel();
			Profiles.get(other).active = "aya";
			helper.assertFalse(TenKit.blocksAim(other), "non-Ten must keep shoulder aim");
			helper.assertTrue(Math.abs(TenKit.fleshEfficiencyBonus(other)) < EPS,
					"non-Ten must not get Ten flesh efficiency");
			helper.assertTrue(Math.abs(TenKit.lootRateMultiplier(other) - 1.0) < EPS,
					"non-Ten must keep the normal loot multiplier");
			helper.assertTrue(Math.abs(TenKit.movementSpreadPenaltyScale(other) - 1.0) < EPS,
					"non-Ten must keep the normal moving spread penalty");
			helper.assertFalse(TenKit.cast(other, false), "non-Ten must not execute Ten Q");
			helper.assertFalse(TenKit.cast(other, true), "non-Ten must not execute Ten G");
			helper.assertFalse(TenKit.onLethal(other), "non-Ten must not take Ten's lethal passive");
			helper.assertFalse(TenKit.blink(other), "non-Ten must not execute Ten blink");
		} finally {
			cleanup(other);
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 140)
	public void lethalWithoutRemainingEnemiesRestoresOnePercentAndStartsCooldown(GameTestHelper helper) {
		ServerPlayer player = ten(helper);
		boolean scheduled = false;
		try {
			place(helper, player, 4, 2, 1);
			player.setHealth(2.0F);
			long start = KitTools.now(player);
			helper.assertTrue(TenKit.onLethal(player), "Ten lethal passive must take over");
			helper.assertTrue(TenKit.invulnerable(player), "auto 开天 must be invulnerable");
			helper.assertFalse(player.isInvulnerable(),
					"TenKit must not write vanilla invulnerability");
			helper.assertFalse(TenKit.onLethal(player),
					"lethal passive must not retrigger while active/on cooldown");
			runAt(helper, player, start + 101L, () -> {
				try {
					TenKit.tick(player);
					helper.assertFalse(Downed.isDowned(player),
							"no remaining enemy must not leave Ten downed");
					float expected = (float) Math.max(0.01, player.getMaxHealth() * 0.01);
					helper.assertTrue(Math.abs(player.getHealth() - expected) < 0.001F,
							"Ten must return at 1% health, was " + player.getHealth()
									+ " expected " + expected);
					helper.assertFalse(TenKit.invulnerable(player),
							"auto 开天 invulnerability must end");
					helper.assertFalse(TenKit.onLethal(player),
							"30s lethal cooldown must still block a second trigger");
				} finally {
					cleanup(player);
				}
				helper.succeed();
			});
			scheduled = true;
		} finally {
			if (!scheduled) {
				cleanup(player);
			}
		}
	}

	@GameTest(maxTicks = 140)
	public void lethalWithEnemyRemainingEntersDowned(GameTestHelper helper) {
		ServerPlayer player = ten(helper);
		boolean scheduled = false;
		try {
			place(helper, player, 4, 2, 1);
			cow(helper, 4, 2, 3, 100_000.0);
			long start = KitTools.now(player);
			helper.assertTrue(TenKit.onLethal(player), "Ten lethal passive must take over");
			runAt(helper, player, start + 101L, () -> {
				try {
					TenKit.tick(player);
					helper.assertTrue(Downed.isDowned(player),
							"remaining enemy must leave Ten downed after auto 开天");
					helper.assertFalse(TenKit.invulnerable(player),
							"TenKit's own invulnerability must end when downed takes over");
					helper.assertTrue(player.isInvulnerable(),
							"downed state owns its own vanilla invulnerability");
				} finally {
					cleanup(player);
				}
				helper.succeed();
			});
			scheduled = true;
		} finally {
			if (!scheduled) {
				cleanup(player);
			}
		}
	}

	@GameTest(maxTicks = 40)
	public void blinkFollowsHeldMovementInsteadOfView(GameTestHelper helper) {
		var player = ten(helper);
		try {
			Profiles.get(player).current().stats.put("vit", 400);
			for (int[] axis : new int[][]{{0,-1}, {-1,0}, {1,0}, {1,-1}, {-1,1}, {0,1}}) {
				Vec3 start = place(helper, player, 4, 60, 4);
				CombatResources.refillFresh(player);
				player.setLastClientInput(new net.minecraft.world.entity.player.Input(
						axis[1] > 0, axis[1] < 0, axis[0] > 0, axis[0] < 0, false, false, false));
				helper.assertTrue(TenKit.blink(player), "blink must execute");
				Vec3 delta = player.position().subtract(start);
				helper.assertTrue(delta.normalize().dot(new Vec3(axis[0], 0, axis[1]).normalize()) > .999,
						"blink must follow movement, delta=" + delta);
			}
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void blinkSpendsStaminaMovesAndGrantsOwnShortInvulnerability(GameTestHelper helper) {
		ServerPlayer player = ten(helper);
		boolean scheduled = false;
		try {
			Profiles.get(player).current().stats.put("vit", 400);
			Profiles.get(player).current().stats.remove("str"); // test unmodified stamina cost
			Vec3 origin = place(helper, player, 4, 2, 1);
			CombatResources.refillFresh(player);
			double staminaBefore = CombatResources.stamina(player);
			helper.assertTrue(staminaBefore >= 20.0,
					"blink fixture needs at least 20 MC stamina, has " + staminaBefore);
			long start = KitTools.now(player);
			helper.assertTrue(TenKit.blink(player), "Ten blink must execute");
			helper.assertTrue(player.position().subtract(origin).length() > 1.0,
					"blink must move the player, moved " + player.position().subtract(origin).length());
			helper.assertTrue(Math.abs(staminaBefore - CombatResources.stamina(player) - 20.0) < 1e-4,
					"blink must spend 200 source stamina (20 MC)");
			helper.assertTrue(TenKit.invulnerable(player),
					"blink must grant its brief invulnerability");
			helper.assertFalse(player.isInvulnerable(),
					"TenKit must not write vanilla invulnerability");
			runAt(helper, player, start + 9L, () -> {
				try {
					helper.assertFalse(TenKit.invulnerable(player),
							"blink invulnerability must be capped to 8 ticks");
					TenKit.tick(player);
				} finally {
					cleanup(player);
				}
				helper.succeed();
			});
			scheduled = true;
		} finally {
			if (!scheduled) {
				cleanup(player);
			}
		}
	}

	@GameTest(maxTicks = 40)
	public void clearRemovesTransientBuffsModifiersAndOwnInvulnerability(GameTestHelper helper) {
		ServerPlayer player = ten(helper);
		try {
			setRank(helper, player, 3);
			place(helper, player, 4, 2, 1);
			AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
			AttributeInstance attack = player.getAttribute(Attributes.ATTACK_DAMAGE);
			dev.g2xmc.player.StatRecompute.force(player);
			double speedRatioBefore = speed.getValue() / speed.getBaseValue();
			double attackRatioBefore = attack.getValue() / attack.getBaseValue();

			helper.assertTrue(TenKit.cast(player, true), "G cast must execute");
			helper.assertTrue(TenKit.cast(player, false), "Q cast must execute");
			helper.assertTrue(TenKit.ultimateActive(player), "G must be active");
			helper.assertTrue(TenKit.invulnerable(player), "Q must grant invulnerability");
			helper.assertTrue(speed.getValue() / speed.getBaseValue() - speedRatioBefore > 0.39,
					"G movement speed modifier must be present");
			helper.assertTrue(attack.getValue() / attack.getBaseValue() - attackRatioBefore > 0.99,
					"G melee damage modifier must be present");

			TenKit.clear(player);
			helper.assertFalse(TenKit.ultimateActive(player), "clear must drop G state");
			helper.assertFalse(TenKit.invulnerable(player), "clear must drop own invulnerability");
			helper.assertFalse(TenKit.ignoresPain(player), "clear must drop pain suppression");
			helper.assertFalse(TenKit.keepsStaminaFull(player), "clear must drop stamina refill");
			helper.assertTrue(Math.abs(speed.getValue() / speed.getBaseValue() - speedRatioBefore) < EPS,
					"clear must remove G movement speed modifier");
			helper.assertTrue(Math.abs(attack.getValue() / attack.getBaseValue() - attackRatioBefore) < EPS,
					"clear must remove G melee damage modifier");
			helper.assertFalse(player.isInvulnerable(),
					"clear must never touch external/vanilla invulnerability");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}
}
