package dev.g2xmc;

import dev.g2xmc.combat.BossBars;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.command.G2Commands;
import dev.g2xmc.event.G2Events;
import dev.g2xmc.net.SkillCastPayload;
import dev.g2xmc.net.WeaponHudPayload;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.entity.G2Entities;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.world.PatrolSpawner;
import dev.g2xmc.skill.SkillExecutor;
import dev.g2xmc.net.GrowthActionPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common entrypoint of the G2 x Minecraft slice.
 *
 * <p>The slice deliberately keeps every subsystem behind a small interface so the
 * full design (see {@code docs/}) can grow in place: registry, profile, skills,
 * progression, combat, noise.
 */
public final class G2xmc implements ModInitializer {
	public static final String MOD_ID = "g2xmc";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		// Fail fast with a clear message if a definition table is missing/broken,
		// before any registry or item touches it.
		dev.g2xmc.data.GameplayData.init();
		G2Components.init();
		dev.g2xmc.combat.SlidePose.init();
		dev.g2xmc.combat.Downed.init();
		dev.g2xmc.skill.SkillTimers.init();
		dev.g2xmc.talent.TalentActions.init();
		G2Items.init();
		dev.g2xmc.combat.WeaponSounds.init();
		dev.g2xmc.world.NoiseHordes.init();
		dev.g2xmc.equipment.GearFactory.init();
		dev.g2xmc.loot.GearLoot.init();
		dev.g2xmc.loot.ArmoryFinds.init();
		// 7.5 get_ECO_map: field-site chest credits, player-only (never a hopper).
		dev.g2xmc.loot.CreditDrops.init();
		dev.g2xmc.block.TanukiShop.init();
		// Legacy currency items are resolved after item registration, so a bad id in
		// economy.json fails at startup instead of leaving stacks unconvertible.
		dev.g2xmc.player.Economy.init();
		G2Blocks.init();
		G2Entities.init();
		BossBars.init();
		ServerState.init();
		// S6-2 (D101): load config/g2xmc-server.json on logical-server startup and
		// install the hearing/noise configuration. Nothing is read on the client.
		dev.g2xmc.config.ServerConfig.init();
		Profiles.init();
		dev.g2xmc.player.TechDataUse.init();
		dev.g2xmc.equipment.GearSlots.init();
		dev.g2xmc.equipment.WornGear.init();
		dev.g2xmc.player.BackpackStorage.init();
		dev.g2xmc.equipment.GearBackpackMenu.init();
		dev.g2xmc.equipment.GearMenu.init();
		dev.g2xmc.block.AmmoMenu.init();
		dev.g2xmc.equipment.VanillaArmorEntryNetwork.init();
		G2Events.init();
		// S6-3 (D102): a hit gives retaliation priority over search/return via the
		// logical-server Fabric damage event (ServerLivingEntityEvents.AFTER_DAMAGE).
		dev.g2xmc.hearing.HearingController.init();
		G2Commands.init();
		dev.g2xmc.workstation.WorkstationBootstrap.init();

