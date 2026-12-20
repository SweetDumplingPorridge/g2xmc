package dev.g2xmc;

import dev.g2xmc.combat.BossBars;
import dev.g2xmc.combat.CombatRoll;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.FireRateGate;
import dev.g2xmc.skill.SkillExecutor;
import dev.g2xmc.world.MarkerRegistry;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.MinecraftServer;

/**
 * Lifetime of the server-scoped static tables.
 *
 * <p>{@link MarkerRegistry}, {@link BossBars} and {@link SkillExecutor} keep their
 * state in static collections because entity and tick callbacks need to reach it
 * without threading a context object through every call. A client JVM hosts one
 * integrated server per world while the mod's statics live across "quit to title
 * -> load another world", so every table needs a stated end of life.
 *
 * <p>Measurement (dev server, 2026-12-05): markers and boss bars were already gone
 * by the time the server stopped — chunk unload unregisters the block entities and
 * the entity unload path drops the bars. The skill cooldown table was the one with
 * no removal path at all: it is keyed by player UUID and survives a disconnect, so
 * the next world would start with the previous world's cooldowns running. The
 * reset below covers all three anyway, so the lifetime is one explicit statement
 * instead of an emergent property of the unload path.
 */
public final class ServerState {
	private ServerState() {
	}

	public static void init() {
		ServerLifecycleEvents.SERVER_STOPPED.register(ServerState::reset);
		// Two-phase real-server acceptance; a no-op unless this JVM was started for it and
		// its run directory asks for it.
		if (Boolean.getBoolean("g2xmc.campAcceptance")) {
			dev.g2xmc.gametest.CampAcceptanceHarness.registerIfRequested();
		}
		// Settlement recovery must run before anything can buy (issue #31): the kernel
		// replays recorded intents without re-reading the ledger, so a stale free intent
		// finished after a newer purchase would issue a second entitlement.
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			dev.g2xmc.world.camp.CampPurchases.recover(server);
		});
	}

	/**
	 * Drops all server-scoped static state and logs what was dropped, so a
	 * shutdown in a dev run is evidence that the hook actually fired.
	 */
	public static void reset(MinecraftServer server) {
		int markers = MarkerRegistry.clear();
		int bars = BossBars.clear();
		int cooldowns = SkillExecutor.clearCooldowns();
		int combat = CombatState.clearAll();
		int fireGates = FireRateGate.clearAll();
		int rolls = CombatRoll.clearAll();
		int swaps = dev.g2xmc.combat.WeaponSwap.clearAll();
		int aims = dev.g2xmc.combat.AimState.clearAll();
		int recoils = dev.g2xmc.combat.Recoil.clearAll();
		int melee = dev.g2xmc.combat.QuickMelee.clearAll();
		int zones = dev.g2xmc.combat.DangerZones.clear();
		int statCaches = dev.g2xmc.player.StatRecompute.clearAll();
		int sessions = dev.g2xmc.combat.CombatSession.clearAll();
		int pools = dev.g2xmc.combat.CombatResources.clearAll();
		int plates = dev.g2xmc.combat.G2Armor.clearAll();
		int downed = dev.g2xmc.combat.Downed.clearAll();
		int budgets = dev.g2xmc.net.RequestBudget.clearAll();
		int alerts = dev.g2xmc.hearing.HearingController.clear();
		int noise = dev.g2xmc.noise.NoiseBus.clear();
		dev.g2xmc.config.ServerConfig.reset();
		int noiseHud = dev.g2xmc.noise.NoiseHud.clearAll();
		int foodTimers = dev.g2xmc.combat.FoodTimers.clearAll();
		int eating = dev.g2xmc.combat.CombatEating.clearAll();
		int backpacks = dev.g2xmc.combat.CombatBackpack.clearAll();
		G2xmc.LOGGER.info("[{}] server stopped: dropped {} markers, {} boss bars, {} skill cooldown holders, "
				+ "{} combat states, {} fire gates, {} roll cooldowns, {} weapon swaps, {} aim states, "
				+ "{} recoil stacks, {} melee cooldowns, {} danger zones, {} stat caches, "
				+ "{} combat sessions, {} combat pools, {} armour plates, {} downed states, "
				+ "{} request-budget holders, {} alert states, {} noise records, {} noise HUD windows, "
				+ "{} food timers, {} eat requests, {} backpack sessions",
				G2xmc.MOD_ID, markers, bars, cooldowns, combat, fireGates, rolls, swaps, aims, recoils, melee,
				zones, statCaches, sessions, pools, plates, downed, budgets, alerts, noise, noiseHud,
				foodTimers, eating, backpacks);
	}
}
