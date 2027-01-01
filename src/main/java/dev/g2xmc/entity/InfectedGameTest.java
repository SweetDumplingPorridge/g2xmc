package dev.g2xmc.entity;

import dev.g2xmc.G2xmc;
import dev.g2xmc.block.MarkerBlockEntity;
import dev.g2xmc.combat.Hitscan;
import dev.g2xmc.combat.NecromorphConversion;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.MarkerRegistry;
import dev.g2xmc.world.NecromorphSpawner;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.JigsawReplacementProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Deterministic strike frames, including misses, with the real vanilla damage pipeline. */
public final class InfectedGameTest {
	@GameTest(maxTicks = 60)
	public void eliteVoices(GameTestHelper h) {
		var level = h.getLevel();
		var start = h.absolutePos(new BlockPos(2, 54, 3));
		for (var role : Variant.values()) {
			var body = NecromorphSpawner.spawn(level, start, role, false, false);
			try {
				body.setBaby(false);
				float ordinary = body.getVoicePitch();
				h.assertTrue(ordinary >= .8f && ordinary <= 1.2f, "ordinary pitch changed " + role);
				Necromorphs.makeElite(body);
				for (int i=0; i<20; i++) {
					float pitch = body.getVoicePitch();
					boolean high = role == Variant.RANGED || role == Variant.LEAPER;
					h.assertTrue(high ? pitch > 1.3f && pitch < 1.7f : pitch >= .5f && pitch < .85f,
							"elite " + role + " pitch=" + pitch);
				}
			} finally {
				body.discard();
			}
		}
		h.succeed();
	}

	@GameTest(maxTicks = 60)
	public void elitePursuitUnderFire(GameTestHelper h) {
		var level = h.getLevel();
		level.getServer().setDifficulty(Difficulty.NORMAL, true);
		var anchor = h.absolutePos(new BlockPos(2, 62, 3));
		// GameTest randomizes the arena's chunk alignment. An adjacent entity section can
		// still be HIDDEN at tick zero. Keep shooter, brute (+5 Z) and bait (+4 X) together.
		var start = anchor.offset(-Math.max(0, (anchor.getX() & 15) - 11), 0,
				-Math.max(0, (anchor.getZ() & 15) - 10));
		var player = h.makeMockServerPlayerInLevel();
		player.snapTo(start.getX()+.5, start.getY(), start.getZ()+.5, 0, 0);
		for (boolean elite : List.of(false, true)) {
			var mob = NecromorphSpawner.spawn(level, start.south(5), Variant.BRUTE, elite, false);
			try {
				// Zombie.finalizeSpawn can choose a 0.98-block baby, below this horizontal ray.
				mob.setBaby(false);
				mob.setOnGround(true);
				mob.setDeltaMovement(Vec3.ZERO);
				float initialHealth = mob.getHealth();
				h.assertTrue(Hitscan.fire(player, 3, 10, 0) && mob.getHealth() < initialHealth, "opening round missed, elite=" + elite
						+ " eye=" + player.getEyePosition() + " bounds=" + mob.getBoundingBox()
						+ " nearby=" + level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
								new net.minecraft.world.phys.AABB(player.getEyePosition(), mob.getEyePosition()).inflate(.5)));
				double impulse = mob.getDeltaMovement().z;
				h.assertTrue(elite ? impulse > 0 && impulse < .1 : impulse > .3, "impulse " + impulse);
				Vec3 pursuit = new Vec3(0, 0, -.2);
				for (double ap : new double[]{0, .5, 1}) {
					float before = mob.getHealth();
					mob.setDeltaMovement(pursuit);
					h.assertTrue(Hitscan.fire(player, 3, 10, 0, 0, ap) && mob.getHealth() < before, "lost burst damage");
					h.assertTrue(mob.getDeltaMovement().equals(pursuit) == elite, "pursuit elite=" + elite + " ap=" + ap);
				}
				mob.hurtTime = 0;
				mob.setDeltaMovement(Vec3.ZERO);
				Hitscan.fire(player, 2, 10, 0);
				h.assertTrue(mob.getDeltaMovement().z > 0, "resistance persisted after burst");
				if (!elite) continue;
				var goal = (InfectedStrikeGoal) mob.getGoalSelector().getAvailableGoals().stream()
						.map(w -> w.getGoal()).filter(g -> g instanceof InfectedStrikeGoal).findFirst().orElseThrow();
				// makeMockServerPlayerInLevel always reports creative. Use an
				// attackable target off the firing line to start a real charge.
				var bait = EntityTypes.VILLAGER.spawn(level, start.south(5).east(4), EntitySpawnReason.EVENT);
				double passive = mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
				mob.setTarget(bait);
				goal.checkAndPerformAttack(bait);
				bait.discard();
				mob.hurtTime = 0;
				mob.setDeltaMovement(Vec3.ZERO);
				float health = mob.getHealth();
				Hitscan.fire(player, 3, 10, 0);
				h.assertTrue(mob.getHealth() < health && mob.getDeltaMovement().equals(Vec3.ZERO)
						&& mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == 1, "brace hp=" + mob.getHealth() + " velocity=" + mob.getDeltaMovement()
						+ " resist=" + mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
				goal.stop();
				h.assertTrue(mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == passive, "brace leaked on abort");
			} finally {
				mob.discard();
			}
		}
		h.succeed();
	}

