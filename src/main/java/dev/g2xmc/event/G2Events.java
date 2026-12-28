package dev.g2xmc.event;

import dev.g2xmc.talent.TalentActions;
import dev.g2xmc.character.Characters;
import dev.g2xmc.combat.NecromorphConversion;
import dev.g2xmc.entity.NecromorphMob;

import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;


/** Gameplay hooks: passive application, exp on kill, infected loot. */
public final class G2Events {
	private static final double EXP_PER_KILL = 60.0;

	private G2Events() {
	}

	public static void init() {
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
			int tick = server.getTickCount();
			for (var p : server.getPlayerList().getPlayers()) {
				dev.g2xmc.entity.FieldCompanion.check(p);
				TalentActions.tickMine(p);
				dev.g2xmc.block.CommissionBoard.flush(p);
				if (tick % 20 == 0) TalentActions.second(p, tick);
			}
			if (tick % 200 == 0) tickCommissions(server);
			if (server.getTickCount() % 600 == 0) {
				for (var player : server.getPlayerList().getPlayers()) reportThreat(player);
			}
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer player = handler.player;
			var saved = player.getAttached(dev.g2xmc.player.Profiles.PROFILE);
			if (saved != null && saved.quarantined()) {
				dev.g2xmc.G2xmc.LOGGER.error("Cannot decode G2 profile for {}, preserving payload", player.getUUID());
				handler.disconnect(Component.translatable("profile.g2xmc.unreadable"));
				return;
			}
			Characters.applyPassive(player);
			dev.g2xmc.block.CommissionBoard.onDaily(player);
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
				player.sendSystemMessage(Component.translatable("profile.g2xmc.newer", loaded.schemaVersion));
				dev.g2xmc.G2xmc.LOGGER.warn("player {} loaded a save with schema {} (this build supports {})",
						player.getGameProfile().name(), loaded.schemaVersion,
						dev.g2xmc.player.PlayerProfile.SCHEMA);
			}
			// D122: finish any prepared disassembly that was interrupted before its
			// effects; duplicate receipts are replayed by id without applying again.
			dev.g2xmc.player.Disassembly.recover(player);
			// Resume anything this payer left half-done <b>before</b> publishing the
			// profile: recovery may charge, and a snapshot sent first would show the old
			// balance until the next sync (PR #32 review, required fix C).
			// The player object is passed explicitly: JOIN fires before placeNewPlayer
			// registers the player, so a lookup by UUID returns null here.
			dev.g2xmc.world.camp.CampPurchases.recoverFor(server, player.getUUID(), player);
			// One publish entry: normalises the save (layer-11 auto nodes), applies
			// attributes, records the fingerprint and sends both snapshots.
			dev.g2xmc.player.Progression.publish(player);
			dev.g2xmc.block.CommissionBoard.sync(player);
			// Only a pending rescue survives closing the world during combat.
			dev.g2xmc.combat.CombatState.set(player.getUUID(), false);
			if (!dev.g2xmc.combat.Downed.resume(player)) dev.g2xmc.net.CombatSyncPayload.send(player);
			// Server cooldowns survive a relog; the client mirror does not.
			dev.g2xmc.skill.SkillExecutor.syncCooldowns(player);

