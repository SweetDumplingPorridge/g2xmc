package dev.g2xmc.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.g2xmc.G2xmc;
import dev.g2xmc.block.CommissionBoard.Entry;
import dev.g2xmc.block.CommissionBoard.Kind;
import dev.g2xmc.block.CommissionBoard.State;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.CampPurchases;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Natural start records give the core's transform. Never open inventories or load a chunk for a quest. */
public final class CommissionSites {
	static final int HISTORY = 48;
	private static final int WATCH = 8, HOLD = 40;
	private static final AttachmentType<List<BlockPos>> REMOVED = AttachmentRegistry.<List<BlockPos>>builder()
			.persistent(BlockPos.CODEC.listOf()).buildAndRegister(G2xmc.id("spent_field_targets"));
	private CommissionSites() {}

	static void init() {
		net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.BEFORE.register((world, player, pos, old, be) -> {
			if (player instanceof ServerPlayer owner && old.is(G2Blocks.NECRO_SPAWNER)) beforeBreak(owner, pos);
			return true;
		});
		net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents.AFTER.register((world, player, pos, old, be) -> {
			if (player instanceof ServerPlayer owner && old.is(G2Blocks.NECRO_SPAWNER)) broken(owner, pos);
		});
	}

	// Local offsets in tools/structures/gen_field_sites.py. The three blocks in a pile form one target.
	record Site(GlobalPos origin, Rotation rotation, int cage, int lost) {
		Site(GlobalPos origin, Rotation rotation, int cage) { this(origin, rotation, cage, 0); }

		static final Codec<Site> CODEC = RecordCodecBuilder.create(i -> i.group(
				GlobalPos.CODEC.fieldOf("origin").forGetter(Site::origin),
				Rotation.CODEC.fieldOf("rotation").forGetter(Site::rotation),
				Codec.intRange(-1, 2).fieldOf("cage").forGetter(Site::cage),
				Codec.intRange(0, 7).optionalFieldOf("lost", 0).forGetter(Site::lost)
		).apply(i, Site::new));

		BlockPos at(int x, int y, int z) { return origin.pos().offset(new BlockPos(x,y,z).rotate(rotation)); }
		BlockPos point(int n) {
			if (cage >= 0) return switch (cage) {
				case 0 -> at(2,1,1);
				case 1 -> at(1,1,5);
				default -> at(5,1,5);
			};
			return switch (n) {
				case 0 -> at(1,1,1);
				case 1 -> at(5,1,5);
				default -> at(5,1,2);
			};
		}

		int index(BlockPos pos) {
			if (pos.equals(point(0))) return 0;
			if (cage >= 0) return -1;
			if (pos.equals(point(1))) return 1;
			return pos.equals(point(2)) || pos.equals(at(4,1,2)) || pos.equals(at(5,2,2)) ? 2 : -1;
		}
	}

	record Visit(Site site, int marks, boolean blocked) {
		static final Codec<Visit> CODEC = RecordCodecBuilder.create(i -> i.group(
				Site.CODEC.fieldOf("site").forGetter(Visit::site),
				Codec.intRange(0, 7).fieldOf("marks").forGetter(Visit::marks),
				Codec.BOOL.fieldOf("blocked").forGetter(Visit::blocked)
		).apply(i, Visit::new));

		GlobalPos next() {
			return GlobalPos.of(site.origin.dimension(), site.point(Integer.numberOfTrailingZeros(~marks)));
		}
	}

	private static Structure structure(ServerLevel level, boolean nest) {
		return level.registryAccess().lookupOrThrow(Registries.STRUCTURE)
				.get(G2xmc.id(nest ? "infection_nest" : "supply_camp")).map(h -> h.value()).orElse(null);
	}

	private static boolean matches(ServerLevel level, StructureStart start, BlockPos pos, boolean nest) {
		if (start == null || !start.isValid() || !(start.getPieces().getFirst() instanceof PoolElementStructurePiece core)) return false;
		var origin = GlobalPos.of(level.dimension(), core.getPosition());
		if (!nest) return new Site(origin, core.getRotation(), -1).index(pos) >= 0;
		for (int i = 0; i < 3; i++) if (new Site(origin, core.getRotation(), i).point(0).equals(pos)) return true;
		return false;
	}

