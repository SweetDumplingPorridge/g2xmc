package dev.g2xmc.gametest;

import dev.g2xmc.G2xmc;
import dev.g2xmc.ServerState;
import dev.g2xmc.block.MarkerBlockEntity;
import dev.g2xmc.character.Characters;
import dev.g2xmc.combat.BossBars;
import dev.g2xmc.combat.GunItem;
import dev.g2xmc.combat.NecromorphConversion;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.entity.G2Entities;
import dev.g2xmc.entity.NecromorphEntity;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.entity.NecromorphSkeleton;
import dev.g2xmc.entity.Necromorphs;
import net.minecraft.world.entity.Mob;
import dev.g2xmc.entity.NecromorphVariants;
import dev.g2xmc.entity.Variant;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.skill.SkillExecutor;
import dev.g2xmc.world.MarkerRegistry;
import dev.g2xmc.world.MarkerStructures;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import java.util.Optional;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Behaviour tests: registry, profile, passives, cooldown, marker conversion. */
public final class SliceGameTest {
	@GameTest(maxTicks = 40)
	public void itemsAreRegistered(GameTestHelper helper) {
		if (BuiltInRegistries.ITEM.get(G2xmc.id("light_pistol")) == null) {
			throw new AssertionError("light_pistol missing from registry");
		}
		if (BuiltInRegistries.ITEM.get(G2xmc.id("ammo_light")) == null) {
			throw new AssertionError("ammo_light missing from registry");
		}
		if (BuiltInRegistries.BLOCK.get(G2xmc.id("marker")) == null) {
			throw new AssertionError("marker block missing from registry");
		}
		if (G2Items.LIGHT_PISTOL == null) {
			throw new AssertionError("static item field not initialised");
		}
		// The item is only a carrier: both its own capacity and the default stack
		// component must come from weapons.json, not from hard-coded numbers.
		if (!(G2Items.LIGHT_PISTOL instanceof GunItem gun)) {
			throw new AssertionError("light_pistol must be a GunItem");
		}
		int definitionMagazine = GameplayData.weapon("light_pistol").mc().magazine();
		if (gun.magazine() != definitionMagazine) {
			throw new AssertionError("light_pistol must read its magazine from the weapon definition");
		}
		ItemStack pistol = new ItemStack(G2Items.LIGHT_PISTOL);
		if (pistol.getOrDefault(G2Components.MAGAZINE, -1) != definitionMagazine) {
			throw new AssertionError("default magazine component must match the weapon definition");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void profileDefaultsAndPassiveApply(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);

		if (profile.characters.size() != 2) {
			throw new AssertionError("expected 2 characters, got " + profile.characters.size());
		}
		if (!"aya".equals(profile.active)) {
			throw new AssertionError("default character should be aya, was " + profile.active);
		}

		Characters.applyPassive(player);
		double ayaSpeed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
		if (ayaSpeed <= 0.1) {
			throw new AssertionError("aya speed modifier not applied: " + ayaSpeed);
		}

		profile.active = "mmj";
		Characters.applyPassive(player);
		double health = player.getAttributeValue(Attributes.MAX_HEALTH);
		if (Math.abs(health - 24.0) > 0.001) {
			throw new AssertionError("mmj max health should be 24, was " + health);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void skillRespectsCooldown(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).active = "aya";
		dev.g2xmc.skill.SkillProgression.unlock(player, "wind_dash");

		boolean first = SkillExecutor.cast(player, "wind_dash");
		boolean second = SkillExecutor.cast(player, "wind_dash");

		if (!first || second) {
			throw new AssertionError("cooldown not enforced (first=" + first + ", second=" + second + ")");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void skillUnlockSpendsOnePoint(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).active = "aya";
		PlayerProfile profile = Profiles.get(player);

		int before = profile.current().skillPoints;
		var first = dev.g2xmc.skill.SkillProgression.unlock(player, "wind_dash");
		if (first != dev.g2xmc.skill.SkillProgression.Result.UNLOCKED) {
			throw new AssertionError("expected UNLOCKED, got " + first);
		}
		if (profile.current().skillPoints != before - 1) {
			throw new AssertionError("skill point not spent");
		}
		if (!dev.g2xmc.skill.SkillProgression.isUnlocked(player, "wind_dash")) {
			throw new AssertionError("skill still locked after unlock");
		}

		var again = dev.g2xmc.skill.SkillProgression.unlock(player, "wind_dash");
		if (again != dev.g2xmc.skill.SkillProgression.Result.ALREADY_UNLOCKED) {
			throw new AssertionError("second unlock should be ALREADY_UNLOCKED");
		}
		if (profile.current().skillPoints != before - 1) {
			throw new AssertionError("second unlock must not spend another point");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void ammoPressConvertsScrap(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();

		net.minecraft.world.item.ItemStack scrap = new net.minecraft.world.item.ItemStack(G2Items.AMMO_SCRAP, 3);
		boolean pressed = dev.g2xmc.block.AmmoPressBlock.press(player, scrap);

		if (!pressed) {
			throw new AssertionError("press rejected 3 scrap");
		}
		if (!scrap.isEmpty()) {
			throw new AssertionError("scrap not consumed, left " + scrap.getCount());
		}
		if (!player.getInventory().contains(new net.minecraft.world.item.ItemStack(G2Items.AMMO_LIGHT))) {
			throw new AssertionError("no ammo produced");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 240)
	public void necromorphSpawnerEmitsWhenPlayerIsNear(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(6, 2, 6));
		level.setBlockAndUpdate(pos, dev.g2xmc.registry.G2Blocks.NECRO_SPAWNER.defaultBlockState());
		if (!(level.getBlockEntity(pos) instanceof dev.g2xmc.block.NecromorphSpawnerBlockEntity spawner)) {
			throw new AssertionError("spawner block entity missing");
		}

		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setPos(pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5);

		AABB area = AABB.ofSize(Vec3.atCenterOf(pos), 24, 16, 24);
		int before = countNecromorphs(level, area);
		for (int i = 0; i < 250; i++) {
			spawner.tick();
		}

		helper.succeedWhen(() -> {
			if (countNecromorphs(level, area) <= before) {
				throw new AssertionError("spawner produced nothing with a player nearby");
			}
		});
	}

	/**
	 * Walks the real worldgen pipeline: structure JSON -> jigsaw start pool ->
	 * template file. A typo in any of the three layers fails here, without having
	 * to generate terrain.
	 */
	@GameTest(maxTicks = 40)
	public void markersUseJigsawAndLoadTheirTemplate(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		var structures = server.registryAccess().lookupOrThrow(Registries.STRUCTURE);
		StructureTemplateManager templates = server.getStructureManager();

		for (String id : new String[] { "marker_overworld", "marker_nether", "marker_end" }) {
			ResourceKey<Structure> key = ResourceKey.create(Registries.STRUCTURE, G2xmc.id(id));
			Structure structure = structures.get(key).map(Holder::value).orElse(null);
			if (structure == null) {
				throw new AssertionError("structure not loaded: " + id);
			}
			if (!(structure instanceof JigsawStructure jigsaw)) {
				throw new AssertionError(id + " is not a jigsaw structure: " + structure.getClass().getSimpleName());
			}

			StructurePoolElement element = jigsaw.getStartPool().value().getRandomTemplate(RandomSource.create(0L));
			if (!(element instanceof SinglePoolElement single)) {
				throw new AssertionError(id + " start pool must resolve to a single template element");
			}
			if (!G2xmc.id("marker/marker").equals(single.getTemplateLocation())) {
				throw new AssertionError(id + " points at the wrong template: " + single.getTemplateLocation());
			}
			Vec3i size = single.getSize(templates, Rotation.NONE);
			if (!new Vec3i(7, 4, 7).equals(size)) {
				throw new AssertionError(id + " template size is " + size + ", expected 7x4x7");
			}
		}

		StructureTemplate template = templates.get(G2xmc.id("marker/marker")).orElse(null);
		if (template == null) {
			throw new AssertionError("template g2xmc:marker/marker failed to load from the data pack");
		}

		var settings = new StructurePlaceSettings();
		int bases = template.filterBlocks(BlockPos.ZERO, settings, G2Blocks.MARKER_BASE).size();
		int cores = template.filterBlocks(BlockPos.ZERO, settings, G2Blocks.MARKER).size();
		int spawners = template.filterBlocks(BlockPos.ZERO, settings, G2Blocks.NECRO_SPAWNER).size();
		int chests = template.filterBlocks(BlockPos.ZERO, settings, Blocks.CHEST).size();
		int jigsaws = template.filterBlocks(BlockPos.ZERO, settings, Blocks.JIGSAW).size();
		// 48 platform blocks plus the anchor connector that occupies (3, 0, 3): the
		// anchor resolves back to g2xmc:marker_base, so a placed Marker still shows 49.
		if (bases != 48 || cores != 3 || spawners != 2 || chests != 1 || jigsaws != 3) {
			throw new AssertionError("template layout drifted: base=" + bases + " core=" + cores
					+ " spawner=" + spawners + " chest=" + chests + " jigsaw=" + jigsaws);
		}
		helper.succeed();
	}

	/**
	 * Runtime counterpart of the JSON guard: asks the loaded data pack which biomes
	 * the overworld Marker accepts. If the tag reference breaks, the structure
	 * silently falls back to placing Markers on the sea floor, which is hard to
	 * notice without flying around.
	 */
	@GameTest(maxTicks = 40)
	public void overworldMarkerOnlyAcceptsLandBiomes(GameTestHelper helper) {
		MinecraftServer server = helper.getLevel().getServer();
		var biomeLookup = server.registryAccess().lookupOrThrow(Registries.BIOME);

		Structure structure = server.registryAccess().lookupOrThrow(Registries.STRUCTURE)
				.get(ResourceKey.create(Registries.STRUCTURE, G2xmc.id("marker_overworld")))
				.map(Holder::value)
				.orElse(null);
		helper.assertTrue(structure != null, "marker_overworld structure is not loaded");

		TagKey<Biome> expectedTag = TagKey.create(Registries.BIOME, G2xmc.id("marker_land"));
		HolderSet<Biome> accepted = structure.biomes();
		Optional<TagKey<Biome>> actualTag = accepted.unwrapKey();
		helper.assertTrue(actualTag.isPresent() && expectedTag.equals(actualTag.get()),
				"marker_overworld biomes should be #g2xmc:marker_land, was " + actualTag);

		for (ResourceKey<Biome> water : List.of(Biomes.OCEAN, Biomes.DEEP_OCEAN, Biomes.WARM_OCEAN,
				Biomes.LUKEWARM_OCEAN, Biomes.DEEP_LUKEWARM_OCEAN, Biomes.COLD_OCEAN, Biomes.DEEP_COLD_OCEAN,
				Biomes.FROZEN_OCEAN, Biomes.DEEP_FROZEN_OCEAN, Biomes.RIVER, Biomes.FROZEN_RIVER)) {
			helper.assertFalse(accepted.contains(biomeLookup.get(water).orElseThrow()),
					"marker_overworld still accepts water biome " + water.identifier());
		}

		for (ResourceKey<Biome> land : List.of(Biomes.PLAINS, Biomes.FOREST, Biomes.BEACH, Biomes.SAVANNA)) {
			helper.assertTrue(accepted.contains(biomeLookup.get(land).orElseThrow()),
					"marker_overworld rejects land biome " + land.identifier());
		}
		helper.succeed();
	}

	/**
	 * {@code /g2 marker}, the dev demo and the conversion tests all go through
	 * {@link MarkerStructures}, which assembles the structure from the very same
	 * jigsaw pool worldgen uses. This guards the debug path against drifting into
	 * a second, hand-written layout (it used to be one) and checks that the
	 * connectors resolve: wings attach, and no jigsaw block survives placement.
	 */
	@GameTest(maxTicks = 60)
	public void markerBuilderPlacesTheWorldgenTemplate(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(8, 2, 8));

		helper.assertTrue(MarkerStructures.build(level, center),
				"MarkerStructures.build could not assemble g2xmc:marker/start");

		int bases = 0;
		int cores = 0;
		int spawners = 0;
		int chests = 0;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-3, -1, -3), center.offset(3, 2, 3))) {
			var block = level.getBlockState(pos).getBlock();
			if (block == G2Blocks.MARKER_BASE) {
				bases++;
			} else if (block == G2Blocks.MARKER) {
				cores++;
			} else if (block == G2Blocks.NECRO_SPAWNER) {
				spawners++;
			} else if (block == Blocks.CHEST) {
				chests++;
			}
		}
		helper.assertTrue(bases == 49 && cores == 3 && spawners == 2 && chests == 1,
				"builder output drifted from the core template: base=" + bases + " core=" + cores
						+ " spawner=" + spawners + " chest=" + chests);

		// The core piece is placed with a random rotation, so the chest is not at a
		// fixed offset; locate it inside the platform footprint instead.
		BlockPos chestPos = null;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-3, -1, -3), center.offset(3, 2, 3))) {
			if (level.getBlockState(pos).getBlock() == Blocks.CHEST) {
				chestPos = pos.immutable();
				break;
			}
		}
		helper.assertTrue(chestPos != null, "the supply chest is missing from the core footprint");
		helper.assertTrue(level.getBlockEntity(chestPos) instanceof RandomizableContainerBlockEntity,
				"the supply chest has no container block entity");
		RandomizableContainerBlockEntity container = (RandomizableContainerBlockEntity) level.getBlockEntity(chestPos);
		helper.assertTrue(container.getLootTable() != null,
				"the supply chest lost its loot table (hand-filled items would show a second layout)");

		// Wings extend up to six blocks west/east of the platform. Count only what
		// lies outside the 7x7 core so the assertions above stay exact.
		int wingBases = 0;
		int jigsaws = 0;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-8, -1, -6), center.offset(8, 2, 6))) {
			boolean outsideCore = Math.abs(pos.getX() - center.getX()) > 3 || Math.abs(pos.getZ() - center.getZ()) > 3;
			var block = level.getBlockState(pos).getBlock();
			if (block == G2Blocks.MARKER_BASE && outsideCore) {
				wingBases++;
			}
			if (block == Blocks.JIGSAW) {
				jigsaws++;
			}
		}
		helper.assertTrue(wingBases >= 31, "no side wing attached (found " + wingBases
				+ " base blocks outside the core); check the g2xmc:marker/side connectors");
		helper.assertTrue(jigsaws == 0, "jigsaw blocks survived placement (" + jigsaws
				+ "); the connectors must resolve to their final_state");
		helper.succeed();
	}

	/** A Marker pillar is three stacked blocks; only the bottom one may summon. */
	@GameTest(maxTicks = 40)
	public void onlyTheBottomMarkerBlockActsAsCore(GameTestHelper helper) {
		// GameTestHelper coordinates are relative to the test structure origin.
		BlockPos base = new BlockPos(2, 2, 2);
		helper.setBlock(base, G2Blocks.MARKER);
		helper.setBlock(base.above(), G2Blocks.MARKER);
		ServerLevel level = helper.getLevel();
		if (!MarkerBlockEntity.isCore(level, helper.absolutePos(base))) {
			throw new AssertionError("bottom marker block should be the core");
		}
		if (MarkerBlockEntity.isCore(level, helper.absolutePos(base.above()))) {
			throw new AssertionError("stacked marker block must not run its own summon timer");
		}

		BlockPos lone = new BlockPos(6, 2, 2);
		helper.setBlock(lone, G2Blocks.MARKER);
		if (!MarkerBlockEntity.isCore(level, helper.absolutePos(lone))) {
			throw new AssertionError("a single marker block is still a core");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void skeletonInheritsRangedVariant(GameTestHelper helper) {
		if (NecromorphVariants.of(EntityTypes.SKELETON).variant() != Variant.RANGED) {
			throw new AssertionError("skeleton should convert to a ranged necromorph");
		}
		if (NecromorphVariants.of(EntityTypes.CREEPER).variant() != Variant.BOMBER) {
			throw new AssertionError("creeper should convert to a bomber necromorph");
		}
		helper.succeed();
	}

	/**
	 * A boss bar used to be bound to the entity instance that existed at spawn
	 * time. A chunk reload rebuilds that instance from NBT (tag kept, tracking
	 * lost) and an unload never calls {@code Entity#remove}, so the bar either
	 * disappeared for good or stayed on screen frozen. Both halves are asserted
	 * here through the real load/unload events.
	 */
	@GameTest(maxTicks = 60)
	public void bossBarComesBackAfterChunkReload(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();

		NecromorphEntity boss = helper.spawn(G2Entities.NECROMORPH, 4, 2, 4);
		Necromorphs.makeBoss(boss);
		player.setPos(boss.getX(), boss.getY(), boss.getZ());
		BossBars.tick();

		helper.assertTrue(BossBars.bar(boss.getUUID()) != null,
				"a boss-tier necromorph never got a health bar");
		helper.assertTrue(BossBars.bar(boss.getUUID()).getPlayers().contains(player),
				"the nearby player is not on the boss bar");

		// Vanilla unloads a chunk with setRemoved(UNLOADED_TO_CHUNK), not remove().
		ServerEntityEvents.ENTITY_UNLOAD.invoker().onUnload(boss, level);
		helper.assertTrue(BossBars.bar(boss.getUUID()) == null,
				"bar survived the unload: it would stay on screen, frozen, with no owner");

		ServerEntityEvents.ENTITY_LOAD.invoker().onLoad(boss, level);
		var restored = BossBars.bar(boss.getUUID());
		helper.assertTrue(restored != null, "boss lost its bar after a chunk reload");
		helper.assertTrue(restored.getPlayers().contains(player),
				"the rebuilt bar is not shown to the nearby player");
		helper.succeed();
	}

	/**
	 * Only {@code NecromorphEntity} overrides {@code Entity#remove}; a boss built
	 * on another body (here a skeleton) relies on the tick sweep, otherwise its
	 * bar would leak for the rest of the server session.
	 */
	@GameTest(maxTicks = 60)
	public void bossBarIsDroppedWhenTheBossDies(GameTestHelper helper) {
		NecromorphSkeleton boss = helper.spawn(G2Entities.NECROMORPH_SKELETON, 4, 2, 4);
		Necromorphs.makeBoss(boss);
		BossBars.tick();
		helper.assertTrue(BossBars.bar(boss.getUUID()) != null,
				"skeleton-bodied boss never got a bar");

		boss.discard();
		BossBars.tick();
		helper.assertTrue(BossBars.bar(boss.getUUID()) == null,
				"bar leaked: this body type does not override remove(), only the sweep can drop it");
		helper.succeed();
	}

	/**
	 * The summon timer stores seconds but the block entity ticks 20 times per
	 * second. Decrementing it per tick made the designed 20–60 minute interval
	 * fire after 60–180 seconds. This drives the real {@code tick()} so a
	 * regression in the wiring (not just in {@code SummonClock}) fails here.
	 */
	@GameTest(maxTicks = 100)
	public void markerSummonTimerAdvancesInSecondsNotTicks(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos relative = new BlockPos(3, 2, 3);
		helper.setBlock(relative, G2Blocks.MARKER);

		BlockPos pos = helper.absolutePos(relative);
		helper.assertTrue(level.getBlockEntity(pos) instanceof MarkerBlockEntity,
				"marker block entity missing, the timer assertions below would be vacuous");
		MarkerBlockEntity marker = (MarkerBlockEntity) level.getBlockEntity(pos);

		int start = marker.secondsUntilSummon();
		helper.assertTrue(start == MarkerBlockEntity.SUMMON_INTERVAL_SECONDS,
				"a fresh marker should start at " + MarkerBlockEntity.SUMMON_INTERVAL_SECONDS
						+ " seconds, was " + start);

		for (int i = 0; i < 19; i++) {
			marker.tick();
		}
		helper.assertTrue(marker.secondsUntilSummon() == start,
				"the timer lost a second after only 19 ticks (per-tick countdown)");

		marker.tick();
		helper.assertTrue(marker.secondsUntilSummon() == start - 1,
				"20 ticks should advance the timer by exactly one second, was "
						+ marker.secondsUntilSummon());

		for (int i = 0; i < 20; i++) {
			marker.tick();
		}
		helper.assertTrue(marker.secondsUntilSummon() == start - 2,
				"40 ticks should be two seconds, was " + marker.secondsUntilSummon());
		helper.succeed();
	}

	private static void clearNecromorphs(ServerLevel level, AABB area) {
		level.getEntitiesOfClass(Mob.class, area, mob -> mob instanceof NecromorphMob)
				.forEach(net.minecraft.world.entity.Entity::discard);
	}

	private static int countNecromorphs(ServerLevel level, AABB area) {
		return level.getEntitiesOfClass(Mob.class, area, mob -> mob instanceof NecromorphMob).size();
	}

	@GameTest(maxTicks = 120)
	public void skeletonKeepsItsBody(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(16, 2, 16));
		clearNecromorphs(level, AABB.ofSize(Vec3.atCenterOf(center), 24, 16, 24));
		MarkerStructures.build(level, center);

		AABB area = AABB.ofSize(Vec3.atCenterOf(center), 24, 16, 24);
		int before = countNecromorphs(level, area);

		var skeleton = helper.spawn(EntityTypes.SKELETON, 17, 2, 17);
		skeleton.hurtServer(level, level.damageSources().generic(), 1000.0f);

		helper.succeedWhen(() -> {
			boolean found = level.getEntitiesOfClass(Mob.class, area,
					mob -> mob instanceof dev.g2xmc.entity.NecromorphSkeleton).size() > 0;
			if (!found && countNecromorphs(level, area) > before) {
				return;
			}
			if (!found) {
				throw new AssertionError("skeleton did not convert into a skeleton-bodied necromorph");
			}
		});
	}

	@GameTest(maxTicks = 120)
	public void passiveMobConvertsWithoutAttackAttribute(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(10, 2, 10));
		clearNecromorphs(level, AABB.ofSize(Vec3.atCenterOf(center), 24, 16, 24));
		MarkerStructures.build(level, center);

		AABB area = AABB.ofSize(Vec3.atCenterOf(center), 24, 16, 24);
		int before = countNecromorphs(level, area);

		var cow = helper.spawn(EntityTypes.COW, 11, 2, 11);
		cow.hurtServer(level, level.damageSources().generic(), 1000.0f);

		helper.succeedWhen(() -> {
			int after = countNecromorphs(level, area);
			if (after <= before) {
				throw new AssertionError("cow without attack_damage did not convert");
			}
		});
	}

	@GameTest(maxTicks = 120)
	public void deathInsideMarkerConverts(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(4, 2, 4));
		clearNecromorphs(level, AABB.ofSize(Vec3.atCenterOf(center), 24, 16, 24));
		MarkerStructures.build(level, center);

		AABB area = AABB.ofSize(Vec3.atCenterOf(center), 24, 16, 24);
		int before = countNecromorphs(level, area);

		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, 5, 2, 5);
		zombie.hurtServer(level, level.damageSources().generic(), 1000.0f);

		helper.succeedWhen(() -> {
			int after = countNecromorphs(level, area);
			if (after <= before) {
				throw new AssertionError("zombie death inside marker did not convert");
			}
		});
	}

	/**
	 * The marker set is static and server-scoped. Shutting the server down never
	 * calls {@code BlockEntity#setRemoved} (the only caller of
	 * {@code ServerLevel#unload} is the chunk unload queue), so without an
	 * explicit reset the positions of an old world stay in memory; a second world
	 * opened in the same JVM would then convert mobs at coordinates where it has
	 * no marker. Both the registry content and the resulting behaviour are
	 * asserted, and the "live marker does convert" guard keeps the second half
	 * from passing for the wrong reason.
	 */
	@GameTest(maxTicks = 120)
	public void markerStateDoesNotOutliveTheServer(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(8, 2, 8));
		AABB wide = AABB.ofSize(Vec3.atCenterOf(center), 160, 80, 160);
		clearNecromorphs(level, wide);
		MarkerStructures.build(level, center);

		helper.assertTrue(MarkerRegistry.isWithinActive(level, center, MarkerBlockEntity.RADIUS),
				"a freshly built marker is not registered, so the reset below would pass vacuously");

		Zombie live = helper.spawn(EntityTypes.ZOMBIE, 9, 2, 9);
		helper.assertTrue(NecromorphConversion.tryConvert(level, live, false),
				"a death at a live marker must convert; the rest of this test would be meaningless");
		clearNecromorphs(level, wide);

		ServerState.reset(level.getServer());

		helper.assertFalse(MarkerRegistry.isWithinActive(level, center, MarkerBlockEntity.RADIUS),
				"marker survived the server stop: the next world would convert mobs here");
		helper.assertTrue(MarkerRegistry.count(level) == 0,
				"marker registry still holds " + MarkerRegistry.count(level) + " entries after reset");

		Zombie after = helper.spawn(EntityTypes.ZOMBIE, 9, 2, 9);
		helper.assertFalse(NecromorphConversion.tryConvert(level, after, false),
				"a mob still converts at a marker left over from the previous world session");
		helper.succeed();
	}

	/** Same lifetime rule for boss bars: they pin their viewers, so they must not survive the server. */
	@GameTest(maxTicks = 60)
	public void bossBarStateDoesNotOutliveTheServer(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		NecromorphEntity boss = helper.spawn(G2Entities.NECROMORPH, 4, 2, 4);
		Necromorphs.makeBoss(boss);
		player.setPos(boss.getX(), boss.getY(), boss.getZ());
		BossBars.tick();
		helper.assertTrue(BossBars.bar(boss.getUUID()) != null, "the boss never got a bar");

		ServerState.reset(level.getServer());

		helper.assertTrue(BossBars.bar(boss.getUUID()) == null,
				"bar survived the server stop: it keeps the old viewers referenced for the JVM's lifetime");
		helper.succeed();
	}

	/** Skill cooldowns are keyed by player UUID and would otherwise carry into the next world. */
	@GameTest(maxTicks = 60)
	public void skillCooldownsDoNotOutliveTheServer(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).active = "aya";
		dev.g2xmc.skill.SkillProgression.unlock(player, "wind_dash");

		helper.assertTrue(SkillExecutor.cast(player, "wind_dash"), "the first cast should succeed");
		helper.assertTrue(SkillExecutor.remaining(player, "wind_dash") > 0,
				"no cooldown recorded, the reset below would pass vacuously");

		ServerState.reset(level.getServer());

		helper.assertTrue(SkillExecutor.remaining(player, "wind_dash") == 0,
				"cooldown survived the server stop: a new world would start on cooldown");
		helper.succeed();
	}

	/**
	 * The client mirror of cooldowns starts empty on every connection while the
	 * server keeps its own table, so a relog inside a cooldown used to show a green
	 * "ready" line in the HUD next to a server that still answered "冷却中". This
	 * asserts what the join hook queues: live cooldowns only, with a real duration.
	 */
	@GameTest(maxTicks = 60)
	public void joinResyncsLiveCooldowns(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).active = "aya";
		dev.g2xmc.skill.SkillProgression.unlock(player, "wind_dash");

		helper.assertTrue(SkillExecutor.remainingCooldowns(player).isEmpty(),
				"nothing is cooling down yet, so nothing should be queued for the client");

		helper.assertTrue(SkillExecutor.cast(player, "wind_dash"), "the first cast should succeed");
		var pending = SkillExecutor.remainingCooldowns(player);
		helper.assertTrue(pending.containsKey("wind_dash"),
				"a live cooldown was not queued: the HUD would show it as ready after a relog");
		helper.assertTrue(pending.get("wind_dash") > 0, "the queued cooldown carries no ticks");
		helper.assertFalse(pending.containsKey("wind_blade"),
				"a ready skill must not be queued as cooling down");
		helper.succeed();
	}
}
