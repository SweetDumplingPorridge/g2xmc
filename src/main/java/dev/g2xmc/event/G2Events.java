package dev.g2xmc.event;

import dev.g2xmc.character.Characters;
import dev.g2xmc.combat.NecromorphConversion;
import dev.g2xmc.entity.NecromorphEntity;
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
			// Economy boundary: currency is player-bound points now, so any legacy
			// item stacks in the inventory become points. This is the one-time
			// conversion PLAN.md section 8.5 asks for, and it needs no free slot —
			// a full inventory loses nothing.
			dev.g2xmc.player.Economy.Migration migrated = dev.g2xmc.player.Economy.migrate(player);
			if (!migrated.empty()) {
				player.sendSystemMessage(Component.literal("旧版货币已转为点数：" + migrated.describe()));
			}
			// The save boundary: a rack persisted by an older build (or with a different
			// character table) may hold a sidearm the active character may not carry.
			// Nothing re-checked that on load, so an illegal sidearm stayed fireable.
			if (dev.g2xmc.character.CharacterSwitch.normalizeSidearm(player)
					== dev.g2xmc.character.CharacterSwitch.NormalizeResult.NO_SPACE) {
				player.sendSystemMessage(Component.literal(
						"副武器与当前角色不符，但背包已满无法收回，暂时不能使用"));
			}
			// A save from a newer build is carried forward verbatim (SchemaCompat); say
			// so, because this build cannot be expected to understand its new fields.
			dev.g2xmc.player.PlayerProfile loaded = dev.g2xmc.player.Profiles.get(player);
			if (loaded.foreign()) {
				dev.g2xmc.G2xmc.LOGGER.warn("player {} loaded a save with schema {} (this build supports {})",
						player.getGameProfile().name(), loaded.schemaVersion,
						dev.g2xmc.player.PlayerProfile.SCHEMA);
			}
			// One publish entry: normalises the save (layer-11 auto nodes), applies
			// attributes, records the fingerprint and sends both snapshots.
			dev.g2xmc.player.Progression.publish(player);
			// Combat mode is session state: a fresh connection always starts out of
			// it, and the client needs the (empty) weapon slots to render the HUD.
			dev.g2xmc.combat.CombatState.set(player.getUUID(), false);
			dev.g2xmc.net.CombatSyncPayload.send(player);
			// Server cooldowns survive a relog; the client mirror does not.
			dev.g2xmc.skill.SkillExecutor.syncCooldowns(player);

			// Dev-only visual check: G2XMC_DEV_DEMO=1 builds a marker and a few
			// necromorphs in front of the player on join.
			if ("1".equals(System.getenv("G2XMC_DEV_DEMO"))) {
				server.execute(() -> devDemo(player));
			}
		});

		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			// One exit path for every way a session ends (see CombatLifecycle): it
			// clears the session tables *and* removes the effects they put on the
			// entity, so a rejoin (or another player) cannot inherit stale state.
			dev.g2xmc.combat.CombatLifecycle.exit(handler.player,
					dev.g2xmc.combat.CombatLifecycle.Reason.DISCONNECT);
			dev.g2xmc.player.StatRecompute.clear(handler.player.getUUID());
		});

		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			Characters.applyPassive(newPlayer);
			// Dying drops back to normal mode; the hunger snapshot, pools and the
			// handling records must not survive the respawn.
			dev.g2xmc.combat.CombatLifecycle.exit(newPlayer,
					dev.g2xmc.combat.CombatLifecycle.Reason.RESPAWN);
			dev.g2xmc.player.Progression.publish(newPlayer);
			dev.g2xmc.net.CombatSyncPayload.send(newPlayer);
		});

		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (!(entity.level() instanceof ServerLevel level)) {
				return;
			}

			// Death inside a marker radius, or killed by a necromorph, converts the mob.
			boolean killedByNecromorph = source.getEntity() instanceof NecromorphEntity;
			NecromorphConversion.tryConvert(level, entity, killedByNecromorph);

			// Loot for necromorphs. Currency is player-bound, so it is credited to the
			// killer instead of dropped as an item: an item form would be a second,
			// unsynchronised copy of the same balance (and a stack on the ground that
			// only converts on the next login). A necromorph killed by the world pays
			// nobody, which is the price of a player-bound economy.
			if (entity instanceof NecromorphEntity) {
				if (source.getEntity() instanceof ServerPlayer scavenger) {
					creditScavenge(scavenger, level);
				}
			}

			// Exp only from hostile mobs killed by a player.
			if (!(source.getEntity() instanceof ServerPlayer killer) || !(entity instanceof Mob)) {
				return;
			}
			// awardExp owns the level-up side effects *and* the single publish entry,
			// so the talent screen sees the new point immediately instead of after a
			// relog (the old code only re-applied attributes here).
			dev.g2xmc.player.Progression.awardExp(killer, EXP_PER_KILL);
		});
	}

	/**
	 * Credits one necromorph kill's worth of points to the player who killed it.
	 *
	 * <p>The amounts mirror the old item drops (1–3 scrap, a 25% chance of one
	 * valuable junk, a 10% chance of one tech datum) but pay in points: the item
	 * worths come from {@code economy.json}, so retuning the conversion retunes the
	 * drop in one place. The scrap range is the only authored number here and is
	 * kept from the pre-economy drop so the scavenging loop earns the same.
	 */
	public static void creditScavenge(ServerPlayer player, ServerLevel level) {
		var profile = dev.g2xmc.player.Profiles.get(player);
		int scrap = 1 + level.getRandom().nextInt(3);
		dev.g2xmc.player.Economy.add(profile, dev.g2xmc.data.EconomyRules.Currency.SCRAP, scrap);
		if (level.getRandom().nextFloat() < 0.25f) {
			dev.g2xmc.player.Economy.add(profile, dev.g2xmc.data.EconomyRules.Currency.CREDITS,
					dev.g2xmc.data.GameplayData.economyRules().rule(
							dev.g2xmc.data.EconomyRules.Currency.CREDITS).pointsPerItem());
		}
		if (level.getRandom().nextFloat() < 0.10f) {
			dev.g2xmc.player.Economy.add(profile, dev.g2xmc.data.EconomyRules.Currency.TECH,
					dev.g2xmc.data.GameplayData.economyRules().rule(
							dev.g2xmc.data.EconomyRules.Currency.TECH).pointsPerItem());
		}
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
		// Reserve ammo instead of an ammo item stack: the item form is retired.
		pistol.set(dev.g2xmc.registry.G2Components.RESERVE, 48);
		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, pistol);
		dev.g2xmc.player.Economy.add(demoProfile, dev.g2xmc.data.EconomyRules.Currency.SCRAP, 64);

		player.sendSystemMessage(net.minecraft.network.chat.Component.literal("[demo] marker + necromorphs spawned"));
	}
}