	/** Persist just the destroyed objective positions. Replacing a chest, cage or bale never restores its identity. */
	public static void removed(ServerLevel level, BlockPos pos, BlockState old, BlockState current) {
		if (old.getBlock() == current.getBlock() || level.dimension() != Level.OVERWORLD) return;
		boolean nest = old.is(G2Blocks.NECRO_SPAWNER);
		if (!nest && !old.is(Blocks.CHEST) && !old.is(Blocks.HAY_BLOCK)) return;
		var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
		if (chunk == null) return;
		var structure = structure(level, nest);
		if (structure == null) return;
		boolean target = matches(level, chunk.getStartForStructure(structure), pos, nest);
		if (!target) for (long key : chunk.getReferencesForStructure(structure)) {
			var home = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
			// Keep the tombstone if the reference's start is currently unloaded. Never load it here.
			if (home == null || matches(level, home.getStartForStructure(structure), pos, nest)) {
				target = true;
				break;
			}
		}
		if (!target) return;
		var spent = chunk.getAttachedOrElse(REMOVED, List.of());
		if (spent.contains(pos)) return;
		var copy = new ArrayList<>(spent);
		copy.add(pos.immutable());
		chunk.setAttached(REMOVED, List.copyOf(copy));
	}

	private static boolean intact(ServerLevel level, BlockPos pos, net.minecraft.world.level.block.Block block) {
		var chunk = level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4);
		return chunk == null || chunk.getBlockState(pos).is(block) && !chunk.getAttachedOrElse(REMOVED, List.of()).contains(pos);
	}

	static boolean available(ServerLevel level, Site site, Kind kind, int marks) {
		if ((kind == Kind.ANOMALY) != (site.cage >= 0)) return false;
		if (level.dimension() != site.origin.dimension()) return true; // remote is unknown, not destroyed
		if (kind == Kind.ANOMALY) {
			return !safeZone(level, site.point(0)) && intact(level, site.point(0), G2Blocks.NECRO_SPAWNER);
		}
		if ((marks & 1) == 0 && !intact(level, site.point(0), Blocks.CHEST)) return false;
		if (kind == Kind.SURVEY) return !safeZone(level, site.point(0));
		if ((marks & 2) == 0 && !intact(level, site.point(1), Blocks.HAY_BLOCK)) return false;
		return (marks & 4) != 0 || intact(level, site.point(2), Blocks.HAY_BLOCK)
				&& intact(level, site.at(4,1,2), Blocks.HAY_BLOCK) && intact(level, site.at(5,2,2), Blocks.HAY_BLOCK);
	}

	private static boolean safeZone(ServerLevel level, BlockPos pos) {
		return CampPurchases.data(level.getServer()).nearActiveCamp(level.dimension(), pos, 16);
	}

	// At most the player's current and eight adjacent loaded start chunks once per second.
	static void discover(ServerPlayer p, State state) {
		ServerLevel level = p.level();
		if (level.dimension() != Level.OVERWORLD || p.isSpectator()) return;
		var supply = structure(level, false);
		var nest = structure(level, true);
		int x = p.blockPosition().getX() >> 4, z = p.blockPosition().getZ() >> 4;
		for (int cx = x - 1; cx <= x + 1; cx++) for (int cz = z - 1; cz <= z + 1; cz++) {
			var chunk = level.getChunkSource().getChunkNow(cx, cz);
			if (chunk == null) continue;
			if (supply != null) learn(p, state, chunk.getStartForStructure(supply), false);
			if (nest != null) learn(p, state, chunk.getStartForStructure(nest), true);
		}
	}

	private static void learn(ServerPlayer p, State state,
			StructureStart start, boolean nest) {
		if (start == null || !start.isValid() || !(start.getPieces().getFirst() instanceof PoolElementStructurePiece core)) return;
		var origin = GlobalPos.of(p.level().dimension(), core.getPosition().immutable());
		var site = new Site(origin, core.getRotation(), nest ? 0 : -1);
		if (!site.at(3,1,3).closerToCenterThan(p.position(), 24) || !p.level().hasChunksAt(site.at(3,1,3).offset(-3,0,-3), site.at(3,1,3).offset(3,0,3))) return;
		for (int i = 0; i < state.known.size(); i++) {
			if (state.known.get(i).origin.equals(origin)) {
				remember(p.level(), state, i);
				return;
			}
		}
		if (state.known.size() == HISTORY) state.known.removeFirst();
		state.known.add(site);
		remember(p.level(), state, state.known.size() - 1);
		state.newSites = true;
	}

	// Carry verified losses back to the board even after the site leaves simulation distance.
	private static Site remember(ServerLevel level, State state, int index) {
		Site s = state.known.get(index);
		if (s.origin.dimension() != level.dimension() || s.lost == 7) return s;
		int mask = s.lost;
		if (s.cage >= 0) {
			for (int n = 0; n < 3; n++) {
				if (!intact(level, new Site(s.origin, s.rotation, n).point(0), G2Blocks.NECRO_SPAWNER)) mask |= 1 << n;
			}
		} else {
			if (!intact(level, s.point(0), Blocks.CHEST)) mask |= 1;
			if (!intact(level, s.point(1), Blocks.HAY_BLOCK)) mask |= 2;
			if (!intact(level, s.point(2), Blocks.HAY_BLOCK) || !intact(level, s.at(4,1,2), Blocks.HAY_BLOCK)
					|| !intact(level, s.at(5,2,2), Blocks.HAY_BLOCK)) mask |= 4;
		}
		if (mask == s.lost) return s;
		var updated = new Site(s.origin, s.rotation, s.cage, mask);
		state.known.set(index, updated);
		return updated;
	}

	static List<Site> candidates(ServerPlayer p, State state, Kind kind) {
		var result = new ArrayList<Site>();
		for (int i = state.known.size() - 1; i >= 0; i--) {
			var known = state.known.get(i);
			if ((kind == Kind.ANOMALY) != (known.cage >= 0)) continue;
			for (int n = 0; n < (known.cage >= 0 ? 3 : 1); n++) {
				int needs = known.cage >= 0 ? 1 << n : kind == Kind.SURVEY ? 1 : 7;
				if ((known.lost & needs) != 0) continue;
				var site = new Site(known.origin, known.rotation, known.cage < 0 ? -1 : n);
				if (available(p.level(), site, kind, 0)) {
					result.add(site);
					break;
				}
			}
		}
		return result;
	}

	static void refresh(ServerPlayer p, State state) {
		if (state.entries.isEmpty()) return;
		for (int i = 0; i < state.entries.size(); i++) {
			Entry e = state.entries.get(i);
			if (e.visit().isEmpty() || e.claimed() || e.progress() >= e.required()) continue;
			Visit v = e.visit().get();
			if (!v.blocked && available(p.level(), v.site, e.kind(), v.marks)) continue;
			for (int k = 0; k < state.known.size(); k++) {
				if (state.known.get(k).origin.equals(v.site.origin)) remember(p.level(), state, k);
			}
			// Never count an already marked pile twice, even if the player has to finish at another camp.
			var next = candidates(p, state, e.kind()).stream().filter(site ->
					state.entries.stream().noneMatch(other -> other != e && other.id() == e.id()
							&& other.visit().filter(old -> old.site.origin.equals(site.origin)).isPresent())).findFirst();
			if (next.isEmpty() && v.blocked) continue;
			state.entries.set(i, e.visit(new Visit(next.orElse(v.site), v.marks, next.isEmpty())));
			state.safeTicks.remove(e.instance());
			CommissionBoard.changed(state);
			if (e.active()) p.sendSystemMessage(Component.literal(e.title() + (next.isPresent()
					? " · 已免费更换目标，保留已有进度。" : " · 现场已失效，探索新地点或回板免费放弃。")));
		}
		if (state.entries.removeIf(e -> !e.accepted() && e.visit().filter(Visit::blocked).isPresent())) {
			state.newSites = true;
			CommissionBoard.changed(state);
		}
	}

	static void tick(ServerPlayer p, State state) {
		if (p.tickCount % 20 == 0) {
			discover(p, state);
			if (state.hasSites) refresh(p, state);
		}
		if (!state.hasSites) return;
		for (var entry : state.entries) {
			if (!entry.active() || entry.kind() != Kind.SURVEY || entry.progress() > 0 || entry.visit().isEmpty()) continue;
			var v = entry.visit().get();
			if (v.blocked || !clear(p, v.site)) state.safeTicks.remove(entry.instance());
			else {
				int ticks = state.safeTicks.getOrDefault(entry.instance(), 0);
				if (ticks < HOLD) {
					state.safeTicks.put(entry.instance(), ticks + 1);
					if (ticks + 1 == HOLD) p.sendOverlayMessage(Component.literal("周围安全 · 潜行空手右键物资箱确认"));
				}
			}
		}
	}

	private static boolean clear(ServerPlayer p, Site site) {
		BlockPos box = site.point(0);
		ServerLevel level = p.level();
		if (level.dimension() != site.origin.dimension() || !p.isAlive() || p.isSpectator()
				|| dev.g2xmc.combat.Downed.isDowned(p) || !box.closerToCenterThan(p.position(), WATCH)
				|| !level.hasChunksAt(box.offset(-WATCH,0,-WATCH), box.offset(WATCH,0,WATCH))
				|| !level.getBlockState(box).is(Blocks.CHEST)) return false;
		return level.getEntitiesOfClass(Mob.class, new AABB(box).inflate(WATCH), mob ->
				mob instanceof NecromorphMob && mob.isAlive() && box.closerToCenterThan(mob.position(), WATCH)).isEmpty();
	}

	public static boolean interact(ServerPlayer p, BlockHitResult hit) {
		var state = p.getAttached(CommissionBoard.ATTACHMENT);
		if (state == null || !state.hasSites || !p.isAlive() || p.isSpectator() || dev.g2xmc.combat.Downed.isDowned(p)
				|| dev.g2xmc.player.Profiles.get(p).quarantined() || !p.isShiftKeyDown() || !p.getMainHandItem().isEmpty()) return false;
		var pos = hit.getBlockPos();
		if (hit.getType() != HitResult.Type.BLOCK || !p.level().hasChunkAt(pos)
				|| !p.level().mayInteract(p, pos) || !p.level().getWorldBorder().isWithinBounds(pos)
				|| !(p.pick(p.blockInteractionRange(), 1, false) instanceof BlockHitResult ray)
				|| ray.getType() != HitResult.Type.BLOCK || !ray.getBlockPos().equals(pos)) return false;
		boolean handled = false;
		for (int i = 0; i < state.entries.size(); i++) {
			Entry e = state.entries.get(i);
			if (!e.active() || e.visit().isEmpty() || e.kind() == Kind.ANOMALY || e.progress() >= e.required()) continue;
			Visit v = e.visit().get();
			int part = v.site.index(pos);
			if (v.blocked || part < 0 || (part != 0 && e.kind() == Kind.SURVEY)
					|| v.site.origin.dimension() != p.level().dimension()
					|| !available(p.level(), v.site, e.kind(), v.marks)) continue;
			handled = true;
			if (e.kind() == Kind.SURVEY) {
				if (state.safeTicks.getOrDefault(e.instance(), 0) < HOLD || !clear(p, v.site)) {
					p.sendOverlayMessage(Component.literal("清理箱旁 8 格内的尸变体，保持安全 2 秒后再次确认"));
					continue;
				}
				state.safeTicks.remove(e.instance());
			}
			int marks = v.marks | (1 << part);
			if (marks == v.marks) {
				p.sendOverlayMessage(Component.literal("该点已标记"));
				continue;
			}
			state.entries.set(i, e.visit(new Visit(v.site, marks, false)).withProgress(Integer.bitCount(marks)));
			CommissionBoard.changed(state);
			p.sendOverlayMessage(Component.literal(e.title() + " · " + Integer.bitCount(marks) + "/" + e.required()));
		}
		return handled;
	}

	// A replaced cage can be broken again between two 20-tick checks. Retire its assignment first.
	static void beforeBreak(ServerPlayer p, BlockPos pos) {
		var state = p.getAttached(CommissionBoard.ATTACHMENT);
		if (state != null && state.hasSites && !intact(p.level(), pos, G2Blocks.NECRO_SPAWNER)) refresh(p, state);
	}

	/** Invoked only by a completed vanilla player break or a successful mod damage destruction. */
	static void broken(ServerPlayer p, BlockPos pos) {
		var state = p.getAttached(CommissionBoard.ATTACHMENT);
		if (state == null || !state.hasSites || p.isSpectator() || !p.isAlive() || dev.g2xmc.player.Profiles.get(p).quarantined()
				|| !p.level().hasChunkAt(pos) || p.level().getBlockState(pos).is(G2Blocks.NECRO_SPAWNER)) return;
		for (int i = 0; i < state.entries.size(); i++) {
			var e = state.entries.get(i);
			if (!e.active() || e.kind() != Kind.ANOMALY || e.progress() > 0 || e.visit().isEmpty()) continue;
			var v = e.visit().get();
			if (!v.blocked && v.site.origin.dimension() == p.level().dimension()
					&& v.site.point(0).equals(pos) && !safeZone(p.level(), pos)) {
				for (int k = 0; k < state.known.size(); k++) {
					if (state.known.get(k).origin.equals(v.site.origin)) remember(p.level(), state, k);
				}
				state.entries.set(i, e.withProgress(1));
				CommissionBoard.changed(state);
				return;
			}
		}
	}

	static String description(ServerPlayer p, Visit visit, Kind kind) {
		var dest = visit.next();
		var pos = dest.pos();
		var title = kind == Kind.ANOMALY ? "异常源" : List.of("物资箱", "单垛", "堆垛").get(Integer.numberOfTrailingZeros(~visit.marks));
		var dim = dest.dimension() == Level.OVERWORLD ? "主世界" : dest.dimension().identifier().getPath();
		String base = title + " · " + dim + " " + pos.getX() + " " + pos.getY() + " " + pos.getZ();
		if (dest.dimension() != p.level().dimension()) return base;
		return base + " " + dev.g2xmc.net.DailyTracker.direction(p.blockPosition(), pos);
	}
}