		PayloadTypeRegistry.serverboundPlay().register(SkillCastPayload.TYPE, SkillCastPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(dev.g2xmc.net.CombatActionPayload.TYPE,
				dev.g2xmc.net.CombatActionPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(dev.g2xmc.net.DodgePayload.TYPE,
				dev.g2xmc.net.DodgePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(dev.g2xmc.net.TalentSpendPayload.TYPE,
				dev.g2xmc.net.TalentSpendPayload.CODEC);
		dev.g2xmc.net.GearOpenPayload.init();
		PayloadTypeRegistry.serverboundPlay().register(GrowthActionPayload.TYPE, GrowthActionPayload.CODEC);
		dev.g2xmc.combat.CombatBackpackMenu.init();
		dev.g2xmc.player.EmergencySlot.init();
		dev.g2xmc.skill.EmergencyBonuses.init();
		dev.g2xmc.player.InventoryEmergencySlotServer.init();
		dev.g2xmc.combat.CombatBackpackNetwork.init();
		// D123: real disassembly workstation menu + bounded C2S intent.
		dev.g2xmc.player.DisassemblyMenu.init();
		dev.g2xmc.player.DisassemblyNetwork.init();
		dev.g2xmc.registry.FacilityItems.init();
		dev.g2xmc.world.camp.StarterCamp.init();
		dev.g2xmc.world.camp.CampMenu.init();
		dev.g2xmc.world.camp.SignalCompassItem.init();
		dev.g2xmc.world.camp.ArmoryMenu.init();
		dev.g2xmc.world.camp.MemberStationMenu.init();
		dev.g2xmc.player.MemberSwitchDebug.init();
		// S4-4b-1: install/remove intents. The channels are registered here, but the
		// receiver refuses every request until the opt-in property and the operator
		// permission are both present (see AttachmentNetwork#clientEntryAllowed).
		dev.g2xmc.attachment.AttachmentNetwork.init();
		dev.g2xmc.attachment.AttachmentChestLoot.init();
		PayloadTypeRegistry.clientboundPlay().register(dev.g2xmc.net.SkillCooldownPayload.TYPE, dev.g2xmc.net.SkillCooldownPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(dev.g2xmc.net.ProfileSyncPayload.TYPE, dev.g2xmc.net.ProfileSyncPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(dev.g2xmc.net.CombatSyncPayload.TYPE,
				dev.g2xmc.net.CombatSyncPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(WeaponHudPayload.TYPE, WeaponHudPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(
				dev.g2xmc.net.CombatResourcesPayload.TYPE, dev.g2xmc.net.CombatResourcesPayload.CODEC);
		// S5-3 (D97): the read-only noise window for the debug HUD. Registered on both
		// sides by this common initialiser, and server-to-client only -- no receiver is
		// registered for it, so a client cannot use it to change anything.
		PayloadTypeRegistry.clientboundPlay().register(dev.g2xmc.net.NoiseHudPayload.TYPE,
				dev.g2xmc.net.NoiseHudPayload.CODEC);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			WeaponHudPayload.forget(handler.player);
			dev.g2xmc.net.CombatResourcesPayload.forget(handler.player);
			dev.g2xmc.noise.NoiseHud.forget(handler.player);
		});
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> {
			// A dimension transition rebuilds the client level without replacing the connection.
			WeaponHudPayload.forget(player);
			WeaponHudPayload.sendIfChanged(player, CombatState.isActive(player.getUUID()));
			dev.g2xmc.net.CombatResourcesPayload.forget(player);
			dev.g2xmc.net.CombatResourcesPayload.sendIfChanged(player,
					CombatState.isActive(player.getUUID()));
			// The new level is a new client-side world; the noise window it was shown
			// belongs to the old one, so the next refresh has to send a full window.
			dev.g2xmc.noise.NoiseHud.forget(player);
		});
		PayloadTypeRegistry.clientboundPlay().register(dev.g2xmc.net.DailyTracker.TYPE, dev.g2xmc.net.DailyTracker.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(dev.g2xmc.net.ShotHitPayload.TYPE, dev.g2xmc.net.ShotHitPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(dev.g2xmc.net.RadarSweep.TYPE, dev.g2xmc.net.RadarSweep.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(dev.g2xmc.net.DangerZonePayload.TYPE,
				dev.g2xmc.net.DangerZonePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(dev.g2xmc.net.TalentSyncPayload.TYPE,
				dev.g2xmc.net.TalentSyncPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(dev.g2xmc.net.CombatEatProgressPayload.TYPE,
				dev.g2xmc.net.CombatEatProgressPayload.CODEC);
		dev.g2xmc.combat.WeaponAimState.init();
		PayloadTypeRegistry.clientboundPlay().register(dev.g2xmc.net.AimPayload.TYPE, dev.g2xmc.net.AimPayload.CODEC);
		dev.g2xmc.net.MotionCuePayload.init();
		// Security audit SEC-03: every C2S handler checks a per-player, per-channel
		// budget before doing any business work. A refused request is dropped
		// silently -- the point is to stop the server spending profile and catalogue
		// cost on a flood, so answering would defeat it.
		//
		// What this is not (issue #25): a connection-level rate limit. The packet
		// has already been decoded and this handler is already running on the server
		// thread. The budget bounds the expensive path (profile lookups, catalogue
		// queries, damage resolution), not the byte rate; that belongs to the server
		// and transport settings. Cheap format checks therefore run first, and the
		// token is taken before anything that touches a registry.
		ServerPlayNetworking.registerGlobalReceiver(SkillCastPayload.TYPE, (payload, context) ->
				context.server().execute(() -> {
					var player = context.player();
					// A release only ends this player's own channel. Never lose it to the cast rate limit.
					if (payload.slot() == SkillCastPayload.RELEASE_BEAM) {
						SkillExecutor.releaseBeam(player);
						return;
					}
					if (!dev.g2xmc.combat.CombatState.isActive(player.getUUID())
							|| payload.slot() < 0 || payload.slot() > 1) return;
					if (!dev.g2xmc.net.RequestBudget.tryConsume(player.getUUID(),
							player.level().getGameTime(), dev.g2xmc.net.RequestBudget.Channel.SKILL)) {
						return;
					}
					var def = dev.g2xmc.character.Characters.of(dev.g2xmc.player.Profiles.get(player).active);
					String id = dev.g2xmc.skill.SkillLayout.skillAt(def.skills(), payload.slot());
					if (id != null) {
						SkillExecutor.cast(player, id);
					}
				}));

		ServerPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.CombatActionPayload.TYPE, (payload, context) ->
				context.server().execute(() -> {
					var player = context.player();
					// Fire has its own, much larger budget: an automatic weapon sends one
					// intent per client tick, and sharing a bucket with the control
					// actions would drop shots and starve reload/aim/swap (review SEC-03).
					var channel = payload.action() == dev.g2xmc.net.CombatActionPayload.FIRE
							? dev.g2xmc.net.RequestBudget.Channel.FIRE
							: dev.g2xmc.net.RequestBudget.Channel.CONTROL;
					if (!dev.g2xmc.net.RequestBudget.tryConsume(player.getUUID(),
							player.level().getGameTime(), channel)) {
						return;
					}
					dev.g2xmc.combat.CombatNetwork.handle(player, payload);
				}));
		ServerPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.DodgePayload.TYPE, (payload, context) ->
				context.server().execute(() -> {
					var player = context.player();
					if (!dev.g2xmc.net.RequestBudget.tryConsume(player.getUUID(),
							player.level().getGameTime(), dev.g2xmc.net.RequestBudget.Channel.DODGE)) {
						return;
					}
					dev.g2xmc.combat.CombatRoll.act(player, true);
				}));
		ServerPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.TalentSpendPayload.TYPE, (payload, context) ->
				context.server().execute(() -> {
					// Cheap format check first: it touches no registry, so a malformed
					// packet is dropped without spending a token.
					if (!payload.hasValidFormat()) {
						return;
					}
					var player = context.player();
					if (!dev.g2xmc.net.RequestBudget.tryConsume(player.getUUID(),
							player.level().getGameTime(), dev.g2xmc.net.RequestBudget.Channel.TALENT)) {
						return;
					}
					// Growth is out-of-combat only; the talent page keeps its
					// existing packet and re-checks the same state here.
					if (!player.isAlive() || player.isSpectator()
							|| dev.g2xmc.combat.CombatState.isActive(player.getUUID())
							|| dev.g2xmc.combat.Downed.isDowned(player)) {
						player.sendSystemMessage(Component.literal("战斗外才能分配天赋"));
						return;
					}
					// The catalogue lookup is business work and happens only after the
					// token, which is the ordering the issue #25 review asked for.
					if (!payload.isKnownTalent()) {
						return;
					}
					var result = dev.g2xmc.talent.TalentProgression.spend(player, payload.talentId());
					var def = dev.g2xmc.data.GameplayData.talent(payload.talentId());
					dev.g2xmc.talent.TalentProgression.notify(player, result,
							def == null ? payload.talentId() : def.name());
				}));
		ServerPlayNetworking.registerGlobalReceiver(GrowthActionPayload.TYPE, (payload, context) ->
				context.server().execute(() -> {
					if (!payload.hasValidFormat()) {
						return;
					}
					var player = context.player();
					if (!dev.g2xmc.net.RequestBudget.tryConsume(player.getUUID(),
							player.level().getGameTime(), dev.g2xmc.net.RequestBudget.Channel.TALENT)) {
						return;
					}
					dev.g2xmc.player.GrowthActions.handle(player, payload);
				}));

		dev.g2xmc.combat.CombatInteractionLock.init();
		// Damage takeover + downed state (B4). Registered after the interaction
		// lock so its UseEntity callback only sees revives that got through.
		dev.g2xmc.combat.CombatDamage.init();

		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
			PatrolSpawner.onServerTick(server);
			// Danger zones are per-level (they use the level's game time), so they
			// advance with each world tick rather than the server tick counter.
			for (var level : server.getAllLevels()) {
				dev.g2xmc.combat.DangerZones.tick(level);
			}
			// S6-2 (D101): advance tracked alert states and discover nearby bodies for
			// weak vision. Only tracked bodies and bodies around living players are
			// visited, never every entity in the world; sounds never set a target.
			dev.g2xmc.hearing.HearingController.tick(server);
			// Backpack session/eating (S3a/S3b) advances one tick per server tick for
			// every player; the map lookup is a no-op otherwise. The session tick runs
			// first so an expired session cancels the eat before it can complete.
			for (var level : server.getAllLevels()) {
				for (var player : level.players()) {
					dev.g2xmc.combat.CombatBackpack.tick(player);
					dev.g2xmc.combat.CombatEating.tick(player);
				}
			}
			// S5-3 (D97): the read-only noise window for the debug HUD. Called every
			// tick so the 20-tick cap is decided per connection rather than by the
			// caller's modulo, and so a window that changed right after a send goes out
			// on the first tick that is allowed rather than up to a second late. The
			// default configuration (property unset) costs one property read per player
			// per tick and writes nothing.
			for (var level : server.getAllLevels()) {
				for (var player : level.players()) {
					dev.g2xmc.noise.NoiseHud.tick(player);
				}
			}
			// Equipment-granted stat points have no change event, so poll them on a
			// throttle and recompute only when the fingerprint actually moved.
			if (server.getTickCount() % dev.g2xmc.player.StatRecompute.PERIOD_TICKS == 0) {
				for (var level : server.getAllLevels()) {
					for (var player : level.players()) {
						dev.g2xmc.player.StatRecompute.tick(player);
					}
				}
			}
			java.util.List<net.minecraft.server.level.ServerPlayer> expired = null;
			// Combat pools (stamina/shield/pain) advance every tick, but only for
			// players actually in combat mode: outside it the bars are inert.
			for (var level : server.getAllLevels()) {
				for (var player : level.players()) {
					if (dev.g2xmc.combat.CombatState.isActive(player.getUUID())) {
						// Hunger and saturation are no longer frozen (issue #38); the food
						// regeneration limit runs from the FoodData tick mixin instead.
						dev.g2xmc.combat.G2Armor.tick(player);
						// Aim raise and recoil recovery advance with the same tick as the
						// pools, so a paused single-player game freezes all of them together.
						dev.g2xmc.combat.AimState.tick(player);
						dev.g2xmc.combat.Recoil.tick(player);
						dev.g2xmc.combat.WeaponSwap.tick(player);
						dev.g2xmc.combat.WeaponAimState.tick(player);
						dev.g2xmc.combat.QuickMelee.tick(player, level.getGameTime());
						if (dev.g2xmc.combat.Downed.isDowned(player)) {
							// A downed player is stable: the pain drain must not finish them
							// off while the revive window is open.
							if (dev.g2xmc.combat.Downed.tick(player)) {
								if (expired == null) expired = new java.util.ArrayList<>();
								expired.add(player);
							}
						} else {
							dev.g2xmc.combat.CombatRoll.tick(player);
							dev.g2xmc.combat.TacticalVault.tick(player);
							dev.g2xmc.combat.CombatResources.tick(player);
							dev.g2xmc.skill.KitRuntime.tick(player);
						}
						// The HUD bars move with regeneration and the hunger-scaled cap, not
						// only on actions; five ticks keeps the numbers live without
						// flooding the connection. Only the small resource companion is
						// re-sent, and only when its values changed.
						if (server.getTickCount() % 5 == 0) {
							dev.g2xmc.net.CombatResourcesPayload.sendIfChanged(player, true);
						}
					}
				}
			}
			if (expired != null) expired.forEach(dev.g2xmc.combat.Downed::expire);
			if (server.getTickCount() % 10 == 0) {
				BossBars.tick();
			}
		});

		LOGGER.info("[{}] minimal slice initialised", MOD_ID);
	}
}
