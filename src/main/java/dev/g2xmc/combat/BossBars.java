package dev.g2xmc.combat;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import dev.g2xmc.entity.Necromorphs;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

/** One boss bar per boss-tier necromorph, shown to players within 48 blocks. */
public final class BossBars {
	private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
	private static final Set<Mob> TRACKED = Collections.newSetFromMap(new WeakHashMap<>());
	private static final double RANGE = 48.0;

	private BossBars() {
	}

	/**
	 * Binds the bar to entity load/unload rather than to the instance that
	 * happened to exist when the boss was created.
	 *
	 * <p>A chunk reload (or a server restart) rebuilds the entity from NBT: the
	 * boss tag survives, the tracking set does not. Without this hook the bar
	 * was simply gone until the boss was killed and re-summoned.
	 */
	public static void init() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> onLoad(entity));
		ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> onUnload(entity));
	}

	static void onLoad(Entity entity) {
		if (entity instanceof Mob mob && Necromorphs.isBoss(mob)) {
			track(mob);
			update(mob);
		}
	}

	/**
	 * Unloading a chunk calls {@code Entity#setRemoved(UNLOADED_TO_CHUNK)}, not
	 * {@code Entity#remove}, so an override in the entity class never fires here.
	 * Without this the bar would stay on screen, frozen, after its boss left the
	 * loaded area.
	 */
	static void onUnload(Entity entity) {
		if (entity instanceof Mob mob) {
			TRACKED.remove(mob);
		}
		remove(entity.getUUID());
	}

	public static void track(Mob entity) {
		TRACKED.add(entity);
	}

	public static void tick() {
		TRACKED.removeIf(mob -> {
			if (!mob.isAlive() || mob.isRemoved()) {
				// Goes through remove() so bars of body types that do not override
				// Entity#remove are dropped as well.
				remove(mob.getUUID());
				return true;
			}
			return false;
		});
		for (Mob mob : TRACKED) {
			update(mob);
		}
	}

	public static void update(Mob entity) {
		if (!(entity.level() instanceof ServerLevel level) || !Necromorphs.isBoss(entity)) {
			return;
		}
		ServerBossEvent bar = BARS.computeIfAbsent(entity.getUUID(), id -> new ServerBossEvent(
				id,
				Component.literal("尸变体·首领"),
				BossEvent.BossBarColor.PURPLE,
				BossEvent.BossBarOverlay.NOTCHED_10));
		bar.setProgress(Math.max(0.0f, Math.min(1.0f, entity.getHealth() / entity.getMaxHealth())));
		// Drop viewers that left the range or the dimension: iterating
		// level.players() alone never sees a player who changed level.
		for (ServerPlayer viewer : List.copyOf(bar.getPlayers())) {
			if (viewer.level() != level || viewer.distanceToSqr(entity) > RANGE * RANGE) {
				bar.removePlayer(viewer);
			}
		}
		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(entity) <= RANGE * RANGE) {
				bar.addPlayer(player);
			}
		}
	}

	public static void remove(UUID id) {
		ServerBossEvent bar = BARS.remove(id);
		if (bar != null) {
			bar.removeAllPlayers();
		}
	}

	/**
	 * Drops every bar and returns how many were held.
	 *
	 * <p>Bars are keyed by entity UUID and each one keeps its viewers referenced.
	 * In a measured shutdown the entity unload path had already removed them, so
	 * this is an invariant rather than the only cleanup: any future path that
	 * stops the server without unloading entities would otherwise pin the old
	 * {@code ServerPlayer}s (and what they reference) for the JVM's lifetime.
	 */
	public static int clear() {
		int dropped = BARS.size();
		for (ServerBossEvent bar : BARS.values()) {
			bar.removeAllPlayers();
		}
		BARS.clear();
		TRACKED.clear();
		return dropped;
	}

	/** Test / diagnostic hook: the live bar of a boss, or {@code null} when none is shown. */
	public static ServerBossEvent bar(UUID bossId) {
		return BARS.get(bossId);
	}
}
