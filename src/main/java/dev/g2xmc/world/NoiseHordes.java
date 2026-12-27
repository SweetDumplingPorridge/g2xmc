package dev.g2xmc.world;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.Downed;
import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.entity.Variant;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.world.camp.CampPurchases;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Short-lived, shared listening areas. No saved cooldowns, global noise history scans or chunk tickets. */
public final class NoiseHordes {
	private static final int AREA = 48;
	static final AttachmentType<List<NoiseHordes>> AREAS = AttachmentRegistry
			.<List<NoiseHordes>>builder().buildAndRegister(G2xmc.id("noise_areas"));
	private static final Holder<SoundEvent> HOWL = sound("horde");
	private static final Holder<SoundEvent> ECHO = sound("horde_echo");

	private final HordePressure pressure = new HordePressure();
	private BlockPos center;
	private NoiseBus.HistoryEntry call;
	private int remaining;
	private long nextGroup;
	private boolean warned;

	private NoiseHordes(BlockPos center) {
		this.center = center;
	}

	private static Holder<SoundEvent> sound(String name) {
		var id = G2xmc.id(name);
		return Registry.registerForHolder(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createFixedRangeEvent(id, 72));
	}

	public static void init() {
		ServerTickEvents.END_LEVEL_TICK.register(NoiseHordes::tick);
		PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, entity) -> {
			if (world instanceof ServerLevel level && player instanceof ServerPlayer miner
					&& state.getDestroySpeed(level, pos) >= 1.5f && vulnerable(miner)) {
				NoiseBus.emit(level, NoiseEvent.ofPlayer(miner, NoiseKind.BLOCK, .65));
			}
		});
	}

	static boolean enabled(ServerLevel level) {
		return level.getDifficulty() != Difficulty.PEACEFUL && level.getGameRules().get(GameRules.SPAWN_MOBS);
	}

	static boolean vulnerable(ServerPlayer player) {
		return player.isAlive() && !player.isSpectator() && !player.isCreative() && !Downed.isDowned(player);
	}

	/** Record only player actions. Enemy explosions, alarm sounds and taking hits cannot feed the cycle. */
	public static void hear(ServerLevel level, NoiseBus.HistoryEntry entry) {
		var snapshot = entry.snapshot();
		var event = snapshot.event();
		if (event.source().isEmpty() || snapshot.radius() <= 0 || !event.dimension().equals(level.dimension().identifier())) return;
		switch (event.kind()) {
			case FIRE, SKILL, EXPLOSION, BLOCK -> { }
			default -> { return; }
		}
		var config = ServerConfig.current().noise();
		if (config.hordeCap() == 0 || !enabled(level)
				|| !(level.getPlayerByUUID(event.source().get()) instanceof ServerPlayer player)
				|| !vulnerable(player)) return;
		BlockPos pos = BlockPos.containing(event.position());
		if (!level.hasChunkAt(pos) || inCamp(level, pos)) return;

		List<NoiseHordes> areas = level.getAttachedOrCreate(AREAS, ArrayList::new);
		NoiseHordes nearest = null;
		double distance = AREA * AREA;
		for (var area : areas) {
			double d = pos.distSqr(area.center);
			if (d <= distance) {
				nearest = area;
				distance = d;
			}
		}
		if (nearest == null) {
			nearest = new NoiseHordes(pos);
			areas.add(nearest);
		}
		int tier = PatrolSpawner.tier(level, pos);
		boolean night = PatrolSpawner.isPatrolNight(level) || level.isThundering();
		double threshold = HordePressure.threshold(config, night, tier);
		// The default 1.0 shot has radius 8 * 1.4. The resolved radius already includes
		// muzzle, equipment and noise weights. Do not apply them a second time.
		if (nearest.pressure.add(entry.gameTime(), snapshot.radius() / 11.2, threshold)) {
			nearest.center = pos;
			nearest.pressure.trigger(entry.gameTime(), config.hordeCooldownTicks());
			nearest.call = entry;
			nearest.nextGroup = entry.gameTime();
			nearest.remaining = (night ? 10 : 6) + tier * 2;
			nearest.warned = false;
		}
	}

	static void tick(ServerLevel level) {
		tick(level, level.getGameTime());
	}

	static void tick(ServerLevel level, long now) {
		var areas = level.getAttached(AREAS);
		if (areas == null) return;
		if (!enabled(level) || ServerConfig.current().noise().hordeCap() == 0) {
			level.removeAttached(AREAS);
			return;
		}
		for (var area : areas) {
			if (area.call != null && now >= area.nextGroup) area.dispatch(level, now);
		}
		if (now % 20 == 0) {
			areas.removeIf(area -> area.call == null && area.pressure.expired(now));
			if (areas.isEmpty()) level.removeAttached(AREAS);
		}
	}

	/** Spawn on loaded ground in two groups, converging on the last loud position, not the player. */
	private void dispatch(ServerLevel level, long now) {
		if (!level.hasChunkAt(center) || inCamp(level, center) || level.players().stream()
				.noneMatch(p -> vulnerable(p) && p.blockPosition().closerThan(center, AREA))) {
			call = null;
			return;
		}
		boolean secondGroup = warned;
		boolean outside = openColumn(level, center);
		int count = Math.min(available(level, center, ServerConfig.current().noise().hordeCap()),
				warned ? remaining : (remaining + 1) / 2);
		double phase = level.getRandom().nextDouble() * Math.PI * 2;
		double arc = Math.PI * 2 / Math.max(1, count);
		int spawned = 0;
		for (int i = 0; i < count; i++) {
			Variant role = i % 4 == 1 ? Variant.LEAPER : i == 4 ? Variant.RANGED : Variant.MELEE;
			Mob mob = NecromorphSpawner.spawnNear(level, center, 15, 23, role, false, false,
					feet -> safeArrival(level, feet, outside), phase + i * arc, arc);
			if (mob == null) continue;
			NoiseBus.investigateHorde(mob, call);
			if (!warned) {
				warn(level, center, mob.position());
				warned = true;
			}
			spawned++;
		}
		remaining -= spawned;
		if (spawned == 0 || remaining <= 0 || secondGroup) {
			if (!warned) pressure.trigger(now, 60); // No viable approach. Back off without a false alarm.
			call = null;
		} else {
			nextGroup = now + 40;
		}
	}

	static int available(ServerLevel level, BlockPos origin, int cap) {
		var box = AABB.ofSize(Vec3.atCenterOf(origin), AREA * 2, 40, AREA * 2);
		return Math.max(0, cap - level.getEntitiesOfClass(Mob.class, box,
				mob -> mob instanceof NecromorphMob && mob.isAlive()).size());
	}

	static boolean inCamp(ServerLevel level, BlockPos pos) {
		return CampPurchases.data(level.getServer()).nearActiveCamp(level.dimension(), pos, 16);
	}

	static boolean openColumn(ServerLevel level, BlockPos pos) {
		return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos.getX(), pos.getZ()) <= pos.getY() + 1;
	}

	static boolean safeArrival(ServerLevel level, BlockPos pos, boolean outside) {
		if ((outside && !openColumn(level, pos)) || inCamp(level, pos)) return false;
		var floor = level.getBlockState(pos.below());
		if (floor.is(BlockTags.LEAVES) || floor.is(Blocks.MAGMA_BLOCK) || floor.is(BlockTags.CAMPFIRES)
				|| level.getBlockState(pos).is(BlockTags.FIRE)) return false;
		for (var player : level.players()) {
			if (player.isAlive() && !player.isSpectator() && pos.closerThan(player.blockPosition(), 10)) return false;
		}
		return true;
	}

	static boolean enclosed(ServerLevel level, BlockPos pos) {
		if (openColumn(level, pos)) return false;
		int covered = 0;
		for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
			var sample = pos.relative(direction, 2);
			if (level.hasChunkAt(sample) && !openColumn(level, sample)) covered++;
		}
		return covered >= 3;
	}

	private static void warn(ServerLevel level, BlockPos origin, Vec3 source) {
		var message = Component.translatable("message.g2xmc.horde").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
		long seed = level.getRandom().nextLong();
		for (ServerPlayer listener : level.players()) {
			if (listener.isSpectator() || !listener.isAlive() || !listener.blockPosition().closerThan(origin, AREA)) continue;
			listener.sendOverlayMessage(message);
			var voice = enclosed(level, listener.blockPosition()) ? ECHO : HOWL;
			listener.connection.send(new ClientboundSoundPacket(voice, SoundSource.HOSTILE,
					source.x, source.y, source.z, 1f, .94f + level.getRandom().nextFloat() * .1f, seed));
		}
	}
}
