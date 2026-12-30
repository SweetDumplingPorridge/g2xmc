package dev.g2xmc.block;

import dev.g2xmc.G2xmc;
import dev.g2xmc.block.CommissionBoard.Kind;
import dev.g2xmc.block.CommissionSites.Site;
import dev.g2xmc.block.CommissionSites.Visit;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.data.WorkstationRules;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.gametest.MockConnection;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import dev.g2xmc.registry.G2Blocks;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.JigsawReplacementProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class CommissionSiteGameTest {
	private static Site site(GameTestHelper h, int altitude, int cage) {
		var start = h.absolutePos(new BlockPos(2, altitude, 2));
		return new Site(GlobalPos.of(h.getLevel().dimension(), start), Rotation.NONE, cage);
	}

	private static void install(ServerPlayer p, Site site, int... ids) {
		var s = CommissionBoard.state(p);
		s.entries.clear();
		s.known.add(site);
		for (int id : ids) {
			var job = WorkstationRules.COMMISSION.jobs().get(id);
			s.entries.add(CommissionBoard.offer(job, id, job.stars()).select(true).visit(new Visit(site, 0, false)));
		}
		CommissionBoard.changed(s);
	}

	private static void supply(GameTestHelper h, Site site) {
		var level = h.getLevel();
		level.setBlockAndUpdate(site.point(0), Blocks.CHEST.defaultBlockState());
		for (BlockPos pos : List.of(site.point(1), site.point(2), site.at(4,1,2), site.at(5,2,2)))
			level.setBlockAndUpdate(pos, Blocks.HAY_BLOCK.defaultBlockState());
	}

	private static BlockHitResult hit(BlockPos pos) {
		return new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
	}

	private static void face(ServerPlayer p, BlockPos pos) {
		face(p, pos, pos.above());
	}

	private static void face(ServerPlayer p, BlockPos pos, BlockPos feet) {
		p.setPos(feet.getX() + .5, feet.getY(), feet.getZ() + .5);
		// JOIN places the signal compass in the selected slot.
		p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
		p.setShiftKeyDown(true);
		p.setPose(net.minecraft.world.entity.Pose.CROUCHING);
		p.lookAt(EntityAnchorArgument.Anchor.EYES, Vec3.atCenterOf(pos));
		var hit = (BlockHitResult) p.pick(p.blockInteractionRange(), 1, false);
		if (!hit.getBlockPos().equals(pos) || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK
				|| !p.getMainHandItem().isEmpty() || !p.isShiftKeyDown() || !p.level().mayInteract(p,pos))
			throw new AssertionError("fixture could not point at " + pos + " from " + p.getEyePosition()
					+ " hitting " + hit.getBlockPos() + ", hand=" + p.getMainHandItem() + ", shift=" + p.isShiftKeyDown());
	}

	@GameTest(maxTicks = 100)
	public void rotationAndNaturalStartAreRequiredAndRebuildingDoesNotRestoreAQuest(GameTestHelper h) {
		var player = MockConnection.survival(h);
		var level = h.getLevel();
		var manager = level.getServer().getStructureManager();
		var chunkPos = ChunkPos.containing(h.absolutePos(new BlockPos(3,2,3)));
		var chunk = level.getChunkSource().getChunkNow(chunkPos.x(), chunkPos.z());
		var before = Map.copyOf(chunk.getAllStarts());
		int y = 26;
		try {
			for (String name : List.of("supply_camp", "infection_nest")) {
				var structure = level.registryAccess().lookupOrThrow(Registries.STRUCTURE).get(G2xmc.id(name)).orElseThrow().value();
				var id = G2xmc.id("field_sites/" + name + "/core");
				var template = manager.get(id).orElseThrow();
				boolean nest = name.equals("infection_nest");
				for (var rotation : Rotation.values()) {
					chunk.setAllStarts(before);
					var center = new BlockPos(chunkPos.x()*16+8, h.absolutePos(BlockPos.ZERO).getY()+y, chunkPos.z()*16+8);
					y += 7;
					var base = center.subtract(new BlockPos(3,0,3).rotate(rotation));
					var settings = new StructurePlaceSettings().setRotation(rotation).addProcessor(JigsawReplacementProcessor.INSTANCE);
					h.assertTrue(template.placeInWorld(level, base, base, settings, level.getRandom(), 2), "place " + id);
					var site = new Site(GlobalPos.of(level.dimension(), base), rotation, nest ? 0 : -1);
					// The raised canopy leaves a two-block aisle next to the chest.
					if (nest) player.setPos(center.getX()+.5, center.getY()+3, center.getZ()+.5);
					else face(player, site.point(0), site.at(2,1,1));
					var state = CommissionBoard.state(player);
					state.known.clear();
					CommissionSites.discover(player, state);
					h.assertFalse(state.known.contains(site), "template alone cannot qualify as a worldgen start");
					var element = StructurePoolElement.single(id.toString()).apply(StructureTemplatePool.Projection.RIGID);
					var core = new PoolElementStructurePiece(manager, element, base, 1, rotation,
							element.getBoundingBox(manager, base, rotation), LiquidSettings.IGNORE_WATERLOGGING);
					chunk.setStartForStructure(structure, new StructureStart(structure, chunkPos, 0,
							new PiecesContainer(List.of(core))));
					CommissionSites.discover(player, state);
					h.assertTrue(state.known.contains(site), "unrecognized natural " + name + rotation);
					if (nest) {
						for (int i = 0; i < 3; i++) h.assertTrue(level.getBlockState(new Site(site.origin(),rotation,i)
								.point(0)).is(G2Blocks.NECRO_SPAWNER), "rotated cage " + i);
					} else {
						h.assertTrue(CommissionSites.available(level, site, Kind.MARK, 0), "rotated supply targets");
						var chest = (ChestBlockEntity) level.getBlockEntity(site.point(0));
						h.assertTrue(chest != null && chest.getLootTable() != null, "discovery opened the chest");
						long money = Profiles.get(player).credits;
						int guns = Profiles.get(player).loadout.armory().guns().size();
						var loot = chest.getLootTable();
						install(player, site, 4101, 4401);
						for (int t = 0; t < 40; t++) CommissionSites.tick(player, state);
						h.assertTrue(CommissionSites.interact(player, hit(site.point(0))) && loot.equals(chest.getLootTable())
								&& state.entries.get(0).progress() == 1 && state.entries.get(1).progress() == 1
								&& Profiles.get(player).credits == money && Profiles.get(player).loadout.armory().guns().size() == guns,
								"survey or mark failed or paid out chest loot " + rotation);
						player.setShiftKeyDown(false);
						level.getBlockState(site.point(0)).useWithoutItem(level, player, hit(site.point(0)));
						h.assertTrue(player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu
								&& chest.getLootTable() == null, "open the chest without removing the canopy");
						player.closeContainer();
						face(player, site.point(0), site.at(2,1,1));
						long paid = Profiles.get(player).credits;
						int found = Profiles.get(player).loadout.armory().guns().size();
						h.assertTrue(paid >= money && found >= guns, "search consumed resources");
						install(player, site, 4401);
						h.assertTrue(CommissionSites.interact(player, hit(site.point(0))), "mark after search");
						chest.unpackLootTable(player);
						h.assertTrue(Profiles.get(player).credits == paid && Profiles.get(player).loadout.armory().guns().size() == found,
								"mark or second opening rolled loot again");
						level.setBlockAndUpdate(site.point(1), Blocks.AIR.defaultBlockState());
						level.setBlockAndUpdate(site.point(1), Blocks.HAY_BLOCK.defaultBlockState());
						h.assertFalse(CommissionSites.available(level, site, Kind.MARK, 0), "rebuilt hay accepted");
					}
				}
			}
		} finally {
			chunk.setAllStarts(before);
		}
		h.succeed();
	}

	@GameTest(maxTicks = 80)
	public void surveyNeedsFortySafeTicksAndMarksArePerPlayerAndPerPile(GameTestHelper h) {
		var p = MockConnection.survival(h);
		var other = MockConnection.survival(h);
		var site = site(h, 28, -1);
		supply(h, site);
		face(p, site.point(0));
		h.assertFalse(CommissionSites.interact(p, hit(site.point(0))), "no pre-credit");
		install(p, site, 4101, 4401);
		install(other, site, 4401);
		var s = CommissionBoard.state(p);
		face(other, site.point(0));
		h.assertTrue(CommissionSites.interact(other, hit(site.point(0))) && s.entries.get(1).progress() == 0, "private record");
		for (int n = 0; n < 39; n++) CommissionSites.tick(p, s);
		h.assertTrue(CommissionSites.interact(p, hit(site.point(0))) && s.entries.getFirst().progress() == 0, "too soon");
		var monster = dev.g2xmc.entity.G2Entities.NECROMORPH.spawn(h.getLevel(), site.point(0).east(2),
				net.minecraft.world.entity.EntitySpawnReason.EVENT);
		h.assertTrue(monster != null, "spawn");
		CommissionSites.tick(p, s);
		monster.discard();
		for (int n = 0; n < 39; n++) CommissionSites.tick(p, s);
		h.assertTrue(CommissionSites.interact(p, hit(site.point(0))) && s.entries.getFirst().progress() == 0, "reset on threat");
		CommissionSites.tick(p, s);
		h.assertTrue(CommissionSites.interact(p, hit(site.point(0))) && s.entries.getFirst().progress() == 1, "confirm after 40");
		h.assertTrue(s.entries.get(1).progress() == 1, "same chest is one mark");
		h.assertFalse(CommissionSites.interact(p, hit(site.point(1))), "forged distant target");
		for (var pos : List.of(site.at(4,1,2), site.at(5,2,2))) {
			face(p, pos);
			h.assertTrue(CommissionSites.interact(p, hit(pos)) && s.entries.get(1).progress() == 2, "one pile one mark");
		}
		var nbt = CommissionBoard.State.CODEC.encodeStart(NbtOps.INSTANCE, s).getOrThrow();
		s = CommissionBoard.State.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow();
		p.setAttached(CommissionBoard.ATTACHMENT, s);
		s.day--;
		CommissionBoard.onDaily(p);
		h.assertTrue(s.entries.get(1).progress() == 2 && s.entries.get(1).visit().orElseThrow().marks() == 5, "mask after day change");
		face(p, site.point(1));
		h.assertTrue(CommissionSites.interact(p, hit(site.point(1))) && s.entries.get(1).progress() == 3, "third mark");
		CommissionBoard.flush(p);
		h.assertTrue(CommissionBoard.paid(p) == 2 && CommissionBoard.paid(other) == 0, "two private payouts");
		h.succeed();
	}

	@GameTest(maxTicks = 80)
	public void wrongDimensionUnloadedTargetAndLossNeverPayOrForceLoad(GameTestHelper h) {
		var p = MockConnection.survival(h);
		var level = h.getLevel();
		var site = site(h, 33, -1);
		var backup = site(h, 47, -1);
		supply(h, site);
		supply(h, backup);
		var elsewhere = new Site(GlobalPos.of(Level.NETHER, site.origin().pos()), Rotation.NONE, -1);
		install(p, elsewhere, 4401);
		face(p, site.point(0));
		h.assertFalse(CommissionSites.interact(p, hit(site.point(0))), "matching numbers in another dimension");
		var remote = new Site(GlobalPos.of(level.dimension(), new BlockPos(480000,64,480000)), Rotation.NONE, -1);
		install(p, remote, 4401);
		var state = CommissionBoard.state(p);
		int chunks = level.getChunkSource().getLoadedChunksCount();
		for (int i = 0; i < 20; i++) CommissionSites.refresh(p, state);
		h.assertTrue(!level.hasChunkAt(remote.origin().pos()) && chunks == level.getChunkSource().getLoadedChunksCount()
				&& state.entries.getFirst().visit().orElseThrow().site().equals(remote), "must preserve unloaded targets");
		state.known.clear();
		install(p, site, 4401);
		h.assertTrue(CommissionSites.interact(p, hit(site.point(0))), "one mark");
		state.known.add(backup);
		level.setBlockAndUpdate(site.point(1), Blocks.AIR.defaultBlockState());
		CommissionSites.refresh(p, state);
		var e = state.entries.getFirst();
		h.assertTrue(e.visit().orElseThrow().site().equals(backup) && e.progress() == 1 && e.instance() == 4401, "free reassignment");
		h.assertFalse(CommissionSites.interact(p, hit(site.point(0))), "retired location");
		face(p, backup.point(0));
		CommissionSites.interact(p, hit(backup.point(0)));
		h.assertTrue(state.entries.getFirst().progress() == 1, "cannot mark the same point category after a move");
		level.setBlockAndUpdate(backup.point(1), Blocks.AIR.defaultBlockState());
		CommissionSites.refresh(p, state);
		h.assertTrue(state.entries.getFirst().visit().orElseThrow().blocked() && CommissionBoard.paid(p) == 0, "blocked safely");
		long balance = Profiles.get(p).credits;
		h.assertTrue(CommissionBoard.select(p, 0) && state.entries.stream().noneMatch(CommissionBoard.Entry::accepted)
				&& Profiles.get(p).credits == balance, "release the slot without paying");
		h.succeed();
	}

	@GameTest(maxTicks = 80)
	public void onlyTheNamedCageAndFinalPlayerCanSettleAnAnomaly(GameTestHelper h) {
		var owner = MockConnection.survival(h);
		var other = MockConnection.survival(h);
		var site = site(h, 37, 0);
		var extra = new Site(site.origin(), site.rotation(), 1);
		var level = h.getLevel();
		level.setBlockAndUpdate(site.point(0), G2Blocks.NECRO_SPAWNER.defaultBlockState());
		level.setBlockAndUpdate(extra.point(0), G2Blocks.NECRO_SPAWNER.defaultBlockState());
		install(owner, site, 4201);
		install(other, site, 4201);
		var state = CommissionBoard.state(owner);
		CombatState.set(owner.getUUID(), true);
		try {
			NecromorphSpawnerBlockEntity.strike(owner, hit(extra.point(0)), 100000);
			h.assertTrue(level.getBlockState(extra.point(0)).isAir(), "neighbor gone");
			NecromorphSpawnerBlockEntity.strike(owner, hit(site.point(0)), 1);
			h.assertTrue(state.entries.getFirst().progress() == 0 && level.getBlockState(site.point(0)).is(G2Blocks.NECRO_SPAWNER),
					"wrong cage or chip damage paid");
			NecromorphSpawnerBlockEntity.strike(owner, hit(site.point(0)), 100000);
			h.assertTrue(state.entries.getFirst().progress() == 1, "final blow");
			CommissionSites.broken(owner, site.point(0));
			CommissionBoard.flush(owner);
			h.assertTrue(CommissionBoard.paid(owner) == 1 && Profiles.get(owner).scrap == 2000, "only once");
			var lost = CommissionBoard.state(other);
			CommissionSites.refresh(other, lost);
			h.assertTrue(lost.entries.getFirst().visit().orElseThrow().blocked() && lost.entries.getFirst().progress() == 0,
					"third party cannot finish the owner's task");
		} finally {
			CombatState.clear(owner.getUUID());
		}
		h.succeed();
	}

	@GameTest(maxTicks = 80)
	public void realBoardHasOnlyEligibleJobsAcrossLevelsDaysAndPaidRefreshes(GameTestHelper h) {
		var p = MockConnection.survival(h);
		var profile = Profiles.get(p);
		profile.credits = 100000;
		var supply = site(h, 68, -1);
		var second = site(h, 76, -1);
		var nest = site(h, 84, 0);
		supply(h, supply);
		supply(h, second);
		h.getLevel().setBlockAndUpdate(nest.point(0), G2Blocks.NECRO_SPAWNER.defaultBlockState());
		var state = CommissionBoard.state(p);
		state.known.clear();
		state.known.addAll(List.of(supply, second, nest));
		var seen = new java.util.HashSet<Integer>();
		for (int level : List.of(1,15,20,30)) {
			profile.current().level = level;
			state.day--;
			CommissionBoard.onOpen(p);
			h.assertTrue(state.entries.size() == 6, "six legal choices across two distinct camps");
			if (level == 1) {
				var visits = state.entries.stream().filter(e -> e.visit().isPresent()).toList();
				h.assertTrue(visits.size() == 3 && visits.stream().map(e -> e.visit().get().site().origin())
						.distinct().count() == 2, "same job allowed at different sites");
			}
			for (int i = 0; i < 32; i++) {
				for (var job : state.entries) {
					h.assertTrue(WorkstationRules.COMMISSION.jobs().get(job.id()).level() <= level, "locked " + job.id());
					h.assertTrue(job.visit().isPresent() == (job.id() < 4500), "unbound location");
					seen.add(job.id());
				}
				if (level >= 15) CommissionBoard.select(p, CommissionBoard.REROLL_INDEX);
			}
		}
		h.assertTrue(seen.equals(WorkstationRules.COMMISSION.jobs().keySet()) && seen.size() == 12, "coverage " + seen);
		int index = -1;
		for (int i = 0; i < state.entries.size(); i++) if (state.entries.get(i).kind() == Kind.ANOMALY) index = i;
		h.assertTrue(index >= 0 && CommissionBoard.select(p, CommissionBoard.row(index)), "accept anomaly");
		face(p, nest.point(0));
		h.assertTrue(p.gameMode.destroyBlock(nest.point(0)) && state.entries.get(index).progress() == 1, "survival break");
		CommissionBoard.flush(p);
		h.assertTrue(CommissionBoard.paid(p) == 1, "once");
		h.succeed();
	}

	/** Read-only probes for the integrated client test. Discovery and binding must run via normal game events. */
	public static boolean learnedSupply(ServerPlayer p, BlockPos terminal) {
		var state = p.getAttached(CommissionBoard.ATTACHMENT);
		return state != null && state.known.stream().anyMatch(s -> s.cage() < 0 && s.lost() == 0
				&& s.at(3,1,5).equals(terminal) && s.origin().dimension() == p.level().dimension());
	}

	public static BlockPos acceptedPile(ServerPlayer p) {
		return CommissionBoard.state(p).entries.stream().filter(e -> e.active() && e.kind() == Kind.MARK)
				.findFirst().orElseThrow().visit().orElseThrow().site().at(5,2,2);
	}

	public record Objective(BlockPos block, BlockPos feet) {}

	/** Read the live contract again after a day change, since the board can move it to another row. */
	public static Objective remainingMark(ServerPlayer p, int part) {
		var job = CommissionBoard.state(p).entries.stream().filter(e -> e.active() && e.kind() == Kind.MARK)
				.findFirst().orElseThrow();
		var v = job.visit().orElseThrow();
		if (v.marks() != (part == 1 ? 4 : 6) || job.progress() != 2 - part)
			throw new AssertionError("mark progress " + job.progress() + " mask " + v.marks());
		return new Objective(v.site().point(part), part == 1 ? v.site().at(4,1,5) : v.site().at(2,1,1));
	}

	@GameTest(maxTicks = 80)
	public void trackersCoalesceIndependentlyAtTheSameSite(GameTestHelper h) {
		var first = MockConnection.survival(h);
		var second = MockConnection.survival(h);
		var site = site(h,28,-1);
		supply(h,site);
		for (var player : List.of(first,second)) {
			install(player,site,4401);
			CommissionBoard.flush(player);
		}
		var one = CommissionBoard.state(first);
		var two = CommissionBoard.state(second);
		var initial = one.lastTracker;
		var other = two.lastTracker;
		h.assertTrue(initial!=null && initial.equals(other), "same starting objectives");
		for (int i=0;i<200;i++) {
			if (i%10==0) one.dirty = two.dirty = true;
			CommissionBoard.flush(first);
			CommissionBoard.flush(second);
		}
		h.assertTrue(one.lastTracker==initial && two.lastTracker==other, "unchanged HUD skipped");
		face(first,site.point(0));
		h.assertTrue(CommissionSites.interact(first,hit(site.point(0))), "mark");
		CommissionBoard.flush(first);
		CommissionBoard.flush(second);
		h.assertTrue(!initial.equals(one.lastTracker) && two.lastTracker==other, "only the owner advances");
		h.succeed();
	}
}