	@GameTest(maxTicks = 60)
	public void strikeWindows(GameTestHelper h) {
		var level = h.getLevel();
		level.getServer().setDifficulty(Difficulty.NORMAL, true);
		BlockPos start = h.absolutePos(new BlockPos(2, 33, 3));
		for (int x = -1; x <= 9; x++) {
			for (int z = -2; z <= 2; z++) level.setBlockAndUpdate(start.offset(x,-1,z), Blocks.STONE.defaultBlockState());
		}
		for (Variant role : List.of(Variant.MELEE, Variant.STALKER, Variant.LEAPER, Variant.BRUTE)) {
			strike(h, start, role, false);
			strike(h, start, role, true);
		}
		h.succeed();
	}

	private static void strike(GameTestHelper h, BlockPos start, Variant role, boolean evade) {
		ServerLevel level = h.getLevel();
		int distance = role == Variant.MELEE ? 1 : role == Variant.STALKER ? 6 : 4;
		var body = (PathfinderMob) NecromorphSpawner.spawn(level, start, role, role == Variant.BRUTE, false);
		var victim = EntityTypes.VILLAGER.spawn(level, start.east(distance), EntitySpawnReason.EVENT);
		var clock = (ServerLevelData) level.getLevelData();
		long old = clock.getGameTime();
		try {
			victim.setNoAi(true);
			body.setBaby(false);
			body.setOnGround(true);
			body.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
			double passive = body.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
			body.setTarget(victim);
			var goal = (InfectedStrikeGoal) body.getGoalSelector().getAvailableGoals().stream()
					.map(w -> w.getGoal()).filter(g -> g instanceof InfectedStrikeGoal).findFirst().orElseThrow();
			clock.setGameTime(18000L);
			float health = victim.getHealth();
			goal.checkAndPerformAttack(victim);
			h.assertTrue(((NecromorphMob.Striker) body).strikeStart() == 18000L, "missing windup " + role);
			for (int i=1; i<role.windup; i++) {
				clock.setGameTime(18000L+i);
				goal.tick();
				h.assertTrue(health == victim.getHealth(), "windup dealt damage " + role);
			}
			if (evade) {
				if (role == Variant.BRUTE) {
					for (int y=0; y<3; y++) level.setBlockAndUpdate(start.offset(2,y,0), Blocks.STONE.defaultBlockState());
				} else {
					victim.setPos(start.getX()+.5, start.getY(), start.getZ()+2.25);
				}
			}
			for (int i=0; i<role.action; i++) {
				clock.setGameTime(18000L + role.windup + i);
				goal.tick();
				if (role == Variant.STALKER && i < role.action-1) {
					h.assertTrue(victim.getHealth() == health, "stalker hit before materialising");
				}
				if (role == Variant.LEAPER || role == Variant.BRUTE) {
					body.travel(Vec3.ZERO);
					if (role == Variant.LEAPER && i == 0) h.assertTrue(body.getY() > start.getY(), "no leap");
				}
			}
			h.assertTrue(evade ? health == victim.getHealth() : health > victim.getHealth(),
					"strike " + role + " evade=" + evade + " body=" + body.position() + " victim=" + victim.position());
			if (role == Variant.BRUTE) h.assertTrue(body.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) == passive,
					"brace persisted after contact or miss");
			if (role == Variant.BRUTE && evade) h.assertTrue(body.getX() < start.getX()+2, "charge crossed stone");
			body.setTarget(null);
			goal.tick();
			h.assertTrue(((NecromorphMob.Striker) body).strikeStart() < 0, "lost target left pending strike");
		} finally {
			clock.setGameTime(old);
			body.discard();
			victim.discard();
			for (int y=0; y<3; y++) level.setBlockAndUpdate(start.offset(2,y,0), Blocks.AIR.defaultBlockState());
		}
	}

	@GameTest(maxTicks = 60)
	public void infectedKillsConvertOutsideMarker(GameTestHelper h) {
		var level = h.getLevel();
		var pos = new BlockPos(3, 146, 3);
		h.assertFalse(MarkerRegistry.isWithinActive(level, h.absolutePos(pos), MarkerBlockEntity.RADIUS),
				"death fixture must be outside a marker");
		for (var type : List.of(EntityTypes.SKELETON, G2Entities.NECROMORPH_SKELETON,
				G2Entities.NECROMORPH_SPIDER, G2Entities.NECROMORPH_CREEPER, G2Entities.NECROMORPH_ENDERMAN,
				G2Entities.NECROMORPH, G2Entities.NECROMORPH_BRUTE)) {
			var attacker = h.spawn(type, pos.west());
			var host = h.spawn(EntityTypes.ZOMBIE, pos);
			try {
				host.hurtServer(level, level.damageSources().mobAttack(attacker), 1000f);
				h.assertFalse(host.isAlive(), "attack must kill the host " + type);
				var bodies = level.getEntitiesOfClass(Mob.class, AABB.ofSize(host.position(), 4, 6, 4),
						m -> m != attacker && m.getType() == G2Entities.NECROMORPH);
				int count = bodies.size();
				bodies.forEach(Mob::discard);
				h.assertTrue(count == (type == EntityTypes.SKELETON ? 0 : 1),
						"unexpected conversion count " + count + " for killer " + type);
			} finally {
				host.discard();
				attacker.discard();
			}
		}
		h.succeed();
	}

	@GameTest(maxTicks = 60)
	public void markerConversionsAndBodies(GameTestHelper h) {
		var level = h.getLevel();
		level.getServer().setDifficulty(Difficulty.NORMAL, true);
		var eye = h.absolutePos(new BlockPos(2, 83, 3));
		level.setBlockAndUpdate(eye, G2Blocks.MARKER.defaultBlockState());
		var core = (MarkerBlockEntity)level.getBlockEntity(eye);
		h.assertTrue(MarkerRegistry.isWithinActive(level, eye.east(32), 32)
				&& !MarkerRegistry.isWithinActive(level, eye.east(33), 32), "32 block radius");
		for (var source : List.of(EntityTypes.ZOMBIE, EntityTypes.WITHER_SKELETON, EntityTypes.SPIDER,
				EntityTypes.CREEPER, EntityTypes.ENDERMAN, EntityTypes.RAVAGER)) {
			var host = source.create(level, EntitySpawnReason.EVENT);
			host.setPos(eye.getX()+3, eye.getY(), eye.getZ());
			h.assertTrue(NecromorphConversion.tryConvert(level, host, false), "conversion " + source);
			var infected = level.getEntitiesOfClass(Mob.class, AABB.ofSize(host.position(), 4, 6, 4),
					m -> m instanceof NecromorphMob);
			h.assertTrue(infected.size() == 1, "one conversion per host");
			var mob = infected.getFirst();
			h.assertTrue(mob.getType() == NecromorphVariants.typeFor(source)
					&& Necromorphs.variant(mob) == NecromorphVariants.of(source).variant(), "host mapping " + source);
			if (source == EntityTypes.WITHER_SKELETON) h.assertTrue(mob.isHolding(Items.BOW), "no bow");
			h.assertFalse(NecromorphConversion.tryConvert(level, mob, true), "recursive conversion");
			mob.discard();
			host.discard();
		}
		core.setActivated(false);
		h.assertFalse(MarkerRegistry.isWithinActive(level, eye, 32), "inactive eye registered");
		level.setBlockAndUpdate(eye, Blocks.AIR.defaultBlockState());
		h.succeed();
	}

	@GameTest(maxTicks = 60)
	public void markerRotations(GameTestHelper h) {
		ServerLevel level = h.getLevel();
		var origin = h.absolutePos(new BlockPos(2, 120, 2));
		var manager = level.getServer().getStructureManager();
		for (var rotation : Rotation.values()) {
			var pivot = new BlockPos(7, 3, 7);
			for (String suffix : List.of("", "_nether", "_end")) {
				var piece = manager.get(G2xmc.id("marker/marker" + suffix)).orElseThrow();
				var settings = new StructurePlaceSettings().setRotation(rotation).setRotationPivot(pivot)
						.addProcessor(JigsawReplacementProcessor.INSTANCE);
				for (var terrain : List.of(Blocks.OAK_LOG, Blocks.STONE, Blocks.SAND)) {
					for (int x = -7; x <= 7; x++) {
						for (int z = -7; z <= 7; z++) {
							var pos = origin.offset(x, 0, z);
							level.setBlock(pos.below(5), Blocks.STONE.defaultBlockState(), 2);
							if (terrain == Blocks.OAK_LOG) {
								level.setBlock(pos.above(4), Blocks.OAK_LOG.defaultBlockState(), 2);
							} else if (terrain == Blocks.STONE) {
								for (int dy=-4; dy<=x/2; dy++) level.setBlock(pos.above(dy), Blocks.STONE.defaultBlockState(), 2);
							} else {
								level.setBlock(pos, Blocks.SAND.defaultBlockState(), 2);
							}
						}
					}
					BlockPos base = origin.subtract(pivot).below();
					h.assertTrue(piece.placeInWorld(level, base, base, settings, level.getRandom(), 2), "marker template placement");
					h.assertTrue(level.getBlockEntity(origin.above()) instanceof MarkerBlockEntity, "core position");
					var crate = origin.offset(new BlockPos(-5, 0, 2).rotate(rotation));
					h.assertTrue(level.getBlockState(crate).is(Blocks.CHEST) && level.getBlockState(crate.above()).isAir()
							&& !level.getBlockState(crate.below()).isAir(), "cache buried or unsupported");
					for (int i=-7; i<=7; i++) {
						var path = origin.offset(new BlockPos(-4, 0, i).rotate(rotation));
						if (i != -2 && i != 3) h.assertTrue(level.getBlockState(path).isAir(), "lane obstructed at " + path);
						h.assertTrue(!level.getBlockState(path.below(4)).isAir(), "undercut footing");
						for (int side : new int[]{-1, 1}) {
							var exit = origin.offset(new BlockPos(side*7, 0, i).rotate(rotation));
							h.assertTrue(level.getBlockState(exit).isAir() && level.getBlockState(exit.above()).isAir()
									&& !level.getBlockState(exit.below()).isAir(), "escape lane blocked " + exit);
						}
					}
					h.assertTrue(level.getBlockState(origin.offset(new BlockPos(-4,0,-2).rotate(rotation))).is(G2Blocks.NECRO_SPAWNER),
							"exposed cage missing");
				}
			}
		}
		level.setBlockAndUpdate(origin.above(), Blocks.AIR.defaultBlockState());
		h.succeed();
	}
}
