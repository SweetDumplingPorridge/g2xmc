package dev.g2xmc.skill;

import java.util.ArrayList;
import java.util.List;

import dev.g2xmc.data.CharacterActions;
import dev.g2xmc.entity.Necromorphs;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.phys.Vec3;

public final class NueKitGameTest {
	private static Vec3 feet(GameTestHelper helper, int x, int y, int z) {
		BlockPos pos = helper.absolutePos(new BlockPos(x, y, z));
		return new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
	}

	private static Vec3 place(GameTestHelper helper, ServerPlayer player, int x, int y, int z) {
		Vec3 pos = feet(helper, x, y, z);
		player.teleportTo(pos.x, pos.y, pos.z);
		player.setYRot(0.0F);
		player.setXRot(0.0F);
		return pos;
	}

	private static void reset(ServerPlayer player) {
		NueKit.clear(player);
		Profiles.set(player, new PlayerProfile());
	}

	private static void highHealth(LivingEntity entity, float health) {
		var max = entity.getAttribute(Attributes.MAX_HEALTH);
		if (max != null) {
			max.setBaseValue(health);
		}
		entity.setHealth(health);
		entity.invulnerableTime = 0;
	}

	private static Zombie zombieAt(GameTestHelper helper, Vec3 pos, float health) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 5);
		zombie.setPos(pos.x, pos.y, pos.z);
		highHealth(zombie, health);
		return zombie;
	}

	private static void setRank(GameTestHelper helper, ServerPlayer player, int rank) {
		PlayerProfile profile = Profiles.get(player);
		profile.active = "nue";
		for (CharacterActions.Action action : CharacterActions.current().actionsOf("nue")) {
			profile.current().skills.put(action.id(), rank);
		}
		helper.assertTrue(KitTools.rank(player) == rank,
				"fixture must set nue rank " + rank + " through profile skill levels, got "
						+ KitTools.rank(player));
	}

	@GameTest(maxTicks = 40)
	public void onlyNueCastsAndQHiddenDurationUsesStats(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			Profiles.get(player).active = "aya";
			helper.assertFalse(NueKit.cast(player, false), "non-nue must not cast Q");
			helper.assertFalse(NueKit.cast(player, true), "non-nue must not cast G");
			helper.assertFalse(NueKit.hidden(player), "non-nue must not be hidden");
			helper.assertFalse(NueKit.invulnerable(player), "nue exposes no invulnerability");

			Profiles.get(player).active = "nue";
			PlayerProfile profile = Profiles.get(player);
			profile.current().stats.put("pow", 30);
			profile.current().stats.put("agi", 20);
			helper.assertTrue(NueKit.cast(player, false), "nue Q cast must run");
			helper.assertTrue(NueKit.hidden(player), "Q must hide the player");
			helper.assertTrue(player.getEffect(MobEffects.INVISIBILITY) != null,
					"Q must apply vanilla invisibility");
			helper.assertFalse(NueKit.cast(player, false), "Q must not restart while hidden");

			int pow = KitTools.stat(player, "pow");
			int agi = KitTools.stat(player, "agi");
			double seconds = KitTools.tune("nue.q.hidden_base_seconds", 10.0)
					+ KitTools.tune("nue.q.hidden_seconds_per_stat", 0.1) * (pow + agi);
			int ticks = (int) Math.max(1, Math.round(Math.max(0.0, seconds) * 20.0));
			for (int i = 0; i < ticks - 1; i++) {
				NueKit.tick(player);
			}
			helper.assertTrue(NueKit.hidden(player), "Q must remain hidden until its last tick");
			NueKit.tick(player);
			helper.assertFalse(NueKit.hidden(player), "Q must reveal when its duration expires");
			helper.assertTrue(player.getEffect(MobEffects.INVISIBILITY) == null,
					"Q expiry must remove the invisibility it applied");

			helper.assertTrue(NueKit.cast(player, false), "Q may be cast again after it ends");
			NueKit.clear(player);
			helper.assertFalse(NueKit.hidden(player), "clear must end Q hidden state");
			helper.assertTrue(player.getEffect(MobEffects.INVISIBILITY) == null,
					"clear must remove Q invisibility");
		} finally {
			reset(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void qFirstAttackCritsOnceAndRevealsAfterShortDelay(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			Profiles.get(player).active = "nue";
			helper.assertFalse(NueKit.onAttack(player), "not hidden: no guaranteed crit");
			helper.assertTrue(NueKit.cast(player, false), "Q cast failed");
			helper.assertTrue(NueKit.onAttack(player),
					"first attack while hidden must be a guaranteed crit");
			helper.assertFalse(NueKit.onAttack(player),
					"later attacks must not be guaranteed crits");
			helper.assertTrue(NueKit.hidden(player),
					"attack must keep the player hidden during the short delay");
			int delay = (int) Math.max(1,
					Math.round(KitTools.tune("nue.q.reveal_delay_ticks", 10.0)));
			for (int i = 0; i < delay - 1; i++) {
				NueKit.tick(player);
			}
			helper.assertTrue(NueKit.hidden(player),
					"player must stay hidden just before the reveal delay ends");
			NueKit.tick(player);
			helper.assertFalse(NueKit.hidden(player),
					"player must reveal when the short delay ends");
			helper.assertFalse(NueKit.onAttack(player),
					"attack after reveal must not be a guaranteed crit");
		} finally {
			reset(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void qClearsNormalAggroAndSparesLockedBoss(GameTestHelper helper) {
		ServerPlayer player = dev.g2xmc.gametest.MockConnection.survival(helper);
		Zombie mob = null;
		Zombie boss = null;
		var difficulty = helper.getLevel().getDifficulty();
		try {
			helper.getLevel().getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
			player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			player.getAbilities().invulnerable = false;
			player.setInvulnerable(false);
			new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket().handle(player.connection);
			Profiles.get(player).active = "nue";
			Vec3 center = place(helper, player, 4, 2, 2);
			mob = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 5);
			mob.setPos(center.x + 2.0, center.y, center.z);
			boss = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 5);
			boss.setPos(center.x + 3.0, center.y, center.z);
			boss.addTag(Necromorphs.TAG_BOSS);
			mob.setTarget(player);
			boss.setTarget(player);
			helper.assertTrue(mob.getTarget() == player, "fixture mob must target the caster");
			helper.assertTrue(boss.getTarget() == player, "fixture boss must target the caster");
			helper.assertTrue(NueKit.cast(player, false), "Q cast failed");
			helper.assertTrue(mob.getTarget() == null,
					"Q must clear ordinary mob aggro");
			helper.assertTrue(boss.getTarget() == player,
					"Q must spare an already-locked boss");
		} finally {
			helper.getLevel().getServer().setDifficulty(difficulty, true);
			if (mob != null) {
				mob.discard();
			}
			if (boss != null) {
				boss.discard();
			}
			reset(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void abyssPullsSlowsDamagesAndClearRestores(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Zombie inside = null;
		Zombie outside = null;
		try {
			Profiles.get(player).active = "nue";
			Vec3 center = place(helper, player, 4, 2, 2);
			inside = zombieAt(helper, center.add(0.0, 0.0, 3.0), 100000.0F);
			outside = zombieAt(helper, center.add(0.0, 0.0, 11.0), 100000.0F);
			double baseInsideSpeed = inside.getAttributeValue(Attributes.MOVEMENT_SPEED);
			double baseOutsideSpeed = outside.getAttributeValue(Attributes.MOVEMENT_SPEED);
			float insideStartHealth = inside.getHealth();
			float outsideStartHealth = outside.getHealth();

			helper.assertFalse(NueKit.abyssActive(player), "G must start inactive");
			helper.assertTrue(NueKit.cast(player, true), "nue G cast must run");
			helper.assertTrue(NueKit.abyssActive(player), "G must activate the abyss");
			helper.assertFalse(NueKit.cast(player, true), "G must not restart while active");

			NueKit.tick(player);
			double fraction = Math.max(0.0,
					Math.min(1.0, KitTools.tune("nue.g.enemy_speed_fraction", 0.30)));
			double slowedSpeed = inside.getAttributeValue(Attributes.MOVEMENT_SPEED);
			helper.assertTrue(slowedSpeed <= baseInsideSpeed * fraction + 1.0E-6,
					"abyss must slow enemies to " + fraction + " speed: base=" + baseInsideSpeed
							+ " slowed=" + slowedSpeed);
			Vec3 delta = inside.getDeltaMovement();
			helper.assertTrue(delta.z < -1.0E-4,
					"abyss must pull enemies toward the center, delta=" + delta);
			helper.assertTrue(Math.abs(outside.getAttributeValue(Attributes.MOVEMENT_SPEED)
							- baseOutsideSpeed) < 1.0E-9,
					"abyss must not slow enemies outside its radius");

			for (int i = 1; i < 20; i++) {
				NueKit.tick(player);
			}
			helper.assertTrue(inside.getHealth() < insideStartHealth,
					"abyss must deal magic damage on its one-second pulse");
			helper.assertTrue(outside.getHealth() == outsideStartHealth,
					"abyss must not damage enemies outside its radius");

			NueKit.clear(player);
			helper.assertFalse(NueKit.abyssActive(player), "clear must stop the abyss");
			helper.assertTrue(Math.abs(inside.getAttributeValue(Attributes.MOVEMENT_SPEED)
							- baseInsideSpeed) < 1.0E-9,
					"clear must remove the abyss slow");
			float healthAfterClear = inside.getHealth();
			for (int i = 0; i < 40; i++) {
				NueKit.tick(player);
			}
			helper.assertTrue(inside.getHealth() == healthAfterClear,
					"cleared abyss must stop ticking damage");
		} finally {
			if (inside != null) {
				inside.discard();
			}
			if (outside != null) {
				outside.discard();
			}
			reset(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 1200)
	public void abyssRankTwoHealsExtendsAndCaps(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		List<Zombie> spawned = new ArrayList<>();
		try {
			Profiles.get(player).active = "nue";
			setRank(helper, player, 2);
			Vec3 center = place(helper, player, 4, 2, 2);
			Zombie victim = zombieAt(helper, center.add(0.0, 0.0, 3.0), 100000.0F);
			spawned.add(victim);
			helper.assertTrue(NueKit.cast(player, true), "rank II G cast failed");

			player.setHealth(Math.max(1.0F, player.getMaxHealth() * 0.5F));
			float healthBefore = player.getHealth();
			float maxHealth = player.getMaxHealth();
			double healFraction = Math.max(0.0, KitTools.tune("nue.g.kill_heal_fraction", 0.05));
			NueKit.onKill(player, victim);
			float expectedHealth = Math.min(maxHealth,
					healthBefore + maxHealth * (float) healFraction);
			helper.assertTrue(Math.abs(player.getHealth() - expectedHealth) <= 0.01F,
					"rank II kill must heal 5% max health: before=" + healthBefore
							+ " after=" + player.getHealth() + " expected=" + expectedHealth);
			float afterFirstKill = player.getHealth();
			NueKit.onKill(player, victim);
			helper.assertTrue(Math.abs(player.getHealth() - afterFirstKill) <= 1.0E-6F,
					"duplicate kill notification must not heal again");

			int baseTicks = (int) Math.max(1,
					Math.round(KitTools.tune("nue.g.duration_seconds", 12.0) * 20.0));
			int perKill = (int) Math.round(Math.max(0.0,
					KitTools.tune("nue.g.extension_per_kill_seconds", 1.0)) * 20.0);
			int maxExt = (int) Math.round(Math.max(0.0,
					KitTools.tune("nue.g.extension_max_seconds", 12.0)) * 20.0);
			int expectedActive = baseTicks + Math.min(perKill, maxExt);
			for (int i = 0; i < expectedActive - 1; i++) {
				NueKit.tick(player);
			}
			helper.assertTrue(NueKit.abyssActive(player),
					"rank II kill must extend the abyss by one second");
			NueKit.tick(player);
			helper.assertFalse(NueKit.abyssActive(player),
					"extended abyss must end after its extended duration");

			helper.assertTrue(NueKit.cast(player, true), "second G cast failed");
			int kills = 16;
			for (int i = 0; i < kills; i++) {
				Zombie extra = zombieAt(helper, center.add(0.0, 0.0, 3.0), 100000.0F);
				spawned.add(extra);
				NueKit.onKill(player, extra);
			}
			int cappedActive = baseTicks + Math.max(0, Math.min(maxExt, kills * perKill));
			for (int i = 0; i < cappedActive - 1; i++) {
				NueKit.tick(player);
			}
			helper.assertTrue(NueKit.abyssActive(player),
					"abyss must stay active until the capped duration");
			NueKit.tick(player);
			helper.assertFalse(NueKit.abyssActive(player),
					"rank II extension must cap at 12 seconds");
		} finally {
			for (Zombie zombie : spawned) {
				zombie.discard();
			}
			reset(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 1200)
	public void abyssRankThreeEndsWithKnockbackExplosion(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Zombie target = null;
		try {
			Profiles.get(player).active = "nue";
			setRank(helper, player, 3);
			Vec3 center = place(helper, player, 4, 2, 2);
			target = zombieAt(helper, center.add(0.0, 0.0, 3.0), 1000000.0F);
			helper.assertTrue(NueKit.cast(player, true), "rank III G cast failed");
			int baseTicks = (int) Math.max(1,
					Math.round(KitTools.tune("nue.g.duration_seconds", 12.0) * 20.0));
			for (int i = 0; i < baseTicks - 1; i++) {
				NueKit.tick(player);
			}
			helper.assertTrue(NueKit.abyssActive(player),
					"abyss must still be active before its final tick");

			int pow = KitTools.stat(player, "pow");
			int agi = KitTools.stat(player, "agi");
			double explosionRaw = Math.max(0.0,
					KitTools.tune("nue.g.explosion_base", 2000.0)
							+ KitTools.tune("nue.g.explosion_per_stat", 35.0) * (pow + agi));
			float explosionAmount = KitTools.damage(player, explosionRaw, true);
			float healthBefore = target.getHealth();
			target.setDeltaMovement(Vec3.ZERO);
			NueKit.tick(player);
			helper.assertFalse(NueKit.abyssActive(player), "abyss must end after its duration");
			float dropped = healthBefore - target.getHealth();
			helper.assertTrue(dropped > explosionAmount * 0.75F,
					"rank III finish must explode for at least " + (explosionAmount * 0.75F)
							+ ", dropped " + dropped);
			helper.assertTrue(target.getDeltaMovement().y > 0.1,
					"rank III explosion must launch targets upward, delta="
							+ target.getDeltaMovement());
			helper.assertTrue(target.getDeltaMovement().z > 0.2,
					"rank III explosion must knock targets away from the center, delta="
							+ target.getDeltaMovement());
		} finally {
			if (target != null) {
				target.discard();
			}
			reset(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void bossBonusIsAppliedOnlyToTaggedMobs(GameTestHelper helper) {
		ServerPlayer player = dev.g2xmc.gametest.MockConnection.survival(helper);
		try {
			Profiles.get(player).active = "nue";
			var pos = place(helper, player, 4, 2, 2);
			Zombie normal = zombieAt(helper, pos.add(1, 0, 0), 60);
			Zombie boss = zombieAt(helper, pos.add(2, 0, 0), 60);
			boss.addTag(Necromorphs.TAG_BOSS);
			for (var target : java.util.List.of(normal, boss)) {
				helper.assertTrue(KitTools.hit(player, target, 10, dev.g2xmc.combat.DamageKind.MAGIC), "magic hit");
			}
			helper.assertTrue(normal.getHealth() == 50 && boss.getHealth() == 49, "only a tagged boss takes +10%");
		} finally {
			reset(player);
		}
		helper.succeed();
	}
}
