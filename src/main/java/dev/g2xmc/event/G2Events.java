package dev.g2xmc.event;

import dev.g2xmc.character.Characters;
import dev.g2xmc.combat.NecromorphConversion;
import dev.g2xmc.entity.NecromorphEntity;
import dev.g2xmc.progression.LevelCurve;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/** Gameplay hooks: passive application, exp on kill, infected loot. */
public final class G2Events {
	private static final double EXP_PER_KILL = 60.0;

	private G2Events() {
	}

	public static void init() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer player = handler.player;
			Characters.applyPassive(player);
			Characters.applyStats(player);
			// Record what was applied so the throttled poll only fires on a change.
			dev.g2xmc.player.StatRecompute.force(player);
			dev.g2xmc.net.ProfileSync.send(player);
			// Combat mode is session state: a fresh connection always starts out of
			// it, and the client needs the (empty) weapon slots to render the HUD.
			dev.g2xmc.combat.CombatState.set(player.getUUID(), false);
			dev.g2xmc.net.CombatSyncPayload.send(player);
			// Server cooldowns survive a relog; the client mirror does not.
			dev.g2xmc.skill.SkillExecutor.syncCooldowns(player);
			// Talent tree snapshot: points + spent levels for the talent screen.
			dev.g2xmc.net.TalentSyncPayload.send(player);

