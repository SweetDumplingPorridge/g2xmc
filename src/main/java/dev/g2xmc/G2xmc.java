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
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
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
		G2Items.init();
		// Legacy currency items are resolved after item registration, so a bad id in
		// economy.json fails at startup instead of leaving stacks unconvertible.
		dev.g2xmc.player.Economy.init();
		G2Blocks.init();
		G2Entities.init();
		BossBars.init();
		ServerState.init();
		Profiles.init();
		G2Events.init();
		G2Commands.init();

		PayloadTypeRegistry.serverboundPlay().register(SkillCastPayload.TYPE, SkillCastPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(dev.g2xmc.net.CombatActionPayload.TYPE,
				dev.g2xmc.net.CombatActionPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(dev.g2xmc.net.DodgePayload.TYPE,
				dev.g2xmc.net.DodgePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(dev.g2xmc.net.TalentSpendPayload.TYPE,
				dev.g2xmc.net.TalentSpendPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(dev.g2xmc.net.CombatBackpackOpenPayload.TYPE,
				dev.g2xmc.net.CombatBackpackOpenPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(dev.g2xmc.net.CombatBackpackClosePayload.TYPE,
				dev.g2xmc.net.CombatBackpackClosePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(dev.g2xmc.net.CombatEatPayload.TYPE,
				dev.g2xmc.net.CombatEatPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(dev.g2xmc.net.SkillCooldownPayload.TYPE, dev.g2xmc.net.SkillCooldownPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(dev.g2xmc.net.ProfileSyncPayload.TYPE, dev.g2xmc.net.ProfileSyncPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(dev.g2xmc.net.CombatSyncPayload.TYPE,
				dev.g2xmc.net.CombatSyncPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(WeaponHudPayload.TYPE, WeaponHudPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(
				dev.g2xmc.net.CombatResourcesPayload.TYPE, dev.g2xmc.net.CombatResourcesPayload.CODEC);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
			WeaponHudPayload.forget(handler.player);
			dev.g2xmc.net.CombatResourcesPayload.forget(handler.player);
		});
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> {
			// A dimension transition rebuilds the client level without replacing the connection.
			WeaponHudPayload.forget(player);
			WeaponHudPayload.sendIfChanged(player, CombatState.isActive(player.getUUID()));
			dev.g2xmc.net.CombatResourcesPayload.forget(player);
			dev.g2xmc.net.CombatResourcesPayload.sendIfChanged(player,
					CombatState.isActive(player.getUUID()));
		});
		PayloadTypeRegistry.clientboundPlay().register(dev.g2xmc.net.DangerZonePayload.TYPE,
				dev.g2xmc.net.DangerZonePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(dev.g2xmc.net.TalentSyncPayload.TYPE,
				dev.g2xmc.net.TalentSyncPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(dev.g2xmc.net.CombatEatProgressPayload.TYPE,
				dev.g2xmc.net.CombatEatProgressPayload.CODEC);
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
					if (!dev.g2xmc.net.RequestBudget.tryConsume(player.getUUID(),
							player.level().getGameTime(), dev.g2xmc.net.RequestBudget.Channel.SKILL)) {
						return;
					}
					var def = dev.g2xmc.character.Characters.of(dev.g2xmc.player.Profiles.get(player).active);
					int slot = payload.slot();
					if (slot >= 0 && slot < def.skills().size()) {
						SkillExecutor.cast(player, def.skills().get(slot));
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
		// S3b: the session is opened by an explicit client intent and its lifetime
		// is owned by the server. Opening is budgeted; closing is not, so a flooded
		// budget can never strand a session (it also expires after 30 s).
		ServerPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.CombatBackpackOpenPayload.TYPE,
				(payload, context) ->
						context.server().execute(() -> {
							var player = context.player();
							// Default-closed C2S entry: a normal player cannot open a session.
							if (!dev.g2xmc.combat.CombatBackpack.clientEntryAllowed(player)) {
								return;
							}
							if (!dev.g2xmc.net.RequestBudget.tryConsume(player.getUUID(),
									player.level().getGameTime(),
									dev.g2xmc.net.RequestBudget.Channel.BACKPACK)) {
								return;
							}
							dev.g2xmc.combat.CombatBackpack.open(player);
						}));
		ServerPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.CombatBackpackClosePayload.TYPE,
				(payload, context) ->
						context.server().execute(() ->
								dev.g2xmc.combat.CombatBackpack.close(context.player())));
		ServerPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.CombatEatPayload.TYPE, (payload, context) ->
				context.server().execute(() -> {
					// The format check touches no registry and runs before the token.
					if (!payload.hasValidFormat()) {
						return;
					}
					var player = context.player();
					if (!dev.g2xmc.combat.CombatBackpack.clientEntryAllowed(player)) {
						return;
					}
					if (!dev.g2xmc.net.RequestBudget.tryConsume(player.getUUID(),
							player.level().getGameTime(), dev.g2xmc.net.RequestBudget.Channel.EAT)) {
						return;
					}
					dev.g2xmc.combat.CombatEating.start(player, payload.slot(), payload.requestId(),
							payload.expectedItem());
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
			// Backpack session/eating (S3a/S3b) advances one tick per server tick for
			// every player; the map lookup is a no-op otherwise. The session tick runs
			// first so an expired session cancels the eat before it can complete.
			for (var level : server.getAllLevels()) {
				for (var player : level.players()) {
					dev.g2xmc.combat.CombatBackpack.tick(player);
					dev.g2xmc.combat.CombatEating.tick(player);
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
						if (dev.g2xmc.combat.Downed.isDowned(player)) {
							// A downed player is stable: the pain drain must not finish them
							// off while the revive window is open.
							if (dev.g2xmc.combat.Downed.tick(player)) {
								dev.g2xmc.combat.Downed.kill(player);
							}
						} else {
							dev.g2xmc.combat.CombatResources.tick(player);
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
			if (server.getTickCount() % 10 == 0) {
				BossBars.tick();
			}
		});

		LOGGER.info("[{}] minimal slice initialised", MOD_ID);
	}
}
