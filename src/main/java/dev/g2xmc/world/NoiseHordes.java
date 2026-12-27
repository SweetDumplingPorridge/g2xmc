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

/** Short-lived reinforcements. Chunk attachments own pressure, adaptation and shared cooldowns. */
public final class NoiseHordes {
	private static final int AREA = 48;
	static final AttachmentType<List<NoiseHordes>> AREAS = AttachmentRegistry
			.<List<NoiseHordes>>builder().buildAndRegister(G2xmc.id("noise_areas"));
	private static final Holder<SoundEvent> HOWL = sound("horde");
	private static final Holder<SoundEvent> ECHO = sound("horde_echo");

	private long quietUntil;
	private boolean storm;
	private boolean manual;
	private final BlockPos center;
	private NoiseBus.HistoryEntry call;
	private int remaining;
	private long nextGroup;
	private boolean warned;

	private NoiseHordes(BlockPos center) {
		this.center = center;
	}

	static Holder<SoundEvent> sound(String name) {
		var id = G2xmc.id(name);
		return Registry.registerForHolder(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createFixedRangeEvent(id, 72));
	}

	public static void init() {
		HordeField.init();
		HordeStorm.init();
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

		long now = entry.gameTime();
		boolean night = PatrolSpawner.isPatrolNight(level) || HordeStorm.active(level);
		int tier = PatrolSpawner.tier(level, pos);
		boolean rain = level.isRainingAt(pos);
		boolean nearCamp = HordeField.nearCamp(level, pos);
		double base = HordePressure.threshold(config, night, tier);
		var origin = HordeField.tile(pos);
		boolean ready = false;
		int potential = 0;
		// Only the source can start a raid. Neighbours hear the same event exactly once.
		for (int x = origin.x() - 2; x <= origin.x() + 2; x++) {
			for (int z = origin.z() - 2; z <= origin.z() + 2; z++) {
				double weight = HordePressure.weight(event.position().x, event.position().z, x, z);
				if (weight == 0) continue;
				var chunk = level.getChunkSource().getChunkNow(x, z);
				if (chunk == null) continue;
				var cell = HordeField.read(chunk, now);
				var pressure = new HordePressure(cell.pressure());
				double threshold = HordePressure.threshold(base, cell.pressure(), now, rain, nearCamp);
				boolean trigger = pressure.hear(now, weight * snapshot.radius() / 11.2, threshold, cell.total(), nearCamp);
				chunk.setAttached(HordeField.CELL, cell.hearing(pressure.state(), now));
				if (x == origin.x() && z == origin.z()) {
					ready = trigger;
					potential = cell.total();
				}
			}
		}
		if (!ready) return;
		var areas = level.getAttachedOrCreate(AREAS, ArrayList::new);
		for (var other : areas) {
			if ((other.call != null || other.quietUntil > now) && pos.distSqr(other.center) <= AREA * AREA) return;
		}
		int count = Math.clamp((int) Math.round(((night ? 10 : 6) + tier * 2) * Math.sqrt(potential / 24.0)),
				1, Math.min(config.hordeCap(), potential));
		var area = new NoiseHordes(pos);
		area.schedule(level, entry, count);
		areas.add(area);
	}

	private void schedule(ServerLevel level, NoiseBus.HistoryEntry entry, int count) {
		call = entry;
		nextGroup = entry.gameTime();
		remaining = count;
		cooldown(level, entry.gameTime(), ServerConfig.current().noise().hordeCooldownTicks());
	}

	private void cooldown(ServerLevel level, long now, int duration) {
		quietUntil = now + duration;
		var origin = HordeField.tile(center);
		for (int x = -3; x <= 3; x++) {
			for (int z = -3; z <= 3; z++) {
				if (x * x + z * z > 10) continue;
				var chunk = level.getChunkSource().getChunkNow(origin.x() + x, origin.z() + z);
				if (chunk == null) continue;
				var cell = HordeField.read(chunk, now);
				var p = new HordePressure(cell.pressure());
				p.trigger(now, duration);
				chunk.setAttached(HordeField.CELL, cell.hearing(p.state(), now));
			}
		}
	}

	/** Disasters and manual drills use the normal spawn rules. Count only an actual arrival. */
	static boolean force(ServerLevel level, BlockPos pos, boolean storm) {
		var config = ServerConfig.current().noise();
		if (!enabled(level) || config.hordeCap() == 0 || inCamp(level, pos)) return false;
		var event = NoiseEvent.of(level, NoiseKind.EXPLOSION, Vec3.atCenterOf(pos), java.util.Optional.empty(), 1, 1);
		var area = new NoiseHordes(pos);
		area.storm = storm;
		area.manual = !storm;
		var entry = new NoiseBus.HistoryEntry(0, level.getGameTime(), new dev.g2xmc.noise.NoiseSnapshot(event, 1, AREA));
		area.call = entry;
		area.remaining = Math.min(12, config.hordeCap());
		area.dispatch(level, entry.gameTime());
		if (!area.warned) return false;
		area.cooldown(level, entry.gameTime(), config.hordeCooldownTicks());
		level.getAttachedOrCreate(AREAS, ArrayList::new).add(area);
		return true;
	}

	static void reset(ServerLevel level, BlockPos pos) {
		var areas = level.getAttached(AREAS);
		if (areas != null) {
			areas.removeIf(area -> area.center.distSqr(pos) <= AREA * AREA);
			if (areas.isEmpty()) level.removeAttached(AREAS);
		}
		new NoiseHordes(pos).cooldown(level, level.getGameTime(), 0);
	}

	static void preview(ServerPlayer player, boolean echo) {
		var pos = player.position();
		player.connection.send(new ClientboundSoundPacket(echo ? ECHO : HOWL, SoundSource.HOSTILE,
				pos.x, pos.y, pos.z, 1f, 1f, player.level().getRandom().nextLong()));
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
			areas.removeIf(area -> area.call == null && now >= area.quietUntil);
			if (areas.isEmpty()) level.removeAttached(AREAS);
		}
	}

	/** Spawn on loaded ground in two groups, converging on the last loud position, not the player. */
	private void dispatch(ServerLevel level, long now) {
		if (!level.hasChunkAt(center) || inCamp(level, center) || level.players().stream()
				.noneMatch(p -> (vulnerable(p) || manual && p.isCreative() && p.isAlive())
						&& p.blockPosition().closerThan(center, AREA))) {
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
			if (!warned && !storm && !manual) cooldown(level, now, 60); // No viable approach. Back off without a false alarm.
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

	private void warn(ServerLevel level, BlockPos origin, Vec3 source) {
		var message = Component.translatable(storm ? "message.g2xmc.storm_wave" : "message.g2xmc.horde").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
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
