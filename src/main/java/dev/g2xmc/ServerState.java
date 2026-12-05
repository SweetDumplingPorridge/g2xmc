package dev.g2xmc;

import dev.g2xmc.combat.BossBars;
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
	}

	/**
	 * Drops all server-scoped static state and logs what was dropped, so a
	 * shutdown in a dev run is evidence that the hook actually fired.
	 */
	public static void reset(MinecraftServer server) {
		int markers = MarkerRegistry.clear();
		int bars = BossBars.clear();
		int cooldowns = SkillExecutor.clearCooldowns();
		G2xmc.LOGGER.info("[{}] server stopped: dropped {} markers, {} boss bars, {} skill cooldown holders",
				G2xmc.MOD_ID, markers, bars, cooldowns);
	}
}
