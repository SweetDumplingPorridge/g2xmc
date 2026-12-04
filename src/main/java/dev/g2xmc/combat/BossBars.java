package dev.g2xmc.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.entity.Necromorphs;
import net.minecraft.world.entity.Mob;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;

/** One boss bar per boss-tier necromorph, shown to players within 48 blocks. */
public final class BossBars {
	private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
	private static final java.util.Set<Mob> TRACKED = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
	private static final double RANGE = 48.0;

	private BossBars() {
	}

	public static void track(Mob entity) {
		TRACKED.add(entity);
	}

	public static void tick() {
		TRACKED.removeIf(mob -> !mob.isAlive() || mob.isRemoved());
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
		for (ServerPlayer player : level.players()) {
			if (player.distanceToSqr(entity) <= RANGE * RANGE) {
				bar.addPlayer(player);
			} else {
				bar.removePlayer(player);
			}
		}
	}

	public static void remove(UUID id) {
		ServerBossEvent bar = BARS.remove(id);
		if (bar != null) {
			bar.removeAllPlayers();
		}
	}
}