			// Dev-only visual check: G2XMC_DEV_DEMO=1 builds a marker and a few
			// necromorphs in front of the player on join.
			if ("1".equals(System.getenv("G2XMC_DEV_DEMO"))) {
				server.execute(() -> devDemo(player));
			}
		});

		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			dev.g2xmc.entity.FieldCompanion.recall(handler.player);
			// One exit path for every way a session ends (see CombatLifecycle): it
			// clears the session tables *and* removes the effects they put on the
			// entity, so a rejoin (or another player) cannot inherit stale state.
			dev.g2xmc.combat.CombatLifecycle.exit(handler.player,
					dev.g2xmc.combat.CombatLifecycle.Reason.DISCONNECT);
			dev.g2xmc.combat.CombatEating.clear(handler.player.getUUID());
			dev.g2xmc.combat.CombatBackpack.clear(handler.player.getUUID());
			dev.g2xmc.player.StatRecompute.clear(handler.player.getUUID());
			// SEC-03: a reconnect must start with a clean request budget, not inherit
			// whatever this session had left.
			dev.g2xmc.net.RequestBudget.clear(handler.player.getUUID());
		});

		ServerPlayerEvents.AFTER_RESPAWN.register(G2Events::afterRespawn);

		// A regular level change does not fire AFTER_RESPAWN (Fabric 26.2 has a
		// separate event). Close the session, which cancels the eat, but do not
		// leave combat by itself.
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> {
			dev.g2xmc.entity.FieldCompanion.recall(player);
			dev.g2xmc.skill.KitRuntime.clear(player);
			dev.g2xmc.combat.QuickMelee.clear(player.getUUID());
			dev.g2xmc.combat.CombatBackpack.close(player);
		});

		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (source.getEntity() instanceof ServerPlayer attacker) {
				dev.g2xmc.skill.NueKit.onKill(attacker, entity);
			}
			if (entity instanceof ServerPlayer player) {
				afterPlayerDeath(player);
				return;
			}
			if (!(entity.level() instanceof ServerLevel level)) {
				return;
			}

			// Prefer the final shooter. Vanilla getKillCredit otherwise keeps an older
			// player hit ahead of a later mob hit. Delayed damage may use its live credit.
			var cause = source.getEntity();
			var creditedActor = cause instanceof ServerPlayer || cause instanceof dev.g2xmc.entity.FieldCompanion
					? cause : entity.getKillCredit();
			var unit = creditedActor instanceof dev.g2xmc.entity.FieldCompanion field ? field : null;
			if (unit != null && unit.skills() != null) unit.skills().onKill(entity);
			var credited = unit != null ? unit.leader()
					: creditedActor instanceof ServerPlayer player ? player : null;
			// Death inside a marker radius, or killed by a necromorph, converts the mob.
			boolean killedByNecromorph = source.getEntity() instanceof NecromorphMob;
			NecromorphConversion.tryConvert(level, entity, killedByNecromorph);

			// Loot for necromorphs. Currency is player-bound, so a kill pays nothing
			// directly: the only payout is the talent battle_006 (tech per kill), and
			// the scavenged ammo that drops has to be recycled at the press before it
			// becomes material (owner's ruling, 2026-12-06).
			if (entity instanceof NecromorphMob) {
				ServerPlayer killer = source.getEntity() instanceof ServerPlayer player ? player : null;
				dev.g2xmc.world.HordeField.death(level, entity.blockPosition());
				dev.g2xmc.loot.NecromorphLoot.onDeath(level, entity, killer);
			} else if (dev.g2xmc.combat.QuickMelee.hostile(entity)) {
				// Vanilla hostiles earn the two first-row kill perks, without granting mod loot twice.
				if (source.getEntity() instanceof ServerPlayer killer) {
					int tech = dev.g2xmc.loot.NecromorphLoot.techPerKill(killer);
					if (tech > 0) dev.g2xmc.player.Economy.add(dev.g2xmc.player.Profiles.get(killer),
							dev.g2xmc.data.EconomyRules.Currency.TECH, tech);
				}
				if (credited != null) dev.g2xmc.loot.S08FoodService.handleEnemyDeath(level, entity, credited, unit);
			}
			// All body types participate. Kill credit is independent of the final
			// damage source, which still governs the original ammo/tech and XP paths.
			if (entity instanceof NecromorphMob && credited != null) {
				dev.g2xmc.loot.S08FoodService.handleEnemyDeath(level, entity, credited, unit);
				dev.g2xmc.loot.GearLoot.onDeath(level, entity, credited,
						source.is(net.minecraft.world.damagesource.DamageTypes.PLAYER_ATTACK) && source.getEntity() == credited);
				dev.g2xmc.loot.CreditDrops.onKill(entity, credited);
				dev.g2xmc.block.CommissionBoard.onKill(credited, entity);
			}

			// Exp only from hostile mobs killed by a player.
			if (!(entity instanceof Mob)) return;
			if (unit != null && credited != null && dev.g2xmc.combat.QuickMelee.hostile(entity)) {
				dev.g2xmc.player.Progression.awardExp(credited, EXP_PER_KILL);
				return;
			}
			if (!(cause instanceof ServerPlayer killer)) return;
			double multiplier = entity instanceof NecromorphMob
					? dev.g2xmc.player.RewardBonuses.multiplier(killer, 47)
					: 1.0;
			// awardExp owns the level-up side effects *and* the single publish entry,
			// so the talent screen sees the new point immediately instead of after a
			// relog (the old code only re-applied attributes here).
			// Channel 47 stays on real enemy rewards, not commission or fixed-exp buys.
			dev.g2xmc.player.Progression.awardExp(killer, EXP_PER_KILL * multiplier);
		});
	}

	/** MC bands for 简易索敌雷达. Only query already loaded entities, including those behind walls. */
	public static int threatBand(ServerPlayer player) {
		if (!player.isAlive() || player.isSpectator()
				|| dev.g2xmc.player.Profiles.get(player).current().talentLevel("special_001") <= 0) return -1;
		int count = player.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
				player.getBoundingBox().inflate(50), mob -> mob.isAlive() && !player.isAlliedTo(mob)
						&& mob.distanceToSqr(player) <= 2500 && dev.g2xmc.combat.QuickMelee.hostile(mob)).size();
		return count < 3 ? 0 : count < 8 ? 1 : 2;
	}

	public static void reportThreat(ServerPlayer player) {
		int band = threatBand(player);
		if (band >= 0) player.sendOverlayMessage(Component.translatable("talent.g2xmc.threat." + band));
	}

	/** Check long-running sessions too. The ledger deduplicates awards by world day. */
	public static void tickCommissions(net.minecraft.server.MinecraftServer server) {
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			dev.g2xmc.block.CommissionBoard.onDaily(player);
		}
	}

	/** Death is immediate: close the session/eat before the respawn callback. */
	public static void afterPlayerDeath(ServerPlayer player) {
		dev.g2xmc.entity.FieldCompanion.recall(player);
		dev.g2xmc.skill.KitRuntime.clear(player);
		dev.g2xmc.player.EmergencySlot.onDeath(player);
		dev.g2xmc.combat.EmergencyTreatment.cancel(player);
		dev.g2xmc.combat.CombatBackpack.close(player);
	}

	/**
	 * Respawn hook.
	 *
	 * <p>Fabric calls this for a real death ({@code alive=false}) and for a
	 * data-preserving replacement such as a dimension change ({@code alive=true}).
	 * Only the former is a death: it ends the session and clears the running exit
	 * window plus the food timers. An alive replacement ends the session too but must
	 * keep an already-running window, otherwise crossing a dimension would silently
	 * restore fast regeneration early (P0-K/P0-L).
	 */
	public static void afterRespawn(ServerPlayer oldPlayer, ServerPlayer newPlayer, boolean alive) {
		dev.g2xmc.player.EmergencySlot.onRespawn(oldPlayer, newPlayer, alive);
		if (!alive) dev.g2xmc.talent.TalentInventory.restore(newPlayer);
		Characters.applyPassive(newPlayer);
		dev.g2xmc.combat.CombatLifecycle.exit(newPlayer, alive
				? dev.g2xmc.combat.CombatLifecycle.Reason.REPLACED
				: dev.g2xmc.combat.CombatLifecycle.Reason.RESPAWN);
		// An eat request/session must not survive death or a replacement entity.
		dev.g2xmc.combat.CombatEating.clear(newPlayer.getUUID());
		dev.g2xmc.combat.CombatBackpack.clear(newPlayer.getUUID());
		dev.g2xmc.player.Progression.publish(newPlayer);
		dev.g2xmc.block.CommissionBoard.sync(newPlayer);
		dev.g2xmc.net.CombatSyncPayload.send(newPlayer);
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
				mob -> mob instanceof NecromorphMob).forEach(net.minecraft.world.entity.Entity::discard);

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

		// Keep the player outside the larger footprint even when looking straight down.
		var base = player.blockPosition().south(16);
		if (level.getBlockState(base).isAir()) {
			dev.g2xmc.world.MarkerStructures.build(level, base);
		}
		for (var role : dev.g2xmc.entity.Variant.values()) {
			dev.g2xmc.world.NecromorphSpawner.placeNear(level, base, 4, 7, role, false,
					role == dev.g2xmc.entity.Variant.BRUTE);
		}
		// Controls: untouched vanilla mobs, to compare against the necromorphs.
		var vanillaZombie = net.minecraft.world.entity.EntityTypes.ZOMBIE.spawn(level,
				base.offset(3, 0, -7), net.minecraft.world.entity.EntitySpawnReason.EVENT);
		if (vanillaZombie != null) {
			vanillaZombie.setCustomName(net.minecraft.network.chat.Component.literal("原版僵尸"));
			vanillaZombie.setCustomNameVisible(true);
		}
		var cow = net.minecraft.world.entity.EntityTypes.COW.spawn(level,
				base.offset(-3, 0, -7), net.minecraft.world.entity.EntitySpawnReason.EVENT);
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

		var demoGun = dev.g2xmc.combat.GunState.create("light_pistol");
		demoGun.setMagazine(12);
		demoGun.setReserve(dev.g2xmc.combat.AmmoReserve.EMPTY
				.withCount(dev.g2xmc.combat.AmmoKind.DEF, 48));
		dev.g2xmc.combat.WeaponSlots.assign(player, 0, demoGun);
		dev.g2xmc.player.Economy.add(demoProfile, dev.g2xmc.data.EconomyRules.Currency.SCRAP, 64);

		player.sendSystemMessage(net.minecraft.network.chat.Component.literal("[demo] marker + necromorphs spawned"));
	}
}