			// Dev-only visual check: G2XMC_DEV_DEMO=1 builds a marker and a few
			// necromorphs in front of the player on join.
			if ("1".equals(System.getenv("G2XMC_DEV_DEMO"))) {
				server.execute(() -> devDemo(player));
			}
		});

		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			var uuid = handler.player.getUUID();
			// Every per-player static table registers itself here so a rejoin (or a
			// different player) never inherits stale combat/roll/fire state.
			dev.g2xmc.combat.CombatState.clear(uuid);
			dev.g2xmc.combat.CombatSession.clear(uuid);
			dev.g2xmc.combat.CombatResources.clear(uuid);
			dev.g2xmc.combat.G2Armor.clear(uuid);
			dev.g2xmc.combat.Downed.clear(uuid);
			dev.g2xmc.combat.FireRateGate.clear(uuid);
			dev.g2xmc.combat.CombatRoll.clear(uuid);
			dev.g2xmc.player.StatRecompute.clear(uuid);
		});

		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			Characters.applyPassive(newPlayer);
			Characters.applyStats(newPlayer);
			// Combat mode is session state: dying drops back to normal mode, so the
			// hunger snapshot and the pools must not survive the respawn.
			dev.g2xmc.combat.CombatState.set(newPlayer.getUUID(), false);
			dev.g2xmc.combat.CombatSession.clear(newPlayer.getUUID());
			dev.g2xmc.combat.CombatResources.clear(newPlayer.getUUID());
			dev.g2xmc.combat.G2Armor.clear(newPlayer.getUUID());
			dev.g2xmc.combat.Downed.clear(newPlayer.getUUID());
			dev.g2xmc.player.StatRecompute.force(newPlayer);
			dev.g2xmc.net.CombatSyncPayload.send(newPlayer);
		});

		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (!(entity.level() instanceof ServerLevel level)) {
				return;
			}

			// Death inside a marker radius, or killed by a necromorph, converts the mob.
			boolean killedByNecromorph = source.getEntity() instanceof NecromorphEntity;
			NecromorphConversion.tryConvert(level, entity, killedByNecromorph);

			// Loot for necromorphs.
			if (entity instanceof NecromorphEntity) {
				entity.spawnAtLocation(level, new ItemStack(G2Items.AMMO_SCRAP, 1 + level.getRandom().nextInt(3)));
				if (level.getRandom().nextFloat() < 0.25f) {
					entity.spawnAtLocation(level, new ItemStack(G2Items.JUNK_VALUABLE, 1));
				}
				if (level.getRandom().nextFloat() < 0.10f) {
					entity.spawnAtLocation(level, new ItemStack(G2Items.TECH_DATA, 1));
				}
			}

			// Exp only from hostile mobs killed by a player.
			if (!(source.getEntity() instanceof ServerPlayer killer) || !(entity instanceof Mob)) {
				return;
			}
			PlayerProfile profile = Profiles.get(killer);
			CharacterState state = profile.current();
			int levels = LevelCurve.addExp(state, EXP_PER_KILL);
			if (state.level >= LevelCurve.MAX_LEVEL && LevelCurve.rebirth(state)) {
				profile.ascension = Math.min(LevelCurve.ASCENSION_MAX, profile.ascension + 1);
				killer.sendSystemMessage(Component.literal("扬升 Lv." + profile.ascension));
			}
			if (levels > 0) {
				killer.sendSystemMessage(Component.literal(
						"等级提升 → Lv." + state.level + "（技能点 +" + levels + "）"));
				Characters.applyStats(killer);
			}
		});
	}

	private static void devDemo(ServerPlayer player) {
		if (!(player.level() instanceof ServerLevel level)) {
			return;
		}
		// Demo/verification must not die to its own mobs.
		player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
		player.setInvulnerable(true);

		// Clear leftovers from previous demo runs so boss bars do not stack up.
		level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
				player.getBoundingBox().inflate(64.0),
				mob -> mob instanceof dev.g2xmc.entity.NecromorphMob).forEach(net.minecraft.world.entity.Entity::discard);

		boolean vanillaOnly = "vanilla".equals(System.getenv("G2XMC_DEV_DEMO"));
		if (vanillaOnly) {
			var look0 = player.getLookAngle();
			var b0 = net.minecraft.core.BlockPos.containing(player.position().add(look0.x * 5.0, 0, look0.z * 5.0));
			net.minecraft.world.entity.EntityTypes.ZOMBIE.spawn(level, b0.offset(-2, 1, 0), net.minecraft.world.entity.EntitySpawnReason.EVENT);
			net.minecraft.world.entity.EntityTypes.SKELETON.spawn(level, b0.offset(0, 1, 0), net.minecraft.world.entity.EntitySpawnReason.EVENT);
			net.minecraft.world.entity.EntityTypes.COW.spawn(level, b0.offset(2, 1, 0), net.minecraft.world.entity.EntitySpawnReason.EVENT);
			player.sendSystemMessage(net.minecraft.network.chat.Component.literal("[demo] vanilla controls only"));
			return;
		}

		net.minecraft.world.phys.Vec3 look = player.getLookAngle();
		net.minecraft.core.BlockPos base = net.minecraft.core.BlockPos.containing(
				player.position().add(look.x * 6.0, 0, look.z * 6.0));
		if (level.getBlockState(base).isAir()) {
			dev.g2xmc.world.MarkerStructures.build(level, base);
		}
		dev.g2xmc.world.NecromorphSpawner.spawn(level, base.offset(2, 1, 2),
				dev.g2xmc.entity.Variant.MELEE, false, false);
		dev.g2xmc.world.NecromorphSpawner.spawn(level, base.offset(-2, 1, 2),
				dev.g2xmc.entity.Variant.RANGED, false, false);
		dev.g2xmc.world.NecromorphSpawner.spawn(level, base.offset(0, 1, -3),
				dev.g2xmc.entity.Variant.BRUTE, false, true);
		dev.g2xmc.world.NecromorphSpawner.spawnBody(level, base.offset(3, 1, -1),
				dev.g2xmc.entity.G2Entities.NECROMORPH_SPIDER, dev.g2xmc.entity.Variant.MELEE, false, false);
		dev.g2xmc.world.NecromorphSpawner.spawnBody(level, base.offset(-3, 1, -1),
				dev.g2xmc.entity.G2Entities.NECROMORPH_CREEPER, dev.g2xmc.entity.Variant.BOMBER, false, false);
		dev.g2xmc.world.NecromorphSpawner.spawnBody(level, base.offset(0, 1, 4),
				dev.g2xmc.entity.G2Entities.NECROMORPH_ENDERMAN, dev.g2xmc.entity.Variant.STALKER, false, false);
		// Controls: untouched vanilla mobs, to compare against the necromorphs.
		var vanillaZombie = net.minecraft.world.entity.EntityTypes.ZOMBIE.spawn(level,
				base.offset(3, 1, 5), net.minecraft.world.entity.EntitySpawnReason.EVENT);
		if (vanillaZombie != null) {
			vanillaZombie.setCustomName(net.minecraft.network.chat.Component.literal("原版僵尸"));
			vanillaZombie.setCustomNameVisible(true);
		}
		var cow = net.minecraft.world.entity.EntityTypes.COW.spawn(level,
				base.offset(-3, 1, 5), net.minecraft.world.entity.EntitySpawnReason.EVENT);
		if (cow != null) {
			cow.setCustomName(net.minecraft.network.chat.Component.literal("原版牛"));
			cow.setCustomNameVisible(true);
		}

		var demoProfile = dev.g2xmc.player.Profiles.get(player);
		dev.g2xmc.G2xmc.LOGGER.info("[demo] char={} points={} skills={}",
				demoProfile.active, demoProfile.current().skillPoints, demoProfile.current().skills);
		for (String skillId : dev.g2xmc.character.Characters.of(demoProfile.active).skills()) {
			var unlockResult = dev.g2xmc.skill.SkillProgression.unlock(player, skillId);
			dev.g2xmc.G2xmc.LOGGER.info("[demo] unlock {} -> {}", skillId, unlockResult);
		}

		net.minecraft.world.item.ItemStack pistol = new net.minecraft.world.item.ItemStack(dev.g2xmc.registry.G2Items.LIGHT_PISTOL);
		pistol.set(dev.g2xmc.registry.G2Components.MAGAZINE, 12);
		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, pistol);
		player.getInventory().add(new net.minecraft.world.item.ItemStack(dev.g2xmc.registry.G2Items.AMMO_LIGHT, 24));

		player.sendSystemMessage(net.minecraft.network.chat.Component.literal("[demo] marker + necromorphs spawned"));
	}
}
