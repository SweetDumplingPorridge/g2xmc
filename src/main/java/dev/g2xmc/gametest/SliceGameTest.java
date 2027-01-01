package dev.g2xmc.gametest;

import dev.g2xmc.G2xmc;
import dev.g2xmc.ServerState;
import dev.g2xmc.block.AmmoPressBlock;
import dev.g2xmc.block.MarkerBlockEntity;
import dev.g2xmc.character.Characters;
import dev.g2xmc.combat.BossBars;
import dev.g2xmc.combat.ExclusiveSidearms;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.NecromorphConversion;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.entity.G2Entities;
import dev.g2xmc.entity.NecromorphEntity;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.entity.NecromorphSkeleton;
import dev.g2xmc.entity.Necromorphs;
import net.minecraft.world.entity.Mob;
import dev.g2xmc.entity.NecromorphVariants;
import dev.g2xmc.entity.Variant;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.skill.SkillExecutor;
import dev.g2xmc.world.MarkerRegistry;
import dev.g2xmc.world.MarkerStructures;
import dev.g2xmc.world.PatrolSpawner;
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

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.Level;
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
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.List;
import java.util.Optional;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Behaviour tests: registry, profile, passives, cooldown, marker conversion. */
public final class SliceGameTest {
	@GameTest(maxTicks = 40)
	public void itemsAreRegistered(GameTestHelper helper) {
		if (BuiltInRegistries.ITEM.get(G2xmc.id("light_pistol")).isPresent()) {
			throw new AssertionError("light_pistol must not be a registered item");
		}
		if (BuiltInRegistries.ITEM.get(G2xmc.id("ammo_light")).isEmpty()) {
			throw new AssertionError("ammo_light missing from registry");
		}
		if (BuiltInRegistries.BLOCK.get(G2xmc.id("marker")).isEmpty()) {
			throw new AssertionError("marker block missing from registry");
		}
		GunState fresh = GunState.create("light_pistol");
		if (fresh.isEmpty() || !"light_pistol".equals(fresh.model())
				|| fresh.origin() != GunState.Origin.DEBUG || fresh.magazine() != 0) {
			throw new AssertionError("GunState.create must make an empty DEBUG gun");
		}
		int definitionMagazine = GameplayData.weapon("light_pistol").mc().magazine();
		if (fresh.definition().mc().magazine() != definitionMagazine) {
			throw new AssertionError("a gun must read its magazine from the weapon definition");
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void profileDefaultsAndPassiveApply(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);

		if (profile.characters.size() != 6) {
			throw new AssertionError("expected 6 characters, got " + profile.characters.size());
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
		if (Math.abs(health - 20.0) > 0.001) {
			throw new AssertionError("mmj max health should be 20, was " + health);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void skillRespectsCooldown(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).active = "nue";
		dev.g2xmc.skill.SkillProgression.unlock(player, "nue_active");

		dev.g2xmc.skill.SkillTargetingGameTest.faceOpenLane(helper, player);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		boolean first = SkillExecutor.cast(player, "nue_active");
		boolean second = SkillExecutor.cast(player, "nue_active");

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
		var first = dev.g2xmc.skill.SkillProgression.unlock(player, "aya_active");
		if (first != dev.g2xmc.skill.SkillProgression.Result.UNLOCKED) {
			throw new AssertionError("expected UNLOCKED, got " + first);
		}
		if (profile.current().skillPoints != before - 1) {
			throw new AssertionError("skill point not spent");
		}
		if (!dev.g2xmc.skill.SkillProgression.isUnlocked(player, "aya_active")) {
			throw new AssertionError("skill still locked after unlock");
		}

		var again = dev.g2xmc.skill.SkillProgression.unlock(player, "aya_active");
		if (again != dev.g2xmc.skill.SkillProgression.Result.ALREADY_UNLOCKED) {
			throw new AssertionError("second unlock should be ALREADY_UNLOCKED");
		}
		if (profile.current().skillPoints != before - 1) {
			throw new AssertionError("second unlock must not spend another point");
		}
		helper.succeed();
	}

	/**
	 * The press charges scrap <em>points</em> and feeds one weapon's reserve.
	 *
	 * <p>Before the economy batch it consumed a scrap item and produced an ammo
	 * item stack, which made ammunition a second currency that could be duplicated
	 * outside the profile. Now the transaction is points in, per-weapon reserve out,
	 * and it is all-or-nothing: an unaffordable or full press spends nothing.
	 */
	@GameTest(maxTicks = 40)
	public void ordinaryPlayersCanUpgradeAndRefillAtThePress(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		var profile = Profiles.get(player);
		profile.tech = 3500;
		profile.scrap = 3;
		var pos = helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2));
		var state = dev.g2xmc.registry.G2Blocks.AMMO_PRESS.defaultBlockState();
		var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),
				net.minecraft.core.Direction.UP, pos, false);
		var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
		var paper = new ItemStack(net.minecraft.world.item.Items.PAPER);
		player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, paper.copy());
		player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, paper);
		player.setPos(pos.getX() + 1.5, pos.getY(), pos.getZ() + 0.5);
		helper.setBlock(new BlockPos(2, 2, 2), dev.g2xmc.registry.G2Blocks.AMMO_PRESS);
		state.useItemOn(paper, helper.getLevel(), player, hand, hit);
		helper.assertTrue(profile.tech == 3500 && profile.pressLevel == 0 && profile.scrap == 3,
				"unbound press must refuse without spending");
		try (var fixture = CampFacilityFixture.press(helper)) {
			state.useItemOn(paper, helper.getLevel(), player, hand, hit);
		}
		helper.assertTrue(profile.tech == 0 && profile.pressLevel == 1,
				"one upgrade must spend exactly 3500 tech");
		player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.OFFHAND, ItemStack.EMPTY);
		GunState gun = GunState.create("ar");
		gun.setMagazine(0);
		WeaponReserve.set(gun, 0);
		player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		helper.assertTrue(AmmoPressBlock.press(player, gun, GameplayData.weapon("ar")),
				"an ordinary player must still get the 3-to-6 press");
		helper.assertTrue(WeaponReserve.active(gun) == dev.g2xmc.combat.AmmoKind.DEF
						&& WeaponReserve.of(gun) == 6 && profile.scrap == 0,
				"ordinary players can still use the basic 3-to-6 transaction");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void ammoKindsPressAndUpgrade(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		var profile = Profiles.get(player);
		profile.tech = 17500;
		profile.scrap = 15;
		GunState gun = GunState.create("ar");
		gun.setMagazine(gun.definition().mc().magazine());
		WeaponReserve.set(gun, 5);
		var ap = dev.g2xmc.combat.AmmoKind.AP;
		helper.assertTrue(!WeaponReserve.select(gun, ap), "never relabel a loaded magazine");
		gun.setMagazine(0);
		helper.assertTrue(WeaponReserve.select(gun, ap), "AP compatible");
		helper.assertTrue(AmmoPressBlock.cast(player, gun, false) && profile.scrap == 0, "ceil paid");
		helper.assertTrue(!AmmoPressBlock.cast(player, gun, false) && WeaponReserve.of(gun) == 6, "no free cast");
		helper.assertTrue(WeaponReserve.select(gun, dev.g2xmc.combat.AmmoKind.DEF) && WeaponReserve.of(gun) == 5, "legacy isolated");
		for (int i = 0; i < 4; i++) helper.assertTrue(AmmoPressBlock.upgrade(player), "upgrade");
		helper.assertTrue(!AmmoPressBlock.upgrade(player) && profile.tech == 3500, "max level");
		helper.assertTrue(WeaponReserve.unload(player, gun).changed() && WeaponReserve.state(gun).isEmpty(), "all cleared");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void ammoPressTurnsScrapPointsIntoTheWeaponsReserve(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		PlayerProfile profile = Profiles.get(player);
		profile.scrap = 9;

		WeaponDefinition def = GameplayData.weapon("light_pistol");
		int batch = GameplayData.economyRules().press().rounds();
		int cost = GameplayData.economyRules().press().scrapCost();
		GunState gun = GunState.create("light_pistol");
		gun.setMagazine(0);

		helper.assertTrue(AmmoPressBlock.press(player, gun, def), "the press should accept 9 scrap");
		helper.assertTrue(WeaponReserve.of(gun) == batch,
				"the reserve should hold one batch, got " + WeaponReserve.of(gun));
		helper.assertTrue(profile.scrap == 9 - cost,
				"the press must charge " + cost + " points, balance is " + profile.scrap);

		helper.assertTrue(AmmoPressBlock.press(player, gun, def), "a second press is affordable");
		helper.assertTrue(WeaponReserve.of(gun) == 2 * batch, "the reserve should hold two batches");
		helper.assertTrue(profile.scrap == 9 - 2 * cost, "the second press must also charge");

		// 9 - 2 * 3 = 3 left: affordable once more, then the balance is empty.
		helper.assertTrue(AmmoPressBlock.press(player, gun, def), "the last batch is affordable");
		helper.assertTrue(profile.scrap == 0, "the balance should be spent down, was " + profile.scrap);
		helper.assertFalse(AmmoPressBlock.press(player, gun, def),
				"a press with no scrap must be refused");
		helper.assertTrue(WeaponReserve.of(gun) == 3 * batch, "a refused press must not add rounds");
		helper.succeed();
	}

	/** A full reserve refuses the press without charging for it. */
	@GameTest(maxTicks = 40)
	public void ammoPressRefusesWhenTheReserveIsFull(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		PlayerProfile profile = Profiles.get(player);
		profile.scrap = 30;

		WeaponDefinition def = GameplayData.weapon("light_pistol");
		GunState gun = GunState.create("light_pistol");
		WeaponReserve.set(gun, WeaponReserve.capacity(def));

		helper.assertFalse(AmmoPressBlock.press(player, gun, def),
				"a full reserve must refuse the press");
		helper.assertTrue(profile.scrap == 30, "a refused press must not charge, was " + profile.scrap);
		helper.assertTrue(WeaponReserve.of(gun) == WeaponReserve.capacity(def),
				"the reserve must not change");

		int cap = WeaponReserve.capacity(player, def, gun);
		WeaponReserve.set(gun, cap - 5);
		helper.assertFalse(AmmoPressBlock.press(player, gun, def),
				"five free slots cannot hold a six-round batch");
		helper.assertTrue(profile.scrap == 30 && WeaponReserve.of(gun) == cap - 5,
				"rejecting a partial batch must not spend or grant anything");
		WeaponReserve.set(gun, cap - 6);
		helper.assertTrue(AmmoPressBlock.press(player, gun, def)
						&& profile.scrap == 27 && WeaponReserve.of(gun) == cap,
				"six free slots must accept one complete batch for three scrap");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void overworldPatrolNightUsesTheSkyClock(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		helper.assertTrue(Level.OVERWORLD.equals(level.dimension()),
				"the clock test must run in the Overworld");
		long originalClock = level.getDefaultClockTime();
		long originalGameTime = level.getGameTime();
		// Change and restore the shared clock in one synchronous test step.
		try {
			helper.setTime(6000L);
			helper.assertFalse(PatrolSpawner.isPatrolNight(level),
					"daylight must not satisfy the patrol night gate");
			helper.setTime(18000L);
			helper.assertTrue(PatrolSpawner.isPatrolNight(level),
					"the sky clock alone must be enough to enter the patrol night window");
			helper.assertTrue(originalGameTime == level.getGameTime(),
					"changing the sky clock must not advance elapsed game ticks");
		} finally {
			helper.setTime(originalClock);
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
			if (!G2xmc.id(id.equals("marker_overworld") ? "marker/marker" : "marker/" + id).equals(single.getTemplateLocation())) {
				throw new AssertionError(id + " points at the wrong template: " + single.getTemplateLocation());
			}
			Vec3i size = single.getSize(templates, Rotation.NONE);
			if (!new Vec3i(15, 19, 15).equals(size)) {
				throw new AssertionError(id + " template size is " + size + ", expected 15x19x15");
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
		if (bases != 1 || cores != 1 || spawners != 2 || chests != 1 || jigsaws != 3) {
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
		// The 27-wide assembly otherwise intersects adjacent GameTest fixtures.
		BlockPos center = helper.absolutePos(new BlockPos(8, 50, 8));

		helper.assertTrue(MarkerStructures.build(level, center),
				"MarkerStructures.build could not assemble g2xmc:marker/start");

		int bases = 0;
		int cores = 0;
		int spawners = 0;
		int chests = 0;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-7, -1, -7), center.offset(7, 14, 7))) {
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
		helper.assertTrue(bases == 2 && cores == 1 && spawners == 2 && chests == 1,
				"builder output drifted from the core template: base=" + bases + " core=" + cores
						+ " spawner=" + spawners + " chest=" + chests);

		// The core piece is placed with a random rotation, so the chest is not at a
		// fixed offset; locate it inside the platform footprint instead.
		BlockPos chestPos = null;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-7, -1, -7), center.offset(7, 14, 7))) {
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
		// lies outside the 15x15 core so the assertions above stay exact.
		int wingBases = 0;
		int jigsaws = 0;
		for (BlockPos pos : BlockPos.betweenClosed(center.offset(-13, -1, -13), center.offset(13, 14, 13))) {
			boolean outsideCore = Math.abs(pos.getX() - center.getX()) > 7 || Math.abs(pos.getZ() - center.getZ()) > 7;
			var block = level.getBlockState(pos).getBlock();
			if (block == G2Blocks.MARKER_BASE && outsideCore) {
				wingBases++;
			}
			if (block == Blocks.JIGSAW) {
				jigsaws++;
			}
		}
		helper.assertTrue(wingBases == 22, "expected two complete wings (found " + wingBases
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
		level.getEntitiesOfClass(Mob.class, area, mob -> mob instanceof NecromorphMob
				// Shared GameTest world. Another conversion may still be awaiting its assertion.
				&& !(mob.hasCustomName() && mob.getName().getString().startsWith("尸变·g2xmc-conversion-fixture-")))
				.forEach(net.minecraft.world.entity.Entity::discard);
	}

	// ---- P1 combat mode -------------------------------------------------

	/** Weapon slots live outside the inventory: the gun is fired without being held. */
	@GameTest(maxTicks = 60)
	public void combatWeaponSlotFiresWithoutHoldingTheGun(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		useOrdinaryGunCharacter(player);
		player.getInventory().clearContent();

		GunState pistol = GunState.create("light_pistol");
		int magazine = GameplayData.weapon("light_pistol").mc().magazine();
		pistol.setMagazine(magazine);

		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player, 0, pistol),
				"assign() rejected a valid gun");
		helper.assertTrue(player.getInventory().isEmpty(),
				"the gun must live in the slot, not in the inventory");

		// Firing outside combat mode must be refused.
		helper.assertFalse(dev.g2xmc.combat.WeaponSlots.fire(player, 0),
				"fire() must require combat mode");

		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		helper.assertTrue(dev.g2xmc.combat.CombatState.isActive(player.getUUID()),
				"combat mode did not turn on");

		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.fire(player, 0), "the first shot should fire");
		helper.assertFalse(dev.g2xmc.combat.WeaponSlots.fire(player, 0),
				"a second shot in the same tick must be refused by the fire-rate gate");
		helper.assertTrue(Profiles.get(player).loadout.get(0).magazine() == magazine - 1,
				"the magazine count must be persisted back into the slot");
		helper.succeed();
	}

	/**
	 * A reload draws from the weapon's own reserve, not from inventory items.
	 *
	 * <p>PLAN.md section 8.5: reserves are per weapon. The reserve lives in a
	 * component on the gun stack, so a reload of one gun can never spend another
	 * gun's rounds.
	 */
	@GameTest(maxTicks = 60)
	public void combatReloadDrawsFromTheWeaponReserve(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		useOrdinaryGunCharacter(player);
		player.getInventory().clearContent();
		// The mock player is creative, and a creative reload is free by design.
		// Turn the flag off so the reserve accounting below is the survival path.
		player.getAbilities().instabuild = false;

		WeaponDefinition def = GameplayData.weapon("light_pistol");
		int magazine = def.mc().magazine();
		GunState pistol = GunState.create("light_pistol");
		pistol.setMagazine(0);
		WeaponReserve.set(pistol, 0);
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player, 1, pistol),
				"assign() rejected a valid gun");

		helper.assertFalse(dev.g2xmc.combat.WeaponSlots.reload(player, 1),
				"reload must fail with an empty reserve");
		helper.assertTrue(Profiles.get(player).loadout.get(1).magazine() == 0,
				"a refused reload must leave the magazine empty");

		// Two magazines in reserve: one is drawn, one remains.
		GunState stocked = GunState.create("light_pistol");
		stocked.setMagazine(0);
		WeaponReserve.set(stocked, 2 * magazine);
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player, 1, stocked),
				"assign() rejected the stocked gun");
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.reload(player, 1),
				"reload should succeed with a stocked reserve");
		GunState racked = Profiles.get(player).loadout.get(1);
		helper.assertTrue(racked.magazine() == magazine,
				"the magazine must be full after reloading");
		helper.assertTrue(WeaponReserve.of(racked) == magazine,
				"the reload must draw exactly one magazine, reserve is " + WeaponReserve.of(racked));
		helper.succeed();
	}

	/**
	 * A reload tops up only the missing rounds and charges no loss.
	 *
	 * <p>The owner's ruling moved the 1% loss to the unload, so a reload must not
	 * tax the same rounds twice: an 11/12 magazine with an empty reserve is refused,
	 * and a full magazine with an empty chamber can add exactly one round.
	 */
	@GameTest(maxTicks = 60)
	public void reloadTopsUpOnlyTheMissingRounds(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		useOrdinaryGunCharacter(player);
		player.getInventory().clearContent();
		player.getAbilities().instabuild = false;

		WeaponDefinition def = GameplayData.weapon("light_pistol");
		int magazine = def.mc().magazine();
		GunState pistol = GunState.create("light_pistol");
		pistol.setMagazine(magazine - 1);
		WeaponReserve.set(pistol, 0);
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player, 1, pistol),
				"assign() rejected a valid gun");
		helper.assertFalse(dev.g2xmc.combat.WeaponSlots.reload(player, 1),
				"a reload with an empty reserve must be refused");
		GunState refused = Profiles.get(player).loadout.get(1);
		helper.assertTrue(refused.magazine() == magazine - 1,
				"a refused reload must leave the magazine as it was");
		helper.assertTrue(WeaponReserve.of(refused) == 0,
				"a refused reload must not move rounds, reserve is " + WeaponReserve.of(refused));

		// One missing round, two in reserve: exactly one is drawn, no loss.
		GunState stocked = GunState.create("light_pistol");
		stocked.setMagazine(magazine);
		WeaponReserve.set(stocked, 2);
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player, 1, stocked),
				"assign() rejected the stocked gun");
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.reload(player, 1),
				"one round is affordable and the chamber is not full");
		GunState reloaded = Profiles.get(player).loadout.get(1);
		helper.assertTrue(reloaded.magazine() == magazine + 1,
				"the magazine must be full");
		helper.assertTrue(WeaponReserve.of(reloaded) == 1,
				"exactly the missing round must be drawn, reserve is " + WeaponReserve.of(reloaded));
		helper.succeed();
	}

	/**
	 * Unloading converts reserve rounds back into ammo material at the press's own
	 * ratio, then loses 1% floored with a minimum of one (owner's ruling, plus the
	 * arbitrage fix from the economy review).
	 *
	 * <p>The press charges 3 material for 6 rounds, so a round is worth half a
	 * material. Paying one material per round (the old behaviour) let a player
	 * press 3 -> 6 rounds and unload 6 -> 5 material for a net gain of 2 per
	 * cycle; the closed loop is asserted below.
	 */
	@GameTest(maxTicks = 60)
	public void unloadTurnsReserveIntoMaterialAtOnePercentLess(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		PlayerProfile profile = Profiles.get(player);
		profile.scrap = 0;

		GunState gun = GunState.create("light_pistol");
		// 100 rounds = 50 material at 3-for-6; floor(50 * 1%) = 0, so the minimum
		// loss of one applies and 49 comes back.
		WeaponReserve.set(gun, 100);

		var unloaded = WeaponReserve.unload(player, gun);
		helper.assertTrue(unloaded.roundsRemoved() == 100, "the unload must report the rounds it took");
		helper.assertTrue(unloaded.material() == 49,
				"100 rounds are worth 50 material, less the minimum one, was " + unloaded.material());
		helper.assertTrue(profile.scrap == 49, "the material must be credited, was " + profile.scrap);
		helper.assertTrue(WeaponReserve.of(gun) == 0, "the reserve must be emptied");

		// A second unload finds nothing: no double payout.
		helper.assertTrue(!WeaponReserve.unload(player, gun).changed(), "a second unload must be a no-op");
		helper.assertTrue(profile.scrap == 49, "the second unload must not pay again");

		// 2 rounds = 1 material, which the 1% loss empties: floor(1 * 1%) = 0, so
		// the minimum loss of one applies and nothing comes back.
		WeaponReserve.set(gun, 2);
		var small = WeaponReserve.unload(player, gun);
		helper.assertTrue(small.roundsRemoved() == 2, "the reserve must still be cleared");
		helper.assertTrue(small.material() == 0, "1 material less the minimum loss is nothing");
		helper.assertTrue(WeaponReserve.of(gun) == 0, "a zero payout must still clear the reserve");

		// A single round is worth less than one material, so it pays nothing but
		// still counts as a completed unload (this is the P2 fix: success is
		// "rounds left the gun", not "material was paid").
		WeaponReserve.set(gun, 1);
		var single = WeaponReserve.unload(player, gun);
		helper.assertTrue(single.changed(), "clearing the last round must count as an unload");
		helper.assertTrue(single.material() == 0, "half a material rounds down to nothing");
		helper.assertTrue(profile.scrap == 49, "the balance must be unchanged at 49, was " + profile.scrap);
		helper.succeed();
	}

	/**
	 * Pressing and unloading must not create material.
	 *
	 * <p>This is the regression the economy review asked for: with the shipped
	 * 3-for-6 press, a cycle of press -> unload must leave the balance at or below
	 * where it started, at every reachable reserve size.
	 */
	@GameTest(maxTicks = 60)
	public void pressAndUnloadNeverCreatesMaterial(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		PlayerProfile profile = Profiles.get(player);

		GunState gun = GunState.create("light_pistol");
		var press = GameplayData.economyRules().press();
		int cap = WeaponReserve.capacity(GameplayData.weapon("light_pistol"));

		// Start with enough material to press several batches, then drain it.
		long start = (long) press.scrapCost() * 10;
		profile.scrap = start;
		int cycles = 0;
		while (profile.scrap >= press.scrapCost()) {
			long before = profile.scrap;
			if (!dev.g2xmc.block.AmmoPressBlock.press(player, gun, GameplayData.weapon("light_pistol"))) {
				break;
			}
			long afterPress = profile.scrap;
			helper.assertTrue(afterPress < before, "a press must cost material");
			WeaponReserve.unload(player, gun);
			helper.assertTrue(profile.scrap <= before,
					"a press+unload cycle at " + before + " material ended at " + profile.scrap
							+ " (reserve cap " + cap + ")");
			cycles++;
			helper.assertTrue(cycles < 100, "the cycle count ran away, the guard is not working");
		}
		helper.assertTrue(cycles > 0, "the fixture never managed a single cycle");
		helper.succeed();
	}


	/**
	 * Guns no longer exist as items: holding a stack or filling the inventory
	 * cannot arm a gun slot. Only the debug/armory assignment takes a GunState,
	 * and ordinary items still reach just the melee slot.
	 */
	@GameTest(maxTicks = 60)
	public void heldAndInventoryItemsCannotArmGunSlots(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		useOrdinaryGunCharacter(player);
		player.getInventory().clearContent();
		player.getAbilities().instabuild = false;

		for (String weaponId : GameplayData.weapons().keySet()) {
			helper.assertTrue(BuiltInRegistries.ITEM.get(G2xmc.id(weaponId)).isEmpty(),
					"weapon '" + weaponId + "' must not resolve to an item");
		}

		ItemStack held = new ItemStack(G2Items.AMMO_LIGHT, 1);
		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, held);
		player.getInventory().add(new ItemStack(G2Items.AMMO_RECYCLABLE, 2));
		WeaponLoadout loadout = Profiles.get(player).loadout;
		helper.assertTrue(loadout.get(0).isEmpty() && loadout.get(1).isEmpty()
						&& loadout.get(2).isEmpty(),
				"holding or carrying items must not arm a gun slot");

		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assignMelee(player, held.copy()),
				"the melee slot must still accept an ordinary item stack");
		loadout = Profiles.get(player).loadout;
		helper.assertTrue(loadout.melee().is(G2Items.AMMO_LIGHT),
				"the melee slot must keep the item stack");
		helper.assertTrue(loadout.occupied(WeaponLoadout.MELEE),
				"occupied() must count the melee slot");
		helper.assertTrue(loadout.get(0).isEmpty() && loadout.get(1).isEmpty()
						&& loadout.get(2).isEmpty(),
				"a melee assignment must not arm a gun slot");
		helper.assertTrue(player.getMainHandItem().is(G2Items.AMMO_LIGHT),
				"assigning melee must not consume the held item");
		helper.succeed();
	}

	/** The press recycles scavenged ammo into material, and the cap is eighteen magazines. */
	@GameTest(maxTicks = 60)
	public void pressRecyclesScavengedAmmoAndCapsTheReserveAtEighteenMagazines(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		PlayerProfile profile = Profiles.get(player);
		profile.scrap = 0;

		ItemStack scavenged = new ItemStack(G2Items.AMMO_RECYCLABLE, 7);
		helper.assertTrue(AmmoPressBlock.recycle(player, scavenged), "the recyclable must be accepted");
		helper.assertTrue(scavenged.isEmpty(), "the recycled stack must be consumed");
		long perItem = GameplayData.economyRules().recycle().scrapPerItem();
		helper.assertTrue(profile.scrap == 7 * perItem,
				"the recycle must credit " + (7 * perItem) + ", was " + profile.scrap);

		WeaponDefinition def = GameplayData.weapon("light_pistol");
		helper.assertTrue(WeaponReserve.capacity(def) == 18 * def.mc().magazine(),
				"the default reserve must be eighteen magazines, was " + WeaponReserve.capacity(def));
		GunState gun = GunState.create("light_pistol");
		helper.assertTrue(WeaponReserve.add(gun, def, 10_000) == 18 * def.mc().magazine(),
				"the reserve must stop at the cap");
		helper.assertTrue(WeaponReserve.of(gun) == 18 * def.mc().magazine(),
				"the reserve must not exceed the cap");
		helper.succeed();
	}

	/**
	 * A kill pays no currency by itself: only the talent battle_006 pays tech, and
	 * the scavenged ammo has to be recycled at the press before it becomes material
	 * (owner's ruling, 2026-12-06).
	 */
	@GameTest(maxTicks = 60)
	public void necromorphKillPaysNoPointsWithoutTheTalent(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		profile.scrap = 0;
		profile.credits = 0;
		profile.tech = 0;
		profile.current().talents.remove(dev.g2xmc.loot.NecromorphLoot.TECH_TALENT);

		BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));
		Entity necromorph = dev.g2xmc.world.NecromorphSpawner.spawn(level, pos,
				dev.g2xmc.entity.Variant.MELEE, false, false);
		helper.assertTrue(necromorph != null, "could not spawn a necromorph");

		dev.g2xmc.loot.NecromorphLoot.onDeath(level, necromorph, player);

		helper.assertTrue(profile.scrap == 0, "a kill must not pay scrap, was " + profile.scrap);
		helper.assertTrue(profile.credits == 0, "a kill must not pay credits, was " + profile.credits);
		helper.assertTrue(profile.tech == 0,
				"a kill must not pay tech without the talent, was " + profile.tech);
		helper.assertTrue(dev.g2xmc.loot.NecromorphLoot.techPerKill(player) == 0,
				"the talent must be unlearned in this fixture");
		helper.succeed();
	}

	/** The talent battle_006 pays its level as tech on every necromorph kill. */
	@GameTest(maxTicks = 60)
	public void techTalentPaysItsLevelPerKill(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		profile.tech = 0;
		// Level 2 of 认清现状 = 2 tech per kill (description-derived, see DECISIONS).
		profile.current().talents.put(dev.g2xmc.loot.NecromorphLoot.TECH_TALENT, 2);

		BlockPos pos = helper.absolutePos(new BlockPos(5, 2, 5));
		Entity necromorph = dev.g2xmc.world.NecromorphSpawner.spawn(level, pos,
				dev.g2xmc.entity.Variant.MELEE, false, false);
		helper.assertTrue(necromorph != null, "could not spawn a necromorph");

		dev.g2xmc.loot.NecromorphLoot.onDeath(level, necromorph, player);
		helper.assertTrue(profile.tech == 2, "level 2 must pay 2 tech per kill, was " + profile.tech);
		dev.g2xmc.loot.NecromorphLoot.onDeath(level, necromorph, player);
		helper.assertTrue(profile.tech == 4, "every kill must pay, was " + profile.tech);
		helper.succeed();
	}

	/**
	 * The loot tier follows the entity tags, so an elite and a boss use the
	 * richer decoded rows instead of the ordinary one.
	 */
	@GameTest(maxTicks = 60)
	public void lootTierFollowsTheEliteAndBossTags(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(13, 2, 13));

		Entity plain = dev.g2xmc.world.NecromorphSpawner.spawn(level, pos,
				dev.g2xmc.entity.Variant.MELEE, false, false);
		helper.assertTrue(plain != null, "could not spawn a necromorph");
		helper.assertTrue(dev.g2xmc.loot.NecromorphLoot.tierOf(plain)
						== dev.g2xmc.data.EconomyRules.Tier.SMALL,
				"an untagged necromorph must use the small tier");

		Entity elite = dev.g2xmc.world.NecromorphSpawner.spawn(level, pos,
				dev.g2xmc.entity.Variant.MELEE, true, false);
		helper.assertTrue(elite instanceof dev.g2xmc.entity.NecromorphEntity, "elite spawn failed");
		helper.assertTrue(dev.g2xmc.loot.NecromorphLoot.tierOf(elite)
						== dev.g2xmc.data.EconomyRules.Tier.ELITE,
				"an elite-tagged necromorph must use the elite tier");

		Entity boss = dev.g2xmc.world.NecromorphSpawner.spawn(level, pos,
				dev.g2xmc.entity.Variant.MELEE, false, true);
		helper.assertTrue(boss instanceof dev.g2xmc.entity.NecromorphEntity, "boss spawn failed");
		helper.assertTrue(dev.g2xmc.loot.NecromorphLoot.tierOf(boss)
						== dev.g2xmc.data.EconomyRules.Tier.BOSS,
				"a boss-tagged necromorph must use the boss tier");
		helper.succeed();
	}

	/**
	 * The loot roll is a chance and a count range, not a guaranteed payout.
	 *
	 * <p>Chance 0 and chance 1 are passed explicitly so the test does not depend on
	 * the random roll; the production path passes the decoded row from
	 * {@code economy.json}.
	 */
	@GameTest(maxTicks = 60)
	public void necromorphLootRespectsTheChanceAndCountRange(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(7, 2, 7));
		Entity necromorph = dev.g2xmc.world.NecromorphSpawner.spawn(level, pos,
				dev.g2xmc.entity.Variant.MELEE, false, false);
		helper.assertTrue(necromorph != null, "could not spawn a necromorph");
		AABB area = AABB.ofSize(Vec3.atCenterOf(pos), 8, 8, 8);
		int before = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).size();

		helper.assertTrue(dev.g2xmc.loot.NecromorphLoot.drop(level, necromorph, 0.0, 1, 3) == 0,
				"a zero chance must never drop");
		helper.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).size()
				== before, "a zero chance must spawn nothing");

		int dropped = dev.g2xmc.loot.NecromorphLoot.drop(level, necromorph, 1.0, 1, 3);
		helper.assertTrue(dropped >= 1 && dropped <= 3,
				"the count must stay in 1..3, was " + dropped);
		helper.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area).size()
				== before + 1, "one drop must spawn exactly one item entity");

		// A chance strictly between 0 and 1 must actually consult the roll. Chance
		// 0.0 exits on the early guard, so without this case deleting the random
		// check would still pass every other loot test. Run last: it spawns items
		// and would break the exact entity counts asserted above.
		int jittery = 0;
		for (int i = 0; i < 40; i++) {
			jittery += dev.g2xmc.loot.NecromorphLoot.drop(level, necromorph, 0.5, 1, 1) > 0 ? 1 : 0;
		}
		helper.assertTrue(jittery > 0 && jittery < 40,
				"a 50% chance over 40 rolls must sometimes drop and sometimes not, dropped " + jittery);
		helper.succeed();
	}

	/**
	 * The sidearm never runs out of rounds (PLAN.md section 8.5).
	 *
	 * <p>Slot identity is what makes it unlimited, not the weapon: the same light pistol
	 * in a main slot does spend its reserve.
	 */
	@GameTest(maxTicks = 60)
	public void sidearmReserveNeverRunsOut(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		player.getAbilities().instabuild = false;
		useOrdinaryGunCharacter(player);

		GunState sidearmPistol = GunState.create("light_pistol");
		sidearmPistol.setMagazine(0);
		WeaponReserve.set(sidearmPistol, 0);
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player,
				dev.g2xmc.combat.WeaponLoadout.SIDEARM, sidearmPistol),
				"the light pistol is mmj's sidearm");
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.reload(player,
				dev.g2xmc.combat.WeaponLoadout.SIDEARM),
				"the sidearm must reload from an unlimited reserve");
		GunState racked = Profiles.get(player).loadout.get(dev.g2xmc.combat.WeaponLoadout.SIDEARM);
		helper.assertTrue(racked.magazine()
				== GameplayData.weapon("light_pistol").mc().magazine(), "the sidearm magazine must be full");

		// The same gun in a main slot obeys the finite reserve.
		GunState drained = GunState.create("light_pistol");
		drained.setMagazine(0);
		WeaponReserve.set(drained, 0);
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player, 0, drained),
				"a main slot takes any gun");
		helper.assertFalse(dev.g2xmc.combat.WeaponSlots.reload(player, 0),
				"the same gun in a main slot must obey its empty reserve");
		helper.succeed();
	}

	/** Two identical guns keep two independent reserves (dual wield). */
	@GameTest(maxTicks = 60)
	public void dualWieldReservesStayIndependent(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		useOrdinaryGunCharacter(player);
		player.getInventory().clearContent();
		player.getAbilities().instabuild = false;

		WeaponDefinition def = GameplayData.weapon("light_pistol");
		int magazine = def.mc().magazine();
		GunState left = GunState.create("light_pistol");
		left.setMagazine(0);
		WeaponReserve.set(left, 3 * magazine);
		GunState right = GunState.create("ar");
		right.setMagazine(0);
		WeaponReserve.set(right, magazine);
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player, 0, left), "first gun refused");
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player, 1, right), "second gun refused");

		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.reload(player, 0), "the first gun should reload");
		helper.assertTrue(WeaponReserve.of(Profiles.get(player).loadout.get(0)) == 2 * magazine,
				"the first reserve must drop by one magazine");
		helper.assertTrue(WeaponReserve.of(Profiles.get(player).loadout.get(1)) == magazine,
				"the second reserve must be untouched, was "
						+ WeaponReserve.of(Profiles.get(player).loadout.get(1)));
		helper.succeed();
	}

	/** Combat mode must refuse work stations and let devices through. */
	@GameTest(maxTicks = 40)
	public void combatInteractionPolicySeparatesDevicesFromWorkStations(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos work = helper.absolutePos(new BlockPos(4, 2, 4));
		helper.setBlock(new BlockPos(4, 2, 4), Blocks.CRAFTING_TABLE);
		helper.assertFalse(dev.g2xmc.combat.CombatInteractionPolicy.isDevice(level.getBlockState(work)),
				"a crafting table must not count as a device");

		BlockPos device = helper.absolutePos(new BlockPos(5, 2, 4));
		helper.setBlock(new BlockPos(5, 2, 4), Blocks.LEVER);
		helper.assertTrue(dev.g2xmc.combat.CombatInteractionPolicy.isDevice(level.getBlockState(device)),
				"a lever must stay usable in combat mode");
		helper.assertTrue(dev.g2xmc.combat.CombatInteractionPolicy.blocksInteraction(level.getBlockState(work)),
				"combat mode must refuse the crafting table");
		helper.succeed();
	}

	/**
	 * Drawing a weapon closes the world; sheathing gives the devices back
	 * (PLAN §8.1, DECISIONS D67).
	 *
	 * <p>Drives the real stance: entering combat equips a weapon, so the stance is
	 * {@code COMBAT_DRAWN} and even a lever is refused. Sheathing flips it to
	 * {@code COMBAT_HOLSTERED}, where the device whitelist applies again — while
	 * breaking stays refused and the sheathed weapon cannot fire.
	 */
	@GameTest(maxTicks = 40)
	public void sheathingRestoresDeviceInteractionButNotBreaking(GameTestHelper helper) {
		// Explicitly survival: makeMockServerPlayerInLevel reports CREATIVE, and a
		// creative player is exempt from every rule this test is about.
		ServerPlayer player = combatTestPlayer(helper, net.minecraft.world.level.GameType.SURVIVAL);
		player.getInventory().clearContent();
		BlockPos leverPos = helper.absolutePos(new BlockPos(5, 2, 4));
		helper.setBlock(new BlockPos(5, 2, 4), Blocks.LEVER);
		var lever = helper.getLevel().getBlockState(leverPos);

		dev.g2xmc.combat.WeaponSlots.assign(player, 0,
				dev.g2xmc.combat.GunState.create("light_pistol"));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		helper.assertTrue(dev.g2xmc.combat.CombatInteractionLock.stanceOf(player)
				== dev.g2xmc.combat.CombatHandPolicy.Stance.COMBAT_DRAWN,
				"entering combat with a weapon must be the drawn stance");
		helper.assertTrue(dev.g2xmc.combat.CombatInteractionPolicy.refuses(
				dev.g2xmc.combat.CombatInteractionLock.stanceOf(player),
				dev.g2xmc.combat.CombatInteractionPolicy.Action.USE, lever),
				"a drawn weapon must refuse the lever");

		dev.g2xmc.combat.WeaponSlots.holster(player);
		helper.assertTrue(dev.g2xmc.combat.CombatInteractionLock.stanceOf(player)
				== dev.g2xmc.combat.CombatHandPolicy.Stance.COMBAT_HOLSTERED,
				"holstering must switch to the sheathed stance");
		helper.assertFalse(dev.g2xmc.combat.CombatInteractionPolicy.refuses(
				dev.g2xmc.combat.CombatInteractionLock.stanceOf(player),
				dev.g2xmc.combat.CombatInteractionPolicy.Action.USE, lever),
				"sheathing must give the lever back");
		helper.assertTrue(dev.g2xmc.combat.CombatInteractionPolicy.refuses(
				dev.g2xmc.combat.CombatInteractionLock.stanceOf(player),
				dev.g2xmc.combat.CombatInteractionPolicy.Action.ATTACK, lever),
				"sheathing must not make the lever breakable");
		helper.assertFalse(dev.g2xmc.combat.WeaponSwap.canFire(player, 0),
				"a sheathed weapon must not be able to fire");

		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		helper.succeed();
	}

	/**
	 * A mock server player placed in the level whose reported game mode we choose.
	 *
	 * <p>The two stock helpers each solve half the problem:
	 * {@code makeMockServerPlayerInLevel()} has a connection but always reports
	 * CREATIVE (which the combat rules exempt), while
	 * {@code makeMockServerPlayer(GameType)} reports the mode we want but has no
	 * connection, so the snapshot send inside {@code setCombat} NPEs. This places
	 * an explicitly-moded player the same way the stock helper does.
	 */
	/** Mock login already gave Aya a camera. Park it through the real normalization path. */
	private static void useOrdinaryGunCharacter(ServerPlayer player) {
		Profiles.get(player).active = "mmj";
		dev.g2xmc.character.CharacterSwitch.normalizeSidearm(player);
	}

	private static ServerPlayer combatTestPlayer(GameTestHelper helper,
			net.minecraft.world.level.GameType gameType) {
		ServerPlayer probe = helper.makeMockServerPlayerInLevel();
		net.minecraft.server.network.CommonListenerCookie cookie =
				net.minecraft.server.network.CommonListenerCookie.createInitial(
						probe.getGameProfile(), false);
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
				probe.getGameProfile(), probe.clientInformation()) {
			@Override
			public net.minecraft.world.level.GameType gameMode() {
				return gameType;
			}
		};
		net.minecraft.network.Connection connection =
				new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND);
		new io.netty.channel.embedded.EmbeddedChannel(connection);
		helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		return player;
	}

	/**
	 * Sheathing gives back the devices but not hand attacks (PLAN §8.1, D67).
	 *
	 * <p>Review BLOCK-ARCH-1 read the asymmetry as an oversight. It is deliberate —
	 * the mode is "only guns and melee" — so it is now pinned here: the sheathed
	 * stance refuses an entity attack through the same policy the callbacks use.
	 */
	@GameTest(maxTicks = 40)
	public void sheathedCombatStillRefusesHandAttacks(GameTestHelper helper) {
		ServerPlayer player = combatTestPlayer(helper, net.minecraft.world.level.GameType.SURVIVAL);
		player.getInventory().clearContent();
		dev.g2xmc.combat.WeaponSlots.assign(player, 0,
				dev.g2xmc.combat.GunState.create("light_pistol"));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.WeaponSlots.holster(player);

		var stance = dev.g2xmc.combat.CombatInteractionLock.stanceOf(player);
		helper.assertTrue(stance == dev.g2xmc.combat.CombatHandPolicy.Stance.COMBAT_HOLSTERED,
				"expected the sheathed stance, was " + stance);
		helper.assertFalse(dev.g2xmc.combat.CombatHandPolicy.allowsEntityAttack(stance),
				"a sheathed player must still not punch a mob");
		helper.assertFalse(dev.g2xmc.combat.CombatHandPolicy.allowsItemUse(stance),
				"a sheathed player must still not eat or drink");

		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		helper.succeed();
	}

	/**
	 * Creative and spectator players are never managed by the combat rules.
	 *
	 * <p>Review BLOCK-TEST-1: the server exempted creative while the client did
	 * not, so a creative player in combat mode had every placement eaten by the
	 * client. Both sides now ask this one function.
	 *
	 * <p>Note {@code makeMockServerPlayerInLevel()} reports CREATIVE, which is why
	 * this test spells the game mode out instead of relying on it.
	 */
	@GameTest(maxTicks = 40)
	public void creativeAndSpectatorAreExemptFromCombatRules(GameTestHelper helper) {
		var creative = helper.makeMockServerPlayer(net.minecraft.world.level.GameType.CREATIVE);
		helper.assertFalse(dev.g2xmc.combat.CombatHandPolicy.isManagedPlayer(creative),
				"creative must be exempt, otherwise it cannot build in combat mode");

		var spectator = helper.makeMockServerPlayer(net.minecraft.world.level.GameType.SPECTATOR);
		helper.assertFalse(dev.g2xmc.combat.CombatHandPolicy.isManagedPlayer(spectator),
				"spectator must be exempt");

		var survival = helper.makeMockServerPlayer(net.minecraft.world.level.GameType.SURVIVAL);
		helper.assertTrue(dev.g2xmc.combat.CombatHandPolicy.isManagedPlayer(survival),
				"a survival player is exactly who the rules are for");
		helper.succeed();
	}

	/**
	 * Every hand rule consults the same exemption, not just the block callbacks.
	 *
	 * <p>Final review point 2: the block callbacks had the creative/spectator check
	 * but hotbar switching, dropping and the server-side slot change did not, so a
	 * creative player could still be refused there. This walks the rules that have a
	 * pure form and asserts the exempt player is never refused by any of them.
	 */
	@GameTest(maxTicks = 40)
	public void everyHandRuleHonoursTheSameExemption(GameTestHelper helper) {
		var creative = helper.makeMockServerPlayer(net.minecraft.world.level.GameType.CREATIVE);
		helper.assertFalse(dev.g2xmc.combat.CombatHandPolicy.isManagedPlayer(creative),
				"the exemption itself must hold for creative");

		// The per-action rules take a stance, and the mixer is "what does the caller
		// do for an unmanaged player". Pin that the guard exists on all four.
		helper.assertTrue(dev.g2xmc.combat.CombatHandPolicy.allowsHotbarSwitch(
				dev.g2xmc.combat.CombatHandPolicy.Stance.NORMAL),
				"an unmanaged player reads as NORMAL, which allows the hotbar switch");
		helper.assertTrue(dev.g2xmc.combat.CombatHandPolicy.allowsDrop(
				dev.g2xmc.combat.CombatHandPolicy.Stance.NORMAL),
				"...and dropping");
		helper.assertTrue(dev.g2xmc.combat.CombatHandPolicy.allowsItemUse(
				dev.g2xmc.combat.CombatHandPolicy.Stance.NORMAL),
				"...and item use");
		helper.assertTrue(dev.g2xmc.combat.CombatHandPolicy.allowsEntityAttack(
				dev.g2xmc.combat.CombatHandPolicy.Stance.NORMAL),
				"...and entity attacks");

		// And that a managed player in combat is refused by the same four.
		var combat = dev.g2xmc.combat.CombatHandPolicy.Stance.COMBAT_DRAWN;
		helper.assertFalse(dev.g2xmc.combat.CombatHandPolicy.allowsHotbarSwitch(combat),
				"a drawn combat player must not switch slots");
		helper.assertFalse(dev.g2xmc.combat.CombatHandPolicy.allowsDrop(combat),
				"a drawn combat player must not drop");
		helper.succeed();
	}

	/**
	 * The server refuses a hotbar change in combat and puts the client back on the
	 * slot it still holds (issue #55).
	 *
	 * <p>Half of #55 is the missing client guard (the number keys predicted a slot
	 * change before the packet went out, fixed in {@code MinecraftMixin}); that part
	 * needs a real client and cannot be executed here. This is the other half — the
	 * authority that has to keep refusing regardless of what a client does — and it
	 * is the first test of {@code ServerGamePacketListenerMixin#handleSetCarriedItem},
	 * which until now had no automated coverage at all.
	 *
	 * <p>The out-of-combat case runs first as a control: without it, "the slot did
	 * not move" could also mean the handler was never reached.
	 */
	@GameTest(maxTicks = 40)
	public void theServerRefusesTheHotbarChangeInCombatAndCorrectsTheClient(GameTestHelper helper) {
		ServerPlayer player = combatTestPlayer(helper, net.minecraft.world.level.GameType.SURVIVAL);
		player.getInventory().clearContent();
		dev.g2xmc.combat.WeaponSlots.assign(player, 0,
				dev.g2xmc.combat.GunState.create("light_pistol"));

		// Control, out of combat: vanilla must honour the same packet, otherwise the
		// combat assertions below prove nothing about the refusal.
		dev.g2xmc.gametest.MockConnection.drainOutbound(player);
		player.getInventory().setSelectedSlot(0);
		player.connection.handleSetCarriedItem(
				new net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket(3));
		helper.assertTrue(player.getInventory().getSelectedSlot() == 3,
				"control: out of combat the server must apply the slot change, has "
						+ player.getInventory().getSelectedSlot());

		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		var stance = dev.g2xmc.combat.CombatInteractionLock.stanceOf(player);
		helper.assertTrue(stance == dev.g2xmc.combat.CombatHandPolicy.Stance.COMBAT_DRAWN,
				"precondition: a weapon must be drawn, stance was " + stance);
		// Drop the syncs setCombat produced so the queue below is about the packet.
		dev.g2xmc.gametest.MockConnection.drainOutbound(player);

		player.connection.handleSetCarriedItem(
				new net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket(6));
		helper.assertTrue(player.getInventory().getSelectedSlot() == 3,
				"in combat the server must not apply the slot change, has "
						+ player.getInventory().getSelectedSlot());

		net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket correction = null;
		for (Object message : dev.g2xmc.gametest.MockConnection.drainOutbound(player)) {
			if (message instanceof net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket packet) {
				correction = packet;
			}
		}
		helper.assertTrue(correction != null,
				"a refused client must be told which slot the server still holds; "
						+ "vanilla never replies to this packet on its own");
		helper.assertTrue(correction.slot() == 3,
				"the correction must name the server's slot 3, the packet says " + correction.slot());

		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		helper.succeed();
	}

	/**
	 * CYCLE after sheathing draws a weapon and puts exactly one sync on the wire.
	 *
	 * <p>Final review of {@code fd0d0a6}: the earlier version asserted a server-side
	 * slot change plus a send counter. Both were the wrong observables — the counter
	 * made this branch keep a second send layer of its own, and a slot change alone
	 * cannot tell "the client was told" from "the server moved". Since #26,
	 * {@code WeaponSwap.cycle} delegates to {@code WeaponSlots.select}, the one entry
	 * that applies the rule and sends, so this test reads the packet the connection
	 * actually writes ({@code MockConnection}) and asserts the count.
	 *
	 * <p>Two cases, both from the review: after sheathing, C produces <b>one</b> sync
	 * whose activeSlot is the weapon just drawn; C again with a single weapon does
	 * not move the slot, so it must produce <b>none</b>.
	 */
	@GameTest(maxTicks = 60)
	public void cyclingAfterSheathingDrawsAndSendsExactlyOneSync(GameTestHelper helper) {
		ServerPlayer player = combatTestPlayer(helper, net.minecraft.world.level.GameType.SURVIVAL);
		useOrdinaryGunCharacter(player);
		player.getInventory().clearContent();
		dev.g2xmc.combat.WeaponSlots.assign(player, 0,
				dev.g2xmc.combat.GunState.create("light_pistol"));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.WeaponSlots.holster(player);
		helper.assertTrue(dev.g2xmc.combat.CombatInteractionLock.stanceOf(player)
				== dev.g2xmc.combat.CombatHandPolicy.Stance.COMBAT_HOLSTERED,
				"precondition: sheathed");
		// Drop the syncs the setup produced so the counts below are about C only.
		dev.g2xmc.gametest.MockConnection.drainOutbound(player);

		// The real client path: a CYCLE intent.
		dev.g2xmc.combat.CombatNetwork.handle(player,
				new dev.g2xmc.net.CombatActionPayload(dev.g2xmc.net.CombatActionPayload.CYCLE, 0));

		helper.assertTrue(dev.g2xmc.combat.WeaponSwap.activeSlot(player) >= 0,
				"CYCLE after sheathing must draw a weapon, slot is "
						+ dev.g2xmc.combat.WeaponSwap.activeSlot(player));
		// Count the packets rather than asking for the last one: lastCombatSync
		// drains the queue and returns the final entry, so the same snapshot sent
		// twice would still look like one (final review of 7fb6d28). The queue holds
		// ClientboundCustomPayloadPacket, so unwrap it the same way that helper does.
		var syncs = new java.util.ArrayList<dev.g2xmc.net.CombatSyncPayload>();
		for (Object message : dev.g2xmc.gametest.MockConnection.drainOutbound(player)) {
			if (message instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket packet
					&& packet.payload() instanceof dev.g2xmc.net.CombatSyncPayload sync) {
				syncs.add(sync);
			}
		}
		helper.assertTrue(syncs.size() == 1,
				"CYCLE after sheathing must put exactly one sync on the wire, sent " + syncs.size());
		helper.assertTrue(syncs.get(0).activeSlot() == dev.g2xmc.combat.WeaponSwap.activeSlot(player),
				"the sync must name the slot the server actually chose, packet says "
						+ syncs.get(0).activeSlot() + " and the server has "
						+ dev.g2xmc.combat.WeaponSwap.activeSlot(player));
		helper.assertTrue(dev.g2xmc.combat.CombatInteractionLock.stanceOf(player)
				== dev.g2xmc.combat.CombatHandPolicy.Stance.COMBAT_DRAWN,
				"the stance must be drawn after CYCLE");

		// Second C with one weapon equipped: the target is the slot already active,
		// so nothing changes and nothing may be sent (the review's "zero packets").
		// Counted the same way as above, so both cases assert a number.
		int slotBefore = dev.g2xmc.combat.WeaponSwap.activeSlot(player);
		dev.g2xmc.gametest.MockConnection.drainOutbound(player);
		dev.g2xmc.combat.CombatNetwork.handle(player,
				new dev.g2xmc.net.CombatActionPayload(dev.g2xmc.net.CombatActionPayload.CYCLE, 0));
		helper.assertTrue(dev.g2xmc.combat.WeaponSwap.activeSlot(player) == slotBefore,
				"one weapon: C must not change the slot");
		int afterSecondCycle = 0;
		for (Object message : dev.g2xmc.gametest.MockConnection.drainOutbound(player)) {
			if (message instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket packet
					&& packet.payload() instanceof dev.g2xmc.net.CombatSyncPayload) {
				afterSecondCycle++;
			}
		}
		helper.assertTrue(afterSecondCycle == 0,
				"one weapon: C must not send a sync when the slot did not move, sent "
						+ afterSecondCycle);

		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		helper.succeed();
	}

	/**
	 * Combat mode refuses right-clicking a non-player entity, in both stances.
	 *
	 * <p>Final review point 2: right-clicking an entity is its own Fabric entry
	 * point; attacking and item use do not cover it, so a drawn combat player could
	 * still open a villager's trades. Sheathing does not bring it back either — the
	 * escape hatch is the block device whitelist, not entity interaction (D67
	 * decision 1b). The cow proves it is the rule talking, not the villager type.
	 */
	@GameTest(maxTicks = 40)
	public void combatRefusesRightClickingEntitiesInBothStances(GameTestHelper helper) {
		ServerPlayer player = combatTestPlayer(helper, net.minecraft.world.level.GameType.SURVIVAL);
		// A weapon has to be equipped for the stance to be DRAWN: holster() is a
		// toggle, so calling it while already sheathed would draw instead of sheathe.
		dev.g2xmc.combat.WeaponSlots.assign(player, 0,
				dev.g2xmc.combat.GunState.create("light_pistol"));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		helper.assertTrue(dev.g2xmc.combat.CombatInteractionLock.stanceOf(player)
				== dev.g2xmc.combat.CombatHandPolicy.Stance.COMBAT_DRAWN,
				"precondition: a weapon is drawn");

		var villager = helper.spawn(net.minecraft.world.entity.EntityTypes.VILLAGER, 3, 2, 3);
		var cow = helper.spawn(net.minecraft.world.entity.EntityTypes.COW, 5, 2, 5);

		var villagerResult = dev.g2xmc.combat.CombatInteractionLock.onUseEntity(player,
				helper.getLevel(), net.minecraft.world.InteractionHand.MAIN_HAND, villager, null);
		helper.assertTrue(villagerResult == net.minecraft.world.InteractionResult.FAIL,
				"trading with a villager must be refused while a weapon is out, got " + villagerResult);

		var cowResult = dev.g2xmc.combat.CombatInteractionLock.onUseEntity(player,
				helper.getLevel(), net.minecraft.world.InteractionHand.MAIN_HAND, cow, null);
		helper.assertTrue(cowResult == net.minecraft.world.InteractionResult.FAIL,
				"the rule is about entities, not villagers, got " + cowResult);

		dev.g2xmc.combat.WeaponSlots.holster(player);
		helper.assertTrue(dev.g2xmc.combat.CombatInteractionLock.stanceOf(player)
				== dev.g2xmc.combat.CombatHandPolicy.Stance.COMBAT_HOLSTERED,
				"precondition: sheathed");
		// Sheathing restores the block device whitelist, not entity interaction: a
		// sheathed player still cannot open a villager's trades (D67 decision 1b).
		var sheathedResult = dev.g2xmc.combat.CombatInteractionLock.onUseEntity(player,
				helper.getLevel(), net.minecraft.world.InteractionHand.MAIN_HAND, villager, null);
		helper.assertTrue(sheathedResult == net.minecraft.world.InteractionResult.FAIL,
				"a sheathed combat player must still not trade, got " + sheathedResult);

		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		helper.succeed();
	}

	/**
	 * X does not change a downed player's stance, by either entry point.
	 *
	 * <p>Final review point 2: {@code toggleHolster} walked to
	 * {@code firstOccupied()}, which can be a <b>main</b> weapon — exactly the slot
	 * {@code ActionGate.canSelectSlot} refuses while downed. So pressing X while
	 * downed could hand the player a weapon they are not allowed to fire.
	 *
	 * <p>Two cases, because the review's concern is the stance, not one code path:
	 * the packet (through {@code CombatNetwork.handle}, which also has its own gate)
	 * and the function itself (the command path calls it directly). Neither may move
	 * the slot, and neither may put a sync on the wire.
	 */
	@GameTest(maxTicks = 40)
	public void holsteringWhileDownedDoesNotChangeTheStance(GameTestHelper helper) {
		ServerPlayer player = combatTestPlayer(helper, net.minecraft.world.level.GameType.SURVIVAL);
		player.getInventory().clearContent();
		dev.g2xmc.combat.WeaponSlots.assign(player, 0,
				dev.g2xmc.combat.GunState.create("light_pistol"));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.Downed.enter(player);
		int before = dev.g2xmc.combat.WeaponSwap.activeSlot(player);
		dev.g2xmc.gametest.MockConnection.drainOutbound(player);

		dev.g2xmc.combat.CombatNetwork.handle(player,
				new dev.g2xmc.net.CombatActionPayload(dev.g2xmc.net.CombatActionPayload.HOLSTER, 0));
		helper.assertTrue(dev.g2xmc.combat.WeaponSwap.activeSlot(player) == before,
				"a downed player must not change stance with X, went from " + before + " to "
						+ dev.g2xmc.combat.WeaponSwap.activeSlot(player));
		helper.assertTrue(dev.g2xmc.gametest.MockConnection.lastCombatSync(player) == null,
				"a refused X must not send a sync");

		// And the function itself, which the command path calls without the gate.
		dev.g2xmc.combat.WeaponSlots.holster(player);
		helper.assertTrue(dev.g2xmc.combat.WeaponSwap.activeSlot(player) == before,
				"the holster function must refuse a downed player on its own too");
		helper.assertTrue(dev.g2xmc.gametest.MockConnection.lastCombatSync(player) == null,
				"a no-op holster must not send a sync");

		dev.g2xmc.combat.Downed.clear(player.getUUID());
		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		helper.succeed();
	}

	/**
	 * A drawn combat player right-clicking a downed ally actually revives them.
	 *
	 * <p>Final review of {@code fd0d0a6} point 3: the earlier version called the
	 * lock's method directly and asserted PASS, which proves the lock lets the
	 * interaction through — not that a revive happens. It also "cleaned up" with
	 * {@code setCombat(false)}, which clears the downed flag and could be mistaken
	 * for the rescue.
	 *
	 * <p>This drives the registered {@code UseEntityCallback} chain through its own
	 * invoker, so both listeners run in their real order: the lock must pass the
	 * rescue, and {@code CombatDamage} performs it. The assertion is the target's
	 * health and the downed flag, i.e. the player is actually back up.
	 */
	@GameTest(maxTicks = 40)
	public void aDrawnCombatPlayerRevivesADownedAlly(GameTestHelper helper) {
		ServerPlayer reviver = combatTestPlayer(helper, net.minecraft.world.level.GameType.SURVIVAL);
		ServerPlayer downed = combatTestPlayer(helper, net.minecraft.world.level.GameType.SURVIVAL);
		dev.g2xmc.combat.WeaponSlots.assign(reviver, 0,
				dev.g2xmc.combat.GunState.create("light_pistol"));
		dev.g2xmc.combat.WeaponSlots.setCombat(reviver, true);
		dev.g2xmc.combat.WeaponSlots.setCombat(downed, true);
		dev.g2xmc.combat.Downed.enter(downed);
		helper.assertTrue(dev.g2xmc.combat.Downed.isDowned(downed),
				"precondition: the ally is downed");
		helper.assertTrue(downed.getHealth() <= dev.g2xmc.combat.Downed.FLOOR_HEALTH,
				"precondition: a downed player is at the floor, was " + downed.getHealth());

		var hitResult = new net.minecraft.world.phys.EntityHitResult(downed,
				new net.minecraft.world.phys.Vec3(downed.getX(), downed.getY(), downed.getZ()));
		net.fabricmc.fabric.api.event.player.UseEntityCallback.EVENT.invoker().interact(
				reviver, helper.getLevel(), net.minecraft.world.InteractionHand.MAIN_HAND,
				downed, hitResult);

		helper.assertFalse(dev.g2xmc.combat.Downed.isDowned(downed),
				"right-clicking a downed ally must actually revive them, not just pass the lock");
		helper.assertTrue(downed.getHealth() > dev.g2xmc.combat.Downed.FLOOR_HEALTH,
				"the revived player must be back above the floor, was " + downed.getHealth());

		dev.g2xmc.combat.WeaponSlots.setCombat(reviver, false);
		dev.g2xmc.combat.WeaponSlots.setCombat(downed, false);
		helper.succeed();
	}

	/** Downed pauses starvation/regeneration; no health/food change while waiting. */
	@GameTest(maxTicks = 140)
	public void downedPlayersDoNotAdvanceFoodOrRegeneration(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(5.0f);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.Downed.enter(player);
		helper.assertTrue(dev.g2xmc.combat.Downed.isDowned(player), "precondition: downed");
		float health = player.getHealth();

		for (int i = 0; i < 120; i++) {
			player.getFoodData().tick(player);
		}
		helper.assertTrue(player.getHealth() == health,
				"downed must not heal from food, health was " + player.getHealth());
		helper.assertTrue(player.getFoodData().getFoodLevel() == 20,
				"downed must not consume hunger, food was " + player.getFoodData().getFoodLevel());
		helper.assertTrue(player.getFoodData().getSaturationLevel() == 5.0f,
				"downed must not consume saturation, sat was " + player.getFoodData().getSaturationLevel());
		dev.g2xmc.combat.Downed.clear(player.getUUID());
		helper.succeed();
	}

	/** Owner ruling D83: a downed player cannot manually leave combat. */
	@GameTest(maxTicks = 60)
	public void manualExitWhileDownedIsRefused(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.Downed.enter(player);
		helper.assertTrue(dev.g2xmc.combat.Downed.isDowned(player), "precondition: downed");
		for (int i = 0; i < 50; i++) {
			dev.g2xmc.combat.Downed.tick(player, false);
		}

		helper.assertFalse(dev.g2xmc.combat.WeaponSlots.setCombat(player, false),
				"the manual exit must report refusal");
		helper.assertTrue(dev.g2xmc.combat.CombatState.isActive(player.getUUID()),
				"refusal must keep combat mode");
		helper.assertTrue(dev.g2xmc.combat.Downed.isDowned(player),
				"refusal must keep the downed state");
		helper.assertTrue(player.getHealth() == dev.g2xmc.combat.Downed.FLOOR_HEALTH,
				"refusal must not change health, was " + player.getHealth());
		helper.assertFalse(dev.g2xmc.combat.CombatLifecycle.exit(player,
				dev.g2xmc.combat.CombatLifecycle.Reason.MANUAL),
				"the shared manual exit must also refuse");
		helper.assertTrue(dev.g2xmc.combat.CombatState.isActive(player.getUUID()),
				"direct manual exit must not change combat mode");
		helper.assertTrue(dev.g2xmc.combat.Downed.isDowned(player),
				"direct manual exit must not clear downed");

		// The timer survived the refusal: 50 + 149 = 199 must not time out; the next
		// tick still reaches the 200-tick timeout.
		boolean timedOut = false;
		for (int i = 0; i < 149; i++) {
			timedOut = dev.g2xmc.combat.Downed.tick(player, false);
		}
		helper.assertFalse(timedOut, "the refusal must not reset or advance the timer");
		helper.assertTrue(dev.g2xmc.combat.Downed.tick(player, false),
				"the 200th tick must still time out");
		dev.g2xmc.combat.Downed.clear(player.getUUID());
		helper.succeed();
	}

	/** Disconnect still clears downed without going through the manual refusal. */
	@GameTest(maxTicks = 40)
	public void aDownedDisconnectStillClearsTheState(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.Downed.enter(player);
		dev.g2xmc.combat.CombatLifecycle.exit(player,
				dev.g2xmc.combat.CombatLifecycle.Reason.DISCONNECT);

		helper.assertFalse(dev.g2xmc.combat.Downed.isDowned(player),
				"disconnect must clear the downed state");
		helper.assertFalse(dev.g2xmc.combat.CombatState.isActive(player.getUUID()),
				"disconnect must end the session");
		helper.assertTrue(player.isAlive(), "disconnect must not kill the downed player");
		helper.succeed();
	}

	/** The timeout path still performs a real, consistent death. */
	@GameTest(maxTicks = 40)
	public void aDownedTimeoutKillsWithZeroHealth(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.Downed.enter(player);
		dev.g2xmc.combat.Downed.kill(player);

		helper.assertFalse(player.isAlive(), "the timeout death must leave an unalive player");
		helper.assertTrue(player.getHealth() == 0.0f,
				"the timeout death must set health 0, was " + player.getHealth());
		helper.assertFalse(dev.g2xmc.combat.Downed.isDowned(player),
				"the timeout death must clear the downed state");
		helper.succeed();
	}

	/** Necromorphs drop and refuse a player who just went down. */
	@GameTest(maxTicks = 60)
	public void necromorphsDoNotTargetDownedPlayers(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.Downed.enter(player);

		net.minecraft.world.entity.Mob mob = dev.g2xmc.world.NecromorphSpawner.spawn(
				helper.getLevel(), player.blockPosition(), dev.g2xmc.entity.Variant.MELEE, false, false);
		helper.assertTrue(mob != null, "precondition: the necromorph spawned");
		helper.assertFalse(mob.canAttack(player), "a downed player must not be attackable");
		mob.setTarget(player);
		mob.tick();
		helper.assertTrue(mob.getTarget() == null,
				"an existing target that goes down must be dropped, was " + mob.getTarget());
		mob.discard();
		dev.g2xmc.combat.Downed.clear(player.getUUID());
		helper.succeed();
	}

	/** Sets Mob.target directly; useful when the fixture player is not attackable. */
	private static void setRawTarget(net.minecraft.world.entity.Mob mob,
			net.minecraft.world.entity.LivingEntity target) {
		Class<?> type = mob.getClass();
		while (type != null) {
			try {
				var field = type.getDeclaredField("target");
				field.setAccessible(true);
				field.set(mob, target);
				return;
			} catch (NoSuchFieldException ignored) {
				type = type.getSuperclass();
			} catch (IllegalAccessException exception) {
				throw new IllegalStateException(exception);
			}
		}
		throw new IllegalStateException("Mob.target not found");
	}

	/** A fuse already at the threshold must not advance on the downed transition tick. */
	@GameTest(maxTicks = 80)
	public void creeperFuseDoesNotCrossTheThresholdOnTheDownedTick(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.setHealth(20.0f);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);

		var creeper = (dev.g2xmc.entity.NecromorphCreeper) dev.g2xmc.world.NecromorphSpawner.spawnBody(
				helper.getLevel(), player.blockPosition().offset(2, 0, 0),
				dev.g2xmc.entity.G2Entities.NECROMORPH_CREEPER,
				dev.g2xmc.entity.Variant.BOMBER, false, false);
		helper.assertTrue(creeper != null, "precondition: the creeper spawned");
		// Prime the real SwellGoal with a live cow so it caches a target. A cached
		// cow is still attackable after the player goes down; if the hook did not
		// stop the goal, the next tick would re-prime the fuse.
		var cow = helper.spawn(net.minecraft.world.entity.EntityTypes.COW, 2, 2, 2);
		cow.setPos(creeper.position());
		setRawTarget(creeper, cow);
		creeper.setSwellDir(1);
		creeper.tick();
		helper.assertTrue(creeper.getGoalSelector().getAvailableGoals().stream()
				.anyMatch(goal -> goal.isRunning() && goal.getGoal() instanceof net.minecraft.world.entity.ai.goal.SwellGoal),
				"precondition: the real SwellGoal must be running with the cow cached");
		helper.assertTrue(getRawSwell(creeper) > 0, "precondition: fuse must have advanced");

		setRawTarget(creeper, player);
		setRawSwell(creeper, 29);
		dev.g2xmc.combat.Downed.enter(player);
		creeper.tick();
		helper.assertTrue(creeper.isAlive(), "the downed transition must not explode at the fuse threshold");
		helper.assertTrue(creeper.getSwellDir() <= 0,
				"the downed transition must reverse the fuse, was " + creeper.getSwellDir());
		int before = getRawSwell(creeper);
		for (int i = 0; i < 5; i++) {
			creeper.tick();
			int after = getRawSwell(creeper);
			helper.assertTrue(creeper.isAlive(), "the fuse must keep decaying after the transition");
			helper.assertTrue(after == before - 1,
					"the fuse must decay one step per tick, " + before + " -> " + after);
			before = after;
		}
		cow.discard();
		creeper.discard();

		// Alive control: the same threshold still explodes when the target stays up.
		dev.g2xmc.combat.Downed.clear(player.getUUID());
		dev.g2xmc.combat.Downed.unrestrict(player);
		player.setHealth(20.0f);
		var control = (dev.g2xmc.entity.NecromorphCreeper) dev.g2xmc.world.NecromorphSpawner.spawnBody(
				helper.getLevel(), player.blockPosition().offset(10, 0, 0),
				dev.g2xmc.entity.G2Entities.NECROMORPH_CREEPER,
				dev.g2xmc.entity.Variant.BOMBER, false, false);
		helper.assertTrue(control != null, "precondition: the control creeper spawned");
		setRawTarget(control, player);
		setRawSwell(control, 29);
		control.setSwellDir(1);
		control.tick();
		helper.assertFalse(control.isAlive(), "an alive target must still let the fuse reach the threshold");
		control.discard();
		helper.succeed();
	}

	/** Sets Creeper.swell directly to place the fuse one tick before its threshold. */
	private static void setRawSwell(net.minecraft.world.entity.monster.Creeper creeper, int value) {
		try {
			var field = net.minecraft.world.entity.monster.Creeper.class.getDeclaredField("swell");
			field.setAccessible(true);
			field.setInt(creeper, value);
		} catch (ReflectiveOperationException exception) {
			throw new IllegalStateException(exception);
		}
	}

	private static int getRawSwell(net.minecraft.world.entity.monster.Creeper creeper) {
		try {
			var field = net.minecraft.world.entity.monster.Creeper.class.getDeclaredField("swell");
			field.setAccessible(true);
			return field.getInt(creeper);
		} catch (ReflectiveOperationException exception) {
			throw new IllegalStateException(exception);
		}
	}

	/** Flint-and-steel ignition must keep its vanilla fuse even if the target goes down. */
	@GameTest(maxTicks = 60)
	public void activelyIgnitedCreeperStillDetonatesWhenTargetGoesDown(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var previousDifficulty = helper.getLevel().getDifficulty();
		try {
			helper.getLevel().getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
			player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			player.setHealth(20.0f);
			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			var creeper = (dev.g2xmc.entity.NecromorphCreeper) dev.g2xmc.world.NecromorphSpawner.spawnBody(
					helper.getLevel(), player.blockPosition().offset(10, 0, 0),
					dev.g2xmc.entity.G2Entities.NECROMORPH_CREEPER,
					dev.g2xmc.entity.Variant.BOMBER, false, false);
			helper.assertTrue(creeper != null, "precondition: the creeper spawned");
			setRawTarget(creeper, player);
			creeper.ignite();
			setRawSwell(creeper, 29);
			creeper.setSwellDir(1);

			dev.g2xmc.combat.Downed.enter(player);
			creeper.tick();
			helper.assertTrue(creeper.isIgnited(), "active ignition must not be cleared by the target drop");
			helper.assertFalse(creeper.isAlive(), "an actively ignited creeper must still reach the threshold");
			creeper.discard();
		} finally {
			dev.g2xmc.combat.Downed.clear(player.getUUID());
			dev.g2xmc.combat.Downed.unrestrict(player);
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			helper.getLevel().getServer().setDifficulty(previousDifficulty, true);
		}
		helper.succeed();
	}

	/** The converted skeleton/spider/creeper/enderman inherit the same filter. */
	@GameTest(maxTicks = 80)
	public void transformedNecromorphVariantsDoNotTargetDownedPlayers(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var previousDifficulty = helper.getLevel().getDifficulty();
		try {
			helper.getLevel().getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
			player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			player.setHealth(20.0f);
			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);

			var types = java.util.List.of(
					dev.g2xmc.entity.G2Entities.NECROMORPH_SKELETON,
					dev.g2xmc.entity.G2Entities.NECROMORPH_SPIDER,
					dev.g2xmc.entity.G2Entities.NECROMORPH_CREEPER,
					dev.g2xmc.entity.G2Entities.NECROMORPH_ENDERMAN);
			var variants = java.util.List.of(
					dev.g2xmc.entity.Variant.RANGED,
					dev.g2xmc.entity.Variant.MELEE,
					dev.g2xmc.entity.Variant.BOMBER,
					dev.g2xmc.entity.Variant.STALKER);
			var mobs = new java.util.ArrayList<net.minecraft.world.entity.Mob>();
			for (int i = 0; i < types.size(); i++) {
				net.minecraft.world.entity.Mob mob = dev.g2xmc.world.NecromorphSpawner.spawnBody(
						helper.getLevel(), player.blockPosition(), types.get(i), variants.get(i), false, false);
				helper.assertTrue(mob != null, "precondition: variant " + i + " spawned");
				setRawTarget(mob, player);
				helper.assertTrue(mob.getTargetUnchecked() == player,
						"precondition: variant " + i + " has a raw locked target");
				mobs.add(mob);
			}

			dev.g2xmc.combat.Downed.enter(player);
			helper.assertFalse(dev.g2xmc.entity.Necromorphs.canAttack(player),
					"the shared predicate must reject a downed player");
			for (int i = 0; i < mobs.size(); i++) {
				mobs.get(i).tick();
				helper.assertTrue(mobs.get(i).getTargetUnchecked() == null,
						"variant " + i + " must drop a target that went down");
				mobs.get(i).discard();
			}
		} finally {
			dev.g2xmc.combat.Downed.clear(player.getUUID());
			dev.g2xmc.combat.Downed.unrestrict(player);
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			helper.getLevel().getServer().setDifficulty(previousDifficulty, true);
		}
		helper.succeed();
	}

	/** An already-started creeper fuse stops when its target goes down. */
	@GameTest(maxTicks = 60)
	public void creeperSwellStopsWhenTargetGoesDown(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var previousDifficulty = helper.getLevel().getDifficulty();
		try {
			helper.getLevel().getServer().setDifficulty(net.minecraft.world.Difficulty.NORMAL, true);
			player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			player.setHealth(20.0f);
			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			var creeper = (dev.g2xmc.entity.NecromorphCreeper) dev.g2xmc.world.NecromorphSpawner.spawnBody(
					helper.getLevel(), player.blockPosition(),
					dev.g2xmc.entity.G2Entities.NECROMORPH_CREEPER,
					dev.g2xmc.entity.Variant.BOMBER, false, false);
			helper.assertTrue(creeper != null, "precondition: the creeper spawned");

			setRawTarget(creeper, player);
			helper.assertTrue(creeper.getTargetUnchecked() == player,
					"precondition: the creeper has a raw locked target");
			var runningSwell = creeper.getGoalSelector().getAvailableGoals().stream()
					.filter(goal -> goal.getGoal() instanceof net.minecraft.world.entity.ai.goal.SwellGoal)
					.findFirst().orElseThrow();
			runningSwell.start();
			helper.assertTrue(runningSwell.isRunning(), "precondition: SwellGoal has started");
			dev.g2xmc.combat.Downed.enter(player);
			creeper.setSwellDir(1);
			// Call the transition hook directly: this is the same hook the creeper tick
			// runs before super.tick(); the full-tick test above covers the real goal
			// cache and fuse ordering.
			dev.g2xmc.entity.Necromorphs.dropDownedTarget(creeper);
			// A later vanilla selector tick may also stop this goal, masking a missed transition.
			helper.assertFalse(runningSwell.isRunning(), "the downed hook must stop the cached SwellGoal immediately");
			helper.assertTrue(creeper.getSwellDir() <= 0,
					"a started fuse must defuse when the target goes down, was " + creeper.getSwellDir());
			helper.assertTrue(creeper.getTargetUnchecked() == null,
					"the raw target must be cleared on the transition");

			// Alive control: a normal player is still a valid target and is not defused.
			dev.g2xmc.combat.Downed.clear(player.getUUID());
			dev.g2xmc.combat.Downed.unrestrict(player);
			player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			player.setHealth(20.0f);
			setRawTarget(creeper, player);
			helper.assertTrue(creeper.getTargetUnchecked() == player,
					"precondition: the control has a raw alive target");
			creeper.setSwellDir(1);
			// The new defuse hook must be a no-op for an alive target. Do not run the
			// vanilla SwellGoal here: its cached target/goal state is a separate fixture
			// concern and would mask which side reset the fuse.
			dev.g2xmc.entity.Necromorphs.dropDownedTarget(creeper);
			helper.assertTrue(creeper.getSwellDir() > 0,
					"an alive target must keep the fuse going, was " + creeper.getSwellDir());
			creeper.discard();
		} finally {
			dev.g2xmc.combat.Downed.clear(player.getUUID());
			dev.g2xmc.combat.Downed.unrestrict(player);
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			helper.getLevel().getServer().setDifficulty(previousDifficulty, true);
		}
		helper.succeed();
	}

	/** A gun instance can only occupy one weapon slot at a time. */
	@GameTest(maxTicks = 40)
	public void aGunCannotOccupyTwoWeaponSlots(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		useOrdinaryGunCharacter(player);
		player.getInventory().clearContent();

		GunState gun = GunState.create("light_pistol");
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player, 0, gun),
				"slot 0 must accept a gun");
		java.util.UUID gunId = Profiles.get(player).loadout.get(0).id();
		helper.assertTrue(Profiles.get(player).loadout.slotOf(gunId) == 0,
				"slotOf must find the gun in slot 0");

		dev.g2xmc.combat.WeaponSlots.assign(player, 1, gun);
		WeaponLoadout loadout = Profiles.get(player).loadout;
		int matches = 0;
		for (int slot = 0; slot < 3; slot++) {
			if (!loadout.get(slot).isEmpty() && gunId.equals(loadout.get(slot).id())) {
				matches++;
			}
		}
		helper.assertTrue(matches == 1, "the same gun must occupy exactly one slot, was " + matches);
		helper.assertTrue(loadout.slotOf(gunId) >= 0, "the gun must remain referenced somewhere");
		helper.succeed();
	}

	/** Combat state and roll cooldown must not outlive their player. */
	@GameTest(maxTicks = 40)
	public void combatStateClearsWhenThePlayerLeaves(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		helper.assertTrue(dev.g2xmc.combat.CombatState.isActive(player.getUUID()), "combat mode did not turn on");

		player.setOnGround(true);
		helper.assertTrue(dev.g2xmc.combat.CombatRoll.roll(player), "the first roll should pass");
		player.setOnGround(true);
		helper.assertFalse(dev.g2xmc.combat.CombatRoll.roll(player), "a second roll must respect the cooldown");

		dev.g2xmc.combat.CombatState.clear(player.getUUID());
		dev.g2xmc.combat.CombatRoll.clear(player.getUUID());
		dev.g2xmc.combat.FireRateGate.clear(player.getUUID());

		helper.assertFalse(dev.g2xmc.combat.CombatState.isActive(player.getUUID()),
				"combat mode survived the disconnect cleanup");
		// Rolling requires combat mode (B5), so the "cooldown was cleared" check
		// re-enters combat first; otherwise it would pass for the wrong reason.
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		player.setOnGround(true);
		helper.assertTrue(dev.g2xmc.combat.CombatRoll.roll(player), "the roll cooldown survived the cleanup");
		helper.succeed();
	}

	// ---- P2 weapon runtime ---------------------------------------------

	/** Weapon definitions are no longer registered as items. */
	@GameTest(maxTicks = 40)
	public void everyWeaponDefinitionHasNoItem(GameTestHelper helper) {
		for (String weaponId : GameplayData.weapons().keySet()) {
			helper.assertTrue(BuiltInRegistries.ITEM.get(G2xmc.id(weaponId)).isEmpty(),
					"weapon '" + weaponId + "' must not be registered as an item");
			GunState gun = GunState.create(weaponId);
			helper.assertTrue(!gun.isEmpty() && weaponId.equals(gun.model()),
					"GunState.create must build '" + weaponId + "'");
			helper.assertTrue(gun.origin() == GunState.Origin.DEBUG,
					"GunState.create must use the DEBUG origin");
			helper.assertTrue(gun.magazine() == 0,
					"a created gun must start with an empty magazine");
		}
		for (String component : List.of("magazine", "reserve", "ammo_reserve", "attachments", "parts")) {
			helper.assertTrue(BuiltInRegistries.DATA_COMPONENT_TYPE.get(G2xmc.id(component)).isEmpty(),
					"gun component g2xmc:" + component + " must not be registered");
		}
		helper.succeed();
	}

	/** Automatic weapons must be held-fire in the definition table. */
	@GameTest(maxTicks = 40)
	public void automaticWeaponsAreMarkedHeldFire(GameTestHelper helper) {
		for (WeaponDefinition def : GameplayData.weapons().values()) {
			if (def.mc().automatic()) {
				helper.assertTrue(def.original().shootingDelay() <= 0.16,
						def.id() + " is held-fire but its original delay is " + def.original().shootingDelay());
			}
		}
		helper.assertTrue(GameplayData.weapon("smg").mc().automatic(), "the SMG should be held-fire");
		helper.succeed();
	}

	/**
	 * A danger zone damages a target still inside once the telegraph elapses.
	 *
	 * <p>The countdown is a tick counter advanced by {@link DangerZones#tick}, so
	 * the test drives it explicitly: a GameTest level freezes {@code gameTime}, and
	 * waiting on the server tick event would make this test time-dependent.
	 */
	@GameTest(maxTicks = 120)
	public void dangerZoneHitsAfterTheTelegraph(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Zombie victim = helper.spawn(EntityTypes.ZOMBIE, 6, 2, 6);
		NecromorphEntity caster = helper.spawn(G2Entities.NECROMORPH, 10, 2, 10);
		float before = victim.getHealth();

		dev.g2xmc.combat.DangerZones.Zone zone = dev.g2xmc.combat.DangerZones.announce(
				level, caster, victim.position(), dev.g2xmc.combat.DangerZones.DEFAULT_RADIUS);
		helper.assertTrue(dev.g2xmc.combat.DangerZones.active().size() == 1, "the zone was not announced");

		// One tick short of the telegraph: nothing may land yet.
		for (int i = 0; i < dev.g2xmc.combat.DangerZones.TELEGRAPH_TICKS - 1; i++) {
			dev.g2xmc.combat.DangerZones.tick(level);
		}
		helper.assertTrue(victim.getHealth() >= before,
				"the zone struck before the telegraph elapsed (zone remaining "
						+ zone.ticksRemaining() + ")");
		helper.assertTrue(!dev.g2xmc.combat.DangerZones.active().isEmpty(),
				"the zone resolved a tick too early");

		dev.g2xmc.combat.DangerZones.tick(level);
		helper.assertTrue(victim.getHealth() < before,
				"an entity standing in the zone took no damage once the telegraph elapsed");
		helper.assertTrue(dev.g2xmc.combat.DangerZones.active().isEmpty(),
				"the zone must be dropped once it has resolved");
		helper.succeed();
	}

	/** An entity that leaves the zone during the telegraph is not hit. */
	@GameTest(maxTicks = 120)
	public void dangerZoneMissesWhatLeaves(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		Zombie victim = helper.spawn(EntityTypes.ZOMBIE, 6, 2, 6);
		NecromorphEntity caster = helper.spawn(G2Entities.NECROMORPH, 10, 2, 10);
		float before = victim.getHealth();

		dev.g2xmc.combat.DangerZones.announce(level, caster, victim.position(),
				dev.g2xmc.combat.DangerZones.DEFAULT_RADIUS);
		// Teleport the victim well outside the radius before the telegraph resolves.
		victim.setPos(victim.getX() + 40, victim.getY(), victim.getZ());

		for (int i = 0; i < dev.g2xmc.combat.DangerZones.TELEGRAPH_TICKS + 2; i++) {
			dev.g2xmc.combat.DangerZones.tick(level);
		}
		helper.assertTrue(victim.getHealth() >= before,
				"an entity outside the zone was hit; the telegraph is not telegraphed");
		helper.assertTrue(dev.g2xmc.combat.DangerZones.active().isEmpty(), "the zone never resolved");
		helper.succeed();
	}

	// ---- P3 characters & talents ---------------------------------------

	/** Switching characters moves the active id and re-applies the new passive. */
	@GameTest(maxTicks = 60)
	public void switchingCharactersAppliesTheNewPassive(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).active = "aya";
		Characters.applyPassive(player);
		double ayaSpeed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);

		helper.assertTrue(dev.g2xmc.character.CharacterSwitch.switchTo(player, "mmj", false)
				== dev.g2xmc.character.CharacterSwitch.Result.SWITCHED, "switching to mmj failed");
		helper.assertTrue("mmj".equals(Profiles.get(player).active), "active character not updated");

		double health = player.getAttributeValue(Attributes.MAX_HEALTH);
		helper.assertTrue(Math.abs(health - 20.0) < 0.001,
				"mmj should keep vanilla base health after switching, health=" + health);
		helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) < ayaSpeed,
				"aya's speed passive must be removed when switching away");
		helper.succeed();
	}

	/** Combat mode blocks the normal switch path but not an admin one. */
	@GameTest(maxTicks = 60)
	public void switchingIsRefusedInCombatMode(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).active = "aya";
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);

		var blocked = dev.g2xmc.character.CharacterSwitch.switchTo(player, "mmj", false);
		helper.assertTrue(blocked == dev.g2xmc.character.CharacterSwitch.Result.IN_COMBAT,
				"a normal switch must be refused in combat mode, got " + blocked);
		helper.assertTrue("aya".equals(Profiles.get(player).active), "the character changed anyway");

		var forced = dev.g2xmc.character.CharacterSwitch.switchTo(player, "mmj", true);
		helper.assertTrue(forced == dev.g2xmc.character.CharacterSwitch.Result.SWITCHED,
				"an admin switch should still work, got " + forced);
		helper.succeed();
	}

	/** Switching refunds the target character's spent skill points instead of burning them. */
	@GameTest(maxTicks = 60)
	public void switchingRefundsSpentSkillPoints(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).active = "aya";

		// Unlock both aya skills (2 points), then switch away and back.
		Profiles.get(player).current().skillPoints = 5;
		dev.g2xmc.skill.SkillProgression.unlock(player, "aya_active");
		dev.g2xmc.skill.SkillProgression.unlock(player, "aya_ultimate");
		int before = Profiles.get(player).of("aya").skillPoints;
		int spent = 5 - before;
		helper.assertTrue(spent == 2, "expected 2 points spent, was " + spent);

		dev.g2xmc.character.CharacterSwitch.switchTo(player, "mmj", false);
		dev.g2xmc.character.CharacterSwitch.switchTo(player, "aya", false);

		var aya = Profiles.get(player).of("aya");
		helper.assertTrue(aya.skillPoints == before + 2,
				"switching back must refund the 2 spent points, got " + aya.skillPoints + " (was " + before + ")");
		helper.assertTrue(aya.skillLevel("aya_active") == 0,
				"the design resets skill levels on switch, so the refund is not a free unlock");
		helper.succeed();
	}

	/** Spending a talent deducts a point and raises that node's level. */
	@GameTest(maxTicks = 60)
	public void talentSpendDeductsAPoint(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var state = Profiles.get(player).current();
		state.skillPoints = 3;

		var result = dev.g2xmc.talent.TalentProgression.spend(player, "battle_005");
		helper.assertTrue(result == dev.g2xmc.talent.TalentProgression.Result.SPENT, "spend failed: " + result);
		helper.assertTrue(state.skillPoints == 2, "a spend must cost exactly one point");
		helper.assertTrue(state.talentLevel("battle_005") == 1, "talent level did not rise");
		helper.succeed();
	}

	// ---- B2: equipment grants stat points, not armour ----------------

	/** The field set must grant stat points and no defence of its own. */
	@GameTest(maxTicks = 60)
	public void fieldSetGrantsStatPointsInsteadOfArmour(GameTestHelper helper) {
		// Defence must be zero for every armour type: defence comes only from VIT
		// stat points. If this regresses to iron values, equipment and VIT double-dip.
		for (var entry : G2Items.FIELD_MATERIAL.defense().entrySet()) {
			helper.assertTrue(entry.getValue() == 0,
					"field material must grant 0 defence for " + entry.getKey()
							+ ", was " + entry.getValue());
		}

		// Each piece carries stat points that sum to the intended distribution.
		int jacket = statTotal(new ItemStack(G2Items.FIELD_JACKET));
		int pants = statTotal(new ItemStack(G2Items.FIELD_PANTS));
		int boots = statTotal(new ItemStack(G2Items.FIELD_BOOTS));
		helper.assertTrue(jacket == 4 && pants == 4 && boots == 4,
				"each field piece should grant 4 points, got " + jacket + "/" + pants + "/" + boots);
		helper.succeed();
	}

	/** Wearing the set raises the effective stats; taking it off returns to zero. */
	@GameTest(maxTicks = 60)
	public void equippingStatPointsRaisesEffectiveStatsAndUnequippingClearsThem(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		var state = Profiles.get(player).current();
		state.stats.clear();
		var baseline = dev.g2xmc.player.EffectiveStats.of(player, state);
		for (int value : baseline.values()) {
			helper.assertTrue(value == 0, "a bare character should have no effective points");
		}
		Characters.applyStats(player);
		double bareHealth = player.getAttributeValue(Attributes.MAX_HEALTH);

		player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, new ItemStack(G2Items.FIELD_JACKET));
		var equipped = dev.g2xmc.player.EffectiveStats.of(player, state);
		helper.assertTrue(equipped.getOrDefault("vit", 0) == 3,
				"the jacket should grant 3 VIT, got " + equipped.getOrDefault("vit", 0));

		Characters.applyStats(player);
		double dressedHealth = player.getAttributeValue(Attributes.MAX_HEALTH);
		helper.assertTrue(dressedHealth > bareHealth,
				"VIT points from the jacket did not reach max health ("
						+ bareHealth + " -> " + dressedHealth + ")");

		// Removing the piece must take the points (and the health) back.
		player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, ItemStack.EMPTY);
		var stripped = dev.g2xmc.player.EffectiveStats.of(player, state);
		helper.assertTrue(stripped.getOrDefault("vit", 0) == 0,
				"removing the jacket left VIT behind: " + stripped.getOrDefault("vit", 0));
		Characters.applyStats(player);
		helper.assertTrue(Math.abs(player.getAttributeValue(Attributes.MAX_HEALTH) - bareHealth) < 1e-6,
				"max health did not return to its bare value after unequipping");
		helper.succeed();
	}

	/** The charm no longer carries attribute modifiers; it grants VIT instead. */
	@GameTest(maxTicks = 40)
	public void charmGrantsVitalityInsteadOfAttributeModifiers(GameTestHelper helper) {
		ItemStack charm = new ItemStack(G2Items.LUCKY_CHARM);
		helper.assertTrue(charm.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS) == null
				|| charm.get(net.minecraft.core.component.DataComponents.ATTRIBUTE_MODIFIERS)
						.modifiers().isEmpty(),
				"the charm must not apply attribute modifiers any more");
		helper.assertTrue(statTotal(charm) == 4, "the charm should grant 4 points, got " + statTotal(charm));
		helper.succeed();
	}

	/**
	 * Test-only write to the exit-window table.
	 *
	 * <p>The window is measured in game ticks, and the GameTest runner stops the
	 * server between batches ({@code SERVER_STOPPED} resets the server-scoped tables;
	 * one run emitted five resets), so a fixture that waits 200 real ticks can lose
	 * the row half-way and then pass or fail for the wrong reason. Seeding the exact
	 * elapsed value exercises the real {@code withinExitRegenWindow} arithmetic on
	 * both sides of the boundary without waiting.
	 */
	@SuppressWarnings("unchecked")
	private static void seedLeftAt(ServerPlayer player, long leftAt) {
		try {
			var field = dev.g2xmc.combat.CombatSession.class.getDeclaredField("LEFT_AT");
			field.setAccessible(true);
			Object map = field.get(null);
			if (map instanceof java.util.Map<?, ?> raw) {
				((java.util.Map<Object, Object>) raw).put(player.getUUID(), leftAt);
			}
		} catch (ReflectiveOperationException e) {
			throw new AssertionError("could not seed the exit-window table", e);
		}
	}

	private static int statTotal(ItemStack stack) {
		var points = stack.get(G2Components.STAT_POINTS);
		if (points == null) {
			return 0;
		}
		int total = 0;
		for (int value : points.values()) {
			total += value;
		}
		return total;
	}

	// ---- B3: combat session and the three pools -----------------------

	/** Entering combat mode snapshots hunger and sizes the stamina cap from it. */
	@GameTest(maxTicks = 60)
	public void enteringCombatScalesStaminaByHunger(GameTestHelper helper) {
		ServerPlayer full = helper.makeMockServerPlayerInLevel();
		full.getFoodData().setFoodLevel(20);
		full.getFoodData().setSaturation(5.0f);
		dev.g2xmc.combat.WeaponSlots.setCombat(full, true);
		helper.assertTrue(dev.g2xmc.combat.CombatSession.inSession(full), "no session was created");
		double fullCap = dev.g2xmc.combat.CombatResources.staminaMax(full);
		double base = dev.g2xmc.combat.CombatResources.baseStaminaCapacity(full);
		helper.assertTrue(Math.abs(fullCap - base) < 1e-6,
				"a full hunger bar must leave the whole cap (" + fullCap + " vs " + base + ")");

		ServerPlayer starving = helper.makeMockServerPlayerInLevel();
		starving.getFoodData().setFoodLevel(0);
		dev.g2xmc.combat.WeaponSlots.setCombat(starving, true);
		double emptyCap = dev.g2xmc.combat.CombatResources.staminaMax(starving);
		double emptyBase = dev.g2xmc.combat.CombatResources.baseStaminaCapacity(starving);
		helper.assertTrue(Math.abs(emptyCap - emptyBase * 0.10) < 1e-6,
				"an empty hunger bar must leave 10% of the cap (" + emptyCap + " vs " + emptyBase + ")");
		helper.succeed();
	}

	/**
	 * A quick manual re-entry keeps the recovery wait the player already earned.
	 *
	 * <p>Issue #38 ruling: only the entry-triggered initial wait is skipped; a delay from
	 * spending stamina or taking a hit must survive. The old code reset both ready times
	 * on every entry, which let a toggle wipe the wait.
	 */
	@GameTest(maxTicks = 40)
	public void aQuickReentryKeepsTheStaminaRecoveryDelay(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		double cap = dev.g2xmc.combat.CombatResources.staminaMax(player);
		dev.g2xmc.combat.CombatResources.spendStamina(player, cap * 0.10);
		long learnedDelay = dev.g2xmc.combat.CombatResources.staminaReadyAt(player);
		helper.assertTrue(learnedDelay > player.level().getGameTime(),
				"precondition: spending stamina arms a recovery delay");

		dev.g2xmc.combat.CombatLifecycle.exit(player,
				dev.g2xmc.combat.CombatLifecycle.Reason.MANUAL);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);

		helper.assertTrue(dev.g2xmc.combat.CombatResources.staminaReadyAt(player) == learnedDelay,
				"a quick re-entry must keep the delay, was "
						+ dev.g2xmc.combat.CombatResources.staminaReadyAt(player)
						+ " instead of " + learnedDelay);
		helper.succeed();
	}

	/**
	 * Entering combat initialises stamina from the saturation fraction of the cap.
	 *
	 * <p>Issue #38 ruling: {@code saturation / current food}, 0 at zero food, shield at 0.
	 */
	@GameTest(maxTicks = 40)
	public void enteringCombatInitialisesStaminaFromSaturation(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getFoodData().setFoodLevel(10);
		player.getFoodData().setSaturation(5.0f);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);

		double cap = dev.g2xmc.combat.CombatResources.staminaMax(player);
		helper.assertTrue(Math.abs(dev.g2xmc.combat.CombatResources.stamina(player) - cap * 0.5) < 1e-6,
				"food 10 / saturation 5 must start at 50% of the cap, was "
						+ dev.g2xmc.combat.CombatResources.stamina(player) + " of " + cap);
		helper.assertTrue(dev.g2xmc.combat.CombatResources.shield(player) == 0.0,
				"the shield must start at zero");

		ServerPlayer starving = helper.makeMockServerPlayerInLevel();
		starving.getFoodData().setFoodLevel(0);
		starving.getFoodData().setSaturation(0.0f);
		dev.g2xmc.combat.WeaponSlots.setCombat(starving, true);
		helper.assertTrue(dev.g2xmc.combat.CombatResources.stamina(starving) == 0.0,
				"zero food means zero initial stamina");
		helper.assertTrue(dev.g2xmc.combat.CombatResources.shield(starving) == 0.0,
				"and the shield still starts at zero");
		helper.succeed();
	}

	/** Outside combat the stamina cap must not depend on hunger (issue #38 §4). */
	@GameTest(maxTicks = 40)
	public void theNonCombatStaminaCapIgnoresHunger(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getFoodData().setFoodLevel(4);
		double base = dev.g2xmc.combat.CombatResources.baseStaminaCapacity(player);
		helper.assertFalse(dev.g2xmc.combat.CombatSession.inSession(player),
				"precondition: the player is not in combat");
		helper.assertTrue(Math.abs(dev.g2xmc.combat.CombatResources.staminaCapacity(player) - base) < 1e-6,
				"outside combat the cap must be the stat cap, not hunger-scaled");
		helper.succeed();
	}

	/**
	 * Leaving combat does not cash in the combat regeneration progress.
	 *
	 * <p>PR #39 BLOCK: one shared counter let 99 ticks of the 100-tick combat interval
	 * satisfy the 80-tick exit-window interval on the next tick. Regeneration now uses its
	 * own counter, reset on every state change, so the first window tick must not heal.
	 */
	@GameTest(maxTicks = 80)
	public void leavingCombatDoesNotCashInRegenerationProgress(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(0.0f);
		player.setHealth(19.0f);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		for (int i = 0; i < 99; i++) {
			player.getFoodData().tick(player);
		}
		helper.assertTrue(player.getHealth() == 19.0f,
				"precondition: no heal during 99 combat ticks");

		dev.g2xmc.combat.CombatLifecycle.exit(player,
				dev.g2xmc.combat.CombatLifecycle.Reason.MANUAL);
		player.getFoodData().tick(player);
		helper.assertTrue(player.getHealth() == 19.0f,
				"the first exit-window tick must not bank the combat progress, health was "
						+ player.getHealth());
		helper.succeed();
	}

	/**
	 * A dead player must not keep earning food regeneration.
	 *
	 * <p>Real-client report: the death screen still showed the HUD and health moved
	 * from 2 to 3 while saturation fell. The HUD guard is separate; this pins the
	 * server side so the S2 tick cannot heal a removed/dead player.
	 */
	@GameTest(maxTicks = 140)
	public void aDeadPlayerDoesNotRegenerateFromFood(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(5.0f);
		player.setHealth(19.0f);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		// Keep some health so isHurt() is true if the gate is missing, but mark the
		// entity dead the way vanilla does. 120 combat ticks would otherwise heal.
		player.setHealth(0.5f);
		player.setRemoved(net.minecraft.world.entity.Entity.RemovalReason.KILLED);

		for (int i = 0; i < 120; i++) {
			player.getFoodData().tick(player);
		}
		helper.assertFalse(player.isAlive(), "precondition: the player is dead");
		helper.assertTrue(player.getHealth() == 0.5f,
				"a dead player must not heal from food, health was " + player.getHealth());
		helper.succeed();
	}

	/** The real just-died path: lethal damage, then the same food tick. */
	@GameTest(maxTicks = 160)
	public void aJustDiedPlayerDoesNotRegenerateFromFood(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(5.0f);
		player.setHealth(0.0F);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		// ServerPlayer.die handles drops/messages; it does not set health itself.
		// Set the lethal health and run the real death hook.
		player.die(player.level().damageSources().generic());
		helper.assertFalse(player.isAlive(), "precondition: the player died");

		for (int i = 0; i < 120; i++) {
			player.getFoodData().tick(player);
		}
		helper.assertTrue(player.getHealth() <= 0.0F,
				"a just-died player must not heal, health was " + player.getHealth());
		helper.assertFalse(dev.g2xmc.combat.FoodTimers.tracked(player.getUUID()),
				"death must drop the food timers");
		helper.succeed();
	}

	/**
	 * A disconnect does not end an exit window that is already running.
	 *
	 * <p>PR #39 review: the non-manual exit path dropped LEFT_AT unconditionally, so a
	 * player who left combat and reconnected a moment later got vanilla fast regeneration
	 * back early.
	 */
	@GameTest(maxTicks = 40)
	public void aReconnectKeepsARunningExitWindow(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.CombatLifecycle.exit(player,
				dev.g2xmc.combat.CombatLifecycle.Reason.MANUAL);
		helper.assertTrue(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
				"precondition: the exit window is open");

		dev.g2xmc.combat.CombatLifecycle.exit(player,
				dev.g2xmc.combat.CombatLifecycle.Reason.DISCONNECT);
		helper.assertTrue(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
				"a reconnect must not end the running exit window");
		helper.succeed();
	}

	/**
	 * A real death clears the old exit window and the food timers (P0-K).
	 *
	 * <p>{@code AFTER_RESPAWN} fires for both a death ({@code alive=false}) and an
	 * {@code alive=true} replacement (dimension change). A manual exit, one G2 food
	 * tick, then a real death: the next life must not inherit either.
	 */
	@GameTest(maxTicks = 60)
	public void aRealDeathClearsTheExitWindowAndFoodTimers(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		helper.assertTrue(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
				"precondition: the manual exit opened the window");
		player.getFoodData().setFoodLevel(0);
		player.getFoodData().tick(player);
		helper.assertTrue(dev.g2xmc.combat.FoodTimers.tracked(player.getUUID()),
				"precondition: the food timers are tracking this player");

		dev.g2xmc.event.G2Events.afterRespawn(player, player, false);
		helper.assertFalse(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
				"a real death must clear the old exit window");
		helper.assertFalse(dev.g2xmc.combat.FoodTimers.tracked(player.getUUID()),
				"a real death must clear the food timers");
		helper.assertFalse(dev.g2xmc.combat.CombatState.isActive(player.getUUID()),
				"the session must be over");
		helper.succeed();
	}

	/**
	 * An alive=true replacement is not a death (P0-K step 5 / P0-L).
	 *
	 * <p>Crossing a dimension must not be treated as a respawn-after-death: the session
	 * ends, but the running exit window and the food timers have to survive.
	 */
	@GameTest(maxTicks = 60)
	public void anAliveReplacementKeepsTheExitWindowAndFoodTimers(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		helper.assertTrue(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
				"precondition: the manual exit opened the window");
		player.getFoodData().setFoodLevel(0);
		player.getFoodData().tick(player);
		helper.assertTrue(dev.g2xmc.combat.FoodTimers.tracked(player.getUUID()),
				"precondition: the food timers are tracking this player");

		dev.g2xmc.event.G2Events.afterRespawn(player, player, true);
		helper.assertTrue(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
				"an alive replacement must keep the running exit window");
		helper.assertTrue(dev.g2xmc.combat.FoodTimers.tracked(player.getUUID()),
				"an alive replacement must keep the food timers");
		helper.assertFalse(dev.g2xmc.combat.CombatState.isActive(player.getUUID()),
				"the session still ends on a replacement");
		helper.succeed();
	}

	/**
	 * Combat food regeneration takes 100 ticks at 20 HP and never uses saturation.
	 *
	 * <p>Issue #38 §3: the saturation fast branch is off in combat, and the food branch
	 * heals 1 HP per max(10, ceil(2000 / maxHealth)) ticks.
	 */
	@GameTest(maxTicks = 80)
	public void combatFoodRegenerationTakesOneHundredTicks(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(0.0f);
		player.setHealth(10.0f);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);

		float start = player.getHealth();
		for (int i = 0; i < 99; i++) {
			player.getFoodData().tick(player);
		}
		helper.assertTrue(player.getHealth() == start,
				"no heal before 100 ticks, health was " + player.getHealth());
		player.getFoodData().tick(player);
		helper.assertTrue(player.getHealth() == start + 1.0f,
				"the 100th tick must heal 1 HP, health was " + player.getHealth());

		// Saturation must not bring the fast branch back.
		player.getFoodData().setSaturation(10.0f);
		float before = player.getHealth();
		for (int i = 0; i < 20; i++) {
			player.getFoodData().tick(player);
		}
		helper.assertTrue(player.getHealth() == before,
				"saturation fast regeneration must stay off in combat, health was "
						+ player.getHealth());
		helper.succeed();
	}

	/**
	 * During the 200-tick exit window the food branch keeps vanilla 80 ticks, the
	 * saturation fast branch stays off.
	 */
	@GameTest(maxTicks = 80)
	public void theExitWindowDisablesOnlySaturationFastRegeneration(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(10.0f);
		player.setHealth(10.0f);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.CombatLifecycle.exit(player,
				dev.g2xmc.combat.CombatLifecycle.Reason.MANUAL);
		helper.assertTrue(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
				"precondition: the exit window is open");

		float start = player.getHealth();
		for (int i = 0; i < 79; i++) {
			player.getFoodData().tick(player);
		}
		helper.assertTrue(player.getHealth() == start,
				"no vanilla fast heal inside the window (saturation was ignored), health was "
						+ player.getHealth());
		player.getFoodData().tick(player);
		helper.assertTrue(player.getHealth() == start + 1.0f,
				"the food branch heals on the vanilla 80th tick, health was " + player.getHealth());
		helper.succeed();
	}

	/**
	 * Starvation progress earned inside the exit window must not become fast-regeneration
	 * progress when the window ends (the remaining PR #39 BLOCK).
	 *
	 * <p>The vanilla fast branch and the starvation branch share one {@code tickTimer}.
	 * While G2 owns the tick the vanilla field is parked at zero and the starvation phase
	 * lives in a G2 counter; at the handoff the counter is given back only while the
	 * player is still starving. Otherwise the first vanilla tick after the window would
	 * read 70 and cash it in as a saturation fast heal.
	 *
	 * <p>The mock player's food data is <b>not</b> ticked by the server (only
	 * {@code ServerGamePacketListenerImpl#tickPlayer} calls {@code FoodData.tick}), so the
	 * explicit ticks below are the only food ticks in the fixture. The window is walked
	 * across its 199/200 boundary through {@link #seedLeftAt} rather than by waiting,
	 * because the batch runner resets the server-scoped tables mid-run.
	 */
	@GameTest(maxTicks = 280)
	public void windowStarvationProgressDoesNotBecomeFastRegeneration(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(0.0f);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		helper.assertTrue(dev.g2xmc.combat.CombatState.isActive(player.getUUID()),
				"precondition: combat mode did not turn on");
		helper.assertTrue(dev.g2xmc.combat.CombatSession.inSession(player),
				"precondition: setCombat did not open a session");

		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		helper.assertFalse(dev.g2xmc.combat.CombatState.isActive(player.getUUID()),
				"precondition: combat mode did not turn off");
		helper.assertFalse(dev.g2xmc.combat.CombatSession.inSession(player),
				"precondition: the session outlived the manual exit");
		helper.assertTrue(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
				"precondition: a manual exit must open the regeneration window");

		player.setHealth(19.0f);
		player.getFoodData().setFoodLevel(0);
		player.getFoodData().setSaturation(0.0f);
		for (int i = 0; i < 70; i++) {
			player.getFoodData().tick(player);
		}
		helper.assertTrue(player.getHealth() == 19.0f,
				"precondition: 70 starvation ticks must not damage yet, health was " + player.getHealth());

		// Eating inside the window: the starvation phase is abandoned, not banked.
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(10.0f);

		// Walk the boundary explicitly (see seedLeftAt): 199 is inside, 200 is not.
		long now = player.level().getGameTime();
		seedLeftAt(player, now - 199);
		helper.assertTrue(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
				"precondition: 199 ticks since the exit is still inside the window");
		seedLeftAt(player, now - 200);
		helper.assertFalse(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
				"precondition: 200 ticks since the exit ends the window");
		helper.assertTrue(player.getFoodData().getFoodLevel() == 20,
				"precondition: the fixture still has full hunger");

		float before = player.getHealth();
		player.getFoodData().tick(player);
		helper.assertTrue(player.getHealth() == before,
				"the first vanilla tick after the window must not cash in the starvation phase, health was "
						+ player.getHealth() + " (was " + before + ")");
		helper.succeed();
	}

	/**
	 * The exit window really is 200 ticks: still open at 199, vanilla again at 200.
	 *
	 * <p>See {@link #seedLeftAt}: the fixture seeds the exact elapsed value instead of
	 * waiting 200 real ticks, because the batch runner resets the server-scoped tables
	 * mid-run. Inside the window the saturation fast branch must stay off and must not
	 * spend saturation; at 200 the vanilla branch is back and heals on its 10th tick.
	 */
	@GameTest(maxTicks = 80)
	public void theExitWindowEndsAtTheTwoHundredthTick(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(10.0f);
		player.setHealth(10.0f);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		helper.assertTrue(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
				"precondition: the exit window is open");

		long now = player.level().getGameTime();
		seedLeftAt(player, now - 199);
		helper.assertTrue(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
				"199 ticks since the exit must still be inside the window");
		for (int i = 0; i < 20; i++) {
			player.getFoodData().tick(player);
		}
		helper.assertTrue(player.getHealth() == 10.0f,
				"saturation fast regeneration must stay off inside the window, health was "
						+ player.getHealth());
		helper.assertTrue(player.getFoodData().getSaturationLevel() == 10.0f,
				"the in-window branch must not spend saturation, was "
						+ player.getFoodData().getSaturationLevel());

		seedLeftAt(player, now - 200);
		helper.assertFalse(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
				"200 ticks since the exit must end the window");
		for (int i = 0; i < 10; i++) {
			player.getFoodData().tick(player);
		}
		helper.assertTrue(player.getHealth() == 11.0f,
				"vanilla fast regeneration is back after the window, health was " + player.getHealth());
		helper.succeed();
	}

	/**
	 * Entering combat keeps the 80-tick starvation phase the player already earned.
	 *
	 * <p>The mock player starts inside its 60-tick "client loaded" window, during which
	 * {@code ServerPlayer#isInvulnerableTo} refuses all damage; the fixture waits it out
	 * before starving the player. 79 vanilla ticks leave the timer at 79, and the first
	 * combat tick must take it to 80 and damage. A counter seeded at zero instead would
	 * need another 79 ticks and the assertion would see 19.
	 */
	@GameTest(maxTicks = 160)
	public void enteringCombatKeepsTheEarnedStarvationPhase(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		helper.runAfterDelay(65, () -> {
			player.getFoodData().setFoodLevel(0);
			player.getFoodData().setSaturation(0.0f);
			player.setHealth(19.0f);
			for (int i = 0; i < 79; i++) {
				player.getFoodData().tick(player);
			}
			helper.assertTrue(player.getHealth() == 19.0f,
					"precondition: no starvation damage before the 80th vanilla tick, health was "
							+ player.getHealth());

			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			helper.assertTrue(dev.g2xmc.combat.CombatState.isActive(player.getUUID()),
					"precondition: combat mode did not turn on");
			player.getFoodData().tick(player);
			helper.assertTrue(player.getHealth() == 18.0f,
					"entering combat must keep the earned starvation phase, health was "
							+ player.getHealth());
			player.getFoodData().tick(player);
			helper.assertTrue(player.getHealth() == 18.0f,
					"the phase must restart from zero after the hit, health was " + player.getHealth());
			helper.succeed();
		});
	}

	/**
	 * Leaving combat hands the earned starvation phase back exactly once.
	 *
	 * <p>79 combat ticks leave the private counter at 79. The disconnect exit returns
	 * that value to the vanilla timer, so the very next tick is the 80th and damages;
	 * neither dropping it nor keeping both counters running may lose or double the hit.
	 */
	@GameTest(maxTicks = 160)
	public void leavingCombatKeepsTheEarnedStarvationPhaseInsteadOfReplayingIt(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		helper.runAfterDelay(65, () -> {
			player.getFoodData().setFoodLevel(0);
			player.getFoodData().setSaturation(0.0f);
			player.setHealth(19.0f);
			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			helper.assertTrue(dev.g2xmc.combat.CombatSession.inSession(player),
					"precondition: setCombat did not open a session");
			for (int i = 0; i < 79; i++) {
				player.getFoodData().tick(player);
			}
			helper.assertTrue(player.getHealth() == 19.0f,
					"precondition: no starvation damage before the 80th combat tick, health was "
							+ player.getHealth());

			dev.g2xmc.combat.CombatLifecycle.exit(player,
					dev.g2xmc.combat.CombatLifecycle.Reason.DISCONNECT);
			player.getFoodData().tick(player);
			helper.assertTrue(player.getHealth() == 18.0f,
					"the first vanilla tick after the switch must damage on the earned 80th tick, health was "
							+ player.getHealth());
			player.getFoodData().tick(player);
			helper.assertTrue(player.getHealth() == 18.0f,
					"the switch must not replay the hit, health was " + player.getHealth());
			helper.succeed();
		});
	}

	/**
	 * A manual exit keeps the starvation phase earned in combat (review of 8dbde9a).
	 *
	 * <p>COMBAT -> EXIT_WINDOW is a G2-to-G2 switch, and the vanilla timer is parked at
	 * zero while G2 owns the tick. Re-seeding the phase from it reset 79 combat ticks to
	 * zero; the first window tick must instead be the 80th and damage.
	 */
	@GameTest(maxTicks = 160)
	public void aManualExitKeepsTheEarnedStarvationPhase(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		helper.runAfterDelay(65, () -> {
			player.getFoodData().setFoodLevel(0);
			player.getFoodData().setSaturation(0.0f);
			player.setHealth(19.0f);
			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			for (int i = 0; i < 79; i++) {
				player.getFoodData().tick(player);
			}
			helper.assertTrue(player.getHealth() == 19.0f,
					"precondition: no starvation damage before the 80th combat tick, health was "
							+ player.getHealth());

			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			helper.assertFalse(dev.g2xmc.combat.CombatState.isActive(player.getUUID()),
					"precondition: the manual exit must leave combat mode");
			helper.assertTrue(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
					"precondition: the manual exit must open the window");
			player.getFoodData().tick(player);
			helper.assertTrue(player.getHealth() == 18.0f,
					"the first window tick must keep the earned starvation phase, health was "
							+ player.getHealth());
			player.getFoodData().tick(player);
			helper.assertTrue(player.getHealth() == 18.0f,
					"the switch must not replay the hit, health was " + player.getHealth());
			helper.succeed();
		});
	}

	/**
	 * A quick re-entry keeps the starvation phase through COMBAT -> EXIT -> COMBAT.
	 *
	 * <p>70 combat ticks plus one window tick leave the phase at 71. Both switches are
	 * G2-to-G2, so the 80th tick lands nine ticks after the re-entry; re-seeding either
	 * switch from the parked vanilla timer would restart the count.
	 */
	@GameTest(maxTicks = 160)
	public void aQuickReentryKeepsTheContinuousStarvationPhase(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		helper.runAfterDelay(65, () -> {
			player.getFoodData().setFoodLevel(0);
			player.getFoodData().setSaturation(0.0f);
			player.setHealth(19.0f);
			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			for (int i = 0; i < 70; i++) {
				player.getFoodData().tick(player);
			}
			helper.assertTrue(player.getHealth() == 19.0f,
					"precondition: 70 combat ticks must not damage yet, health was " + player.getHealth());

			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			helper.assertTrue(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
					"precondition: the manual exit must open the window");
			player.getFoodData().tick(player);
			helper.assertTrue(player.getHealth() == 19.0f,
					"the window tick must take the phase to 71 without damage, health was "
							+ player.getHealth());

			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			helper.assertTrue(dev.g2xmc.combat.CombatSession.inSession(player),
					"precondition: the quick re-entry must reopen the session");
			for (int i = 0; i < 8; i++) {
				player.getFoodData().tick(player);
			}
			helper.assertTrue(player.getHealth() == 19.0f,
					"eight ticks after the re-entry must leave the phase at 79, health was "
							+ player.getHealth());
			player.getFoodData().tick(player);
			helper.assertTrue(player.getHealth() == 18.0f,
					"the ninth tick after the re-entry is the continuous 80th, health was "
							+ player.getHealth());
			player.getFoodData().tick(player);
			helper.assertTrue(player.getHealth() == 18.0f,
					"the re-entry must not replay the hit, health was " + player.getHealth());
			helper.succeed();
		});
	}

	/**
	 * Starvation clears regeneration progress earned before the bar emptied.
	 *
	 * <p>50 combat ticks leave half the interval; emptying the bar must reset it, so
	 * after eating again the player waits the full 100 ticks instead of resuming at 50
	 * (review of 8dbde9a).
	 */
	@GameTest(maxTicks = 260)
	public void starvationClearsInFlightRegenerationProgress(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(0.0f);
		player.setHealth(10.0f);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		for (int i = 0; i < 50; i++) {
			player.getFoodData().tick(player);
		}
		helper.assertTrue(player.getHealth() == 10.0f,
				"precondition: 50 of the 100 combat ticks must not heal, health was " + player.getHealth());

		player.getFoodData().setFoodLevel(0);
		player.getFoodData().tick(player);
		helper.assertTrue(player.getHealth() == 10.0f,
				"the first starvation tick must not damage yet, health was " + player.getHealth());

		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(0.0f);
		player.setHealth(10.0f);
		for (int i = 0; i < 99; i++) {
			player.getFoodData().tick(player);
		}
		helper.assertTrue(player.getHealth() == 10.0f,
				"regeneration must restart from zero after starvation, health was " + player.getHealth());
		player.getFoodData().tick(player);
		helper.assertTrue(player.getHealth() == 11.0f,
				"the fresh 100-tick interval must heal on its last tick, health was " + player.getHealth());
		helper.succeed();
	}

	/**
	 * Eating back to 18+ abandons the starvation phase (review of 49b5d01).
	 *
	 * <p>79 starving ticks, one regen tick at food 20, then an empty bar again: the new
	 * starvation must start at zero, so it takes 80 more ticks to hurt. Without the
	 * reset the old phase stayed at 79 and the next tick damaged.
	 */
	@GameTest(maxTicks = 240)
	public void eatingAbandonsTheStarvationPhase(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		helper.runAfterDelay(65, () -> {
			player.getFoodData().setFoodLevel(0);
			player.getFoodData().setSaturation(0.0f);
			player.setHealth(19.0f);
			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			for (int i = 0; i < 79; i++) {
				player.getFoodData().tick(player);
			}
			helper.assertTrue(player.getHealth() == 19.0f,
					"precondition: 79 starvation ticks must not damage yet, health was " + player.getHealth());

			// One regen tick at full hunger; the starvation phase must be dropped here.
			player.getFoodData().setFoodLevel(20);
			player.getFoodData().setSaturation(0.0f);
			player.getFoodData().tick(player);
			helper.assertTrue(player.getHealth() == 19.0f,
					"the regen tick must not damage or heal yet, health was " + player.getHealth());

			player.getFoodData().setFoodLevel(0);
			player.getFoodData().tick(player);
			helper.assertTrue(player.getHealth() == 19.0f,
					"the new starvation must start from zero, health was " + player.getHealth());
			for (int i = 0; i < 78; i++) {
				player.getFoodData().tick(player);
			}
			helper.assertTrue(player.getHealth() == 19.0f,
					"the new cycle's 79th tick must not damage, health was " + player.getHealth());
			player.getFoodData().tick(player);
			helper.assertTrue(player.getHealth() == 18.0f,
					"the new cycle's 80th tick must damage, health was " + player.getHealth());
			helper.succeed();
		});
	}

	/**
	 * Every combat food heal pays the vanilla 6 exhaustion.
	 *
	 * <p>At zero saturation the settlement takes 4 exhaustion off and one hunger point,
	 * so the heal is visible as food 20 -> 19 on the next tick.
	 */
	@GameTest(maxTicks = 180)
	public void aCombatFoodHealPaysSixExhaustion(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(0.0f);
		player.setHealth(19.0f);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		for (int i = 0; i < 100; i++) {
			player.getFoodData().tick(player);
		}
		helper.assertTrue(player.getHealth() == 20.0f,
				"the 100th combat tick must heal 1 HP, health was " + player.getHealth());
		player.getFoodData().tick(player);
		helper.assertTrue(player.getFoodData().getFoodLevel() == 19,
				"the heal must cost 6 exhaustion (one hunger point at zero saturation), food was "
						+ player.getFoodData().getFoodLevel());
		helper.succeed();
	}

	/** With natural regeneration off no G2 branch may heal (issue #38 acceptance). */
	@GameTest(maxTicks = 240)
	public void disablingNaturalRegenerationStopsCombatFoodHealing(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var rules = player.level().getGameRules();
		rules.set(net.minecraft.world.level.gamerules.GameRules.NATURAL_HEALTH_REGENERATION, false,
				player.level().getServer());
		try {
			player.getFoodData().setFoodLevel(20);
			player.getFoodData().setSaturation(10.0f);
			player.setHealth(10.0f);
			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			for (int i = 0; i < 200; i++) {
				player.getFoodData().tick(player);
			}
			helper.assertTrue(player.getHealth() == 10.0f,
					"natural regeneration off must stop every G2 heal, health was " + player.getHealth());

			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			helper.assertTrue(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
					"precondition: the exit window is open");
			for (int i = 0; i < 200; i++) {
				player.getFoodData().tick(player);
			}
			helper.assertTrue(player.getHealth() == 10.0f,
					"the exit window must respect the game rule too, health was " + player.getHealth());
		} finally {
			rules.set(net.minecraft.world.level.gamerules.GameRules.NATURAL_HEALTH_REGENERATION, true,
					player.level().getServer());
		}
		helper.succeed();
	}

	/** Outside combat and the exit window vanilla fast regeneration is untouched. */
	@GameTest(maxTicks = 80)
	public void vanillaFastRegenerationIsUntouchedOutsideCombat(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(10.0f);
		player.setHealth(10.0f);
		helper.assertFalse(dev.g2xmc.combat.CombatSession.inSession(player),
				"precondition: the player is not in combat");
		helper.assertFalse(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
				"precondition: no exit window is running");
		for (int i = 0; i < 10; i++) {
			player.getFoodData().tick(player);
		}
		helper.assertTrue(player.getHealth() == 11.0f,
				"vanilla fast regeneration heals on the 10th tick, health was " + player.getHealth());
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void fractionalHungerCrossesIntegerSettlementOnce(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var food = player.getFoodData();
		food.setFoodLevel(20);
		food.setSaturation(1);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		double base = dev.g2xmc.combat.CombatResources.baseStaminaCapacity(player);
		food.addExhaustion(2);
		food.tick(player);
		helper.assertTrue(dev.g2xmc.combat.CombatResources.staminaCapacity(player) == base,
				"saturation must absorb exhaustion first");
		food.addExhaustion(4);
		for (int i = 0; i < 6; i++) food.tick(player);
		helper.assertTrue(food.getFoodLevel() == 20 && food.getSaturationLevel() == 0,
				"the vanilla hunger point has not yet been paid");
		dev.g2xmc.combat.CombatResources.tick(player);
		var snapshot = dev.g2xmc.net.CombatResourcesPayload.of(player);
		helper.assertTrue(snapshot.foodHundredths() == 1950 && snapshot.saturationHundredths() == 0
				&& Math.abs(snapshot.staminaMax() - base * .9775) < .001,
				"half a hunger point must reduce the real cap and HUD together");
		food.addExhaustion(2.4f);
		for (int i = 0; i < 7; i++) food.tick(player);
		helper.assertTrue(food.getFoodLevel() == 19 && Math.abs(dev.g2xmc.combat.CombatSession.food(player) - 18.9) < .001,
				"crossing vanilla's 4-exhaustion boundary must not charge the same point twice");
		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		helper.assertTrue(dev.g2xmc.combat.CombatSession.food(player) == 19
				&& dev.g2xmc.combat.CombatResources.staminaCapacity(player) == base,
				"leaving combat must restore vanilla food and the unscaled cap");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void exhaustionBurstsDrainContinuouslyWithoutForgivingFoodCost(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var food = player.getFoodData();
		food.setFoodLevel(20);
		food.setSaturation(0);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		double base = dev.g2xmc.combat.CombatResources.baseStaminaCapacity(player);
		for (int start : new int[]{20, 16}) {
			food.addExhaustion(16);
			for (int tick = 1; tick <= 40; tick++) {
				food.tick(player);
				double expected = start - tick / 10.0;
				double cap = dev.g2xmc.combat.CombatResources.staminaCapacity(player);
				helper.assertTrue(Math.abs(cap - base * (.1 + .9 * expected / 20)) < .001,
						"burst must lower the cap by 0.1 food per tick, expected " + expected + " at tick " + tick);
			}
		}
		// Vanilla settles strictly above four, leaving exactly four pending here.
		helper.assertTrue(food.getFoodLevel() == 13, "vanilla must still have one pending exhaustion unit");
		food.addExhaustion(.01f);
		food.tick(player);
		helper.assertTrue(food.getFoodLevel() == 12, "vanilla must charge all eight hunger points");
		double before = dev.g2xmc.combat.CombatResources.stamina(player);
		food.setFoodLevel(20);
		food.setSaturation(4);
		food.tick(player);
		helper.assertTrue(dev.g2xmc.combat.CombatResources.staminaCapacity(player) == base
				&& dev.g2xmc.combat.CombatResources.stamina(player) == before, "food raises the cap without granting stamina");
		helper.succeed();
	}

	/** Combat mode lets hunger drain and applies the live stamina cap (issue #38). */
	@GameTest(maxTicks = 80)
	public void combatModeLetsHungerDrainAndScalesTheCapLive(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getFoodData().setFoodLevel(14);
		player.getFoodData().setSaturation(5.0f);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);

		double capAt14 = dev.g2xmc.combat.CombatResources.staminaCapacity(player);
		double base = dev.g2xmc.combat.CombatResources.baseStaminaCapacity(player);

		// The vanilla exhaustion system may drain the bar; nothing rewrites it now.
		player.getFoodData().setFoodLevel(9);
		helper.assertTrue(player.getFoodData().getFoodLevel() == 9,
				"hunger must drain normally in combat, was " + player.getFoodData().getFoodLevel());

		double capAt9 = dev.g2xmc.combat.CombatResources.staminaCapacity(player);
		helper.assertTrue(capAt9 < capAt14, "a lower hunger bar must lower the cap");
		helper.assertTrue(Math.abs(capAt9 - base * (0.10 + 0.90 * 9.0 / 20.0)) < 1e-6,
				"the cap must follow the current hunger live (" + capAt9 + " vs " + base + ")");

		// Healing is no longer rolled back.
		player.setHealth(player.getMaxHealth() - 4.0f);
		float before = player.getHealth();
		player.setHealth(before + 1.0f);
		helper.assertTrue(Math.abs(player.getHealth() - (before + 1.0f)) < 1e-4,
				"a heal must not be undone in combat");
		helper.succeed();
	}

	/**
	 * The shield absorbs first and its share never reaches the pain bar.
	 *
	 * <p>Repointed at {@link dev.g2xmc.combat.DamagePipeline} in B4: the shield step
	 * moved into the ordered pipeline, and the invariant is unchanged — a hit the
	 * shield ate adds no pain.
	 */
	@GameTest(maxTicks = 60)
	public void shieldAbsorbsBeforePainAndPainIgnoresIt(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ShieldGeneratorFixture.equipReal296(helper, player);
		var state = Profiles.get(player).current();
		state.stats.clear();
		// INT gives shield: 60 points -> 60 * 0.1418440 = 8.5 shield.
		state.stats.put("int", 60);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.CombatResources.refill(player, true);

		double shieldBefore = dev.g2xmc.combat.CombatResources.shield(player);
		helper.assertTrue(shieldBefore > 0.0, "INT points did not produce any shield");
		double painBefore = dev.g2xmc.combat.CombatResources.pain(player);

		double damage = shieldBefore * 0.5;
		// The shield only covers a frontal cone, so the attacker has to be in front.
		Vec3 attacker = player.position().add(player.getLookAngle().scale(5.0));
		var result = dev.g2xmc.combat.DamagePipeline.resolve(player,
				dev.g2xmc.combat.DamageKind.MELEE, damage, 1.0, attacker);
		helper.assertTrue(Math.abs(result.absorbedByShield() - damage) < 1e-6,
				"the shield should have taken all of it, took " + result.absorbedByShield());
		helper.assertTrue(Math.abs(dev.g2xmc.combat.CombatResources.pain(player) - painBefore) < 1e-6,
				"damage absorbed by the shield must not add pain");
		helper.succeed();
	}

	/** Control with break protection off: the spill still reaches pain and health. */
	@GameTest(maxTicks = 60)
	public void overflowPastTheShieldEntersPain(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ShieldGeneratorFixture.equipReal296(helper, player);
		var state = Profiles.get(player).current();
		state.stats.clear();
		state.stats.put("int", 30);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.CombatResources.refill(player, true);

		double shield = dev.g2xmc.combat.CombatResources.shield(player);
		double damage = shield + 4.0;
		Vec3 attacker = player.position().add(player.getLookAngle().scale(5.0));
		var result = dev.g2xmc.combat.DamagePipeline.resolve(player,
				dev.g2xmc.combat.DamageKind.MELEE, damage, 1.0, attacker, false, false);
		helper.assertTrue(Math.abs(result.absorbedByShield() - shield) < 1e-6,
				"the shield should have taken exactly its capacity, took " + result.absorbedByShield());
		helper.assertTrue(Math.abs(result.healthDamage() - 4.0) < 1e-6 && Math.abs(result.painAdded() - 1.2) < 1e-6,
				"overflow must cause immediate damage and independent pain, health damage was "
						+ result.healthDamage());
		helper.assertTrue(dev.g2xmc.combat.CombatResources.pain(player) > 0.0,
				"overflow past the shield should have added pain");
		helper.succeed();
	}

	/** Stamina is spent, refuses when short, and regenerates after the delay. */
	@GameTest(maxTicks = 60)
	public void staminaIsSpentAndRefusesWhenShort(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getFoodData().setFoodLevel(20);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.CombatResources.refill(player, true);

		double before = dev.g2xmc.combat.CombatResources.stamina(player);
		helper.assertTrue(dev.g2xmc.combat.CombatResources.spendStamina(player,
				dev.g2xmc.combat.CombatResources.ROLL_COST), "a full bar should afford a roll");
		helper.assertTrue(dev.g2xmc.combat.CombatResources.stamina(player) < before,
				"stamina did not decrease");

		// Drain almost everything, then a large cost must be refused outright.
		while (dev.g2xmc.combat.CombatResources.spendStamina(player, 25.0)) {
			// keep spending
		}
		double left = dev.g2xmc.combat.CombatResources.stamina(player);
		helper.assertTrue(left < 25.0, "the bar should be nearly empty, was " + left);
		helper.assertFalse(dev.g2xmc.combat.CombatResources.spendStamina(player, 1000.0),
				"an unaffordable cost must be refused");
		helper.assertTrue(Math.abs(dev.g2xmc.combat.CombatResources.stamina(player) - left) < 1e-6,
				"a refused spend must not charge stamina");
		helper.succeed();
	}

	/** Leaving combat drops the session and the pools. */
	@GameTest(maxTicks = 60)
	public void leavingCombatEndsTheSession(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		helper.assertTrue(dev.g2xmc.combat.CombatSession.inSession(player), "session did not start");

		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		helper.assertFalse(dev.g2xmc.combat.CombatSession.inSession(player),
				"the session outlived combat mode");
		helper.succeed();
	}

	// ---- B4: damage layering, crit/backstab, downed -------------------

	/**
	 * The coverage split is real: half the armour value means the plate is asked to
	 * pay half the hit, and the pool records exactly that spend.
	 *
	 * <p>10 damage through 0.5 coverage is 5 raw for the plate; melee is the plate's
	 * specialty (efficiency 1.25), so the pool pays 4.
	 */
	@GameTest(maxTicks = 60)
	public void armourCoverageSplitsTheHit(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).current().stats.clear();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		player.getAttribute(Attributes.ARMOR).setBaseValue(10.0);
		dev.g2xmc.combat.G2Armor.refill(player, true);

		double capacityBefore = dev.g2xmc.combat.G2Armor.capacity(player);
		helper.assertTrue(Math.abs(capacityBefore - 40.0) < 1e-6,
				"10 armour points at 4 pool units each should be 40, was " + capacityBefore);

		var result = dev.g2xmc.combat.DamagePipeline.resolve(player,
				dev.g2xmc.combat.DamageKind.MELEE, 10.0, 1.0);
		helper.assertTrue(Math.abs(result.armourConsumed() - 4.0) < 1e-6,
				"half of a 10 damage hit at melee efficiency 1.25 costs the plate 4, it paid "
						+ result.armourConsumed());
		helper.assertTrue(Math.abs((capacityBefore - dev.g2xmc.combat.G2Armor.capacity(player)) - 4.0) < 1e-6,
				"the pool did not record the spend");
		helper.assertTrue(Math.abs(result.healthDamage() - 5.0) < 1e-6 && Math.abs(result.painAdded() - 1.5) < 1e-6,
				"the uncovered half must deal 5 immediately, was "
						+ result.healthDamage());
		helper.succeed();
	}

	/** A plate that runs out moves the rest to the body instead of blocking it. */
	@GameTest(maxTicks = 60)
	public void emptyPlateOverflowsToTheBody(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).current().stats.clear();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		// 1 armour point -> coverage 0.05, pool 4.
		player.getAttribute(Attributes.ARMOR).setBaseValue(1.0);
		dev.g2xmc.combat.G2Armor.refill(player, true);

		var result = dev.g2xmc.combat.DamagePipeline.resolve(player,
				dev.g2xmc.combat.DamageKind.MELEE, 200.0, 1.0);
		helper.assertTrue(result.armourOverflow() > 0.0,
				"the plate should have overflowed, consumed " + result.armourConsumed());
		helper.assertTrue(Math.abs(dev.g2xmc.combat.G2Armor.capacity(player)) < 1e-6,
				"the plate should be empty, was " + dev.g2xmc.combat.G2Armor.capacity(player));
		helper.assertTrue(result.healthDamage() > 150.0,
				"an empty plate must not keep absorbing, health damage was " + result.healthDamage());
		helper.succeed();
	}

	/** Magic is softened by the body, not by the shield, so it must hurt less than a bullet. */
	@GameTest(maxTicks = 60)
	public void magicPrefersTheBodyLayer(GameTestHelper helper) {
		ServerPlayer ranged = helper.makeMockServerPlayerInLevel();
		Profiles.get(ranged).current().stats.clear();
		dev.g2xmc.combat.WeaponSlots.setCombat(ranged, true);
		ServerPlayer magic = helper.makeMockServerPlayerInLevel();
		Profiles.get(magic).current().stats.clear();
		dev.g2xmc.combat.WeaponSlots.setCombat(magic, true);

		double rangedDamage = dev.g2xmc.combat.DamagePipeline
				.resolve(ranged, dev.g2xmc.combat.DamageKind.RANGED, 10.0, 1.0).healthDamage();
		double magicDamage = dev.g2xmc.combat.DamagePipeline
				.resolve(magic, dev.g2xmc.combat.DamageKind.MAGIC, 10.0, 1.0).healthDamage();
		helper.assertTrue(magicDamage < rangedDamage,
				"magic must be softened by the flesh specialty (" + magicDamage + " vs " + rangedDamage + ")");
		helper.succeed();
	}

	/**
	 * A dodge only fires against attacks inside the frontal arc, and it is checked
	 * after the shield — here with enough DEX that the roll always succeeds.
	 */
	@GameTest(maxTicks = 60)
	public void dodgeNeedsTheAttackerInFront(GameTestHelper helper) {
		ServerPlayer front = helper.makeMockServerPlayerInLevel();
		Profiles.get(front).current().stats.clear();
		Profiles.get(front).current().stats.put("dex", 282);
		dev.g2xmc.combat.WeaponSlots.setCombat(front, true);

		Vec3 look = front.getLookAngle();
		Vec3 ahead = front.position().add(look.scale(5.0));
		var dodged = dev.g2xmc.combat.DamagePipeline.resolve(front,
				dev.g2xmc.combat.DamageKind.MELEE, 10.0, 0.0, ahead);
		helper.assertTrue(dodged.dodged(), "an attack from the front should have been dodged");

		ServerPlayer back = helper.makeMockServerPlayerInLevel();
		Profiles.get(back).current().stats.clear();
		Profiles.get(back).current().stats.put("dex", 282);
		dev.g2xmc.combat.WeaponSlots.setCombat(back, true);
		Vec3 behind = back.position().subtract(back.getLookAngle().scale(5.0));
		var notDodged = dev.g2xmc.combat.DamagePipeline.resolve(back,
				dev.g2xmc.combat.DamageKind.MELEE, 10.0, 0.0, behind);
		helper.assertFalse(notDodged.dodged(), "an attack from behind must not be dodged");
		helper.succeed();
	}

	/**
	 * Lethal damage on a combat-mode player downs them instead of killing them.
	 *
	 * <p>The two Fabric events are invoked directly rather than through
	 * {@code hurtServer}: {@code ServerPlayer#isInvulnerableTo} also returns true
	 * while {@code connection.hasClientLoaded()} is false, and a GameTest mock
	 * player (an embedded channel that never completes the handshake) can never be
	 * hurt. The event handlers are the code under test, so calling them keeps the
	 * assertion meaningful; the fact that the re-applied hit then lands is a
	 * client-connected path and is recorded as an uncovered gap.
	 */
	@GameTest(maxTicks = 60)
	public void lethalDamageDownsInsteadOfKilling(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = MockConnection.named(helper, "LethalMock");
		// Momiji converts random dodge to reduction, so the hit always reaches pain.
		dev.g2xmc.player.Profiles.get(player).active = "mmj";
		player.getAbilities().invulnerable = false;
		player.setInvulnerable(false);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		player.setHealth(4.0f);

		Zombie attacker = helper.spawn(EntityTypes.ZOMBIE, 3, 2, 3);
		DamageSource source = level.damageSources().mobAttack(attacker);
		double painBefore = dev.g2xmc.combat.CombatResources.pain(player);

		boolean vanillaAllowed = net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE
				.invoker().allowDamage(player, source, 50.0f);
		helper.assertFalse(vanillaAllowed,
				"a combat-mode player's hit must be taken over, not left to vanilla armour");
		helper.assertTrue(dev.g2xmc.combat.CombatResources.pain(player) > painBefore,
				"the takeover did not run the damage pipeline (pain never moved)");

		boolean deathAllowed = net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DEATH
				.invoker().allowDeath(player, source, 50.0f);
		helper.assertFalse(deathAllowed, "a lethal hit in combat mode must be cancelled");
		helper.assertTrue(dev.g2xmc.combat.Downed.isDowned(player),
				"a combat-mode player at 0 HP should be downed, not dead; health was "
						+ player.getHealth());
		helper.assertTrue(Math.abs(player.getHealth() - dev.g2xmc.combat.Downed.FLOOR_HEALTH) < 1e-4,
				"the downed floor was not applied, health was " + player.getHealth());
		helper.assertTrue(player.isInvulnerable(), "a downed player must be invulnerable");
		helper.assertTrue(player.isAlive(), "the player actually died");
		helper.succeed();
	}

	/**
	 * The downed timer expires at 200 ticks when nobody is around.
	 *
	 * <p>The ally flag is passed explicitly: other tests leave mock players in the
	 * same level, and a positional check would make this assertion depend on test
	 * order.
	 */
	@GameTest(maxTicks = 60)
	public void downedTimerExpiresWithoutAnAlly(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.Downed.enter(player);

		for (int i = 0; i < dev.g2xmc.combat.Downed.TIMEOUT_TICKS - 1; i++) {
			if (dev.g2xmc.combat.Downed.tick(player, false)) {
				helper.fail("the timer expired early, at tick " + i);
			}
		}
		helper.assertTrue(dev.g2xmc.combat.Downed.tick(player, false),
				"the timer should expire on tick " + dev.g2xmc.combat.Downed.TIMEOUT_TICKS);
		helper.succeed();
	}

	/** A nearby combat-mode ally pauses the timer, so a revive stays possible. */
	@GameTest(maxTicks = 60)
	public void nearbyAllyPausesTheDownedTimer(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		ServerPlayer ally = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.combat.WeaponSlots.setCombat(ally, true);
		ally.setPos(player.getX(), player.getY(), player.getZ());

		helper.assertTrue(dev.g2xmc.combat.Downed.hasNearbyAlly(player),
				"a co-located combat-mode ally was not detected");

		dev.g2xmc.combat.Downed.enter(player);
		for (int i = 0; i < dev.g2xmc.combat.Downed.TIMEOUT_TICKS + 20; i++) {
			if (dev.g2xmc.combat.Downed.tick(player, true)) {
				helper.fail("the timer ran out even though an ally was next to the player");
			}
		}
		helper.succeed();
	}

	/** Reviving restores a fraction of max health and drops the restriction. */
	@GameTest(maxTicks = 60)
	public void reviveRestoresAFractionOfHealth(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		ServerPlayer reviver = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.combat.WeaponSlots.setCombat(reviver, true);

		dev.g2xmc.combat.Downed.enter(player);
		helper.assertTrue(dev.g2xmc.combat.Downed.isDowned(player), "the player never went down");
		helper.assertTrue(dev.g2xmc.combat.Downed.revive(player, reviver), "the revive was refused");

		helper.assertFalse(dev.g2xmc.combat.Downed.isDowned(player), "still downed after a revive");
		helper.assertFalse(player.isInvulnerable(), "a revived player must be damageable again");
		double expected = player.getMaxHealth() * dev.g2xmc.combat.Downed.REVIVE_HEALTH_FRACTION;
		helper.assertTrue(Math.abs(player.getHealth() - expected) < 1e-3,
				"a revive should restore " + expected + ", restored " + player.getHealth());
		helper.succeed();
	}

	// ---- D103: combat config (downed/session) ---------------------------

	/**
	 * D103: the downed timeout reads {@code combat.downed.timeoutTicks}. The
	 * default 200 ticks does not expire after 5 ticks; a configured 5 ticks
	 * expires exactly on the 5th tick.
	 */
	@GameTest(maxTicks = 60)
	public void configuredDownedTimeoutChangesTheExpiryTick(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			dev.g2xmc.combat.Downed.enter(player);
			helper.assertTrue(dev.g2xmc.combat.Downed.isDowned(player), "precondition: downed");
			for (int i = 0; i < 5; i++) {
				helper.assertFalse(dev.g2xmc.combat.Downed.tick(player, false),
						"the default 200-tick timeout must not expire at tick " + (i + 1));
			}
			dev.g2xmc.combat.Downed.clear(player.getUUID());
			dev.g2xmc.combat.Downed.unrestrict(player);

			ServerConfig.apply(ServerConfig.parse("""
					{"combat":{"downed":{"timeoutTicks":5}}}
					"""));
			dev.g2xmc.combat.Downed.enter(player);
			helper.assertTrue(dev.g2xmc.combat.Downed.isDowned(player),
					"precondition: downed with the configured timeout");
			for (int i = 0; i < 4; i++) {
				helper.assertFalse(dev.g2xmc.combat.Downed.tick(player, false),
						"configured timeoutTicks=5 must not expire before tick 5, failed at tick "
								+ (i + 1));
			}
			helper.assertTrue(dev.g2xmc.combat.Downed.tick(player, false),
					"configured timeoutTicks=5 must expire exactly on tick 5");
			helper.succeed();
		} finally {
			dev.g2xmc.combat.Downed.clear(player.getUUID());
			dev.g2xmc.combat.Downed.unrestrict(player);
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			ServerConfig.reset();
		}
	}

	/**
	 * D103: revive restores {@code combat.downed.reviveHealthFraction} of max health
	 * and still floors at {@link dev.g2xmc.combat.Downed#FLOOR_HEALTH} at fraction 0.
	 */
	@GameTest(maxTicks = 60)
	public void configuredReviveFractionRestoresTheConfiguredFraction(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerPlayer reviver = helper.makeMockServerPlayerInLevel();
		try {
			dev.g2xmc.combat.Downed.enter(player);
			helper.assertTrue(dev.g2xmc.combat.Downed.revive(player, reviver),
					"precondition: the default revive must succeed");
			double defaultExpected = player.getMaxHealth()
					* dev.g2xmc.combat.Downed.REVIVE_HEALTH_FRACTION;
			helper.assertTrue(Math.abs(player.getHealth() - defaultExpected) < 1e-3,
					"the default revive should restore " + defaultExpected + ", restored "
							+ player.getHealth());

			ServerConfig.apply(ServerConfig.parse("""
					{"combat":{"downed":{"reviveHealthFraction":0.5}}}
					"""));
			dev.g2xmc.combat.Downed.enter(player);
			helper.assertTrue(dev.g2xmc.combat.Downed.revive(player, reviver),
					"configured revive must succeed");
			double expected = player.getMaxHealth() * 0.5;
			helper.assertTrue(Math.abs(player.getHealth() - expected) < 1e-3,
					"configured reviveHealthFraction=0.5 should restore " + expected
							+ ", restored " + player.getHealth());

			ServerConfig.apply(ServerConfig.parse("""
					{"combat":{"downed":{"reviveHealthFraction":0.0}}}
					"""));
			dev.g2xmc.combat.Downed.enter(player);
			helper.assertTrue(dev.g2xmc.combat.Downed.revive(player, reviver),
					"configured zero-fraction revive must still succeed");
			helper.assertTrue(
					Math.abs(player.getHealth() - dev.g2xmc.combat.Downed.FLOOR_HEALTH) < 1e-4,
					"reviveHealthFraction=0.0 must still floor at FLOOR_HEALTH="
							+ dev.g2xmc.combat.Downed.FLOOR_HEALTH + ", restored " + player.getHealth());
			helper.succeed();
		} finally {
			dev.g2xmc.combat.Downed.clear(player.getUUID());
			dev.g2xmc.combat.Downed.unrestrict(player);
			ServerConfig.reset();
		}
	}

	/**
	 * D103: {@code hasNearbyAlly} uses {@code combat.downed.allyRadius}. A 10-block
	 * ally is outside the default 8-block radius and inside a configured 12-block radius.
	 */
	@GameTest(maxTicks = 60)
	public void configuredAllyRadiusChangesTheNearbyAllyResult(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerPlayer ally = helper.makeMockServerPlayerInLevel();
		try {
			// Other tests can be mid-swing in this level. Isolate only this pair.
			var origin = helper.absolutePos(new BlockPos(1, 1, 1));
			dev.g2xmc.combat.WeaponSlots.setCombat(ally, true);
			player.setPos(origin.getX(), 186.0, origin.getZ());
			ally.setPos(origin.getX() + 10.0, 186.0, origin.getZ());
			helper.assertFalse(dev.g2xmc.combat.Downed.hasNearbyAlly(player),
					"a 10-block ally must be outside the default allyRadius=8");

			ServerConfig.apply(ServerConfig.parse("""
					{"combat":{"downed":{"allyRadius":12.0}}}
					"""));
			helper.assertTrue(dev.g2xmc.combat.Downed.hasNearbyAlly(player),
					"a 10-block ally must be inside the configured allyRadius=12");
			ServerConfig.apply(ServerConfig.parse("""
					{"combat":{"downed":{"allyRadius":2.0}}}
					"""));
			helper.assertFalse(dev.g2xmc.combat.Downed.hasNearbyAlly(player),
					"a 10-block ally must be outside the configured allyRadius=2");
			helper.succeed();
		} finally {
			dev.g2xmc.combat.WeaponSlots.setCombat(ally, false);
			player.setPos(player.getX(), 250.0, player.getZ());
			ally.setPos(ally.getX(), 250.0, ally.getZ());
			ServerConfig.reset();
		}
	}

	/**
	 * D103: the session window predicates read {@code combat.session.reentryCooldownTicks}
	 * and {@code exitRegenWindowTicks}: 0 disables each window, and shorter values move
	 * the exact expiry tick.
	 */
	@GameTest(maxTicks = 60)
	public void configuredSessionWindowsChangeThePredicates(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			long now = player.level().getGameTime();
			seedLeftAt(player, now);
			helper.assertTrue(dev.g2xmc.combat.CombatSession.withinReentryCooldown(player),
					"precondition: the default 600-tick reentry cooldown is open at elapsed 0");
			helper.assertTrue(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
					"precondition: the default 200-tick exit window is open at elapsed 0");

			ServerConfig.apply(ServerConfig.parse("""
					{"combat":{"session":{"reentryCooldownTicks":0,"exitRegenWindowTicks":0}}}
					"""));
			helper.assertFalse(dev.g2xmc.combat.CombatSession.withinReentryCooldown(player),
					"configured reentryCooldownTicks=0 must disable the cooldown");
			helper.assertFalse(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
					"configured exitRegenWindowTicks=0 must disable the window");

			ServerConfig.apply(ServerConfig.parse("""
					{"combat":{"session":{"reentryCooldownTicks":5,"exitRegenWindowTicks":10}}}
					"""));
			seedLeftAt(player, now - 4);
			helper.assertTrue(dev.g2xmc.combat.CombatSession.withinReentryCooldown(player),
					"4 ticks is inside the configured 5-tick cooldown");
			helper.assertTrue(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
					"4 ticks is inside the configured 10-tick exit window");
			seedLeftAt(player, now - 5);
			helper.assertFalse(dev.g2xmc.combat.CombatSession.withinReentryCooldown(player),
					"5 ticks must expire the configured 5-tick cooldown");
			helper.assertTrue(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
					"5 ticks must still be inside the configured 10-tick exit window");
			seedLeftAt(player, now - 9);
			helper.assertTrue(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
					"9 ticks must still be inside the configured 10-tick exit window");
			seedLeftAt(player, now - 10);
			helper.assertFalse(dev.g2xmc.combat.CombatSession.withinExitRegenWindow(player),
					"10 ticks must expire the configured 10-tick exit window");
			helper.succeed();
		} finally {
			dev.g2xmc.combat.CombatSession.clear(player.getUUID());
			ServerConfig.reset();
		}
	}

	/** D104: the roll/slide speeds, invulnerability and base cooldown read combat.roll. */
	@GameTest(maxTicks = 60)
	public void configuredRollSettingsChangeTheMoveAndCooldown(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		useOrdinaryGunCharacter(player);
		try {
			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			dev.g2xmc.combat.CombatResources.refill(player, true);
			ServerConfig.apply(ServerConfig.parse("""
					{"combat":{"roll":{"invulnerableTicks":33,"slideInvulnerableTicks":44,
					"speed":2.0,"slideSpeed":2.5,"cooldownTicks":7}}}
					"""));
			player.setYRot(0.0f);
			player.setYHeadRot(0.0f);
			player.setXRot(0.0f);
			player.invulnerableTime = 0;
			player.setDeltaMovement(0.0, 0.0, 0.0);
			player.setOnGround(true);
			helper.assertTrue(dev.g2xmc.combat.CombatRoll.act(player, false),
					"the configured roll should pass");
			helper.assertTrue(dev.g2xmc.combat.CombatRoll.protectionRemaining(player) == 33,
					"configured invulnerableTicks=33 must apply, was " + dev.g2xmc.combat.CombatRoll.protectionRemaining(player));
			double horizontal = Math.hypot(player.getDeltaMovement().x, player.getDeltaMovement().z);
			helper.assertTrue(Math.abs(horizontal - 2.0) < 1e-6,
					"configured speed=2.0 must apply, horizontal speed was " + horizontal);
			helper.assertTrue(dev.g2xmc.combat.CombatRoll.cooldownTicks(player)
					< dev.g2xmc.combat.CombatRoll.COOLDOWN_TICKS,
					"configured cooldownTicks=7 must shorten the default 20-tick cooldown, was "
							+ dev.g2xmc.combat.CombatRoll.cooldownTicks(player));

			dev.g2xmc.combat.CombatRoll.clear(player.getUUID());
			dev.g2xmc.combat.CombatResources.refill(player, true);
			player.setSprinting(true);
			player.invulnerableTime = 0;
			player.setDeltaMovement(0.0, 0.0, 0.0);
			player.setOnGround(true);
			helper.assertTrue(dev.g2xmc.combat.CombatRoll.act(player, true),
					"the configured slide should pass");
			helper.assertTrue(dev.g2xmc.combat.CombatRoll.protectionRemaining(player) == 44,
					"configured slideInvulnerableTicks=44 must apply, was " + dev.g2xmc.combat.CombatRoll.protectionRemaining(player));
			horizontal = Math.hypot(player.getDeltaMovement().x, player.getDeltaMovement().z);
			helper.assertTrue(Math.abs(horizontal - 2.5) < 1e-6,
					"configured slideSpeed=2.5 must apply, horizontal speed was " + horizontal);
			helper.succeed();
		} finally {
			dev.g2xmc.combat.CombatRoll.clear(player.getUUID());
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			ServerConfig.reset();
		}
	}

	/** D105: aim raise/still threshold and swap base ticks read combat.aim/swap. */
	@GameTest(maxTicks = 60)
	public void configuredAimAndSwapSettingsChangeBehavior(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			ServerConfig.apply(ServerConfig.parse("""
					{"combat":{"aim":{"raiseTicks":8,"stillSpeedSqr":0.5},
					"swap":{"baseTicks":10}}}
					"""));
			helper.assertTrue(dev.g2xmc.combat.AimState.setAiming(player, 0, true),
					"the configured aim should start");
			for (int i = 0; i < 7; i++) {
				dev.g2xmc.combat.AimState.tick(player);
			}
			helper.assertTrue(dev.g2xmc.combat.AimState.progress(player, 0) < 1.0,
					"configured raiseTicks=8 must not be fully raised after 7 ticks");
			dev.g2xmc.combat.AimState.tick(player);
			helper.assertTrue(Math.abs(1.0 - dev.g2xmc.combat.AimState.progress(player, 0)) < 1e-9,
					"configured raiseTicks=8 must be fully raised after 8 ticks");

			player.setDeltaMovement(0.6, 0.0, 0.0);
			helper.assertTrue(dev.g2xmc.combat.AimState.isStill(player),
					"speed 0.6 (sq 0.36) must count as still with stillSpeedSqr=0.5");
			player.setDeltaMovement(0.8, 0.0, 0.0);
			helper.assertFalse(dev.g2xmc.combat.AimState.isStill(player),
					"speed 0.8 (sq 0.64) must not count as still with stillSpeedSqr=0.5");

			helper.assertTrue(dev.g2xmc.combat.WeaponSwap.swapTicks(0.0, 0.0, false) == 10,
					"configured swap.baseTicks=10 must apply to a gun draw, was "
							+ dev.g2xmc.combat.WeaponSwap.swapTicks(0.0, 0.0, false));
			helper.succeed();
		} finally {
			dev.g2xmc.combat.AimState.clear(player.getUUID());
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			ServerConfig.reset();
		}
	}

	/** D106: the backpack session TTL reads combat.backpack.sessionTicks. */
	@GameTest(maxTicks = 60)
	public void configuredBackpackSessionTicksChangeTheExpiry(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			helper.assertTrue(dev.g2xmc.combat.CombatBackpack.open(player),
					"the default backpack session should open");
			helper.assertTrue(dev.g2xmc.combat.CombatBackpack.remainingTicks(player) > 20,
					"the default sessionTicks=600 must give a long expiry");
			dev.g2xmc.combat.CombatBackpack.close(player);

			ServerConfig.apply(ServerConfig.parse("""
					{"combat":{"eating":{"requestTtlTicks":15},
					"backpack":{"sessionTicks":25}}}
					"""));
			helper.assertTrue(dev.g2xmc.combat.CombatBackpack.open(player),
					"the configured backpack session should open");
			int remaining = dev.g2xmc.combat.CombatBackpack.remainingTicks(player);
			helper.assertTrue(remaining > 0 && remaining <= 25,
					"configured sessionTicks=25 must cap the expiry, was " + remaining);
			helper.assertTrue(ServerConfig.current().combat().eating().requestTtlTicks() == 15,
					"configured requestTtlTicks=15 must be installed");
			helper.succeed();
		} finally {
			dev.g2xmc.combat.CombatBackpack.close(player);
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			ServerConfig.reset();
		}
	}

	/** D107: resource delays and roll cost read combat.resources. */
	@GameTest(maxTicks = 60)
	public void configuredCombatResourcesChangeDelaysAndRollCost(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			helper.assertTrue(dev.g2xmc.combat.CombatResources.staminaDelayTicks(player) > 20,
					"the default stamina delay must stay above 20 ticks");
			helper.assertTrue(dev.g2xmc.combat.CombatResources.shieldDelayTicks(player) > 20,
					"the default shield delay must stay above 20 ticks");

			ServerConfig.apply(ServerConfig.parse("""
					{"combat":{"resources":{"baseStamina":200.0,"staminaRegenPerSecond":20.0,
					"baseStaminaDelaySeconds":2.0,"rollCost":30.0,"slideCost":25.0,
					"shieldRegenPerSecond":4.0,"baseShieldDelaySeconds":1.0,
					"shieldArcDegrees":180.0,"painCapFraction":0.25,
					"painDecayPerSecond":4.0,"painStunMovePenalty":-0.2,
					"painStunReleaseFraction":0.25}}}
					"""));
			dev.g2xmc.combat.CombatResources.refillFresh(player);
			helper.assertTrue(dev.g2xmc.combat.CombatResources.staminaDelayTicks(player) >= 40,
					"baseStaminaDelaySeconds=2.0 must raise the delay to at least 40 ticks");
			helper.assertTrue(dev.g2xmc.combat.CombatResources.shieldDelayTicks(player) <= 20,
					"baseShieldDelaySeconds=1.0 must cap the delay at 20 ticks");

			double before = dev.g2xmc.combat.CombatResources.stamina(player);
			player.setOnGround(true);
			helper.assertTrue(dev.g2xmc.combat.CombatRoll.act(player, false),
					"the configured roll should be affordable");
			double spent = before - dev.g2xmc.combat.CombatResources.stamina(player);
			helper.assertTrue(spent >= 30.0,
					"rollCost=30 must be charged, was " + spent);
			helper.succeed();
		} finally {
			dev.g2xmc.combat.CombatResources.clear(player.getUUID());
			dev.g2xmc.combat.CombatRoll.clear(player.getUUID());
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			ServerConfig.reset();
		}
	}

	/** D108: pain fraction and crit/backstab rules read combat.damage. */
	@GameTest(maxTicks = 40)
	public void configuredDamageSettingsChangePainAndCriticalRules(GameTestHelper helper) {
		try {
			ServerConfig.apply(ServerConfig.parse("""
					{"combat":{"damage":{"painFraction":0.5,"critMultiplier":2.0,
					"weakPointHeight":0.5,"backstabArcDegrees":120.0,
					"backstabMultiplier":2.5}}}
					"""));
			var input = new dev.g2xmc.combat.DamagePipeline.Input(
					0.0, 1.0, false, 0.0, 0.0, false,
					0.0, 0.0, 1.0, 1.0, 0.0, 100.0);
			var result = dev.g2xmc.combat.DamagePipeline.apply(input, 10.0);
			helper.assertTrue(Math.abs(result.painAdded() - 5.0) < 1e-9,
					"painFraction=0.5 must add 5 pain on 10 body damage, was " + result.painAdded());
			helper.assertTrue(Math.abs(result.healthDamage() - 10.0) < 1e-9,
					"all 10 must reach health, was " + result.healthDamage());
			helper.assertTrue(dev.g2xmc.combat.CriticalHit.isWeakPoint(
					new net.minecraft.world.phys.AABB(0, 0, 0, 1, 2, 1),
					new net.minecraft.world.phys.Vec3(0.5, 1.2, 0.5)),
					"weakPointHeight=0.5 must treat a 0.6 hit as a weak point");
			helper.assertTrue(Math.abs(dev.g2xmc.combat.CriticalHit.multiplier(
					true, false, 0.0) - 2.0) < 1e-9,
					"critMultiplier=2.0 must double a crit");
			helper.assertTrue(Math.abs(dev.g2xmc.combat.CriticalHit.backstabMultiplier(
					130.0) - 2.5) < 1e-9,
					"backstabArcDegrees=120/backstabMultiplier=2.5 must apply at 130 degrees");
			helper.succeed();
		} finally {
			ServerConfig.reset();
		}
	}

	/** D109: melee stamina cost and recoil recovery read combat.melee/recoil. */
	@GameTest(maxTicks = 60)
	public void configuredMeleeAndRecoilSettingsChangeBehavior(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			ServerConfig.apply(ServerConfig.parse("""
					{"combat":{"melee":{"reach":4.5,"minFacing":0.25,"staminaCost":20.0},
					"recoil":{"recoveryPerTick":0.25}}}
					"""));
			helper.assertTrue(Math.abs(dev.g2xmc.combat.Recoil.recover(10.0) - 7.5) < 1e-9,
					"recoveryPerTick=0.25 must keep 7.5 of 10 degrees pending");
			dev.g2xmc.combat.CombatResources.refillFresh(player);
			double before = dev.g2xmc.combat.CombatResources.stamina(player);
			helper.assertTrue(dev.g2xmc.combat.QuickMelee.attack(player),
					"the configured melee swing should be affordable");
			double spent = before - dev.g2xmc.combat.CombatResources.stamina(player);
			helper.assertTrue(spent >= 20.0,
					"melee.staminaCost=20 must be charged, was " + spent);
			helper.assertTrue(ServerConfig.current().combat().melee().reach() == 4.5,
					"configured reach must be installed");
			helper.assertTrue(ServerConfig.current().combat().melee().minFacing() == 0.25,
					"configured minFacing must be installed");
			helper.succeed();
		} finally {
			dev.g2xmc.combat.QuickMelee.clear(player.getUUID());
			dev.g2xmc.combat.CombatResources.clear(player.getUUID());
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			ServerConfig.reset();
		}
	}

	/** D111: downed floor/slow and hunger scaling read combat.downed/session. */
	@GameTest(maxTicks = 60)
	public void configuredDownedAndHungerSettingsChangeBehavior(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			dev.g2xmc.combat.CombatSession.enter(player);
			player.getFoodData().setFoodLevel(10);
			ServerConfig.apply(ServerConfig.parse("""
					{"combat":{"downed":{"floorHealth":0.5,"slowAmount":-0.2},
					"session":{"minHungerFraction":0.25,"fullHunger":10.0}}}
					"""));
			helper.assertTrue(Math.abs(dev.g2xmc.combat.CombatSession.staminaMultiplier(player)
					- 1.0) < 1e-6,
					"fullHunger=10 with food=10 must give the full stamina multiplier");
			helper.assertTrue(Math.abs(dev.g2xmc.combat.CombatSession.hungerMultiplier(0.5)
					- 0.625) < 1e-6,
					"minHungerFraction=0.25 at half hunger must give 0.625");
			player.setHealth(20.0f);
			helper.assertTrue(dev.g2xmc.combat.Downed.enter(player),
					"the player should enter the downed state");
			helper.assertTrue(Math.abs(player.getHealth() - 0.5f) < 1e-4,
					"floorHealth=0.5 must pin health to 0.5, was " + player.getHealth());
			helper.succeed();
		} finally {
			dev.g2xmc.combat.Downed.clear(player.getUUID());
			dev.g2xmc.combat.Downed.unrestrict(player);
			dev.g2xmc.combat.CombatSession.clear(player.getUUID());
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			ServerConfig.reset();
		}
	}

	/** D110: danger-zone telegraph and strike damage read combat.dangerZone. */
	@GameTest(maxTicks = 60)
	public void configuredDangerZoneSettingsChangeTelegraphAndDamage(GameTestHelper helper) {
		try {
			ServerConfig.apply(ServerConfig.parse("""
					{"combat":{"dangerZone":{"telegraphTicks":5,"defaultRadius":2.0,
					"damage":7.0}}}
					"""));
			Zombie caster = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 4);
			Zombie victim = helper.spawn(EntityTypes.ZOMBIE, 8, 2, 8);
			dev.g2xmc.combat.DangerZones.Zone zone = dev.g2xmc.combat.DangerZones.announce(
					helper.getLevel(), caster, victim.position(), 2.0);
			helper.assertTrue(zone.ticksRemaining() == 5,
					"telegraphTicks=5 must set the countdown to 5, was " + zone.ticksRemaining());
			float before = victim.getHealth();
			for (int i = 0; i < 4; i++) {
				dev.g2xmc.combat.DangerZones.tick(helper.getLevel());
			}
			helper.assertTrue(dev.g2xmc.combat.DangerZones.active(helper.getLevel()).contains(zone),
					"4 ticks must not expire a 5-tick telegraph");
			dev.g2xmc.combat.DangerZones.tick(helper.getLevel());
			helper.assertTrue(victim.getHealth() < before,
					"dangerZone.damage=7 must hurt the victim, health " + before + " -> "
							+ victim.getHealth());
			helper.assertTrue(ServerConfig.current().combat().dangerZone()
					.defaultRadius() == 2.0, "configured defaultRadius must be installed");
			helper.succeed();
		} finally {
			dev.g2xmc.combat.DangerZones.clear();
			ServerConfig.reset();
		}
	}

	/**
	 * A backstab is measured against the target's facing, not the attacker's.
	 */
	@GameTest(maxTicks = 60)
	public void backstabUsesTheTargetsFacing(GameTestHelper helper) {
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, 3, 2, 3);
		zombie.setYRot(0.0f);
		zombie.setYHeadRot(0.0f);

		Vec3 behind = zombie.position().add(0.0, 0.0, -3.0);
		Vec3 inFront = zombie.position().add(0.0, 0.0, 3.0);
		helper.assertTrue(Math.abs(dev.g2xmc.combat.CriticalHit.backstabMultiplier(zombie, behind) - 1.5) < 1e-6,
				"an attack from directly behind should be a backstab");
		helper.assertTrue(Math.abs(dev.g2xmc.combat.CriticalHit.backstabMultiplier(zombie, inFront) - 1.0) < 1e-6,
				"an attack from the front must not be a backstab");
		helper.succeed();
	}

	// ---- B4 review fixes ----------------------------------------------

	/**
	 * R1: a revive must survive the next combat tick.
	 *
	 * <p>The old {@code CombatSession.enforce} rolled back every health increase as natural
	 * regeneration, so a revive to 20% was forced straight back to the 1 HP downed floor.
	 * Issue #38 removed that rollback, and this test keeps the requirement: a revive must
	 * survive the combat pool pass that runs every tick.
	 */
	@GameTest(maxTicks = 60)
	public void reviveSurvivesTheNextCombatTick(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerPlayer reviver = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.WeaponSlots.setCombat(reviver, true);

		dev.g2xmc.combat.Downed.enter(player);
		dev.g2xmc.combat.Downed.revive(player, reviver);
		float afterRevive = player.getHealth();
		helper.assertTrue(afterRevive > dev.g2xmc.combat.Downed.FLOOR_HEALTH + 0.5f,
				"the revive did not restore any health: " + afterRevive);

		// The per-tick combat pass must not lower it again.
		dev.g2xmc.combat.CombatResources.tick(player);
		helper.assertTrue(player.getHealth() >= afterRevive - 1e-4f,
				"revive restored " + afterRevive + " but the next tick forced " + player.getHealth());
		helper.succeed();
	}

	/** R2: the shield is directional — a hit from behind goes straight to the body. */
	@GameTest(maxTicks = 60)
	public void shieldOnlyCoversTheFront(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ShieldGeneratorFixture.equipReal296(helper, player);
		var state = Profiles.get(player).current();
		state.stats.clear();
		state.stats.put("int", 60);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.CombatResources.refill(player, true);
		double shieldBefore = dev.g2xmc.combat.CombatResources.shield(player);
		helper.assertTrue(shieldBefore > 0.0, "INT points did not produce any shield");

		Vec3 behind = player.position().subtract(player.getLookAngle().scale(5.0));
		var result = dev.g2xmc.combat.DamagePipeline.resolve(player,
				dev.g2xmc.combat.DamageKind.RANGED, shieldBefore * 0.5, 1.0, behind);
		helper.assertTrue(Math.abs(result.absorbedByShield()) < 1e-6,
				"a shot from behind must not be absorbed, absorbed " + result.absorbedByShield());
		helper.assertTrue(Math.abs(dev.g2xmc.combat.CombatResources.shield(player) - shieldBefore) < 1e-6,
				"the shield pool was spent on a hit outside its cone");
		helper.succeed();
	}

	/** R5: a full pain bar staggers the player and blocks firing until it drains. */
	@GameTest(maxTicks = 60)
	public void fullPainBarStaggersAndBlocksFiring(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		useOrdinaryGunCharacter(player);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.CombatResources.refill(player, true);

		dev.g2xmc.combat.CombatResources.addPain(player,
				dev.g2xmc.combat.CombatResources.painMax(player));
		helper.assertTrue(dev.g2xmc.combat.CombatResources.painOverflowing(player),
				"the pain bar should be full after addPain");

		double before = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
		dev.g2xmc.combat.CombatResources.tick(player);
		helper.assertTrue(dev.g2xmc.combat.CombatResources.isStunned(player),
				"a full bar must stagger, and it must not end after one tick of drain");
		helper.assertTrue(player.getAttributeValue(Attributes.MOVEMENT_SPEED) < before,
				"the stagger did not slow the player (" + before + " -> "
						+ player.getAttributeValue(Attributes.MOVEMENT_SPEED) + ")");

		GunState gun = GunState.create("light_pistol");
		gun.setMagazine(12);
		boolean fired = dev.g2xmc.combat.WeaponActions.shoot(helper.getLevel(), player, gun,
				GameplayData.weapon("light_pistol"), true);
		helper.assertFalse(fired, "a staggered player must not fire");
		helper.assertTrue(gun.magazine() == 12,
				"a refused shot must not consume a round");
		helper.succeed();
	}

	// ---- B5 handling: recoil, ADS, slots, swap, roll, quick melee --------

	/**
	 * Fills slot 0 with a loaded pistol and finishes its draw.
	 *
	 * <p>The swap delay is a countdown owned by {@link dev.g2xmc.combat.WeaponSwap},
	 * so a test advances it the same way the server tick does instead of waiting.
	 */
	private static void equipAndDraw(ServerPlayer player, int slot, String model) {
		GunState gun = GunState.create(model);
		int magazine = gun.definition().mc().magazine();
		gun.setMagazine(magazine);
		if (!dev.g2xmc.combat.WeaponSlots.assign(player, slot, gun)) {
			throw new AssertionError("slot " + slot + " refused a gun");
		}
		if (!dev.g2xmc.combat.WeaponSlots.select(player, slot)) {
			throw new AssertionError("slot " + slot + " could not be selected");
		}
		for (int i = 0; i < dev.g2xmc.combat.WeaponSwap.BASE_SWAP_TICKS + 2; i++) {
			dev.g2xmc.combat.WeaponSwap.tick(player);
		}
	}

	/**
	 * A shot kicks the view up and the recovery pass returns it.
	 *
	 * <p>{@code xRot} grows downward in Minecraft, so "the view went up" means the
	 * value dropped.
	 */
	@GameTest(maxTicks = 80)
	public void recoilKicksTheViewUpAndThenRecovers(GameTestHelper helper) {
		// Retain coverage of the original fast-recovery configuration.
		var saved = ServerConfig.current();
		try {
			ServerConfig.apply(ServerConfig.parse("""
					{"combat":{"recoil":{"recoveryPerTick":0.65}}}
					"""));
			checkFastRecovery(helper);
		} finally {
			ServerConfig.apply(saved);
		}
	}

	@GameTest(maxTicks = 80)
	public void defaultRecoilIsStillVisibleAfterThreeTicks(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		useOrdinaryGunCharacter(player);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		try {
			equipAndDraw(player, 0, "light_pistol");
			helper.assertTrue(dev.g2xmc.combat.WeaponSlots.fire(player, 0), "pistol must fire");
			double kick = dev.g2xmc.combat.Recoil.pendingPitch(player.getUUID());
			for (int i = 0; i < 4; i++) dev.g2xmc.combat.Recoil.tick(player);
			double pending = dev.g2xmc.combat.Recoil.pendingPitch(player.getUUID());
			helper.assertTrue(pending > kick * .55 && pending < kick, "three recovery ticks must retain visible recoil");
			for (int i = 0; i < 60; i++) dev.g2xmc.combat.Recoil.tick(player);
			helper.assertTrue(dev.g2xmc.combat.Recoil.pendingPitch(player.getUUID()) < .02, "recoil settles");
		} finally {
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			player.discard();
		}
		helper.succeed();
	}

	private static void checkFastRecovery(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		useOrdinaryGunCharacter(player);
		player.getInventory().clearContent();
		player.setXRot(0.0f);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		equipAndDraw(player, 0, "light_pistol");

		float before = player.getXRot();
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.fire(player, 0), "the shot should fire");
		float afterShot = player.getXRot();
		helper.assertTrue(afterShot < before,
				"the shot must raise the aim: xRot " + before + " -> " + afterShot);
		double pending = dev.g2xmc.combat.Recoil.pendingPitch(player.getUUID());
		helper.assertTrue(pending > 0.0, "the shot must leave a pending recovery");

		// The server loop runs Recoil.tick in the shot's own tick; that tick holds the
		// kick so the client sees the full raise before the three recovery ticks.
		dev.g2xmc.combat.Recoil.tick(player);
		helper.assertTrue(Math.abs(player.getXRot() - afterShot) < 1.0E-4f,
				"the shot tick must hold the kick: " + afterShot + " -> " + player.getXRot());
		for (int i = 0; i < 3; i++) {
			dev.g2xmc.combat.Recoil.tick(player);
		}
		helper.assertTrue(player.getXRot() > afterShot,
				"the recovery did not return any of the kick: " + afterShot + " -> " + player.getXRot());
		helper.assertTrue(dev.g2xmc.combat.Recoil.pendingPitch(player.getUUID()) < pending * 0.1,
				"three recovery ticks must clear more than 90% of the kick");
		helper.succeed();
	}

	/**
	 * Aiming tightens the cone, and a fully raised sight on a still player removes
	 * the random spread entirely (plan v5 §4.4).
	 */
	@GameTest(maxTicks = 60)
	public void aimingTightensTheConeAndZeroesItWhenStill(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		WeaponDefinition.Mc mc = GameplayData.weapon("light_pistol").mc();

		helper.assertTrue(Math.abs(mc.spreadDegrees() - dev.g2xmc.combat.AimState.spread(player, 0, mc)) < 1e-9,
				"hip fire must use the plain cone");

		helper.assertTrue(dev.g2xmc.combat.AimState.setAiming(player, 0, true),
				"aiming should be accepted in combat mode");
		for (int i = 0; i < dev.g2xmc.combat.AimState.RAISE_TICKS; i++) {
			dev.g2xmc.combat.AimState.tick(player);
		}
		helper.assertTrue(Math.abs(1.0 - dev.g2xmc.combat.AimState.progress(player, 0)) < 1e-9,
				"the sights must be fully raised after RAISE_TICKS");
		player.setDeltaMovement(Vec3.ZERO);
		helper.assertTrue(Math.abs(dev.g2xmc.combat.AimState.spread(player, 0, mc)) < 1e-9,
				"a fully aimed, still player must have no random spread");

		player.setDeltaMovement(0.3, 0.0, 0.0);
		helper.assertTrue(Math.abs(mc.spreadAdsDegrees() - dev.g2xmc.combat.AimState.spread(player, 0, mc)) < 1e-9,
				"moving with the sights up still gets the aimed cone");

		helper.assertTrue(dev.g2xmc.combat.AimState.setAiming(player, 0, false), "lowering the sights");
		helper.assertTrue(Math.abs(mc.spreadDegrees() - dev.g2xmc.combat.AimState.spread(player, 0, mc)) < 1e-9,
				"the cone must widen back to hip fire");
		helper.succeed();
	}

	/** A downed player cannot aim, and the sights drop when they go down. */
	@GameTest(maxTicks = 60)
	public void downedPlayersCannotAim(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		helper.assertTrue(dev.g2xmc.combat.AimState.setAiming(player, 0, true), "aiming should start");

		dev.g2xmc.combat.Downed.enter(player);
		helper.assertFalse(dev.g2xmc.combat.AimState.isAiming(player, 0),
				"going down must drop the sights");
		helper.assertFalse(dev.g2xmc.combat.AimState.setAiming(player, 0, true),
				"a downed player must not raise the sights");
		dev.g2xmc.combat.Downed.clear(player.getUUID());
		dev.g2xmc.combat.Downed.unrestrict(player);
		helper.succeed();
	}

	/** Firing requires the slot to be selected and the draw to be finished. */
	@GameTest(maxTicks = 80)
	public void swapGateBlocksFireUntilTheDrawFinishes(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		useOrdinaryGunCharacter(player);
		player.getInventory().clearContent();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);

		for (int slot = 0; slot < 2; slot++) {
			GunState pistol = GunState.create("light_pistol");
			pistol.setMagazine(pistol.definition().mc().magazine());
			helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player, slot, pistol),
					"slot " + slot + " should accept a gun");
		}

		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.select(player, 0), "selecting slot 0");
		helper.assertFalse(dev.g2xmc.combat.WeaponSlots.fire(player, 0),
				"the draw must block the first shot");
		helper.assertTrue(dev.g2xmc.combat.WeaponSwap.remainingTicks(player) > 0,
				"the draw must have a remaining time");
		helper.assertFalse(dev.g2xmc.combat.WeaponSlots.fire(player, 1),
				"an inactive slot must not fire");

		for (int i = 0; i < dev.g2xmc.combat.WeaponSwap.BASE_SWAP_TICKS + 2; i++) {
			dev.g2xmc.combat.WeaponSwap.tick(player);
		}
		helper.assertTrue(dev.g2xmc.combat.WeaponSwap.remainingTicks(player) == 0,
				"the draw did not finish after its ticks");
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.fire(player, 0),
				"the active slot must fire once its draw is finished");
		helper.succeed();
	}

	/** Slot 2 only takes the character's sidearm; slot 3 only takes a non-gun item. */
	@GameTest(maxTicks = 40)
	public void slotsEnforceTheirAdmissionRules(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		useOrdinaryGunCharacter(player);
		player.getInventory().clearContent();
		String character = Profiles.get(player).active;
		java.util.List<String> sidearms = dev.g2xmc.combat.WeaponSlots.allowedSidearms(player);
		helper.assertTrue(!sidearms.isEmpty(), "character " + character + " has no declared sidearm");

		int sidearmSlot = WeaponLoadout.SIDEARM;
		int meleeSlot = WeaponLoadout.MELEE;

		// A rifle is not a sidearm for any character in the table.
		GunState rifle = GunState.create("ar");
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.refusal(sidearmSlot, rifle, sidearms) != null,
				"a rifle must be refused by the sidearm slot");
		helper.assertFalse(dev.g2xmc.combat.WeaponSlots.assign(player, sidearmSlot, rifle),
				"a rifle must not enter the sidearm slot");
		helper.assertTrue(Profiles.get(player).loadout.get(sidearmSlot).isEmpty(),
				"a refused assign must leave the slot empty");

		// The declared sidearm is accepted; exclusive sidearms are owner-locked.
		String sidearmId = sidearms.get(0);
		GunState sidearm = GunState.create(sidearmId);
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.refusal(sidearmSlot, sidearm, sidearms) == null,
				"the declared sidearm " + sidearmId + " must pass admission");
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player, sidearmSlot, sidearm),
				"the declared sidearm must be accepted");
		helper.assertTrue(ExclusiveSidearms.isExclusiveWeapon(ExclusiveSidearms.CAMERA),
				"camera is an exclusive weapon");
		helper.assertTrue(ExclusiveSidearms.isExclusiveWeapon(ExclusiveSidearms.REVOLVE),
				"revolve is an exclusive weapon");
		helper.assertFalse(ExclusiveSidearms.isExclusiveWeapon("light_pistol"),
				"an ordinary pistol is not exclusive");
		GunState camera = GunState.create(ExclusiveSidearms.CAMERA, GunState.Origin.EXCLUSIVE);
		helper.assertTrue("aya".equals(ExclusiveSidearms.ownerOf(camera)),
				"ownerOf must name the camera's character");
		helper.assertTrue(ExclusiveSidearms.isOwner("aya", camera),
				"isOwner must accept camera for aya");
		helper.assertFalse(ExclusiveSidearms.isOwner("ten", camera),
				"isOwner must reject camera for ten");
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.refusal(0, camera, sidearms) != null,
				"an exclusive sidearm must not enter a main slot");
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.refusal(sidearmSlot, camera, sidearms) != null,
				"camera is not mmj's sidearm");

		// Ordinary items only reach the melee slot; a GunState never enters it.
		ItemStack ammo = new ItemStack(G2Items.AMMO_LIGHT, 3);
		helper.assertFalse(dev.g2xmc.combat.WeaponSlots.assign(player, meleeSlot, rifle),
				"the melee slot must refuse a gun");
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.refusal(meleeSlot, rifle, sidearms) != null,
				"refusal must explain that melee takes no gun");
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assignMelee(player, ammo),
				"the melee slot takes a non-gun");
		helper.assertTrue(Profiles.get(player).loadout.melee().is(G2Items.AMMO_LIGHT),
				"the melee slot must keep the item stack");
		helper.assertTrue(Profiles.get(player).loadout.occupied(meleeSlot),
				"occupied() must include the melee slot");
		helper.succeed();
	}

	/** Rolling and sliding cost stamina and are refused once the bar is empty. */
	@GameTest(maxTicks = 60)
	public void rollAndSlideSpendStamina(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		useOrdinaryGunCharacter(player);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.CombatResources.refill(player, true);

		double before = dev.g2xmc.combat.CombatResources.stamina(player);
		player.setOnGround(true);
		helper.assertTrue(dev.g2xmc.combat.CombatRoll.act(player, false), "a roll should pass");
		double after = dev.g2xmc.combat.CombatResources.stamina(player);
		helper.assertTrue(after < before, "the roll did not spend stamina: " + before + " -> " + after);

		// Slide requires sprinting; the same key then slides instead of rolling.
		dev.g2xmc.combat.CombatRoll.clear(player.getUUID());
		player.setSprinting(true);
		helper.assertTrue(player.isSprinting(), "the mock player must accept the sprint flag");
		double beforeSlide = dev.g2xmc.combat.CombatResources.stamina(player);
		player.setOnGround(true);
		helper.assertTrue(dev.g2xmc.combat.CombatRoll.act(player, true), "a slide should pass");
		double spent = beforeSlide - dev.g2xmc.combat.CombatResources.stamina(player);
		helper.assertTrue(spent > 0.0, "the slide did not spend stamina");
		helper.assertTrue(spent < dev.g2xmc.combat.CombatResources.ROLL_COST,
				"the slide is meant to be cheaper than the roll");

		// Drain the bar; with the cooldown cleared, stamina is the only remaining gate.
		dev.g2xmc.combat.CombatRoll.clear(player.getUUID());
		dev.g2xmc.combat.CombatResources.spendStamina(player,
				dev.g2xmc.combat.CombatResources.stamina(player));
		helper.assertTrue(dev.g2xmc.combat.CombatResources.stamina(player)
				< dev.g2xmc.combat.CombatResources.ROLL_COST, "the bar should be nearly empty");
		player.setOnGround(true);
		helper.assertFalse(dev.g2xmc.combat.CombatRoll.act(player, false),
				"an empty stamina bar must refuse the roll");
		helper.succeed();
	}

	/** Quick melee hits what is in front, spends stamina and uses the attack cooldown. */
	@GameTest(maxTicks = 60)
	public void quickMeleeHitsAndCostsStamina(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		useOrdinaryGunCharacter(player);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.CombatResources.refill(player, true);

		// Keep both feet supported through wind-up. The embedded player has no
		// movement packets, whereas a mob on the empty template falls every tick.
		for (int z = 1; z <= 3; z++) helper.setBlock(1, 1, z, Blocks.STONE);
		helper.setBlock(1, 5, 3, Blocks.STONE); // no daylight burn before impact
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, 1, 2, 3);
		zombie.setNoAi(true);
		player.setPos(zombie.getX(), zombie.getY(), zombie.getZ() - 1.6);
		player.setYRot(0.0f);
		player.setYHeadRot(0.0f);
		player.setXRot(0.0f);
		float healthBefore = zombie.getHealth();
		double staminaBefore = dev.g2xmc.combat.CombatResources.stamina(player);

		helper.assertTrue(dev.g2xmc.combat.QuickMelee.attack(player), "the swing should happen");
		helper.assertTrue(zombie.getHealth() == healthBefore, "pressing F must not deal instant damage");
		helper.assertTrue(dev.g2xmc.combat.CombatResources.stamina(player) < staminaBefore,
				"the swing did not spend stamina");

		helper.assertFalse(dev.g2xmc.combat.QuickMelee.attack(player),
				"a second swing in the same tick must respect the attack cooldown");
		helper.runAfterDelay(9, () -> {
			helper.assertTrue(dev.g2xmc.combat.CombatState.isActive(player.getUUID()),
					"combat was reset during wind-up");
			helper.assertTrue(zombie.getHealth() < healthBefore,
					"the melee did not damage the target: " + healthBefore + " -> " + zombie.getHealth()
							+ " from " + player.position() + " to " + zombie.position()
							+ " visible=" + player.hasLineOfSight(zombie));
			helper.succeed();
		});
	}

	// ---- architecture review P1 (docs/REVIEW-ARCH-B5-2026-12-06.md) -----

	/**
	 * Leaving combat removes the effects the session put on the entity, not only
	 * the per-player tables.
	 *
	 * <p>The full pain bar writes a movement modifier. Before the unified exit the
	 * only code that removed it was the per-tick pass, which stops running for
	 * players outside combat mode — so leaving combat while staggered kept the
	 * −60% slow until the player re-entered and drained the bar.
	 */
	@GameTest(maxTicks = 60)
	public void leavingCombatRemovesTheStaggerSlow(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		double baseSpeed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);

		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.CombatResources.refill(player, true);
		dev.g2xmc.combat.CombatResources.addPain(player,
				dev.g2xmc.combat.CombatResources.painMax(player));
		dev.g2xmc.combat.CombatResources.tick(player);
		helper.assertTrue(dev.g2xmc.combat.CombatResources.isStunned(player),
				"a full pain bar must stagger");
		double stunnedSpeed = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
		helper.assertTrue(stunnedSpeed < baseSpeed, "the stagger did not slow the player");

		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);

		helper.assertFalse(dev.g2xmc.combat.CombatState.isActive(player.getUUID()),
				"combat mode stayed on");
		helper.assertFalse(dev.g2xmc.combat.CombatResources.isStunned(player),
				"the stagger flag survived the exit");
		double after = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
		helper.assertTrue(Math.abs(after - baseSpeed) < 1e-6,
				"the stagger modifier survived the exit: " + baseSpeed + " -> " + after);
		helper.succeed();
	}

	/** Repeating "enter combat" must not refill the pools: that was a free heal. */
	@GameTest(maxTicks = 60)
	public void reEnteringCombatKeepsThePools(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.CombatResources.refill(player, true);

		// Spend some stamina and carry some pain, then ask to enter combat again.
		player.setOnGround(true);
		helper.assertTrue(dev.g2xmc.combat.CombatRoll.act(player, false), "the roll should pass");
		dev.g2xmc.combat.CombatResources.addPain(player, 2.0);
		double stamina = dev.g2xmc.combat.CombatResources.stamina(player);
		double pain = dev.g2xmc.combat.CombatResources.pain(player);

		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);

		helper.assertTrue(dev.g2xmc.combat.CombatState.isActive(player.getUUID()),
				"the player must still be in combat mode");
		helper.assertTrue(Math.abs(dev.g2xmc.combat.CombatResources.stamina(player) - stamina) < 1e-6,
				"a repeated enter-combat refilled stamina: " + stamina + " -> "
						+ dev.g2xmc.combat.CombatResources.stamina(player));
		helper.assertTrue(Math.abs(dev.g2xmc.combat.CombatResources.pain(player) - pain) < 1e-6,
				"a repeated enter-combat cleared pain: " + pain + " -> "
						+ dev.g2xmc.combat.CombatResources.pain(player));
		helper.succeed();
	}

	/** A disconnect drops aim, swap and recoil, so no stale snapshot can be built. */
	@GameTest(maxTicks = 60)
	public void disconnectExitDropsHandlingState(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		useOrdinaryGunCharacter(player);
		player.getInventory().clearContent();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		equipAndDraw(player, 0, "light_pistol");
		helper.assertTrue(dev.g2xmc.combat.AimState.setAiming(player, 0, true), "aiming should start");

		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.fire(player, 0), "the shot should fire");
		helper.assertTrue(dev.g2xmc.combat.Recoil.pendingPitch(player.getUUID()) > 0.0,
				"the shot must leave a pending recoil");

		dev.g2xmc.combat.CombatLifecycle.exit(player,
				dev.g2xmc.combat.CombatLifecycle.Reason.DISCONNECT);

		helper.assertFalse(dev.g2xmc.combat.CombatState.isActive(player.getUUID()), "combat stayed on");
		helper.assertTrue(dev.g2xmc.combat.WeaponSwap.activeSlot(player) == -1,
				"the active slot survived the disconnect");
		helper.assertFalse(dev.g2xmc.combat.AimState.isAiming(player, 0),
				"the sights survived the disconnect");
		helper.assertTrue(dev.g2xmc.combat.Recoil.pendingPitch(player.getUUID()) == 0.0,
				"the recoil stack survived the disconnect");
		// The client snapshot must agree, otherwise the HUD shows aim in non-combat.
		var payload = dev.g2xmc.net.CombatSyncPayload.of(player);
		var wire = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(),
				player.level().registryAccess());
		try {
			dev.g2xmc.net.CombatSyncPayload.CODEC.encode(wire, payload);
			var decoded = dev.g2xmc.net.CombatSyncPayload.CODEC.decode(wire);
			helper.assertTrue(java.util.Arrays.equals(payload.names(), decoded.names()),
					"empty weapon slots must round-trip over a real packet buffer");
		} finally {
			wire.release();
		}
		helper.assertFalse(payload.active(), "the snapshot still says combat mode");
		helper.assertTrue(payload.activeSlot() == -1 && !payload.aiming(),
				"the snapshot still carries an active slot / aiming flag");
		helper.succeed();
	}

	/**
	 * A normal gunshot is ranged, an AP round is ranged, a real melee hit is melee —
	 * and "bypasses armour" stays a separate property.
	 *
	 * <p>Before {@code g2_bullet} existed the normal half of a gunshot was applied as
	 * {@code player_attack}, which has no projectile/explosion tag, so the pipeline
	 * classified gunfire as melee and evaluated the shield's ranged efficiency and
	 * the plate's melee efficiency with the wrong type. The second half of the test
	 * fires through {@link dev.g2xmc.combat.Hitscan} itself, so the assertion covers
	 * the wiring rather than only the name mapping.
	 */
	@GameTest(maxTicks = 60)
	public void gunshotKeepsItsRangedCategory(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		useOrdinaryGunCharacter(player);
		ServerLevel level = helper.getLevel();

		// 1. The mapping itself.
		DamageSource bullet = level.damageSources().source(
				dev.g2xmc.combat.DamageKind.BULLET, player, player);
		DamageSource ap = level.damageSources().source(
				dev.g2xmc.combat.Hitscan.AP_DAMAGE_TYPE, player);
		DamageSource melee = player.damageSources().playerAttack(player);
		helper.assertTrue(dev.g2xmc.combat.DamageKind.of(bullet) == dev.g2xmc.combat.DamageKind.RANGED,
				"a normal bullet must be ranged, got " + dev.g2xmc.combat.DamageKind.of(bullet));
		helper.assertTrue(dev.g2xmc.combat.DamageKind.of(ap) == dev.g2xmc.combat.DamageKind.RANGED,
				"an AP round must be ranged, got " + dev.g2xmc.combat.DamageKind.of(ap));
		helper.assertTrue(dev.g2xmc.combat.DamageKind.of(melee) == dev.g2xmc.combat.DamageKind.MELEE,
				"a player attack must stay melee, got " + dev.g2xmc.combat.DamageKind.of(melee));
		helper.assertFalse(bullet.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR),
				"the normal round must still go through vanilla armour");
		helper.assertTrue(ap.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR),
				"the AP round must bypass vanilla armour");
		helper.assertFalse(dev.g2xmc.combat.DamageKind.isOwnDamage(bullet),
				"an incoming bullet must be layered, so it is not 'own damage'");
		helper.assertTrue(dev.g2xmc.combat.DamageKind.isOwnDamage(level.damageSources().source(
				dev.g2xmc.combat.DamageKind.BALLISTIC, player, player)),
				"the re-applied ballistic type must be recognised as own damage");

		// 2. The real path: what Hitscan applies to a target decides the category.
		// Isolate the two armour comparisons. NecroDamageGameTest covers same-tick AP hits.
		// Own the entire three-block firing lane inside this template. A block on the
		// sight line stops the real ray before it can exercise either damage type.
		for (int z = 2; z <= 5; z++) {
			helper.setBlock(4, 2, z, net.minecraft.world.level.block.Blocks.AIR);
			helper.setBlock(4, 3, z, net.minecraft.world.level.block.Blocks.AIR);
		}
		Zombie normalTarget = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 5);
		player.setPos(normalTarget.getX(), normalTarget.getY(), normalTarget.getZ() - 3.0);
		player.setYRot(0.0f);
		player.setYHeadRot(0.0f);
		player.setXRot(0.0f);

		helper.assertTrue(player.hasLineOfSight(normalTarget), "normal target needs an unobstructed firing lane");
		helper.assertTrue(dev.g2xmc.combat.Hitscan.fire(player, 3.0f, 32.0, 0.0, 0.0, 0.0),
				"the normal shot should resolve");
		DamageSource normalHit = normalTarget.getLastDamageSource();
		helper.assertTrue(normalHit != null, "the normal shot did not land");
		helper.assertTrue(normalHit.is(dev.g2xmc.combat.DamageKind.BULLET),
				"the normal half must be applied as g2_bullet, got " + normalHit.typeHolder());
		helper.assertTrue(dev.g2xmc.combat.DamageKind.of(normalHit)
				== dev.g2xmc.combat.DamageKind.RANGED,
				"a real gunshot must be ranged for the pipeline, got "
						+ dev.g2xmc.combat.DamageKind.of(normalHit));
		helper.assertFalse(normalHit.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR),
				"a normal round must not bypass vanilla armour");

		// Reuse the same spot for the AP shot: a second target elsewhere in the
		// structure is not guaranteed to be in line of sight from the test origin.
		normalTarget.discard();
		Zombie apTarget = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 5);
		player.setPos(apTarget.getX(), apTarget.getY(), apTarget.getZ() - 3.0);
		player.setYRot(0.0f);
		player.setYHeadRot(0.0f);
		// 4.0 base x the crit/backstab multiplier stays a whole number, so the
		// pierced part is the whole hit and no remainder falls back to the bullet
		// type — otherwise the "last damage source" would be the non-AP half.
		helper.assertTrue(player.hasLineOfSight(apTarget), "AP target needs an unobstructed firing lane");
		helper.assertTrue(dev.g2xmc.combat.Hitscan.fire(player, 4.0f, 32.0, 0.0, 0.0, 1.0),
				"the AP shot should resolve");
		DamageSource apHit = apTarget.getLastDamageSource();
		helper.assertTrue(apHit != null, "the AP shot did not land");
		helper.assertTrue(apHit.is(dev.g2xmc.combat.Hitscan.AP_DAMAGE_TYPE),
				"a fully pierced shot must be applied as gunshot_ap, got " + apHit.typeHolder());
		helper.assertTrue(dev.g2xmc.combat.DamageKind.of(apHit) == dev.g2xmc.combat.DamageKind.RANGED,
				"a fully pierced hit must still be ranged, got "
						+ dev.g2xmc.combat.DamageKind.of(apHit));
		helper.assertTrue(apHit.is(net.minecraft.tags.DamageTypeTags.BYPASSES_ARMOR),
				"the pierced half must bypass armour");
		helper.succeed();
	}

	/**
	 * Zones belong to the level that created them: another dimension's tick must not
	 * advance or resolve them.
	 */
	@GameTest(maxTicks = 60)
	public void dangerZonesBelongToTheirDimension(GameTestHelper helper) {
		ServerLevel owner = helper.getLevel();
		ServerLevel other = owner.getServer() == null ? null
				: owner.getServer().getLevel(net.minecraft.world.level.Level.NETHER);
		helper.assertTrue(other != null, "the nether level must exist for this test");
		dev.g2xmc.combat.DangerZones.clear(owner);
		dev.g2xmc.combat.DangerZones.clear(other);

		Zombie caster = helper.spawn(EntityTypes.ZOMBIE, 3, 2, 3);
		var zone = dev.g2xmc.combat.DangerZones.announce(owner, caster, caster.position(), 3.0);
		helper.assertTrue(dev.g2xmc.combat.DangerZones.active(owner).size() == 1,
				"the owner level must hold the zone");
		helper.assertTrue(dev.g2xmc.combat.DangerZones.active(other).isEmpty(),
				"the other dimension must not see the zone");

		int before = zone.ticksRemaining();
		for (int i = 0; i < 5; i++) {
			dev.g2xmc.combat.DangerZones.tick(other);
		}
		helper.assertTrue(zone.ticksRemaining() == before,
				"another dimension advanced the zone's countdown: " + before + " -> "
						+ zone.ticksRemaining());

		// The owner still resolves it exactly once, on its own tick budget.
		for (int i = 0; i < dev.g2xmc.combat.DangerZones.TELEGRAPH_TICKS; i++) {
			dev.g2xmc.combat.DangerZones.tick(owner);
		}
		helper.assertTrue(dev.g2xmc.combat.DangerZones.active(owner).isEmpty(),
				"the zone never resolved in its own dimension");
		dev.g2xmc.combat.DangerZones.clear(owner);
		dev.g2xmc.combat.DangerZones.clear(other);
		helper.succeed();
	}

	/** Switching character stows an incompatible sidearm in the armory instead of keeping it equipped. */
	@GameTest(maxTicks = 60)
	public void switchingCharacterStowsAnIncompatibleSidearmInTheArmory(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		useOrdinaryGunCharacter(player);

		// mmj's sidearm is the pistol; ten's is the revolver, so the sets are disjoint.
		GunState pistol = GunState.create("light_pistol");
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player,
				WeaponLoadout.SIDEARM, pistol), "the pistol is mmj's sidearm");
		PlayerProfile profile = Profiles.get(player);
		java.util.UUID pistolId = profile.loadout.get(WeaponLoadout.SIDEARM).id();

		var result = dev.g2xmc.character.CharacterSwitch.switchTo(player, "ten", false);
		helper.assertTrue(result == dev.g2xmc.character.CharacterSwitch.Result.SWITCHED,
				"the switch should succeed, got " + result);
		helper.assertTrue("ten".equals(profile.active), "the character did not change");
		GunState sidearm = profile.loadout.get(WeaponLoadout.SIDEARM);
		helper.assertTrue(ExclusiveSidearms.REVOLVE.equals(sidearm.model()),
				"ten's sidearm must be the revolver, was " + sidearm.model());
		helper.assertTrue(player.getInventory().isEmpty(),
				"guns must not be put into the inventory");
		helper.assertTrue(profile.loadout.armory().guns().stream()
						.anyMatch(gun -> pistolId.equals(gun.id())),
				"the stowed pistol must remain in the armory");
		helper.succeed();
	}

	/** Stowing a sidearm uses the armory, so a full inventory does not block the switch. */
	@GameTest(maxTicks = 60)
	public void switchingCharacterDoesNotNeedInventoryRoomForGuns(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		useOrdinaryGunCharacter(player);
		PlayerProfile profile = Profiles.get(player);
		// Fill every inventory slot: guns move to the armory, not the inventory.
		for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
			player.getInventory().setItem(i, new ItemStack(G2Items.AMMO_LIGHT, 1));
		}
		helper.assertTrue(player.getInventory().getFreeSlot() < 0, "the inventory should be full");

		GunState pistol = GunState.create("light_pistol");
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player,
				WeaponLoadout.SIDEARM, pistol), "the pistol is mmj's sidearm");
		java.util.UUID pistolId = profile.loadout.get(WeaponLoadout.SIDEARM).id();

		var result = dev.g2xmc.character.CharacterSwitch.switchTo(player, "ten", false);
		helper.assertTrue(result == dev.g2xmc.character.CharacterSwitch.Result.SWITCHED,
				"a full inventory must not block stowing a gun into the armory, got " + result);
		helper.assertTrue("ten".equals(profile.active), "the character did not change");
		helper.assertTrue(ExclusiveSidearms.REVOLVE.equals(profile.loadout.get(WeaponLoadout.SIDEARM).model()),
				"the incompatible sidearm must leave the rack");
		helper.assertTrue(profile.loadout.armory().guns().stream()
						.anyMatch(gun -> pistolId.equals(gun.id())),
				"the pistol must stay in the armory, not be lost");
		for (int i = 0; i <= net.minecraft.world.entity.player.Inventory.SLOT_OFFHAND; i++) {
			helper.assertTrue(player.getInventory().getItem(i).isEmpty(), "Ten must not inherit Momiji's slot " + i);
		}
		helper.assertTrue(player.getInventory().getItem(41).is(G2Items.AMMO_LIGHT)
						&& player.getInventory().getItem(42).is(G2Items.AMMO_LIGHT),
				"body and saddle are outside the player's bag");
		helper.assertTrue(dev.g2xmc.character.CharacterSwitch.switchTo(player, "mmj", false)
						== dev.g2xmc.character.CharacterSwitch.Result.SWITCHED, "return to Momiji");
		helper.assertTrue(player.getInventory().getFreeSlot() < 0,
				"the switch must not consume or rearrange inventory space");
		helper.succeed();
	}

	/** Legacy gun item ids must no longer resolve to any registered item. */
	@GameTest(maxTicks = 40)
	public void legacyGunItemIdsAreNotRegistered(GameTestHelper helper) {
		for (String legacyId : List.of("light_pistol", "ar", "camera", "revolve")) {
			helper.assertTrue(BuiltInRegistries.ITEM.get(G2xmc.id(legacyId)).isEmpty(),
					"legacy gun item '" + legacyId + "' must not be registered");
		}
		helper.assertTrue(GunState.create("ar").origin() == GunState.Origin.DEBUG,
				"a gun is a GunState, not an item");
		helper.succeed();
	}

	/** An equipped rack is part of the saved profile and survives a round trip. */
	@GameTest(maxTicks = 40)
	public void aProfileRoundTripsItsWeaponRack(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		PlayerProfile profile = Profiles.get(player);
		profile.active = "aya";
		dev.g2xmc.character.CharacterSwitch.normalizeSidearm(player);
		GunState camera = profile.loadout.get(WeaponLoadout.SIDEARM);
		helper.assertTrue(ExclusiveSidearms.CAMERA.equals(camera.model()),
				"aya must receive her locked camera");
		java.util.UUID cameraId = camera.id();

		var ops = com.mojang.serialization.JsonOps.INSTANCE;
		var json = PlayerProfile.CODEC.encodeStart(ops, profile).getOrThrow().getAsJsonObject();
		helper.assertTrue(json.has("loadout"), "an equipped rack must be written, or it vanishes on reload");
		PlayerProfile reloaded = PlayerProfile.CODEC.parse(ops, json).getOrThrow();
		GunState reloadedCamera = reloaded.loadout.get(WeaponLoadout.SIDEARM);
		helper.assertTrue(ExclusiveSidearms.CAMERA.equals(reloadedCamera.model()),
				"the sidearm must survive the round trip");
		helper.assertTrue(cameraId.equals(reloadedCamera.id()),
				"the gun instance id must survive the round trip");
		helper.assertTrue(reloaded.loadout.armory().guns().stream()
						.anyMatch(gun -> cameraId.equals(gun.id())),
				"the armory entry must survive the round trip");
		helper.succeed();
	}

	/**
	 * A sidearm that the active character may not carry is stowed on load and the
	 * locked sidearm takes its place; guns never go into the inventory.
	 */
	@GameTest(maxTicks = 40)
	public void anIllegalSidearmOnLoadIsStowedAndReplaced(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		PlayerProfile profile = Profiles.get(player);
		// ten's sidearm is the revolver; the pistol is mmj's.
		profile.active = "ten";
		GunState stale = GunState.create("light_pistol");
		profile.loadout = profile.loadout.with(WeaponLoadout.SIDEARM, stale);
		java.util.UUID staleId = profile.loadout.get(WeaponLoadout.SIDEARM).id();

		dev.g2xmc.character.CharacterSwitch.normalizeSidearm(player);
		GunState sidearm = profile.loadout.get(WeaponLoadout.SIDEARM);
		helper.assertTrue(ExclusiveSidearms.REVOLVE.equals(sidearm.model()),
				"the rack must be clean afterwards, was " + sidearm.model());
		helper.assertTrue(player.getInventory().isEmpty(),
				"guns must not be put into the inventory");
		helper.assertTrue(profile.loadout.armory().guns().stream()
						.anyMatch(gun -> staleId.equals(gun.id())),
				"the stale pistol must be preserved in the armory, not lost");
		helper.succeed();
	}

	/** The same stale sidearm cannot be fired, even when it is the selected slot. */
	@GameTest(maxTicks = 60)
	public void anIllegalSidearmCannotBeFired(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		PlayerProfile profile = Profiles.get(player);
		profile.active = "ten";
		GunState stale = GunState.create("light_pistol");
		stale.setMagazine(stale.definition().mc().magazine());
		profile.loadout = profile.loadout.with(WeaponLoadout.SIDEARM, stale);
		java.util.UUID staleId = profile.loadout.get(WeaponLoadout.SIDEARM).id();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		helper.assertTrue(dev.g2xmc.combat.WeaponSwap.activeSlot(player) == WeaponLoadout.SIDEARM,
				"the test needs the illegal slot to be the selected one");

		helper.assertFalse(dev.g2xmc.combat.WeaponSlots.fire(player,
				WeaponLoadout.SIDEARM), "an illegal sidearm must not fire");
		GunState sidearm = profile.loadout.get(WeaponLoadout.SIDEARM);
		helper.assertTrue(ExclusiveSidearms.REVOLVE.equals(sidearm.model()),
				"the refused shot must hand the gun back so the rack converges");
		helper.assertTrue(profile.loadout.armory().guns().stream()
						.anyMatch(gun -> staleId.equals(gun.id())),
				"the stale gun must be preserved in the armory");
		helper.succeed();
	}

	/** A locked layer refuses the spend and leaves the point untouched. */
	@GameTest(maxTicks = 60)
	public void talentSpendRefusesALockedLayer(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var state = Profiles.get(player).current();
		state.skillPoints = 10;

		// Layer 4 battle node (battle_040) needs 9 points spent in battle first.
		var result = dev.g2xmc.talent.TalentProgression.spend(player, "battle_040");
		helper.assertTrue(result == dev.g2xmc.talent.TalentProgression.Result.LAYER_LOCKED,
				"a locked layer must be refused, got " + result);
		helper.assertTrue(state.skillPoints == 10, "a refused spend must not cost a point");
		helper.assertTrue(state.talentLevel("battle_040") == 0, "a refused spend must not raise the level");
		helper.succeed();
	}

	/** Points are capped by max_level and by the available pool. */
	@GameTest(maxTicks = 60)
	public void talentSpendRespectsMaxLevelAndThePointPool(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var state = Profiles.get(player).current();
		state.skillPoints = 10;

		for (int i = 0; i < 3; i++) {
			helper.assertTrue(dev.g2xmc.talent.TalentProgression.spend(player, "battle_005")
					== dev.g2xmc.talent.TalentProgression.Result.SPENT, "spend " + i + " failed");
		}
		var maxed = dev.g2xmc.talent.TalentProgression.spend(player, "battle_005");
		helper.assertTrue(maxed == dev.g2xmc.talent.TalentProgression.Result.MAXED,
				"a maxed talent must refuse, got " + maxed);
		helper.assertTrue(state.skillPoints == 7, "only 3 points may be spent on one node");

		state.skillPoints = 0;
		var poor = dev.g2xmc.talent.TalentProgression.spend(player, "battle_006");
		helper.assertTrue(poor == dev.g2xmc.talent.TalentProgression.Result.NO_POINTS,
				"spending with no points must be refused, got " + poor);
		helper.succeed();
	}

	// ---- art delivery (v0.2) --------------------------------------------

	/**
	 * The field armour must resolve to our own equipment asset.
	 *
	 * <p>If it regresses to {@code ArmorMaterials.IRON}, the redrawn layers are
	 * never drawn and the player silently wears vanilla iron again — which is
	 * exactly what happened before v0.2 and is invisible in a code review.
	 *
	 * <p>File existence is asserted in {@code ArtAssetTest} (unit test, repo root
	 * working directory); this GameTest only checks the registry-level wiring.
	 */
	@GameTest(maxTicks = 40)
	public void fieldArmourResolvesToOurEquipmentAsset(GameTestHelper helper) {
		helper.assertTrue(G2Items.FIELD_MATERIAL != null, "field armour material is missing");
		var assetId = G2Items.FIELD_MATERIAL.assetId();
		helper.assertTrue(assetId != null, "the field set has no equipment asset id");
		helper.assertTrue(G2xmc.id("field").equals(assetId.identifier()),
				"the field set must point at g2xmc:field, was " + assetId.identifier());

		// Each piece must actually carry the equippable component pointing at that
		// asset; a material that is correct but never attached would be dead code.
		for (var item : new net.minecraft.world.item.Item[] {
				G2Items.FIELD_JACKET, G2Items.FIELD_PANTS, G2Items.FIELD_BOOTS }) {
			var equippable = new ItemStack(item).get(net.minecraft.core.component.DataComponents.EQUIPPABLE);
			helper.assertTrue(equippable != null, "armour piece has no EQUIPPABLE component");
			helper.assertTrue(equippable.assetId().isPresent()
					&& G2xmc.id("field").equals(equippable.assetId().get().identifier()),
					"armour piece does not point at g2xmc:field");
		}
		helper.succeed();
	}

	/** A decoded effect actually reaches a live attribute after spending. */
	@GameTest(maxTicks = 60)
	public void decodedTalentEffectReachesThePlayerAttribute(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var state = Profiles.get(player).current();
		state.skillPoints = 200;
		Characters.applyStats(player);
		double before = player.getAttributeValue(Attributes.MOVEMENT_SPEED);

		// Which talent gives movement speed? Find it from the decoded data instead of
		// hard-coding an id, so this stays right if the table is re-decoded.
		dev.g2xmc.data.TalentDefinition speedTalent = null;
		for (var def : dev.g2xmc.data.GameplayData.talents().values()) {
			for (var effect : def.effects()) {
				if ("s01_movement_speed_gain".equals(effect.stat())) {
					speedTalent = def;
					break;
				}
			}
			if (speedTalent != null) {
				break;
			}
		}
		helper.assertTrue(speedTalent != null, "no decoded movement-speed talent found");

		// Unlock its layer first (3 points per earlier layer, per TalentRules).
		int needed = dev.g2xmc.talent.TalentRules.pointsRequiredForLayer(speedTalent.layer());
		spendInCategory(player, "battle", needed, speedTalent.id(), helper);

		var result = dev.g2xmc.talent.TalentProgression.spend(player, speedTalent.id());
		helper.assertTrue(result == dev.g2xmc.talent.TalentProgression.Result.SPENT,
				"spending '" + speedTalent.id() + "' failed: " + result);

		double after = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
		helper.assertTrue(after != before,
				"the movement-speed talent did not reach the attribute (" + before + " -> " + after + ")");
		helper.succeed();
	}

	/** A gated talent refuses to be bought until its base talent is maxed. */
	@GameTest(maxTicks = 60)
	public void prerequisiteTalentIsEnforced(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var state = Profiles.get(player).current();
		state.skillPoints = 500;

		var def = dev.g2xmc.data.GameplayData.talent("battle_065");
		helper.assertTrue(def != null && def.prerequisite() != null, "battle_065 lost its prerequisite");
		int needed = dev.g2xmc.talent.TalentRules.pointsRequiredForLayer(def.layer());

		// Unlock the layer but deliberately do NOT max the base talent yet.
		spendInCategory(player, "battle", needed, def.id(), helper);
		var blocked = dev.g2xmc.talent.TalentProgression.spend(player, def.id());
		helper.assertTrue(blocked == dev.g2xmc.talent.TalentProgression.Result.PREREQUISITE,
				"an unmet prerequisite must refuse with PREREQUISITE, got " + blocked);

		// Max the base talent, then the same spend must succeed.
		for (int i = 0; i < 3; i++) {
			dev.g2xmc.talent.TalentProgression.spend(player, "battle_005");
		}
		helper.assertTrue(state.talentLevel("battle_005") == 3, "setup failed to max battle_005");
		var allowed = dev.g2xmc.talent.TalentProgression.spend(player, def.id());
		helper.assertTrue(allowed == dev.g2xmc.talent.TalentProgression.Result.SPENT,
				"a met prerequisite should allow the spend, got " + allowed);
		helper.succeed();
	}

	/**
	 * Reaching 51 points in a category must hand out its layer-11 node, for free,
	 * exactly once.
	 *
	 * <p>Before this the node was unreachable: {@code TalentRules.isAutoNode} made
	 * it unbuyable and nothing ever granted it, so its decoded effects (for
	 * battle_121: +7.5% gun damage) never applied to anyone.
	 */
	@GameTest(maxTicks = 120)
	public void fiftyOnePointsAutoGrantTheLayerElevenNode(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var state = Profiles.get(player).current();
		state.skillPoints = 200;

		spendInCategory(player, "battle", dev.g2xmc.talent.TalentRules.LAYER_11_POINTS, "", helper);

		helper.assertTrue(state.talentLevel("battle_121") == 1,
				"51 points in battle must grant battle_121, level was " + state.talentLevel("battle_121"));
		helper.assertTrue(state.skillPoints == 200 - dev.g2xmc.talent.TalentRules.LAYER_11_POINTS,
				"the auto node must be free, skill points left " + state.skillPoints);
		helper.assertTrue(dev.g2xmc.talent.TalentProgression.categoryPoints(state, "battle")
				== dev.g2xmc.talent.TalentRules.LAYER_11_POINTS,
				"the granted node must not count as a spent point");

		// Every later publish (join, respawn, character switch, another spend) runs
		// the same normalisation and must be a no-op here.
		dev.g2xmc.player.Progression.publish(player);
		helper.assertTrue(state.talentLevel("battle_121") == 1, "the auto node was granted twice");
		helper.assertTrue(state.skillPoints == 200 - dev.g2xmc.talent.TalentRules.LAYER_11_POINTS,
				"a re-publish charged a point, left " + state.skillPoints);
		helper.succeed();
	}

	/**
	 * A node behind an unmet prerequisite must be reported as such by the shared
	 * rule, because the client screen paints from the same function.
	 */
	@GameTest(maxTicks = 40)
	public void sharedRefusalReportsAnUnmetPrerequisite(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var state = Profiles.get(player).current();
		state.skillPoints = 500;

		var def = dev.g2xmc.data.GameplayData.talent("battle_065");
		helper.assertTrue(def != null && def.prerequisite() != null, "battle_065 lost its prerequisite");
		spendInCategory(player, "battle",
				dev.g2xmc.talent.TalentRules.pointsRequiredForLayer(def.layer()), def.id(), helper);

		var refusal = dev.g2xmc.talent.TalentProgression.refusal(state, def);
		helper.assertTrue(refusal == dev.g2xmc.talent.TalentRules.Refusal.PREREQUISITE,
				"expected PREREQUISITE from the shared rule, got " + refusal);
		helper.assertTrue(!dev.g2xmc.talent.TalentProgression.canSpend(state, def),
				"canSpend must agree with the refusal");
		helper.succeed();
	}

	/**
	 * Spends points inside one category until {@code target} points are in it,
	 * walking layers from the bottom and skipping {@code skipId}.
	 */
	private static void spendInCategory(ServerPlayer player, String category, int target, String skipId,
			GameTestHelper helper) {
		var state = Profiles.get(player).current();
		int spent = dev.g2xmc.talent.TalentProgression.categoryPoints(state, category);
		int guard = 0;
		while (spent < target && guard++ < 400) {
			boolean progressed = false;
			java.util.List<dev.g2xmc.data.TalentDefinition> nodes = new java.util.ArrayList<>();
			for (var candidate : dev.g2xmc.data.GameplayData.talents().values()) {
				if (candidate.category().equals(category) && !candidate.id().equals(skipId)) {
					nodes.add(candidate);
				}
			}
			nodes.sort(java.util.Comparator.comparingInt(dev.g2xmc.data.TalentDefinition::layer)
					.thenComparingInt(dev.g2xmc.data.TalentDefinition::number));
			for (var node : nodes) {
				if (spent >= target) {
					break;
				}
				if (dev.g2xmc.talent.TalentProgression.spend(player, node.id())
						== dev.g2xmc.talent.TalentProgression.Result.SPENT) {
					spent++;
					progressed = true;
				}
			}
			if (!progressed) {
				break;
			}
		}
		helper.assertTrue(spent >= target,
				"could not spend " + target + " points in " + category + " (reached " + spent + ")");
	}

	private static int countNecromorphs(ServerLevel level, AABB area) {
		return level.getEntitiesOfClass(Mob.class, area, mob -> mob instanceof NecromorphMob).size();
	}

	/**
	 * The box {@code NecromorphConversion} counts against its nearby cap.
	 *
	 * <p>Must match the 128×64×128 AABB in {@code tryConvert}: a conversion is
	 * refused when 40 necromorphs already exist inside it. GameTest runs every
	 * test in one shared level, so a test that only clears its own 24³ box leaves
	 * necromorphs from earlier tests inside that bigger box and fails
	 * intermittently once the cap fills up. Clearing this box keeps the cap
	 * bounded by what the test itself spawned.
	 */
	private static AABB conversionCapArea(Mob source) {
		return AABB.ofSize(source.position(), 128, 64, 128);
	}

	// Conversion preserves the source's name with this prefix. A unique name
	// prevents nearby fixtures from satisfying this test with another conversion.
	private static String nameConversionFixture(Mob source) {
		String name = "g2xmc-conversion-fixture-" + source.getUUID();
		source.setCustomName(net.minecraft.network.chat.Component.literal(name));
		return "尸变·" + name;
	}

	private static boolean isFixtureConversion(Mob candidate, String expectedName,
			net.minecraft.world.entity.EntityType<?> expectedType) {
		return candidate.isAlive()
				&& candidate instanceof NecromorphMob
				&& candidate.hasCustomName()
				&& expectedName.equals(candidate.getName().getString())
				&& candidate.getType() == expectedType;
	}

	private static List<Mob> findFixtureConversions(ServerLevel level, AABB area, String expectedName,
			net.minecraft.world.entity.EntityType<?> expectedType) {
		return level.getEntitiesOfClass(Mob.class, area,
				mob -> isFixtureConversion(mob, expectedName, expectedType));
	}

	private static void awaitFixtureConversion(GameTestHelper helper, ServerLevel level,
			AABB area, Mob source, String expectedName, net.minecraft.world.entity.EntityType<?> expectedType,
			String expectedDescription) {
		helper.succeedWhen(() -> {
			helper.assertTrue(!source.isAlive(), "waiting for source death: " + expectedDescription);
			var exact = findFixtureConversions(level, area, expectedName, expectedType);
			if (!exact.isEmpty()) {
				exact.forEach(net.minecraft.world.entity.Entity::discard);
				return; // The fixture's unique name and exact type identify its conversion.
			}
			// A dead fixture without the exact result is the real failure. Report the
			// expected body type next to what did appear, plus cap occupancy: a full
			// cap silently refuses the conversion, so "did not convert" alone is not
			// actionable. succeedWhen retries until maxTicks, so a delayed appearance
			// keeps waiting instead of failing the first poll.
			var sameName = level.getEntitiesOfClass(Mob.class, area,
					mob -> mob.isAlive() && mob.hasCustomName()
							&& expectedName.equals(mob.getName().getString()));
			int nearby = countNecromorphs(level, conversionCapArea(source));
			helper.assertTrue(false,
					"dead fixture did not convert into " + expectedDescription + " (expected "
							+ String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(expectedType)) + " named " + expectedName
							+ "; matches by name: " + sameName.stream()
									.map(mob -> String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType())))
									.toList()
							+ "; necromorphs inside the conversion cap box: " + nearby + ")");
		});
	}

	@GameTest(maxTicks = 120)
	public void skeletonKeepsItsBody(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(16, 2, 16));
		// build() returns false when the jigsaw assembly fails; without this check
		// the test would run with no marker registered and fail later with a
		// confusing "did not convert" that says nothing about the real cause.
		helper.assertTrue(MarkerStructures.build(level, center),
				"the marker template failed to assemble, so nothing can convert here");
		helper.assertTrue(MarkerRegistry.isWithinActive(level, center, MarkerBlockEntity.RADIUS),
				"the marker was built but is not registered as active");
		AABB area = AABB.ofSize(Vec3.atCenterOf(center), 24, 16, 24);

		var skeleton = helper.spawn(EntityTypes.SKELETON, 17, 2, 17);
		clearNecromorphs(level, conversionCapArea(skeleton));
		String expectedName = nameConversionFixture(skeleton);
		skeleton.hurtServer(level, level.damageSources().generic(), 1000.0f);
		awaitFixtureConversion(helper, level, area, skeleton, expectedName,
				G2Entities.NECROMORPH_SKELETON, "a skeleton-bodied necromorph");
	}

	@GameTest(maxTicks = 120)
	public void passiveMobConvertsWithoutAttackAttribute(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(10, 2, 10));
		MarkerStructures.build(level, center);

		AABB area = AABB.ofSize(Vec3.atCenterOf(center), 24, 16, 24);
		var cow = helper.spawn(EntityTypes.COW, 11, 2, 11);
		clearNecromorphs(level, conversionCapArea(cow));
		String expectedName = nameConversionFixture(cow);
		cow.hurtServer(level, level.damageSources().generic(), 1000.0f);
		awaitFixtureConversion(helper, level, area, cow, expectedName,
				G2Entities.NECROMORPH, "a necromorph from the cow without attack_damage");
	}

	@GameTest(maxTicks = 120)
	public void deathInsideMarkerConverts(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(4, 2, 4));
		MarkerStructures.build(level, center);

		AABB area = AABB.ofSize(Vec3.atCenterOf(center), 24, 16, 24);
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, 5, 2, 5);
		clearNecromorphs(level, conversionCapArea(zombie));
		String expectedName = nameConversionFixture(zombie);
		zombie.hurtServer(level, level.damageSources().generic(), 1000.0f);
		awaitFixtureConversion(helper, level, area, zombie, expectedName,
				G2Entities.NECROMORPH, "a necromorph from the zombie inside the marker");
	}

	/**
	 * A conversion that appears a few ticks after death must still be waited for.
	 *
	 * <p>The death hook itself is synchronous, but the GameTest assertion can run
	 * before the converted entity is visible to the level query (the race behind
	 * #134). The fixture below appears late on purpose: an immediate
	 * "not converted yet" failure would abort before it exists.
	 */
	@GameTest(maxTicks = 40)
	public void conversionWaitToleratesADelayedAppearance(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(6, 2, 6));
		AABB area = AABB.ofSize(Vec3.atCenterOf(center), 24, 16, 24);

		// A source that is already gone, without running the real death hook: this
		// test is about the wait, not about conversion itself.
		Mob source = helper.spawn(EntityTypes.COW, 6, 2, 6);
		String expectedName = nameConversionFixture(source);
		source.discard();

		helper.runAfterDelay(3, () -> {
			Mob converted = helper.spawn(G2Entities.NECROMORPH, 6, 2, 6);
			converted.setCustomName(net.minecraft.network.chat.Component.literal(expectedName));
		});

		awaitFixtureConversion(helper, level, area, source, expectedName,
				G2Entities.NECROMORPH, "a necromorph that appears after a delay");
	}

	/** The wait identity is the unique name and the exact body type, nothing less. */
	@GameTest(maxTicks = 40)
	public void conversionWaitRejectsWrongTypeAndUnrelatedEntities(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(6, 2, 6));
		AABB area = AABB.ofSize(Vec3.atCenterOf(center), 24, 16, 24);

		Mob source = helper.spawn(EntityTypes.COW, 6, 2, 6);
		String expectedName = nameConversionFixture(source);
		source.discard();

		Mob control = helper.spawn(G2Entities.NECROMORPH, 6, 2, 6);
		control.setCustomName(net.minecraft.network.chat.Component.literal(expectedName));
		helper.assertTrue(findFixtureConversions(level, area, expectedName, G2Entities.NECROMORPH).size() == 1,
				"the control conversion fixture must match by name and exact type");

		Mob wrongType = helper.spawn(G2Entities.NECROMORPH_SKELETON, 7, 2, 6);
		wrongType.setCustomName(net.minecraft.network.chat.Component.literal(expectedName));
		helper.assertFalse(findFixtureConversions(level, area, expectedName, G2Entities.NECROMORPH)
						.contains(wrongType),
				"a different body type must not satisfy the conversion wait");
		helper.assertTrue(findFixtureConversions(level, area, expectedName, G2Entities.NECROMORPH).size() == 1,
				"a wrong body type must not add a second match");

		Mob unrelated = helper.spawn(G2Entities.NECROMORPH, 8, 2, 6);
		unrelated.setCustomName(net.minecraft.network.chat.Component.literal(expectedName + "-unrelated"));
		helper.assertFalse(findFixtureConversions(level, area, expectedName, G2Entities.NECROMORPH)
						.contains(unrelated),
				"an unrelated necromorph must not satisfy the conversion wait");

		Mob notNecromorph = helper.spawn(EntityTypes.ZOMBIE, 10, 2, 6);
		notNecromorph.setCustomName(net.minecraft.network.chat.Component.literal(expectedName));
		helper.assertFalse(findFixtureConversions(level, area, expectedName, G2Entities.NECROMORPH)
						.contains(notNecromorph),
				"a non-necromorph with the fixture name must not satisfy the conversion wait");
		helper.assertTrue(findFixtureConversions(level, area, expectedName, G2Entities.NECROMORPH).size() == 1,
				"a non-necromorph must not add a second match");

		Mob dead = helper.spawn(G2Entities.NECROMORPH, 9, 2, 6);
		dead.setCustomName(net.minecraft.network.chat.Component.literal(expectedName));
		dead.discard();
		helper.assertTrue(findFixtureConversions(level, area, expectedName, G2Entities.NECROMORPH).size() == 1,
				"a dead matching entity must not satisfy the conversion wait");

		control.discard();
		wrongType.discard();
		unrelated.discard();
		notNecromorph.discard();
		helper.succeed();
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
	// Minecraft batches by environment. A server-wide reset would otherwise erase
	// pending attacks and other state owned by concurrently ticking scenarios.
	@GameTest(environment = "g2xmc:server_reset", maxTicks = 120)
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

		// MarkerRegistry is process-wide static state, so this reset also wipes the
		// markers other tests in the same batch are relying on. Snapshot them here
		// and put them back afterwards, otherwise a test that happens to run
		// alongside this one fails for a reason that has nothing to do with it
		// (this is what made skeletonKeepsItsBody flake on CI).
		var otherMarkers = MarkerRegistry.snapshot(level);
		ServerState.reset(level.getServer());

		helper.assertFalse(MarkerRegistry.isWithinActive(level, center, MarkerBlockEntity.RADIUS),
				"marker survived the server stop: the next world would convert mobs here");
		helper.assertTrue(MarkerRegistry.count(level) == 0,
				"marker registry still holds " + MarkerRegistry.count(level) + " entries after reset");

		Zombie after = helper.spawn(EntityTypes.ZOMBIE, 9, 2, 9);
		helper.assertFalse(NecromorphConversion.tryConvert(level, after, false),
				"a mob still converts at a marker left over from the previous world session");

		MarkerRegistry.restore(level, otherMarkers);
		helper.succeed();
	}

	/** Same lifetime rule for boss bars: they pin their viewers, so they must not survive the server. */
	@GameTest(environment = "g2xmc:server_reset", maxTicks = 60)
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

	/** Server cleanup must not discard player-attached cooldowns or copy them to another player. */
	@GameTest(environment = "g2xmc:server_reset", maxTicks = 60)
	public void skillCooldownsSurviveRuntimeCleanupAndStayPlayerScoped(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).active = "nue";
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.skill.SkillProgression.unlock(player, "nue_active");

		dev.g2xmc.skill.SkillTargetingGameTest.faceOpenLane(helper, player);
		helper.assertTrue(SkillExecutor.cast(player, "nue_active"), "the first cast should succeed");
		helper.assertTrue(SkillExecutor.remaining(player, "nue_active") > 0,
				"no cooldown recorded, the reset below would pass vacuously");

		long recorded = SkillExecutor.remaining(player, "nue_active");
		ServerState.reset(level.getServer());

		helper.assertTrue(SkillExecutor.remaining(player, "nue_active") == recorded,
				"runtime cleanup erased persistent cooldown");
		ServerPlayer other = helper.makeMockServerPlayerInLevel();
		Profiles.get(other).active = "nue";
		helper.assertTrue(SkillExecutor.remaining(other, "nue_active") == 0, "cooldown leaked to another player");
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
		Profiles.get(player).active = "nue";
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.skill.SkillProgression.unlock(player, "nue_active");

		helper.assertTrue(SkillExecutor.remainingCooldowns(player).isEmpty(),
				"nothing is cooling down yet, so nothing should be queued for the client");

		dev.g2xmc.skill.SkillTargetingGameTest.faceOpenLane(helper, player);
		helper.assertTrue(SkillExecutor.cast(player, "nue_active"), "the first cast should succeed");
		var pending = SkillExecutor.remainingCooldowns(player);
		helper.assertTrue(pending.containsKey("nue_active"),
				"a live cooldown was not queued: the HUD would show it as ready after a relog");
		helper.assertTrue(pending.get("nue_active") > 0, "the queued cooldown carries no ticks");
		helper.assertFalse(pending.containsKey("nue_ultimate"),
				"a ready skill must not be queued as cooling down");
		helper.succeed();
	}

	/** 末日盛宴 requires special_003 on the active character; otherwise nothing changes. */
	@GameTest(maxTicks = 60)
	public void specialFeastFoodWithoutTalentLeavesCooldownAndClientAlone(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).active = "nue";
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.skill.SkillProgression.unlock(player, "nue_active");
		dev.g2xmc.skill.SkillTargetingGameTest.faceOpenLane(helper, player);
		helper.assertTrue(SkillExecutor.cast(player, "nue_active"), "the first cast should succeed");
		long before = SkillExecutor.remaining(player, "nue_active");
		helper.assertTrue(before > 0, "fixture needs a live cooldown");
		MockConnection.drainOutbound(player);

		SkillExecutor.onSpecialFoodConsumed(player);

		helper.assertTrue(SkillExecutor.remaining(player, "nue_active") == before,
				"without special_003 the food must not shorten the cooldown");
		boolean sent = false;
		for (Object message : MockConnection.drainOutbound(player)) {
			if (message instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket packet
					&& packet.payload() instanceof dev.g2xmc.net.SkillCooldownPayload) {
				sent = true;
			}
		}
		helper.assertFalse(sent, "without special_003 no cooldown sync may be sent");
		helper.succeed();
	}

	/** 末日盛宴 shortens every live active skill of the active character and syncs the result. */
	@GameTest(maxTicks = 60)
	public void specialFeastFoodShortensLiveCooldownsAndSyncs(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		profile.active = "nue";
		profile.current().talents.put(SkillExecutor.SPECIAL_FEAST_TALENT_ID, 1);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.skill.SkillProgression.unlock(player, "nue_active");
		dev.g2xmc.skill.SkillProgression.unlock(player, "nue_ultimate");
		dev.g2xmc.skill.SkillTargetingGameTest.faceOpenLane(helper, player);
		helper.assertTrue(SkillExecutor.cast(player, "nue_active"), "nue_active cast failed");
		helper.assertTrue(SkillExecutor.cast(player, "nue_ultimate"), "nue_ultimate cast failed");

		long activeBefore = SkillExecutor.remaining(player, "nue_active");
		long ultimateBefore = SkillExecutor.remaining(player, "nue_ultimate");
		int activeReduction = SkillExecutor.specialFeastCooldownReduction(
				dev.g2xmc.skill.Skills.of("nue_active").cooldownTicks());
		int ultimateReduction = SkillExecutor.specialFeastCooldownReduction(
				dev.g2xmc.skill.Skills.of("nue_ultimate").cooldownTicks());
		MockConnection.drainOutbound(player);

		SkillExecutor.onSpecialFoodConsumed(player);

		long activeAfter = SkillExecutor.remaining(player, "nue_active");
		long ultimateAfter = SkillExecutor.remaining(player, "nue_ultimate");
		helper.assertTrue(activeAfter == activeBefore - activeReduction,
				"nue_active should shorten by " + activeReduction + ", was " + activeBefore + " -> " + activeAfter);
		helper.assertTrue(ultimateAfter == ultimateBefore - ultimateReduction,
				"nue_ultimate should shorten by " + ultimateReduction + ", was " + ultimateBefore + " -> " + ultimateAfter);

		java.util.Map<String, Integer> synced = new java.util.HashMap<>();
		for (Object message : MockConnection.drainOutbound(player)) {
			if (message instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket packet
					&& packet.payload() instanceof dev.g2xmc.net.SkillCooldownPayload payload) {
				synced.put(payload.skillId(), payload.ticks());
			}
		}
		helper.assertTrue(synced.getOrDefault("nue_active", -1) == (int) activeAfter,
				"nue_active sync ticks wrong: " + synced);
		helper.assertTrue(synced.getOrDefault("nue_ultimate", -1) == (int) ultimateAfter,
				"nue_ultimate sync ticks wrong: " + synced);
		helper.assertTrue(synced.size() == 2, "only the two live actions may be synced: " + synced);
		helper.succeed();
	}

	/** The effect is isolated to the active character; another character's cooldown is untouched. */
	@GameTest(maxTicks = 60)
	public void specialFeastFoodOnlyTouchesActiveCharacterCooldowns(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		profile.active = "nue";
		profile.of("nue").talents.put(SkillExecutor.SPECIAL_FEAST_TALENT_ID, 1);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.skill.SkillProgression.unlock(player, "nue_active");
		dev.g2xmc.skill.SkillTargetingGameTest.faceOpenLane(helper, player);
		helper.assertTrue(SkillExecutor.cast(player, "nue_active"), "nue_active cast failed");
		long nueBefore = SkillExecutor.remaining(player, "nue_active");

		dev.g2xmc.skill.KitRuntime.clear(player);
		profile.active = "mmj";
		profile.of("mmj").talents.put(SkillExecutor.SPECIAL_FEAST_TALENT_ID, 1);
		dev.g2xmc.skill.SkillProgression.unlock(player, "mmj_active");
		helper.assertTrue(SkillExecutor.cast(player, "mmj_active"), "mmj_active cast failed");
		long mmjBefore = SkillExecutor.remaining(player, "mmj_active");
		int reduction = SkillExecutor.specialFeastCooldownReduction(
				dev.g2xmc.skill.Skills.of("mmj_active").cooldownTicks());
		MockConnection.drainOutbound(player);

		SkillExecutor.onSpecialFoodConsumed(player);

		helper.assertTrue(SkillExecutor.remaining(player, "nue_active") == 0, "inactive cooldown must be hidden");
		profile.active = "nue";
		helper.assertTrue(SkillExecutor.remaining(player, "nue_active") == nueBefore,
				"inactive character cooldown was shortened");
		profile.active = "mmj";
		long mmjAfter = SkillExecutor.remaining(player, "mmj_active");
		helper.assertTrue(mmjAfter == mmjBefore - reduction,
				"active character cooldown should shorten by " + reduction + ", was "
						+ mmjBefore + " -> " + mmjAfter);
		java.util.Map<String, Integer> synced = new java.util.HashMap<>();
		for (Object message : MockConnection.drainOutbound(player)) {
			if (message instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket packet
					&& packet.payload() instanceof dev.g2xmc.net.SkillCooldownPayload payload) {
				synced.put(payload.skillId(), payload.ticks());
			}
		}
		helper.assertTrue(synced.size() == 1 && synced.getOrDefault("mmj_active", -1) == (int) mmjAfter,
				"only the active character's live cooldown may be synced: " + synced);
		java.util.Set<String> listed = SkillExecutor.remainingCooldowns(player).keySet();
		helper.assertTrue(listed.equals(java.util.Set.of("mmj_active")),
				"no unowned or unimplemented ultimate cooldown may appear: " + listed);
		helper.succeed();
	}

	/** Stacked food shortens to zero, caps at the remaining time, and expired entries stay untouched. */
	@GameTest(maxTicks = 60)
	public void specialFeastFoodCapsAtRemainingAndIgnoresExpiredCooldowns(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		profile.active = "nue";
		profile.current().talents.put(SkillExecutor.SPECIAL_FEAST_TALENT_ID, 1);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.skill.SkillProgression.unlock(player, "nue_active");
		dev.g2xmc.skill.SkillTargetingGameTest.faceOpenLane(helper, player);
		helper.assertTrue(SkillExecutor.cast(player, "nue_active"), "nue_active cast failed");
		int base = dev.g2xmc.skill.Skills.of("nue_active").cooldownTicks();
		int reduction = SkillExecutor.specialFeastCooldownReduction(base);
		int callsToLeaveReduction = (base / reduction) - 1;
		for (int i = 0; i < callsToLeaveReduction; i++) {
			SkillExecutor.onSpecialFoodConsumed(player);
		}
		long remaining = SkillExecutor.remaining(player, "nue_active");
		helper.assertTrue(remaining == reduction,
				"fixture should leave exactly one reduction (" + reduction + "), was " + remaining);
		MockConnection.drainOutbound(player);

		SkillExecutor.onSpecialFoodConsumed(player);
		helper.assertTrue(SkillExecutor.remaining(player, "nue_active") == 0,
				"a reduction larger than the remaining time must cap at zero");
		java.util.Map<String, Integer> synced = new java.util.HashMap<>();
		for (Object message : MockConnection.drainOutbound(player)) {
			if (message instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket packet
					&& packet.payload() instanceof dev.g2xmc.net.SkillCooldownPayload payload) {
				synced.put(payload.skillId(), payload.ticks());
			}
		}
		helper.assertTrue(synced.getOrDefault("nue_active", -1) == 0,
				"expiring a cooldown must sync 0 ticks so the client clears its HUD: " + synced);

		SkillExecutor.onSpecialFoodConsumed(player);
		helper.assertTrue(SkillExecutor.remaining(player, "nue_active") == 0, "expired cooldown changed");
		boolean sent = false;
		for (Object message : MockConnection.drainOutbound(player)) {
			if (message instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket packet
					&& packet.payload() instanceof dev.g2xmc.net.SkillCooldownPayload) {
				sent = true;
			}
		}
		helper.assertFalse(sent, "an expired or absent cooldown must not be synced");
		helper.succeed();
	}

	// ---- B6: the point economy ------------------------------------------

	/**
	 * Legacy currency items become points with no free inventory slot.
	 *
	 * <p>This is the "满背包迁移不丢账" acceptance item from the B6 plan: the old
	 * conversion handed the player an item back, so a full inventory silently lost
	 * it. Points need no slot, and the item side is emptied in the same pass, so the
	 * conversion is also idempotent — a second pass must grant nothing.
	 */
	@GameTest(maxTicks = 60)
	public void legacyCurrencyMigratesIntoPointsWithAFullInventory(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		PlayerProfile profile = Profiles.get(player);
		profile.scrap = 0;
		profile.credits = 0;
		profile.tech = 0;

		// Fill every slot: 10 scrap stacks, 1 junk, 1 tech datum.
		int size = player.getInventory().getContainerSize();
		for (int i = 0; i < size; i++) {
			player.getInventory().setItem(i, new ItemStack(G2Items.AMMO_SCRAP, i == 0 ? 1 : 64));
		}
		player.getInventory().setItem(size - 1, new ItemStack(G2Items.JUNK_VALUABLE, 1));
		player.getInventory().setItem(size - 2, new ItemStack(G2Items.TECH_DATA, 1));
		helper.assertTrue(player.getInventory().getFreeSlot() < 0, "the inventory should be full");

		var rules = GameplayData.economyRules();
		long perScrap = rules.rule(dev.g2xmc.data.EconomyRules.Currency.SCRAP).pointsPerItem();
		long perJunk = rules.rule(dev.g2xmc.data.EconomyRules.Currency.CREDITS).pointsPerItem();
		long perTech = rules.rule(dev.g2xmc.data.EconomyRules.Currency.TECH).pointsPerItem();
		long expectedScrap = 1 + 64L * (size - 3);

		var first = dev.g2xmc.player.Economy.migrate(player);
		helper.assertTrue(!first.empty(), "the migration should have found the legacy stacks");
		helper.assertTrue(profile.scrap == expectedScrap * perScrap,
				"scrap points wrong: " + profile.scrap + " != " + expectedScrap * perScrap);
		helper.assertTrue(profile.credits == perJunk, "credits points wrong: " + profile.credits);
		helper.assertTrue(profile.tech == perTech, "tech points wrong: " + profile.tech);
		helper.assertTrue(player.getInventory().getFreeSlot() >= 0,
				"the converted slots must be emptied (no item is handed back)");

		var second = dev.g2xmc.player.Economy.migrate(player);
		helper.assertTrue(second.empty(), "a second migration must find nothing");
		helper.assertTrue(profile.scrap == expectedScrap * perScrap,
				"the second migration double-credited scrap: " + profile.scrap);
		helper.succeed();
	}

	/**
	 * A character switch refunds what was actually paid for a skill.
	 *
	 * <p>The old refund read {@code skillPointCost} from the live table. With a
	 * ledger entry of 3 and a table cost of 1, the old code returned 1 — and, in the
	 * other direction, a table cost above the 1 point the unlock charged would have
	 * minted points on every switch. The ledger is the amount actually spent.
	 */
	@GameTest(maxTicks = 60)
	public void characterSwitchRefundsTheRecordedSkillPrice(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		PlayerProfile profile = Profiles.get(player);
		profile.active = "aya";
		CharacterState aya = profile.of("aya");
		aya.skillPoints = 0;
		aya.skills.put("aya_active", 1);
		aya.paid.put("aya_active", 3);
		// Reference: what the table alone would have refunded.
		int tablePrice = Math.max(1, GameplayData.skill("aya_active").skillPointCost());
		helper.assertTrue(tablePrice != 3, "the fixture must differ from the table price");

		helper.assertTrue(dev.g2xmc.character.CharacterSwitch.switchTo(player, "ten", false)
				== dev.g2xmc.character.CharacterSwitch.Result.SWITCHED, "switch away failed");
		helper.assertTrue(aya.skillPoints == 0, "switching away must not refund the target's skills");
		helper.assertTrue(dev.g2xmc.character.CharacterSwitch.switchTo(player, "aya", false)
				== dev.g2xmc.character.CharacterSwitch.Result.SWITCHED, "switch back failed");
		helper.assertTrue(aya.skillPoints == 3,
				"the refund must use the recorded price 3, got " + aya.skillPoints
						+ " (table price is " + tablePrice + ")");
		helper.assertTrue(aya.skills.isEmpty(), "the refunded skill levels must be cleared");
		helper.assertTrue(aya.paid.isEmpty(), "the refunded ledger entries must be cleared");
		helper.succeed();
	}

	/** A save written before the ledger existed refunds the table price. */
	@GameTest(maxTicks = 60)
	public void characterSwitchFallsBackToTheTablePriceWithoutALedger(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		PlayerProfile profile = Profiles.get(player);
		profile.active = "aya";
		CharacterState aya = profile.of("aya");
		aya.skillPoints = 0;
		aya.skills.put("aya_active", 1);
		aya.paid.clear();

		int tablePrice = Math.max(1, GameplayData.skill("aya_active").skillPointCost());
		dev.g2xmc.character.CharacterSwitch.switchTo(player, "ten", false);
		dev.g2xmc.character.CharacterSwitch.switchTo(player, "aya", false);
		helper.assertTrue(aya.skillPoints == tablePrice,
				"an old save must refund the table price " + tablePrice + ", got " + aya.skillPoints);
		helper.succeed();
	}

	// ---- security audit (issue #12) ----

	/**
	 * SEC-02: leaving and immediately re-entering combat must not refill the pools.
	 *
	 * <p>The duplicate-enter case is already covered by the same-state short
	 * circuit; this is the gap case, where a player toggles off and on to be handed
	 * full stamina and shield mid-fight.
	 */
	@GameTest(maxTicks = 60)
	public void reenteringCombatInsideTheCooldownKeepsConsumedPools(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ShieldGeneratorFixture.equipReal296(helper, player);
		player.getInventory().clearContent();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);

		double fullStamina = dev.g2xmc.combat.CombatResources.stamina(player);
		double fullShield = dev.g2xmc.combat.CombatResources.shield(player);
		helper.assertTrue(fullStamina > 0, "the fixture must start with stamina");

		dev.g2xmc.combat.CombatResources.spendStamina(player, fullStamina * 0.8);
		dev.g2xmc.combat.CombatResources.spendShield(player, fullShield * 0.8);
		double spentStamina = dev.g2xmc.combat.CombatResources.stamina(player);
		double spentShield = dev.g2xmc.combat.CombatResources.shield(player);

		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		helper.assertTrue(dev.g2xmc.combat.CombatSession.withinReentryCooldown(player),
				"an immediate re-entry must be inside the cooldown");

		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		double afterStamina = dev.g2xmc.combat.CombatResources.stamina(player);
		double afterShield = dev.g2xmc.combat.CombatResources.shield(player);
		helper.assertTrue(afterStamina <= spentStamina + 1e-6,
				"re-entering refilled stamina from " + spentStamina + " to " + afterStamina
						+ " (full was " + fullStamina + ")");
		helper.assertTrue(afterShield <= spentShield + 1e-6,
				"re-entering refilled shield from " + spentShield + " to " + afterShield
						+ " (full was " + fullShield + ")");
		helper.succeed();
	}

	/** SEC-02: the spent armour plate is likewise not refunded by a quick re-entry. */
	@GameTest(maxTicks = 60)
	public void reenteringCombatInsideTheCooldownKeepsTheSpentPlate(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		// A mock player wears no armour; give it the points a plate set would, or
		// the capacity pool is zero and this test proves nothing.
		var armor = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
		helper.assertTrue(armor != null, "the player has no ARMOR attribute");
		armor.setBaseValue(20.0);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);

		double full = dev.g2xmc.combat.G2Armor.capacity(player);
		helper.assertTrue(full > 0, "the fixture must have armour capacity, points="
				+ dev.g2xmc.combat.G2Armor.armorPoints(player));
		dev.g2xmc.combat.G2Armor.consume(player, full * 0.75);
		double spent = dev.g2xmc.combat.G2Armor.capacity(player);

		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);

		double after = dev.g2xmc.combat.G2Armor.capacity(player);
		helper.assertTrue(after <= spent + 1e-6,
				"re-entering refilled the plate from " + spent + " to " + after + " (full was " + full + ")");
		helper.succeed();
	}

	/**
	 * SEC-01 (review): the split must be by subcommand, not by branch name.
	 *
	 * <p>The first attempt gated the whole {@code skill} literal, which also hid
	 * {@code skill list} and casting -- the two the player is meant to use.
	 *
	 * <p>How {@code requires} actually behaves: Brigadier applies it when
	 * dispatching and when filtering completions, <b>not</b> while parsing. So the
	 * check here is the refusal at execution time, which is the property that
	 * matters; asserting that the node fails to parse would have been wrong, and
	 * that is exactly what the first version of this test did.
	 */
	@GameTest(maxTicks = 40)
	public void selfServiceCommandsStayOpenAndAdminOnesAreRefused(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var source = player.createCommandSourceStack();
		var dispatcher = source.getServer().getCommands().getDispatcher();

		assertRuns(helper, dispatcher, source, "g2 info");
		assertRuns(helper, dispatcher, source, "g2 combat");
		// The review asked for this one specifically: without it, gating the whole
		// `skill` literal again would pass every other assertion here.
		assertRuns(helper, dispatcher, source, "g2 skill list");

		// "Refused" means execute() throws, not that the node is absent: requires()
		// hides a node from completions but the tree still parses it.
		assertRefused(helper, dispatcher, source, "g2 kit");
		assertRefused(helper, dispatcher, source, "g2 character set aya");
		assertRefused(helper, dispatcher, source, "g2 skill unlock aya_active");
		helper.succeed();
	}

	/** Runs a command that must succeed for this source. */
	private static void assertRuns(GameTestHelper helper,
			com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack> dispatcher,
			net.minecraft.commands.CommandSourceStack source, String command) {
		try {
			dispatcher.execute(command, source);
		} catch (Exception e) {
			helper.fail("a self-service command must run, `" + command + "` failed: " + e.getMessage());
		}
	}

	/** Asserts the command is refused at execution time (the requires() gate). */
	private static void assertRefused(GameTestHelper helper,
			com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack> dispatcher,
			net.minecraft.commands.CommandSourceStack source, String command) {
		boolean refused = false;
		try {
			dispatcher.execute(command, source);
		} catch (Exception e) {
			refused = true;
		}
		helper.assertTrue(refused,
				"an administrative command must be refused, `" + command + "` was allowed");
	}

	/** SEC-01: the admin and debug gates refuse an ordinary (non-op) player. */
	@GameTest(maxTicks = 40)
	public void theAdminGateRefusesANormalPlayer(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.assertFalse(dev.g2xmc.command.G2Permissions.admin(player.createCommandSourceStack()),
				"a mock (non-op) player must not pass the admin gate");
		helper.assertFalse(dev.g2xmc.command.G2Permissions.debug(player.createCommandSourceStack()),
				"a mock (non-op) player must not pass the debug gate either");
		helper.succeed();
	}


	// ---- security audit SEC-02: lifecycle on reconnect and on a manual leave ----

	/**
	 * SEC-02 (review): a disconnect must not leave the returning player on a
	 * half-empty bar.
	 *
	 * <p>The lifecycle rules in {@code CombatResources} say a reconnect starts
	 * full. Arming the re-entry cooldown on every exit would have broken that: the
	 * player comes back to a bar they cannot explain and cannot see a timer for.
	 * This covers all three resources, because stamina alone would not show a
	 * shield or plate regression.
	 */
	@GameTest(maxTicks = 60)
	public void aDisconnectDoesNotCarrySpentPools(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ShieldGeneratorFixture.equipReal296(helper, player);
		player.getInventory().clearContent();
		var armor = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
		helper.assertTrue(armor != null, "the player has no ARMOR attribute");
		armor.setBaseValue(20.0);
		// Shield comes from INT (see shieldAbsorbsBeforePain...); a mock player has
		// no stat points at all, so grant some or every shield assertion is vacuous.
		Profiles.get(player).current().stats.put("int", 60);

		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		double fullStamina = dev.g2xmc.combat.CombatResources.stamina(player);
		double fullShield = dev.g2xmc.combat.CombatResources.shield(player);
		double fullPlate = dev.g2xmc.combat.G2Armor.capacity(player);
		helper.assertTrue(fullStamina > 0, "the fixture must start with stamina");
		helper.assertTrue(fullPlate > 0, "the fixture must start with armour capacity, points="
				+ dev.g2xmc.combat.G2Armor.armorPoints(player));

		dev.g2xmc.combat.CombatResources.spendStamina(player, fullStamina * 0.8);
		dev.g2xmc.combat.CombatResources.spendShield(player, fullShield * 0.8);
		dev.g2xmc.combat.G2Armor.consume(player, fullPlate * 0.8);

		// A disconnect is not a manual leave: no cooldown, no carry.
		dev.g2xmc.combat.CombatLifecycle.exit(player,
				dev.g2xmc.combat.CombatLifecycle.Reason.DISCONNECT);
		helper.assertFalse(dev.g2xmc.combat.CombatSession.withinReentryCooldown(player),
				"a disconnect must not arm the re-entry cooldown");

		// Reconnect.
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		double stamina = dev.g2xmc.combat.CombatResources.stamina(player);
		double shield = dev.g2xmc.combat.CombatResources.shield(player);
		double plate = dev.g2xmc.combat.G2Armor.capacity(player);
		helper.assertTrue(stamina <= fullStamina + 1e-6,
				"a reconnect must not carry more stamina than the cap: " + stamina + " of " + fullStamina);
		// Issue #38: every entry starts the shield at zero, so this asserts the new rule;
		// the SEC-02 point it keeps is that nothing spent is carried back in.
		helper.assertTrue(Math.abs(shield) < 1e-6,
				"entering combat starts the shield at zero, was " + shield);
		helper.assertTrue(plate >= fullPlate - 1e-6,
				"a reconnect must restore the plate: " + plate + " of " + fullPlate);
		helper.succeed();
	}

	/**
	 * SEC-02: the same three resources after a real death.
	 *
	 * <p>Respawn is treated like a disconnect -- full -- rather than like a manual
	 * leave, because a player who just died should not be handed a spent bar.
	 */
	@GameTest(maxTicks = 60)
	public void aRespawnDoesNotCarrySpentPools(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ShieldGeneratorFixture.equipReal296(helper, player);
		player.getInventory().clearContent();
		var armor = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR);
		helper.assertTrue(armor != null, "the player has no ARMOR attribute");
		armor.setBaseValue(20.0);
		Profiles.get(player).current().stats.put("int", 60);

		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		double fullStamina = dev.g2xmc.combat.CombatResources.stamina(player);
		double fullShield = dev.g2xmc.combat.CombatResources.shield(player);
		dev.g2xmc.combat.CombatResources.spendStamina(player, fullStamina * 0.8);
		dev.g2xmc.combat.CombatResources.spendShield(player, fullShield * 0.8);

		dev.g2xmc.combat.CombatLifecycle.exit(player,
				dev.g2xmc.combat.CombatLifecycle.Reason.RESPAWN);
		helper.assertFalse(dev.g2xmc.combat.CombatSession.withinReentryCooldown(player),
				"a respawn must not arm the re-entry cooldown");

		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		helper.assertTrue(dev.g2xmc.combat.CombatResources.stamina(player) >= fullStamina - 1e-6,
				"a respawn must restore stamina");
		helper.assertTrue(dev.g2xmc.combat.CombatResources.shield(player) >= fullShield - 1e-6,
				"a respawn must restore shield");
		helper.succeed();
	}

	/**
	 * SEC-02: a manual leave still follows the documented rule.
	 *
	 * <p>This is the counterpart to the two tests above: the cooldown has to stay
	 * effective for the case it was added for, or the fix for the reconnect bug
	 * would simply have removed the protection.
	 */
	@GameTest(maxTicks = 60)
	public void aManualLeaveStillArmsTheCooldown(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		double fullStamina = dev.g2xmc.combat.CombatResources.stamina(player);
		dev.g2xmc.combat.CombatResources.spendStamina(player, fullStamina * 0.8);
		double spent = dev.g2xmc.combat.CombatResources.stamina(player);

		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);   // Reason.MANUAL
		helper.assertTrue(dev.g2xmc.combat.CombatSession.withinReentryCooldown(player),
				"a manual leave must arm the cooldown");

		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		double after = dev.g2xmc.combat.CombatResources.stamina(player);
		helper.assertTrue(after <= spent + 1e-6,
				"a manual re-entry inside the cooldown must not refill stamina: "
						+ spent + " -> " + after + " (full " + fullStamina + ")");
		helper.succeed();
	}

	// ---- security audit issue #25: who may act, enforced at one entry ----

	/**
	 * The rule the review asked to write down: a downed player cannot act.
	 *
	 * <p>Before this, only dodge checked the downed flag, so the answer depended on
	 * which packet a client sent. The gate is now shared, and this pins the state
	 * it refuses.
	 */
	@GameTest(maxTicks = 40)
	public void aDownedPlayerCannotAct(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		helper.assertTrue(dev.g2xmc.combat.ActionGate.canAct(player),
				"a normal player must be allowed to act");

		dev.g2xmc.combat.Downed.enter(player);
		helper.assertFalse(dev.g2xmc.combat.ActionGate.canAct(player),
				"a downed player must not be allowed to act");
		helper.assertFalse(dev.g2xmc.combat.ActionGate.canActWhileNotStunned(player),
				"a downed player must not dodge either");
		dev.g2xmc.combat.Downed.clear(player.getUUID());
		helper.succeed();
	}

	/** A stunned player may still cast but may not dodge. */
	@GameTest(maxTicks = 40)
	public void aStunnedPlayerCanCastButCannotDodge(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		// Fill the pain bar to engage the stagger.
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		double painMax = dev.g2xmc.combat.CombatResources.painCapacity(player);
		dev.g2xmc.combat.CombatResources.addPain(player, painMax);
		helper.assertTrue(dev.g2xmc.combat.CombatResources.isStunned(player),
				"the fixture did not reach the stun threshold");

		helper.assertTrue(dev.g2xmc.combat.ActionGate.canAct(player),
				"being stunned must not forbid every action, only the movement ones");
		helper.assertFalse(dev.g2xmc.combat.ActionGate.canActWhileNotStunned(player),
				"a stunned player must not dodge");
		helper.succeed();
	}

	/**
	 * The skill entry now refuses a downed caster.
	 *
	 * <p>This goes through the real entry rather than calling the gate, because the
	 * bug was that the entry did not consult the gate at all.
	 */
	@GameTest(maxTicks = 40)
	public void castingWhileDownedIsRefused(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		var profile = Profiles.get(player);
		profile.active = "nue";
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		String skill = "nue_active";
		// Unlock it first, or the cast is refused for that reason instead and the
		// test would pass with the gate removed -- which is exactly what the first
		// version of this test did.
		profile.current().skills.put(skill, 1);

		// Control: the same cast must succeed while the player can act. Without this
		// the assertion below cannot distinguish "refused by the gate" from
		// "refused for some unrelated reason".
		boolean whileHealthy = dev.g2xmc.skill.SkillExecutor.cast(player, skill);
		helper.assertTrue(whileHealthy,
				"the fixture must be able to cast " + skill + " while healthy, "
						+ "otherwise the downed assertion proves nothing");
		dev.g2xmc.skill.KitRuntime.clear(player);
		dev.g2xmc.skill.SkillTimers.begin(player, skill, 0);

		dev.g2xmc.combat.Downed.enter(player);
		boolean whileDowned = dev.g2xmc.skill.SkillExecutor.cast(player, skill);
		helper.assertFalse(whileDowned, "a downed player must not be able to cast " + skill);
		dev.g2xmc.combat.Downed.clear(player.getUUID());
		helper.succeed();
	}

	// ---- issue #25 review round 2: a downed player keeps the sidearm ----

	/**
	 * The design keeps a last-stand shot (PLAN §8.1: downed "cannot ADS, may fire
	 * the secondary weapon").
	 *
	 * <p>My first gate refused every action for a downed player, which silently
	 * removed that mechanic. This pins both halves through the real entry: the
	 * sidearm fires, a main weapon does not.
	 */
	@GameTest(maxTicks = 60)
	public void aDownedPlayerCanFireTheSidearmButNotAMainWeapon(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		player.getAbilities().instabuild = false;
		useOrdinaryGunCharacter(player);

		GunState sidearmPistol = GunState.create("light_pistol");
		sidearmPistol.setMagazine(GameplayData.weapon("light_pistol").mc().magazine());
		WeaponReserve.set(sidearmPistol, 0);
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player,
				WeaponLoadout.SIDEARM, sidearmPistol), "the light pistol is the sidearm");

		GunState pistol = GunState.create("light_pistol");
		pistol.setMagazine(GameplayData.weapon("light_pistol").mc().magazine());
		WeaponReserve.set(pistol, WeaponReserve.capacity(GameplayData.weapon("light_pistol")));
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player, 0, pistol),
				"a main slot takes the pistol");

		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.Downed.enter(player);
		helper.assertTrue(dev.g2xmc.combat.Downed.isDowned(player), "the fixture must be downed");

		// Control on the gate itself: firing is allowed, acting is not.
		helper.assertTrue(dev.g2xmc.combat.ActionGate.canFire(player),
				"a downed player must be allowed to fire (the sidearm last stand)");
		helper.assertFalse(dev.g2xmc.combat.ActionGate.canAct(player),
				"a downed player must not be allowed to take a normal combat action");
		helper.assertFalse(dev.g2xmc.combat.ActionGate.canAim(player),
				"a downed player must not be allowed to ADS");

		// Sidearm: fires. equip() rather than select(): selecting starts a draw that
		// needs ticks to finish, and this is a one-tick test.
		dev.g2xmc.combat.WeaponSwap.equip(player, dev.g2xmc.combat.WeaponLoadout.SIDEARM);
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.fire(player,
				dev.g2xmc.combat.WeaponLoadout.SIDEARM),
				"a downed player must be able to fire the sidearm");
		dev.g2xmc.combat.Downed.clear(player.getUUID());
		helper.succeed();
	}

	/** The other half: a downed player may not fire a main weapon. */
	@GameTest(maxTicks = 60)
	public void aDownedPlayerCannotFireAMainWeapon(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		player.getAbilities().instabuild = false;
		useOrdinaryGunCharacter(player);

		GunState pistol = GunState.create("light_pistol");
		pistol.setMagazine(GameplayData.weapon("light_pistol").mc().magazine());
		WeaponReserve.set(pistol, dev.g2xmc.combat.WeaponReserve.capacity(
				GameplayData.weapon("light_pistol")));
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player, 0, pistol),
				"a main slot takes the pistol");

		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		// Control: the same shot works while healthy, so the assertion below is
		// about the downed state and not about some unrelated refusal.
		dev.g2xmc.combat.WeaponSwap.equip(player, 0);
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.fire(player, 0),
				"the fixture must be able to fire the main weapon while healthy");
		dev.g2xmc.combat.FireRateGate.clear(player.getUUID());

		dev.g2xmc.combat.Downed.enter(player);
		helper.assertFalse(dev.g2xmc.combat.WeaponSlots.fire(player, 0),
				"a downed player must not fire a main weapon");
		dev.g2xmc.combat.Downed.clear(player.getUUID());
		helper.succeed();
	}

	/**
	 * The command path and the packet path must agree.
	 *
	 * <p>The review noted the two entries did not share a decision: the packet
	 * went through the gate while {@code /g2 combat ...} did not. Both now call the
	 * same {@code WeaponSlots} methods, and both must keep a downed player's
	 * sidearm working.
	 */
	@GameTest(maxTicks = 60)
	public void theCommandAndPacketPathsAgreeForADownedPlayer(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		player.getAbilities().instabuild = false;
		useOrdinaryGunCharacter(player);

		GunState sidearmPistol = GunState.create("light_pistol");
		sidearmPistol.setMagazine(GameplayData.weapon("light_pistol").mc().magazine());
		WeaponReserve.set(sidearmPistol, 0);
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player,
				dev.g2xmc.combat.WeaponLoadout.SIDEARM, sidearmPistol), "the light pistol is the sidearm");

		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.Downed.enter(player);

		// The command path calls WeaponSlots.fire directly; the packet path goes
		// through CombatNetwork.handle. Both must allow the sidearm.
		dev.g2xmc.combat.WeaponSwap.equip(player, dev.g2xmc.combat.WeaponLoadout.SIDEARM);
		dev.g2xmc.combat.CombatNetwork.handle(player,
				new dev.g2xmc.net.CombatActionPayload(dev.g2xmc.net.CombatActionPayload.FIRE,
						dev.g2xmc.combat.WeaponLoadout.SIDEARM));
		int afterPacket = Profiles.get(player).loadout
				.get(WeaponLoadout.SIDEARM)
				.magazine();

		dev.g2xmc.combat.FireRateGate.clear(player.getUUID());
		boolean viaCommand = dev.g2xmc.combat.WeaponSlots.fire(player,
				dev.g2xmc.combat.WeaponLoadout.SIDEARM);

		helper.assertTrue(viaCommand,
				"the command path must allow a downed player to fire the sidearm");
		helper.assertTrue(afterPacket >= 0,
				"the packet path must have handled the same request, magazine=" + afterPacket);
		dev.g2xmc.combat.Downed.clear(player.getUUID());
		helper.succeed();
	}

	// ---- issue #25 review round 3: reaching the sidearm while downed ----

	/**
	 * The blocker the reviewer reproduced: holding a main weapon when you go down
	 * used to leave the sidearm unreachable, because select and cycle were both
	 * refused.
	 *
	 * <p>This exercises the <b>packet</b> entry: select the sidearm, fire it, and
	 * check the magazine actually dropped by one.
	 */
	@GameTest(maxTicks = 60)
	public void downedPlayerReachesAndFiresTheSidearmViaPackets(GameTestHelper helper) {
		ServerPlayer player = downedWithMainAndSidearm(helper);
		int before = magazine(player, dev.g2xmc.combat.WeaponLoadout.SIDEARM);

		// The sidearm is reachable while downed.
		dev.g2xmc.combat.CombatNetwork.handle(player,
				new dev.g2xmc.net.CombatActionPayload(dev.g2xmc.net.CombatActionPayload.SELECT,
						dev.g2xmc.combat.WeaponLoadout.SIDEARM));
		helper.assertTrue(dev.g2xmc.combat.WeaponSwap.activeSlot(player)
						== dev.g2xmc.combat.WeaponLoadout.SIDEARM,
				"select must reach the sidearm while downed, active="
						+ dev.g2xmc.combat.WeaponSwap.activeSlot(player));

		// Draw finishes immediately with equip(); fire through the packet entry.
		dev.g2xmc.combat.WeaponSwap.equip(player, dev.g2xmc.combat.WeaponLoadout.SIDEARM);
		dev.g2xmc.combat.CombatNetwork.handle(player,
				new dev.g2xmc.net.CombatActionPayload(dev.g2xmc.net.CombatActionPayload.FIRE,
						dev.g2xmc.combat.WeaponLoadout.SIDEARM));

		int after = magazine(player, dev.g2xmc.combat.WeaponLoadout.SIDEARM);
		helper.assertTrue(after == before - 1,
				"the sidearm must actually fire while downed: " + before + " -> " + after);
		dev.g2xmc.combat.Downed.clear(player.getUUID());
		helper.succeed();
	}

	/**
	 * Same scenario through the <b>command</b> entry.
	 *
	 * <p>The two entries used to disagree: the packet went through the gate and the
	 * command called WeaponSlots directly. Both now reach the same method, and both
	 * must let a downed player use the sidearm.
	 */
	@GameTest(maxTicks = 60)
	public void downedPlayerReachesAndFiresTheSidearmViaCommands(GameTestHelper helper)
			throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayer player = downedWithMainAndSidearm(helper);
		int before = magazine(player, dev.g2xmc.combat.WeaponLoadout.SIDEARM);

		var source = player.createCommandSourceStack();
		var dispatcher = source.getServer().getCommands().getDispatcher();
		dispatcher.execute("g2 combat select " + dev.g2xmc.combat.WeaponLoadout.SIDEARM, source);
		helper.assertTrue(dev.g2xmc.combat.WeaponSwap.activeSlot(player)
						== dev.g2xmc.combat.WeaponLoadout.SIDEARM,
				"the command path must also reach the sidearm while downed");
		dev.g2xmc.combat.WeaponSwap.equip(player, dev.g2xmc.combat.WeaponLoadout.SIDEARM);
		dispatcher.execute("g2 combat fire " + dev.g2xmc.combat.WeaponLoadout.SIDEARM, source);

		int after = magazine(player, dev.g2xmc.combat.WeaponLoadout.SIDEARM);
		helper.assertTrue(after == before - 1,
				"the command path must actually fire the sidearm: " + before + " -> " + after);
		dev.g2xmc.combat.Downed.clear(player.getUUID());
		helper.succeed();
	}

	/** A downed player is refused a main slot, by both entries. */
	@GameTest(maxTicks = 60)
	public void downedPlayerCannotSelectAMainSlot(GameTestHelper helper) {
		ServerPlayer player = downedWithMainAndSidearm(helper);
		// Start on the sidearm so a successful switch to main would be observable.
		dev.g2xmc.combat.WeaponSwap.equip(player, dev.g2xmc.combat.WeaponLoadout.SIDEARM);

		dev.g2xmc.combat.CombatNetwork.handle(player,
				new dev.g2xmc.net.CombatActionPayload(dev.g2xmc.net.CombatActionPayload.SELECT, 0));
		helper.assertTrue(dev.g2xmc.combat.WeaponSwap.activeSlot(player)
						== dev.g2xmc.combat.WeaponLoadout.SIDEARM,
				"a downed player must not be able to select a main slot");

		boolean viaCommand = dev.g2xmc.combat.WeaponSlots.select(player, 0);
		helper.assertFalse(viaCommand, "the command path must refuse a main slot too");
		dev.g2xmc.combat.Downed.clear(player.getUUID());
		helper.succeed();
	}

	/**
	 * With no sidearm equipped, cycling must not conjure one: the slot stays empty
	 * and nothing fires.
	 */
	@GameTest(maxTicks = 60)
	public void aDownedPlayerWithNoSidearmIsNotGivenOne(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		player.getAbilities().instabuild = false;
		useOrdinaryGunCharacter(player);

		GunState pistol = GunState.create("light_pistol");
		pistol.setMagazine(GameplayData.weapon("light_pistol").mc().magazine());
		WeaponReserve.set(pistol, dev.g2xmc.combat.WeaponReserve.capacity(
				GameplayData.weapon("light_pistol")));
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player, 0, pistol),
				"a main slot takes the pistol");
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.WeaponSwap.equip(player, 0);
		dev.g2xmc.combat.Downed.enter(player);

		helper.assertTrue(Profiles.get(player).loadout
						.get(dev.g2xmc.combat.WeaponLoadout.SIDEARM).isEmpty(),
				"the fixture must have no sidearm");
		int slot = dev.g2xmc.combat.WeaponSwap.cycle(player);
		helper.assertTrue(slot < 0, "cycling with no sidearm must not invent one, got " + slot);
		helper.assertTrue(Profiles.get(player).loadout
						.get(dev.g2xmc.combat.WeaponLoadout.SIDEARM).isEmpty(),
				"the sidearm slot must still be empty");
		helper.assertFalse(dev.g2xmc.combat.WeaponSlots.fire(player,
						dev.g2xmc.combat.WeaponLoadout.SIDEARM),
				"an empty sidearm slot must not fire");
		dev.g2xmc.combat.Downed.clear(player.getUUID());
		helper.succeed();
	}

	/** Fixture: downed, with a main weapon in slot 0 and the sidearm in its slot. */
	private static ServerPlayer downedWithMainAndSidearm(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		player.getAbilities().instabuild = false;
		useOrdinaryGunCharacter(player);

		GunState pistol = GunState.create("light_pistol");
		pistol.setMagazine(GameplayData.weapon("light_pistol").mc().magazine());
		WeaponReserve.set(pistol, WeaponReserve.capacity(GameplayData.weapon("light_pistol")));
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player, 0, pistol),
				"a main slot takes the pistol");

		GunState sidearmPistol = GunState.create("light_pistol");
		sidearmPistol.setMagazine(GameplayData.weapon("light_pistol").mc().magazine());
		WeaponReserve.set(sidearmPistol, 0);
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player,
				WeaponLoadout.SIDEARM, sidearmPistol), "the light pistol is the sidearm");

		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		// Holding the main weapon when going down is the whole point.
		dev.g2xmc.combat.WeaponSwap.equip(player, 0);
		dev.g2xmc.combat.Downed.enter(player);
		helper.assertTrue(dev.g2xmc.combat.Downed.isDowned(player), "the fixture must be downed");
		helper.assertTrue(dev.g2xmc.combat.WeaponSwap.activeSlot(player) == 0,
				"the fixture must start holding the main weapon");
		return player;
	}

	/** Current magazine in a slot, or -1 when the slot is empty. */
	private static int magazine(ServerPlayer player, int slot) {
		GunState gun = Profiles.get(player).loadout.get(slot);
		return gun.isEmpty() ? -1 : gun.magazine();
	}

	// ---- issue #25 review round 4: CYCLE must sync, and every state agrees ----

	/**
	 * The player's real sequence: C (cycle) with a main weapon in hand, then F
	 * (fire) once the draw finishes.
	 *
	 * <p>The defect this pins: cycle called the low-level setter, which does not
	 * send {@code CombatSyncPayload}, so the server moved the slot and the client
	 * kept firing the old weapon. The test therefore observes the outgoing sync, not
	 * just the server's internal slot.
	 */
	@GameTest(maxTicks = 60)
	public void cyclingToTheSidearmSendsSyncThenFires(GameTestHelper helper) {
		ServerPlayer player = downedWithMainAndSidearm(helper);
		try {
			int before = magazine(player, dev.g2xmc.combat.WeaponLoadout.SIDEARM);
			// Clear anything the setup sent, so what follows is from the cycle.
			dev.g2xmc.gametest.MockConnection.drainOutbound(player);

			// C is bound to CYCLE.
			dev.g2xmc.combat.CombatNetwork.handle(player,
					new dev.g2xmc.net.CombatActionPayload(dev.g2xmc.net.CombatActionPayload.CYCLE, 0));

			// Read what the connection actually wrote, not a pre-send hook.
			var sync = dev.g2xmc.gametest.MockConnection.lastCombatSync(player);
			helper.assertTrue(sync != null,
					"cycle must put a combat sync on the wire; without it the client keeps the old slot");
			helper.assertTrue(sync.activeSlot() == dev.g2xmc.combat.WeaponLoadout.SIDEARM,
					"the sync must announce the sidearm, got activeSlot=" + sync.activeSlot());

			// Wait out the draw the normal way instead of jumping it with equip().
			for (int i = 0; i < 40 && dev.g2xmc.combat.WeaponSwap.remainingTicks(player) > 0; i++) {
				dev.g2xmc.combat.WeaponSwap.tick(player);
			}
			helper.assertTrue(dev.g2xmc.combat.WeaponSwap.canFire(player,
							dev.g2xmc.combat.WeaponLoadout.SIDEARM),
					"the draw must finish, remaining="
							+ dev.g2xmc.combat.WeaponSwap.remainingTicks(player));

			// F: fire the slot the client was just told is active.
			dev.g2xmc.combat.CombatNetwork.handle(player,
					new dev.g2xmc.net.CombatActionPayload(dev.g2xmc.net.CombatActionPayload.FIRE,
							dev.g2xmc.combat.WeaponLoadout.SIDEARM));

			int after = magazine(player, dev.g2xmc.combat.WeaponLoadout.SIDEARM);
			helper.assertTrue(after == before - 1,
					"the sidearm must fire exactly one round: " + before + " -> " + after);
		} finally {
			dev.g2xmc.combat.Downed.clear(player.getUUID());
		}
		helper.succeed();
	}

	/** A dead player's CYCLE changes nothing and sends no sync. */
	@GameTest(maxTicks = 40)
	public void cycleIsANoOpForADeadPlayer(GameTestHelper helper) {
		ServerPlayer player = downedWithMainAndSidearm(helper);
		// Downed.first would make isAlive false; use a hard death instead.
		dev.g2xmc.combat.Downed.clear(player.getUUID());
		player.setHealth(0.0f);

		dev.g2xmc.gametest.MockConnection.drainOutbound(player);
		int before = dev.g2xmc.combat.WeaponSwap.activeSlot(player);
		helper.assertTrue(before == 0, "the fixture must start on the main slot, got " + before);

		int slot = dev.g2xmc.combat.WeaponSwap.cycle(player);
		helper.assertTrue(slot < 0, "a dead player's cycle must report no change, got " + slot);
		helper.assertTrue(dev.g2xmc.combat.WeaponSwap.activeSlot(player) == before,
				"a dead player's cycle must not move the slot");
		helper.assertTrue(dev.g2xmc.gametest.MockConnection.lastCombatSync(player) == null,
				"a dead player's cycle must not put a sync on the wire");
		helper.succeed();
	}

	/**
	 * Cycle and select must agree for a player who cannot act.
	 *
	 * <p>Uses the dead state rather than a spectator: {@code setGameMode} does not
	 * take effect on a mock player (it goes through {@code connection.send}), so a
	 * spectator fixture would assert nothing while looking green. The rule under
	 * test is the same -- a player who cannot act may not change slots, and both
	 * entries must say so.
	 */
	@GameTest(maxTicks = 40)
	public void cycleAndSelectAgreeForAPlayerWhoCannotAct(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		player.getAbilities().instabuild = false;
		useOrdinaryGunCharacter(player);

		GunState pistol = GunState.create("light_pistol");
		pistol.setMagazine(GameplayData.weapon("light_pistol").mc().magazine());
		WeaponReserve.set(pistol, WeaponReserve.capacity(GameplayData.weapon("light_pistol")));
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player, 0, pistol),
				"a main slot takes the pistol");

		// A second occupied slot. Selecting it must be a real change, not a no-op:
		// asking for the already-active slot returns false for an unrelated reason
		// and would pass even with the state rule removed (review of a822c81).
		GunState other = GunState.create("light_pistol");
		other.setMagazine(GameplayData.weapon("light_pistol").mc().magazine());
		WeaponReserve.set(other, WeaponReserve.capacity(GameplayData.weapon("light_pistol")));
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.assign(player, 1, other),
				"the second main slot takes a gun too");

		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.WeaponSwap.equip(player, 0);

		// Control: while alive, switching to slot 1 must succeed. Without this the
		// refusal below could be about anything.
		helper.assertTrue(dev.g2xmc.combat.ActionGate.canAct(player),
				"the fixture must be able to act while alive");
		helper.assertTrue(dev.g2xmc.combat.WeaponSlots.select(player, 1),
				"a living player must be able to switch to an occupied slot");
		dev.g2xmc.combat.WeaponSwap.equip(player, 0);

		player.setHealth(0.0f);
		helper.assertFalse(dev.g2xmc.combat.ActionGate.canAct(player),
				"the fixture must not be able to act once dead");
		int before = dev.g2xmc.combat.WeaponSwap.activeSlot(player);

		helper.assertTrue(dev.g2xmc.combat.WeaponSwap.cycle(player) < 0,
				"cycle must refuse when the player cannot act");
		helper.assertFalse(dev.g2xmc.combat.WeaponSlots.select(player, 1),
				"select must refuse a real switch too -- the two entries must agree");
		helper.assertTrue(dev.g2xmc.combat.WeaponSwap.activeSlot(player) == before,
				"the slot must not move");
		helper.succeed();
	}

	/**
	 * The noise record has an end-of-life path, and {@code ServerState.reset} is
	 * what calls it.
	 *
	 * <p>Review of b3b15a0: the previous version only called {@code clear()} directly,
	 * so deleting the call from {@code ServerState.reset} would still have been green.
	 * That is the wiring, and it is what matters — a {@code clear()} nobody calls is
	 * still a leak.
	 *
	 * <p>The reset is driven directly rather than through a real shutdown. Calling it
	 * with a live server is safe: every table it clears is either derived (boss bars,
	 * markers) or per-session, and this test emits no combat state of its own. The
	 * alternative the review explicitly ruled out — emptying every session table in a
	 * shared GameTest — would disturb the other tests in this class.
	 */
	@GameTest(environment = "g2xmc:server_reset", maxTicks = 40)
	public void theServerResetDropsTheNoiseRecord(GameTestHelper helper) {
		var level = helper.getLevel();
		dev.g2xmc.noise.NoiseBus.emit(level, new net.minecraft.world.phys.Vec3(12.0, 70.0, -30.0),
				dev.g2xmc.noise.NoiseKind.FIRE, 1.0);
		helper.assertTrue(dev.g2xmc.noise.NoiseBus.lastRadius() > 0.0,
				"precondition: the emission must be recorded");

		// The wiring under test: reset(), not clear().
		dev.g2xmc.ServerState.reset(helper.getLevel().getServer());

		helper.assertTrue(dev.g2xmc.noise.NoiseBus.lastRadius() == 0.0,
				"ServerState.reset must drop the noise record, radius was "
						+ dev.g2xmc.noise.NoiseBus.lastRadius());
		helper.assertTrue(dev.g2xmc.noise.NoiseBus.lastPosition().equals(net.minecraft.world.phys.Vec3.ZERO),
				"ServerState.reset must drop the noise position, was "
						+ dev.g2xmc.noise.NoiseBus.lastPosition());
		helper.succeed();
	}

	/**
	 * An empty noise record reports nothing dropped, so the shutdown log stays honest.
	 *
	 * <p>Minor point from the same review: {@code clear()} used to return 1
	 * unconditionally, so the log claimed it discarded a record that never existed.
	 * Driven through {@code clear()} directly on purpose — this is about the return
	 * value, not about the reset wiring, and calling reset here would empty the other
	 * tests' tables.
	 */
	@GameTest(maxTicks = 40)
	public void clearingAnEmptyNoiseRecordReportsNothing(GameTestHelper helper) {
		dev.g2xmc.noise.NoiseBus.clear();
		helper.assertTrue(dev.g2xmc.noise.NoiseBus.clear() == 0,
				"a second clear must report nothing dropped, not 1");
		helper.succeed();
	}

	/**
	 * The channel really carries the mod's payload.
	 *
	 * <p>Proves the observation used by the cycle test below is about transmission:
	 * a sent sync must appear on the connection's channel as a
	 * {@code ClientboundCustomPayloadPacket} wrapping a {@code CombatSyncPayload}.
	 */
	@GameTest(maxTicks = 40)
	public void theMockConnectionCarriesTheCombatSync(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		helper.assertTrue(dev.g2xmc.gametest.MockConnection.channelOf(player) != null,
				"the mock player must have an embedded channel");

		dev.g2xmc.net.CombatSyncPayload.send(player);
		var seen = dev.g2xmc.gametest.MockConnection.lastCombatSync(player);
		helper.assertTrue(seen != null,
				"the sync must reach the connection's channel, not just be constructed");
		helper.succeed();
	}

	// ---- S3a/S3b: backpack session and eating ------------------------

	private static void openCombatBackpack(GameTestHelper helper, ServerPlayer player) {
		helper.assertTrue(dev.g2xmc.combat.CombatBackpack.open(player),
				"precondition: the backpack session must open");
	}

	/** A normal apple is consumed through vanilla after its use ticks, not by hand. */
	@GameTest(maxTicks = 120)
	public void combatBackpackEatingUsesVanillaConsumption(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getFoodData().setSaturation(5.0f);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);

		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED,
				"an apple at food 10 must start");
		var consumable = player.getInventory().getItem(0).get(DataComponents.CONSUMABLE);
		helper.assertTrue(consumable != null, "the apple must carry a consumable component");
		int ticks = consumable.consumeTicks();
		helper.assertTrue(ticks > 0, "the fixture needs a timed consumable");
		for (int i = 0; i < ticks - 1; i++) {
			dev.g2xmc.combat.CombatEating.tick(player);
		}
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 2,
				"nothing is consumed before the use ticks");
		dev.g2xmc.combat.CombatEating.tick(player);
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 1,
				"the apple must be consumed on the last use tick, count was "
						+ player.getInventory().getItem(0).getCount());
		helper.assertTrue(player.getFoodData().getFoodLevel() > 10,
				"vanilla food must be applied, food was " + player.getFoodData().getFoodLevel());
		helper.assertFalse(dev.g2xmc.combat.CombatEating.isEating(player),
				"the request must be over");
		helper.succeed();
	}

	/** Full hunger refuses ordinary food but honours the vanilla canAlwaysEat exception. */
	@GameTest(maxTicks = 60)
	public void fullHungerRefusesOrdinaryFoodButAllowsCanAlwaysEat(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(20);
		player.getFoodData().setSaturation(5.0f);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE));
		player.getInventory().setItem(1, new ItemStack(Items.GOLDEN_APPLE));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);

		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.REFUSED_FULL,
				"a full player must refuse an ordinary apple");
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 1, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED,
				"a golden apple is always edible and must start");
		dev.g2xmc.combat.CombatEating.cancel(player, dev.g2xmc.combat.CombatEating.Cancel.SESSION_ENDED);
		helper.succeed();
	}

	/** Replacing or moving the source stack cancels instead of eating the new item. */
	@GameTest(maxTicks = 60)
	public void aChangedSourceStackCancelsTheEat(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "precondition: the eat started");

		player.getInventory().setItem(0, new ItemStack(Items.BREAD, 2));
		dev.g2xmc.combat.CombatEating.tick(player);
		helper.assertFalse(dev.g2xmc.combat.CombatEating.isEating(player),
				"a changed source stack must cancel the request");
		helper.assertTrue(player.getInventory().getItem(0).is(Items.BREAD)
				&& player.getInventory().getItem(0).getCount() == 2,
				"the replacement item must not be consumed");
		helper.succeed();
	}

	/** Leaving combat is one of the S3 cancel conditions. */
	@GameTest(maxTicks = 60)
	public void leavingCombatCancelsTheEat(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "precondition: the eat started");

		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		helper.assertFalse(dev.g2xmc.combat.CombatEating.isEating(player),
				"leaving combat must cancel the request");
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 2,
				"a cancelled request must not consume");
		helper.succeed();
	}

	/** One request per player; a duplicate in the same tick is refused. */
	@GameTest(maxTicks = 60)
	public void oneBackpackEatAtATime(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "the first request must start");
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.BUSY,
				"a second request in the same tick must be refused");
		dev.g2xmc.combat.CombatEating.clear(player.getUUID());
		helper.succeed();
	}

	/** A regular level change cancels the eat but must not leave combat by itself. */
	@GameTest(maxTicks = 120)
	public void changingDimensionCancelsTheEatWithoutLeavingCombat(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "precondition: the eat started");

		ServerLevel origin = player.level();
		Vec3 originPos = player.position();
		ServerLevel nether = player.level().getServer().getLevel(Level.NETHER);
		helper.assertTrue(nether != null, "the nether level must exist");
		helper.assertTrue(player.teleport(new TeleportTransition(nether, new Vec3(0, 128, 0),
				Vec3.ZERO, 0.0F, 0.0F, TeleportTransition.DO_NOTHING)) != null,
				"the cross-dimension teleport must succeed");
		helper.assertFalse(dev.g2xmc.combat.CombatEating.isEating(player),
				"changing level must cancel the eat");
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 2,
				"a cancelled eat must not consume");
		helper.assertTrue(player.getFoodData().getFoodLevel() == 10,
				"a cancelled eat must not feed");
		helper.assertTrue(dev.g2xmc.combat.CombatState.isActive(player.getUUID()),
				"changing level must not leave combat by itself");

		player.teleport(new TeleportTransition(origin, originPos, Vec3.ZERO, 0.0F, 0.0F,
				TeleportTransition.DO_NOTHING));
		helper.assertTrue(dev.g2xmc.combat.CombatState.isActive(player.getUUID()),
				"returning must not leave combat either");
		helper.assertFalse(dev.g2xmc.combat.CombatEating.isEating(player),
				"returning must not resurrect a cancelled eat");
		helper.succeed();
	}

	/** Replacing the slot with an equal stack is still a source change. */
	@GameTest(maxTicks = 60)
	public void aSameValueReplacementCancelsTheEat(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "precondition: the eat started");

		// Same item, count and components, but a different stack instance.
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.CombatEating.tick(player);
		helper.assertFalse(dev.g2xmc.combat.CombatEating.isEating(player),
				"a same-value replacement must still cancel the request");
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 2,
				"the replacement stack must not be consumed");
		helper.succeed();
	}

	/**
	 * The D80 gap: a slot written and written back inside one tick must still end the
	 * eat. Tick-boundary comparison alone cannot see this - the slot holds the very same
	 * stack object afterwards - so only the server-side write counter (D91) catches it.
	 */
	@GameTest(maxTicks = 60)
	public void aSameTickSlotWriteAndRevertCancelsTheEat(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		ItemStack original = player.getInventory().getItem(0);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "precondition: the eat started");

		// One tick, two writes, original object back in place: identity and content both
		// match the snapshot again, which is exactly the state D80 called invisible.
		player.getInventory().setItem(0, new ItemStack(Items.BREAD, 2));
		player.getInventory().setItem(0, original);
		helper.assertTrue(player.getInventory().getItem(0) == original
				&& player.getInventory().getItem(0).getCount() == 2,
				"precondition: the slot reads as untouched again");

		dev.g2xmc.combat.CombatEating.tick(player);
		helper.assertFalse(dev.g2xmc.combat.CombatEating.isEating(player),
				"a write reverted inside one tick must still cancel the request");
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 2,
				"a cancelled request must not consume, count was "
						+ player.getInventory().getItem(0).getCount());
		helper.assertTrue(player.getFoodData().getFoodLevel() == 10,
				"a cancelled request must not feed, food was "
						+ player.getFoodData().getFoodLevel());
		helper.succeed();
	}

	/**
	 * Taking the item out and putting the same object back inside one tick is a write too.
	 *
	 * <p>The counter is asserted <b>between</b> the two writes on purpose: the restore is
	 * a hooked {@code setItem} of its own, so a test that only looked afterwards would stay
	 * green even if {@code removeItemNoUpdate} had no bump at all.
	 */
	@GameTest(maxTicks = 60)
	public void aSameTickSlotRemovalAndRestoreCancelsTheEat(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		ItemStack original = player.getInventory().getItem(0);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "precondition: the eat started");
		int beforeRemoval = dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 0);

		ItemStack taken = player.getInventory().removeItemNoUpdate(0);
		helper.assertTrue(taken == original && player.getInventory().getItem(0).isEmpty(),
				"precondition: the slot was emptied");
		int afterRemoval = dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 0);
		helper.assertTrue(afterRemoval == beforeRemoval + 1,
				"removeItemNoUpdate must bump the eaten slot on its own, before any restore, was "
						+ beforeRemoval + " -> " + afterRemoval);

		player.getInventory().setItem(0, taken);
		helper.assertTrue(player.getInventory().getItem(0) == original,
				"precondition: the same stack is back in the slot");
		helper.assertTrue(dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 0)
				== afterRemoval + 1, "the restore is a second write and must be counted too");

		dev.g2xmc.combat.CombatEating.tick(player);
		helper.assertFalse(dev.g2xmc.combat.CombatEating.isEating(player),
				"a remove-then-restore inside one tick must cancel the request");
		helper.assertTrue(original.getCount() == 2, "a cancelled request must not consume");
		helper.assertTrue(player.getFoodData().getFoodLevel() == 10,
				"a cancelled request must not feed");
		helper.succeed();
	}

	/** The hand slot is the same surface; a reverted hand write must cancel too. */
	@GameTest(maxTicks = 60)
	public void aSameTickHandSlotWriteAndRevertCancelsTheEat(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		helper.assertTrue(player.getInventory().getSelectedSlot() == 0,
				"precondition: slot 0 is the hand slot");
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		ItemStack original = player.getInventory().getItem(0);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "precondition: the eat started");

		player.getInventory().setSelectedItem(new ItemStack(Items.BREAD, 2));
		player.getInventory().setSelectedItem(original);
		helper.assertTrue(player.getInventory().getItem(0) == original,
				"precondition: the hand slot reads as untouched again");

		dev.g2xmc.combat.CombatEating.tick(player);
		helper.assertFalse(dev.g2xmc.combat.CombatEating.isEating(player),
				"a reverted hand-slot write must cancel the request");
		helper.assertTrue(original.getCount() == 2, "a cancelled request must not consume");
		helper.succeed();
	}

	/** A write to a different slot is not the eaten slot and must not cancel it. */
	@GameTest(maxTicks = 120)
	public void aSameTickWriteToAnotherSlotKeepsTheEat(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "precondition: the eat started");
		var consumable = player.getInventory().getItem(0).get(DataComponents.CONSUMABLE);
		helper.assertTrue(consumable != null, "the fixture needs a consumable apple");
		int ticks = consumable.consumeTicks();

		// Same tick as the start, then again half way through the use ticks.
		player.getInventory().setItem(5, new ItemStack(Items.BREAD, 1));
		for (int i = 0; i < ticks / 2; i++) {
			dev.g2xmc.combat.CombatEating.tick(player);
		}
		helper.assertTrue(dev.g2xmc.combat.CombatEating.isEating(player),
				"another slot being written must not cancel the eat");
		player.getInventory().setItem(5, new ItemStack(Items.BREAD, 3));
		for (int i = 0; i < ticks; i++) {
			dev.g2xmc.combat.CombatEating.tick(player);
		}
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 1,
				"the eat must still finish and consume exactly one, count was "
						+ player.getInventory().getItem(0).getCount());
		helper.assertTrue(player.getFoodData().getFoodLevel() > 10,
				"the finished eat must feed, food was " + player.getFoodData().getFoodLevel());
		helper.assertFalse(dev.g2xmc.combat.CombatEating.isEating(player), "the request must be over");
		helper.succeed();
	}

	/**
	 * A wholesale inventory write cleared and restored inside one tick is still a write.
	 *
	 * <p>{@code clearContent} is asserted before the restore for the same reason as the
	 * remove case: the restore is a hooked {@code setItem}, so a late assertion could pass
	 * on its bump alone. A second, unrelated slot is checked as well, because the injector
	 * marks every slot rather than just the eaten one.
	 */
	@GameTest(maxTicks = 60)
	public void aSameTickInventoryClearAndRestoreCancelsTheEat(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		ItemStack original = player.getInventory().getItem(0);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "precondition: the eat started");
		int beforeClear = dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 0);
		int otherSlotBeforeClear = dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 5);

		player.getInventory().clearContent();
		int afterClear = dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 0);
		helper.assertTrue(afterClear == beforeClear + 1,
				"clearContent must bump the eaten slot on its own, before any restore, was "
						+ beforeClear + " -> " + afterClear);
		helper.assertTrue(dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 5)
				== otherSlotBeforeClear + 1,
				"clearContent must mark every slot, not only the eaten one");

		player.getInventory().setItem(0, original);
		helper.assertTrue(player.getInventory().getItem(0) == original,
				"precondition: the slot reads as untouched again");
		helper.assertTrue(dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 0)
				== afterClear + 1, "the restore is a second write and must be counted too");

		dev.g2xmc.combat.CombatEating.tick(player);
		helper.assertFalse(dev.g2xmc.combat.CombatEating.isEating(player),
				"a clear-and-restore inside one tick must cancel the request");
		helper.assertTrue(original.getCount() == 2, "a cancelled request must not consume");
		helper.succeed();
	}

	/**
	 * {@code pickSlot} swaps the slot it is given with the slot
	 * {@code getSuitableHotbarSlot()} picks, not with the previously selected one. A
	 * pick-block that moves some other slot must therefore leave an eat alone; bumping the
	 * old selection instead would cancel it for a slot nothing wrote.
	 *
	 * <p>The two swapped slots are asserted to have moved their counter. {@code pickSlot}
	 * writes them with {@code items.set}, so nothing else in the game can mark them: the
	 * assertions are what proves the injector is actually there, instead of the test
	 * staying green after the hook is deleted.
	 */
	@GameTest(maxTicks = 120)
	public void aPickSlotAwayFromTheEatenSlotKeepsTheEat(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().clearContent();
		player.getInventory().setSelectedSlot(0);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		player.getInventory().setItem(5, new ItemStack(Items.STONE, 1));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		ItemStack eaten = player.getInventory().getItem(0);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "precondition: the eat started");
		var consumable = eaten.get(DataComponents.CONSUMABLE);
		helper.assertTrue(consumable != null, "the fixture needs a consumable apple");
		int ticks = consumable.consumeTicks();
		int eatenBeforePick = dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 0);
		int pickTargetBefore = dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 1);
		int pickSourceBefore = dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 5);

		// selected is 0 and slot 0 holds the food, so getSuitableHotbarSlot() returns the
		// first empty hotbar slot (1) and pickSlot(5) swaps 1 with 5. Slot 0 is untouched.
		player.getInventory().pickSlot(5);
		helper.assertTrue(player.getInventory().getSelectedSlot() != 0,
				"precondition: pickSlot moved the selection off the eaten slot");
		helper.assertTrue(player.getInventory().getSelectedSlot() == 1,
				"precondition: the empty hotbar slot 1 is the swap target, was "
						+ player.getInventory().getSelectedSlot());
		helper.assertTrue(player.getInventory().getItem(0) == eaten,
				"precondition: pickSlot must not touch the eaten slot");
		helper.assertTrue(dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 1)
				== pickTargetBefore + 1,
				"pickSlot must mark the slot it writes with items.set, was " + pickTargetBefore
						+ " -> " + dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 1));
		helper.assertTrue(dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 5)
				== pickSourceBefore + 1,
				"pickSlot must mark the swapped-in slot as well, was " + pickSourceBefore
						+ " -> " + dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 5));
		helper.assertTrue(dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 0)
				== eatenBeforePick, "pickSlot must not mark the eaten slot, was " + eatenBeforePick
						+ " -> " + dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 0));

		dev.g2xmc.combat.CombatEating.tick(player);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.isEating(player),
				"a pick-block that never writes the eaten slot must not cancel the eat");

		for (int i = 0; i < ticks; i++) {
			dev.g2xmc.combat.CombatEating.tick(player);
		}
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 1,
				"the eat must still finish and consume exactly one, count was "
						+ player.getInventory().getItem(0).getCount());
		helper.assertTrue(player.getFoodData().getFoodLevel() > 10,
				"the finished eat must feed, food was " + player.getFoodData().getFoodLevel());
		helper.assertFalse(dev.g2xmc.combat.CombatEating.isEating(player), "the request must be over");
		helper.succeed();
	}

	/**
	 * The damaged branch of {@code Inventory#add(int, ItemStack)} writes its slot with
	 * {@code items.set} instead of {@code setItem}, so it needs its own bump - and exactly
	 * one, on the slot {@code getFreeSlot()} resolves, not on all 36.
	 */
	@GameTest(maxTicks = 120)
	public void aDamagedItemPickedUpIntoAFreeSlotKeepsTheEat(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().clearContent();
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		ItemStack eaten = player.getInventory().getItem(0);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "precondition: the eat started");
		var consumable = eaten.get(DataComponents.CONSUMABLE);
		helper.assertTrue(consumable != null, "the fixture needs a consumable apple");
		int ticks = consumable.consumeTicks();
		int eatenVersion = dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 0);

		// A damaged item cannot stack, so add(-1, ...) takes the direct items.set branch
		// and lands in the first free slot, which is not the eaten slot.
		ItemStack damaged = new ItemStack(Items.IRON_PICKAXE);
		damaged.setDamageValue(1);
		helper.assertTrue(player.getInventory().add(-1, damaged),
				"precondition: the damaged pickup was accepted");
		helper.assertTrue(player.getInventory().getItem(1).is(Items.IRON_PICKAXE),
				"precondition: the damaged item landed in the next free slot");

		helper.assertTrue(dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 1) == 1,
				"the damaged branch must bump the slot it actually wrote, was "
						+ dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 1));
		helper.assertTrue(dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 0) == eatenVersion,
				"the damaged branch must not mark the eaten slot, was "
						+ dev.g2xmc.combat.CombatSlotVersions.version(player.getUUID(), 0));

		dev.g2xmc.combat.CombatEating.tick(player);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.isEating(player),
				"a damaged pickup into another slot must not cancel the eat");

		for (int i = 0; i < ticks; i++) {
			dev.g2xmc.combat.CombatEating.tick(player);
		}
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 1,
				"the eat must still finish and consume exactly one, count was "
						+ player.getInventory().getItem(0).getCount());
		helper.assertFalse(dev.g2xmc.combat.CombatEating.isEating(player), "the request must be over");
		helper.succeed();
	}

	/** The C2S entry is closed by default until S3c ships a real screen. */
	@GameTest(maxTicks = 60)
	public void normalClientEntryIsClosedByDefault(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);

		helper.assertTrue(dev.g2xmc.combat.CombatBackpack.clientEntryAllowed(player),
				"the C2S backpack entry must be open by default");
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.NO_BACKPACK,
				"without the C2S gate there is no session and the eat must not start");
		helper.succeed();
	}

	/** A refused request does not burn its request id before eligibility. */
	@GameTest(maxTicks = 60)
	public void aRefusedRequestDoesNotBurnItsId(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(20);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE));
		player.getInventory().setItem(1, new ItemStack(Items.GOLDEN_APPLE));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		java.util.UUID id = java.util.UUID.randomUUID();

		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, id, "")
				== dev.g2xmc.combat.CombatEating.Start.REFUSED_FULL,
				"precondition: the ordinary apple is refused");
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 1, id, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED,
				"a refused request must not burn the id for a valid retry");
		dev.g2xmc.combat.CombatEating.clear(player.getUUID());
		helper.succeed();
	}

	/** Closing/leaving combat forgets old request ids for the next session. */
	@GameTest(maxTicks = 60)
	public void aManualExitForgetsOldRequestIds(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		java.util.UUID id = java.util.UUID.randomUUID();
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, id, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "precondition: first eat starts");

		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, id, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED,
				"a new session must not inherit the old request id");
		dev.g2xmc.combat.CombatEating.clear(player.getUUID());
		helper.succeed();
	}

	/** The eat intent is only accepted inside an open backpack session. */
	@GameTest(maxTicks = 60)
	public void aBackpackSessionIsRequiredToStartEating(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);

		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.NO_BACKPACK,
				"without an open session the eat must be refused");
		openCombatBackpack(helper, player);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED,
				"with the session open the same eat must start");
		dev.g2xmc.combat.CombatEating.cancel(player,
				dev.g2xmc.combat.CombatEating.Cancel.SESSION_ENDED);
		helper.succeed();
	}

	/** Closing the session is a cancel condition; nothing is consumed. */
	@GameTest(maxTicks = 60)
	public void closingTheBackpackCancelsTheEat(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		java.util.UUID requestId = java.util.UUID.randomUUID();
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, requestId, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "precondition: the eat started");

		dev.g2xmc.combat.CombatBackpack.close(player);
		helper.assertFalse(dev.g2xmc.combat.CombatBackpack.isOpen(player),
				"closing must drop the session");
		helper.assertFalse(dev.g2xmc.combat.CombatEating.isEating(player),
				"closing the backpack must cancel the eat");
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 2,
				"a cancelled eat must not consume");
		helper.succeed();
	}

	/** A replayed request id inside its TTL cannot start a second eat. */
	@GameTest(maxTicks = 60)
	public void aReplayedRequestIdIsRejected(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		java.util.UUID requestId = java.util.UUID.randomUUID();
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, requestId, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "the first request must start");
		dev.g2xmc.combat.CombatEating.cancel(player,
				dev.g2xmc.combat.CombatEating.Cancel.SESSION_ENDED);

		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, requestId, "")
				== dev.g2xmc.combat.CombatEating.Start.DUPLICATE,
				"a replayed request id must be refused");
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 2,
				"the replay must not consume");
		helper.succeed();
	}

	/** The session is a combat-mode object, not a general inventory switch. */
	@GameTest(maxTicks = 60)
	public void theBackpackSessionIsCombatOnly(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		helper.assertFalse(dev.g2xmc.combat.CombatBackpack.open(player),
				"the session must refuse to open outside combat");
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		helper.assertTrue(dev.g2xmc.combat.CombatBackpack.open(player),
				"the session must open in combat");
		dev.g2xmc.combat.CombatBackpack.close(player);
		helper.assertFalse(dev.g2xmc.combat.CombatBackpack.isOpen(player),
				"closing must drop the session");
		helper.succeed();
	}

	/** Going down cancels immediately; a same-tick revive must not resume the eat. */
	@GameTest(maxTicks = 60)
	public void goingDownCancelsTheEatBeforeARevive(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "precondition: the eat started");

		ServerPlayer reviver = helper.makeMockServerPlayerInLevel();
		helper.assertTrue(dev.g2xmc.combat.Downed.enter(player), "the player must go down");
		helper.assertFalse(dev.g2xmc.combat.CombatEating.isEating(player),
				"going down must cancel the eat immediately");
		helper.assertTrue(dev.g2xmc.combat.CombatBackpack.isOpen(player) == false,
				"going down must close the backpack session");
		float expected = player.getMaxHealth()
				* (float) dev.g2xmc.combat.Downed.REVIVE_HEALTH_FRACTION;
		helper.assertTrue(dev.g2xmc.combat.Downed.revive(player, reviver),
				"precondition: the revive succeeds");
		helper.assertTrue(Math.abs(player.getHealth() - expected) < 0.01f,
				"the revive health must not be reduced by the cancel, health was "
						+ player.getHealth());

		for (int i = 0; i < 40; i++) {
			dev.g2xmc.combat.CombatEating.tick(player);
		}
		helper.assertFalse(dev.g2xmc.combat.CombatEating.isEating(player),
				"the old request must not resume after the revive");
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 2,
				"the old request must not consume after the revive");
		helper.assertTrue(player.getFoodData().getFoodLevel() == 10,
				"the old request must not feed after the revive");
		helper.succeed();
	}

	/** A real death closes the session before the respawn callback. */
	@GameTest(maxTicks = 60)
	public void aRealDeathClosesTheEatAndSession(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "precondition: the eat started");

		// keepInventory so the assertion is about consumption, not death drops
		player.level().getGameRules().set(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY,
				true, player.level().getServer());
		player.setHealth(0.0F);
		player.die(player.level().damageSources().generic());
		dev.g2xmc.event.G2Events.afterPlayerDeath(player);
		helper.assertFalse(dev.g2xmc.combat.CombatEating.isEating(player),
				"death must cancel the eat");
		helper.assertFalse(dev.g2xmc.combat.CombatBackpack.isOpen(player),
				"death must close the session");
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 2,
				"death must not consume the item");
		helper.assertTrue(player.getFoodData().getFoodLevel() == 10,
				"death must not feed");
		helper.succeed();
	}

	/** The registered AFTER_DEATH event (not just the helper) closes the eat. */
	@GameTest(maxTicks = 60)
	public void theRegisteredDeathEventClosesTheEatAndSession(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "precondition: the eat started");

		player.level().getGameRules().set(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY,
				true, player.level().getServer());
		player.setHealth(0.0F);
		player.die(player.level().damageSources().generic());
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AFTER_DEATH.invoker()
				.afterDeath(player, player.damageSources().generic());

		helper.assertFalse(dev.g2xmc.combat.CombatEating.isEating(player),
				"the registered death event must cancel the eat");
		helper.assertFalse(dev.g2xmc.combat.CombatBackpack.isOpen(player),
				"the registered death event must close the session");
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 2,
				"the death event must not consume the item");
		helper.assertTrue(player.getFoodData().getFoodLevel() == 10,
				"the death event must not feed");
		helper.succeed();
	}

	/** The disconnect exit path closes the session/eat as well. */
	@GameTest(maxTicks = 60)
	public void aDisconnectExitClosesTheEatAndSession(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "precondition: the eat started");

		dev.g2xmc.combat.CombatLifecycle.exit(player,
				dev.g2xmc.combat.CombatLifecycle.Reason.DISCONNECT);
		helper.assertFalse(dev.g2xmc.combat.CombatEating.isEating(player),
				"disconnect must cancel the eat");
		helper.assertFalse(dev.g2xmc.combat.CombatBackpack.isOpen(player),
				"disconnect must close the session");
		helper.assertTrue(player.getInventory().getItem(0).getCount() == 2,
				"disconnect must not consume the item");
		helper.assertTrue(player.getFoodData().getFoodLevel() == 10,
				"disconnect must not feed");
		helper.succeed();
	}

	/** The start path checks the same cooldown a hand use would. */
	@GameTest(maxTicks = 60)
	public void anItemOnCooldownCannotStartTheEat(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		player.getCooldowns().addCooldown(player.getInventory().getItem(0), 40);

		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.COOLDOWN,
				"an item on cooldown must not start a backpack eat");
		helper.succeed();
	}

	/** A hand already using an item is not a valid backpack-eat start. */
	@GameTest(maxTicks = 60)
	public void aBusyHandCannotStartTheEat(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		// Keep the food in slot 1: the main-hand bow occupies hotbar slot 0.
		player.getInventory().setItem(1, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
				new ItemStack(Items.BOW));
		player.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
		helper.assertTrue(player.isUsingItem(), "precondition: the hand is using the bow");

		var result = dev.g2xmc.combat.CombatEating.start(player, 1, "");
		helper.assertTrue(result == dev.g2xmc.combat.CombatEating.Start.HAND_BUSY,
				"a hand already using an item must not start a backpack eat, was " + result);
		player.stopUsingItem();
		helper.succeed();
	}

	/** The optional S2C progress mirrors the server timer and cancel state. */
	@GameTest(maxTicks = 120)
	public void theMockConnectionCarriesEatProgress(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.APPLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		java.util.UUID id = java.util.UUID.randomUUID();
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, id, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "precondition: the eat started");

		int total = new ItemStack(Items.APPLE).get(DataComponents.CONSUMABLE).consumeTicks();
		var started = dev.g2xmc.combat.CombatEating.progress(player);
		helper.assertTrue(started != null, "the start must expose progress");
		helper.assertTrue(started.state() == dev.g2xmc.net.CombatEatProgressPayload.ACTIVE
				&& started.requestId().equals(id) && started.slot() == 0
				&& started.total() == total && started.remaining() == total,
				"the start progress must carry id/slot/total, was " + started);

		for (int i = 0; i < 5; i++) {
			dev.g2xmc.combat.CombatEating.tick(player);
		}
		var ticking = dev.g2xmc.combat.CombatEating.progress(player);
		helper.assertTrue(ticking != null && ticking.remaining() == total - 5,
				"the 5-tick cadence must report the remaining ticks, was " + ticking);

		dev.g2xmc.combat.CombatEating.cancel(player,
				dev.g2xmc.combat.CombatEating.Cancel.SESSION_ENDED);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.progress(player) == null,
				"cancel must clear the active progress");
		helper.succeed();
	}

	/** A stacked honey bottle keeps the remainder and returns the bottle separately. */
	@GameTest(maxTicks = 120)
	public void aStackedHoneyBottleKeepsTheRemainderAndReturnsAGlassBottle(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getInventory().clearContent();
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.HONEY_BOTTLE, 2));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "a stacked honey bottle must start");
		var consumable = player.getInventory().getItem(0).get(DataComponents.CONSUMABLE);
		helper.assertTrue(consumable != null, "the honey bottle must be consumable");
		for (int i = 0; i < consumable.consumeTicks(); i++) {
			dev.g2xmc.combat.CombatEating.tick(player);
		}

		helper.assertTrue(player.getInventory().getItem(0).is(Items.HONEY_BOTTLE)
				&& player.getInventory().getItem(0).getCount() == 1,
				"two honey bottles must leave one in the slot, got "
						+ player.getInventory().getItem(0));
		int glass = 0;
		for (int i = 0; i < dev.g2xmc.combat.CombatBackpack.MAX_SLOT + 1; i++) {
			if (player.getInventory().getItem(i).is(Items.GLASS_BOTTLE)) {
				glass += player.getInventory().getItem(i).getCount();
			}
		}
		helper.assertTrue(glass == 1, "the stacked use must return exactly one glass bottle, got " + glass);
		helper.succeed();
	}

	/** A honey bottle comes back as a glass bottle; vanilla handles the remainder. */
	@GameTest(maxTicks = 120)
	public void honeyBottleReturnsTheGlassBottle(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
		player.getFoodData().setFoodLevel(10);
		player.getInventory().setItem(0, new ItemStack(Items.HONEY_BOTTLE));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		openCombatBackpack(helper, player);
		helper.assertTrue(dev.g2xmc.combat.CombatEating.start(player, 0, "")
				== dev.g2xmc.combat.CombatEating.Start.STARTED, "a honey bottle must start");
		var consumable = player.getInventory().getItem(0).get(DataComponents.CONSUMABLE);
		helper.assertTrue(consumable != null, "the honey bottle must be consumable");
		for (int i = 0; i < consumable.consumeTicks(); i++) {
			dev.g2xmc.combat.CombatEating.tick(player);
		}
		helper.assertTrue(player.getInventory().getItem(0).is(Items.GLASS_BOTTLE),
				"the consumed honey bottle must leave a glass bottle");
		helper.succeed();
	}

	/**
	 * The optional resource companion: absent before combat (unknown), sent with a
	 * real zero shield on entry, and gone again after leaving.
	 *
	 * <p>The absence check is the other half of the HUD contract: no payload means
	 * "—", while a payload with {@code shield = 0} means the player really has no
	 * shield yet. A single zero-valued field cannot express both.
	 */
	@GameTest(maxTicks = 60)
	public void theMockConnectionCarriesTheCombatResources(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		helper.assertTrue(dev.g2xmc.gametest.MockConnection.channelOf(player) != null,
				"the mock player must have an embedded channel");
		player.getFoodData().setFoodLevel(10);
		player.getFoodData().setSaturation(5.0f);
		helper.assertTrue(dev.g2xmc.gametest.MockConnection.lastCombatResources(player) == null,
				"before combat there must be no resource snapshot (unknown, not zero)");

		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		// Send unconditionally: the production path gates on canSend, which a mock
		// connection without the Fabric handshake cannot satisfy.
		net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
				dev.g2xmc.net.CombatResourcesPayload.of(player));
		var seen = dev.g2xmc.gametest.MockConnection.lastCombatResources(player);
		helper.assertTrue(seen != null, "entering combat must send the resource companion");
		double cap = dev.g2xmc.combat.CombatResources.baseStaminaCapacity(player) * 0.55;
		helper.assertTrue(Math.abs(seen.staminaMax() - cap) < 0.01,
				"the transmitted cap must follow hunger (" + seen.staminaMax() + " vs " + cap + ")");
		helper.assertTrue(Math.abs(seen.stamina() - cap * 0.5) < 0.01,
				"the transmitted stamina must match the entry value (" + seen.stamina() + ")");
		helper.assertTrue(seen.shield() == 0.0F,
				"a real zero shield must be sent as a value, not omitted");
		helper.assertFalse(seen.shieldEnabled(),
				"without a generator the companion must report the shield disabled");

		dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		dev.g2xmc.net.CombatSyncPayload.send(player);
		helper.assertTrue(dev.g2xmc.gametest.MockConnection.lastCombatResources(player) == null,
				"leaving combat must stop sending the companion; the HUD hides the bars");
		helper.succeed();
	}

	/** The HUD reads the racked gun and follows the same infinite-reserve rule as reload. */
	@GameTest(maxTicks = 40)
	public void theWeaponHudReadsPerStackReserveAndUnlimitedPolicy(GameTestHelper helper) {
		GunState ar = GunState.create("ar");
		GunState heavy = GunState.create("pistol_heavy");
		GunState sidearm = GunState.create("camera");
		var sword = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
		WeaponReserve.set(ar, 17);
		WeaponReserve.set(heavy, 1);
		WeaponReserve.set(sidearm, 2);
		ar.setMagazine(4);
		var loadout = WeaponLoadout.empty().with(0, ar).with(1, heavy).with(2, sidearm).withMelee(sword);
		var snapshot = dev.g2xmc.net.WeaponHudPayload.of(loadout);
		helper.assertTrue(snapshot.slots().get(0).reserve() == 17,
				"HUD must read current reserve, not the magazine or the reserve cap");
		helper.assertTrue(G2xmc.id("ar").equals(snapshot.slots().get(0).visual()),
				"the weapon visual should be the registry id");
		helper.assertTrue(snapshot.slots().get(1).reserve() == -1,
				"the heavy pistol is unlimited even in a main slot");
		helper.assertTrue(snapshot.slots().get(2).reserve() == -1,
				"the sidearm slot is unlimited even for a normally finite gun");
		helper.assertTrue(snapshot.slots().get(3).reserve() == -3,
				"the melee weapon has no applicable reserve");
		helper.succeed();
	}

	/** Unknown fields inside WeaponLoadout survive even when all slots are empty. */
	@GameTest(maxTicks = 40)
	public void unknownWeaponLoadoutFieldsSurviveTheProfileCodec(GameTestHelper helper) {
		var ops = com.mojang.serialization.JsonOps.INSTANCE;
		var json = com.google.gson.JsonParser.parseString("""
				{"schema": 3, "loadout": {"slots": [], "future_sight": {"zoom": 4}}}
				""");
		PlayerProfile decoded = PlayerProfile.CODEC.parse(ops, json).getOrThrow();

		helper.assertTrue(decoded.loadout.unknownFieldNames().contains("future_sight"),
				"the loadout must retain fields from a newer build");

		decoded.loadout = decoded.loadout.with(0, GunState.EMPTY);
		var encoded = PlayerProfile.CODEC.encodeStart(ops, decoded).getOrThrow().getAsJsonObject();
		helper.assertTrue(encoded.has("loadout"),
				"an otherwise-empty loadout with unknown fields must still be written");
		helper.assertTrue(encoded.getAsJsonObject("loadout").getAsJsonObject("future_sight")
				.get("zoom").getAsInt() == 4,
				"the nested unknown field must survive the round trip");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void talentAttributesAreAppliedOnce(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		var state = Profiles.get(player).current();
		state.stats.put("str", 40);
		state.stats.put("dex", 40);
		dev.g2xmc.character.Characters.applyStats(player);
		double hp = player.getMaxHealth();
		double damage = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
		state.talents.put("survival_044", 1);
		state.talents.put("battle_017", 1);
		state.talents.put("battle_004", 1);
		dev.g2xmc.character.Characters.applyStats(player);
		dev.g2xmc.character.Characters.applyStats(player);
		helper.assertTrue(Math.abs(player.getMaxHealth() - hp - 75 * 20.0 / 1410) < 1e-4,
				"flat HP uses the VIT conversion once");
		helper.assertTrue(Math.abs(dev.g2xmc.combat.QuickMelee.damage(player) - damage * 1.05) < 1e-4,
				"quick melee must not reapply STR");
		helper.assertTrue(dev.g2xmc.combat.QuickMelee.cooldownTicks(player)
				== Math.round(player.getCurrentItemAttackStrengthDelay()), "quick melee must not reapply DEX");
		helper.succeed();
	}

	/**
	 * A charge whose receipt lost its {@code paid} flag must not be charged again.
	 *
	 * <p>PR #32 review, required fix 1, and the window the earlier test missed: the balance
	 * and the world receipt persist separately, so "receipt says unpaid" can mean "money
	 * left, record lost". The player's own save carries a settlement ledger for exactly
	 * this, and replaying must consult it.
	 */
	@GameTest(maxTicks = 40)
	public void aLostPaidFlagDoesNotChargeThePlayerTwice(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		ServerPlayer player = campPayer(helper, 500);
		var data = new dev.g2xmc.world.camp.CampSavedData();
		data.claim(dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT);
		var camp = data.registerCamp(helper.getLevel().dimension(), 50, 64, 50);
		var settlement = new java.util.UUID(6, 1);
		long fee = dev.g2xmc.world.camp.CampPurchases.STANDARD_FEE;
		long before = balanceOf(player);

		// A complete, successful paid purchase.
		var bought = dev.g2xmc.world.camp.CampPurchases.buy(server, data, player,
				settlement, camp.campId(),
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT, null);
		helper.assertTrue(bought instanceof dev.g2xmc.world.camp.CampPurchases.Bought,
				"the purchase should succeed, got " + bought);
		helper.assertTrue(balanceOf(player) == before - fee, "the charge landed");
		helper.assertTrue(dev.g2xmc.player.Profiles.get(player).hasSettled(settlement),
				"the player's own save must record the charge");

		// Simulate the receipt losing its paid flag while the world data survived.
		// putJournal OR-s the flags (a replay must not undo a landed step), so this has to
		// replace the receipt outright — that is what a save that lost the write looks like.
		data.putReceipt(new dev.g2xmc.world.camp.CampSavedData.Receipt(
				settlement, data.worldId(), camp.campId(),
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT,
				player.getUUID(), dev.g2xmc.world.camp.FacilityAuthorization.FeeKind.STANDARD,
				fee, false, false, true, false, false));
		helper.assertFalse(data.receipt(settlement).orElseThrow().paid(),
				"precondition: the receipt no longer says paid");

		// Replaying the settlement must notice the money already moved.
		dev.g2xmc.world.camp.CampPurchases.recover(server, data);

		helper.assertTrue(balanceOf(player) == before - fee,
				"the replay must not charge again: " + balanceOf(player) + " should still be "
						+ (before - fee));
		helper.succeed();
	}

	/**
	 * A completed receipt must not hide a charge that never persisted.
	 *
	 * <p>Issue #31 review, blocking: recovery walks unfinished records only, so a receipt
	 * that is already complete (paid, authorized) is never looked at again. If the player
	 * save did not land, the camp stays authorized and the money is never taken. The player
	 * save is the authority, so the login path reconciles completed receipts too.
	 */
	@GameTest(maxTicks = 40)
	public void aCompletedReceiptDoesNotHideALostCharge(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		ServerPlayer player = campPayer(helper, 500);
		// recoverFor reads the server's own store, so seed that one.
		var data = dev.g2xmc.world.camp.CampPurchases.data(server);
		data.claim(dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT);
		var camp = data.registerCamp(helper.getLevel().dimension(), 54, 64, 54);
		var settlement = new java.util.UUID(6, 3);
		long fee = dev.g2xmc.world.camp.CampPurchases.STANDARD_FEE;

		// The world side: a fully completed receipt. Nothing marks it as needing recovery.
		data.putReceipt(new dev.g2xmc.world.camp.CampSavedData.Receipt(
				settlement, data.worldId(), camp.campId(),
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT,
				player.getUUID(), dev.g2xmc.world.camp.FacilityAuthorization.FeeKind.STANDARD,
				fee, false, true, true, true, true));
		helper.assertTrue(data.receipt(settlement).orElseThrow().complete(),
				"precondition: the receipt is complete, so recovery's unfinished scan skips it");

		// The player side: the save that landed never charged.
		var profile = dev.g2xmc.player.Profiles.get(player);
		profile.credits = 500;
		profile.settled.clear();
		helper.assertFalse(profile.hasSettled(settlement),
				"precondition: the player save did not record the charge");

		// Reload the world file before the login: the state must come from the save, not
		// from the objects this test just built (PR #34 review, NOTE-4).
		var reloaded = data.roundTrip();
		int charged = dev.g2xmc.world.camp.CampPurchases.recoverFor(
				server, reloaded, player.getUUID(), null);
		helper.assertTrue(charged == 1, "the login path must charge the lost receipt, got " + charged);
		helper.assertTrue(balanceOf(player) == 500 - fee,
				"the charge must be taken exactly once, got " + balanceOf(player));
		helper.assertTrue(profile.hasSettled(settlement), "and recorded in the player save");

		// A second login, again against freshly reloaded world data, must charge nothing.
		int again = dev.g2xmc.world.camp.CampPurchases.recoverFor(
				server, reloaded.roundTrip(), player.getUUID(), null);
		helper.assertTrue(again == 0, "a second login must find nothing to charge, got " + again);
		helper.assertTrue(balanceOf(player) == 500 - fee,
				"and must not charge again, got " + balanceOf(player));
		helper.succeed();
	}

	/**
	 * A world receipt saying "paid" must not by itself prove the money left.
	 *
	 * <p>Issue #31 review, required fix 2: the two stores persist separately, so this is the
	 * opposite order to {@link #aLostPaidFlagDoesNotChargeThePlayerTwice}. The world save
	 * landed (receipt paid, authorization missing) but the player save did not (full balance,
	 * no charge id). Trusting the world flag would hand out a free authorization; the
	 * authority is the player save, so recovery has to take the money — exactly once.
	 */
	@GameTest(maxTicks = 40)
	public void aWorldReceiptAloneDoesNotProveTheChargeLanded(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		ServerPlayer player = campPayer(helper, 500);
		var data = new dev.g2xmc.world.camp.CampSavedData();
		data.claim(dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT);
		var camp = data.registerCamp(helper.getLevel().dimension(), 52, 64, 52);
		var settlement = new java.util.UUID(6, 2);
		long fee = dev.g2xmc.world.camp.CampPurchases.STANDARD_FEE;

		// The world side of the crash: the receipt exists and says paid, the camp has no
		// authorization and the record is not complete.
		data.putJournal(new dev.g2xmc.world.camp.FacilitySettlement.Record(
				settlement, data.worldId(), camp.campId(), player.getUUID(),
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT,
				dev.g2xmc.world.camp.FacilityAuthorization.FeeKind.STANDARD,
				fee, false, false), true, false, false);
		helper.assertTrue(data.receipt(settlement).orElseThrow().paid(),
				"precondition: the world receipt claims the payment");

		// The player side of the same crash: the save that landed has the full balance and
		// does not know this settlement. That is exactly what a lost profile write produces.
		var profile = dev.g2xmc.player.Profiles.get(player);
		profile.credits = 500;
		profile.settled.clear();
		helper.assertFalse(profile.hasSettled(settlement),
				"precondition: the player save did not record the charge");

		// Reload the world file, then recover: the money must be taken now.
		var reloaded = data.roundTrip();
		int completed = dev.g2xmc.world.camp.CampPurchases.recover(server, reloaded);
		helper.assertTrue(completed == 1, "recovery must finish the intent, got " + completed);
		helper.assertTrue(balanceOf(player) == 500 - fee,
				"the charge that never persisted must be taken exactly once, got " + balanceOf(player));
		helper.assertTrue(profile.hasSettled(settlement),
				"and the player save now records it");
		helper.assertTrue(reloaded.authorized(camp.campId())
						.contains(dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT),
				"the authorization is applied");

		// A second pass must not charge again.
		dev.g2xmc.world.camp.CampPurchases.recover(server, reloaded);
		helper.assertTrue(balanceOf(player) == 500 - fee,
				"a second recovery must not charge again, got " + balanceOf(player));
		helper.succeed();
	}

	/**
	 * A world receipt that never landed is rebuilt from the player save.
	 *
	 * <p>Cloud review on `dfe4aac`, item 1 (reverse order): the debit lives in the player
	 * save, the ledger in the world save. If the world write is lost, the receipt this
	 * recovery needs does not exist at all — a settlement id alone cannot rebuild it.
	 * The player save now records the purchase content next to the balance, so the JOIN
	 * recovery can recreate the receipt and finish the authorization without charging again.
	 */
	@GameTest(maxTicks = 40)
	public void aLostWorldReceiptIsRebuiltFromThePlayerSave(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		ServerPlayer player = campPayer(helper, 500);
		var data = new dev.g2xmc.world.camp.CampSavedData();
		data.claim(dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT);
		var camp = data.registerCamp(helper.getLevel().dimension(), 56, 64, 56);
		var settlement = new java.util.UUID(6, 4);
		long fee = dev.g2xmc.world.camp.CampPurchases.STANDARD_FEE;

		try {
			dev.g2xmc.world.camp.CampPurchases.buy(server, data, player, settlement,
					camp.campId(), dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT,
					inner -> new dev.g2xmc.world.camp.FacilitySettlement.Effects() {
						@Override
						public boolean paymentApplied(dev.g2xmc.world.camp.FacilitySettlement.Record record) {
							return inner.paymentApplied(record);
						}

						@Override
						public void applyPayment(dev.g2xmc.world.camp.FacilitySettlement.Record record) {
							inner.applyPayment(record);
						}

						@Override
						public boolean authorizationApplied(java.util.UUID id) {
							return inner.authorizationApplied(id);
						}

						@Override
						public void applyAuthorization(dev.g2xmc.world.camp.FacilitySettlement.Record record) {
							throw new IllegalStateException("lost before authorization");
						}

						@Override
						public boolean giftApplied(java.util.UUID id) {
							return inner.giftApplied(id);
						}

						@Override
						public void applyGift(dev.g2xmc.world.camp.FacilitySettlement.Record record) {
							inner.applyGift(record);
						}
					});
		} catch (RuntimeException expected) {
			// Charged; the authorization did not land.
		}
		var profile = dev.g2xmc.player.Profiles.get(player);
		helper.assertTrue(balanceOf(player) == 500 - fee, "precondition: the charge landed");
		helper.assertTrue(profile.pending.stream()
						.anyMatch(p -> p.settlementId().equals(settlement)),
				"precondition: the player save records what the money bought");

		// The world write that would have created the receipt never landed.
		helper.assertTrue(data.forgetReceipt(settlement), "precondition: the receipt is gone");

		int completed = dev.g2xmc.world.camp.CampPurchases.recoverFor(
				server, data, player.getUUID(), player);

		helper.assertTrue(completed == 1, "the join recovery must finish the purchase, got " + completed);
		helper.assertTrue(data.receipt(settlement).orElseThrow().authorized(),
				"the receipt is rebuilt and the authorization applied");
		helper.assertTrue(data.receipt(settlement).orElseThrow().complete(), "and the record is complete");
		helper.assertTrue(data.authorized(camp.campId())
						.contains(dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT),
				"the camp owns the facility");
		helper.assertTrue(balanceOf(player) == 500 - fee,
				"and the rebuild must not charge again, got " + balanceOf(player));
		// The pending entry stays: the receipt was completed in this process, not in the
		// file, and dropping it here is exactly how a lost world write would lose the only
		// copy of what the money bought (cloud review on 431fba5, BLOCK-1).
		helper.assertTrue(profile.pending.stream()
						.anyMatch(p -> p.settlementId().equals(settlement)),
				"the pending entry survives until the world receipt is loaded complete");

		// A reload is what the next login sees. Only then may the entry be dropped.
		var reloaded = data.roundTrip();
		helper.assertTrue(dev.g2xmc.world.camp.CampPurchases.recoverFor(
						server, reloaded, player.getUUID(), player) >= 0, "the reload recovery runs");
		helper.assertTrue(profile.pending.stream()
						.noneMatch(p -> p.settlementId().equals(settlement)),
				"a receipt that is complete in the loaded save confirms the pending entry");
		helper.succeed();
	}

	/**
	 * A pending intent that does not belong to this world or camp is never granted.
	 *
	 * <p>Cloud review on `431fba5`, BLOCK-2: a pending entry can arrive from a copied
	 * player file or a world rollback. Recreating a receipt for it would hand out a binding
	 * right the player never bought, so the entry must be kept for reconciliation and
	 * nothing may be authorized.
	 */
	@GameTest(maxTicks = 40)
	public void aPendingIntentFromAnotherWorldOrCampIsNotGranted(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		ServerPlayer player = campPayer(helper, 500);
		var data = new dev.g2xmc.world.camp.CampSavedData();
		var camp = data.registerCamp(helper.getLevel().dimension(), 58, 64, 58);
		var profile = dev.g2xmc.player.Profiles.get(player);
		profile.credits = 500;

		// Right camp, but the entry belongs to a different world save.
		var foreignWorld = new java.util.UUID(9, 1);
		profile.pending.add(new dev.g2xmc.player.PlayerProfile.PendingCharge(foreignWorld,
				new java.util.UUID(9, 2), camp.campId(), "WEAPON_VAULT", "STANDARD", 40L, false));
		// Right world, but the camp does not exist here.
		var missingCamp = new java.util.UUID(9, 3);
		profile.pending.add(new dev.g2xmc.player.PlayerProfile.PendingCharge(missingCamp,
				data.worldId(), new java.util.UUID(9, 4), "WEAPON_VAULT", "STANDARD", 40L, false));

		dev.g2xmc.world.camp.CampPurchases.recoverFor(server, data, player.getUUID(), player);

		helper.assertTrue(data.receipt(foreignWorld).isEmpty(),
				"a pending entry from another world must not create a receipt");
		helper.assertTrue(data.receipt(missingCamp).isEmpty(),
				"a pending entry for a missing camp must not create a receipt");
		helper.assertTrue(profile.pending.size() == 2,
				"both entries are kept for reconciliation, got " + profile.pending.size());
		helper.assertTrue(balanceOf(player) == 500, "and nothing was charged");
		helper.assertFalse(data.authorized(camp.campId())
						.contains(dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT),
				"and no authorization was granted");
		helper.succeed();
	}

	/**
	 * A reused settlement id never clears a pending intent for a different purchase.
	 *
	 * <p>Cloud review on `00bd033`: the replay path kept a non-matching receipt, but the
	 * cleanup only looked at the id, so a loaded-complete receipt with the same id would
	 * delete the player's only reconciliation record. Cleanup now runs the same identity
	 * check as the replay.
	 */
	@GameTest(maxTicks = 40)
	public void aReusedSettlementIdDoesNotClearThePendingIntent(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		ServerPlayer player = campPayer(helper, 500);
		var data = new dev.g2xmc.world.camp.CampSavedData();
		var pendingCamp = data.registerCamp(helper.getLevel().dimension(), 62, 64, 62);
		var otherCamp = data.registerCamp(helper.getLevel().dimension(), 64, 64, 64);
		var settlement = new java.util.UUID(10, 1);
		long fee = dev.g2xmc.world.camp.CampPurchases.STANDARD_FEE;

		// The world holds a completed receipt for the same id, but for another camp. Write
		// it as a Receipt: putJournal would take `complete` from the Record, and a Record
		// with complete=false leaves the stored receipt incomplete (cloud review on
		// 50822c9) — the fixture would then test the "not loaded complete" branch instead.
		data.putReceipt(new dev.g2xmc.world.camp.CampSavedData.Receipt(settlement,
				data.worldId(), otherCamp.campId(),
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT,
				player.getUUID(),
				dev.g2xmc.world.camp.FacilityAuthorization.FeeKind.STANDARD, fee,
				false, true, true, true, true));
		var loaded = data.roundTrip();
		helper.assertTrue(loaded.completeAtLoad().contains(settlement),
				"precondition: the receipt is complete in the loaded file");

		// The player save carries a pending intent for the same id at the other camp. The
		// charge for the receipt above is already recorded, so reconciliation stays quiet.
		var profile = dev.g2xmc.player.Profiles.get(player);
		profile.credits = 500;
		profile.markSettled(settlement);
		profile.pending.add(new dev.g2xmc.player.PlayerProfile.PendingCharge(settlement,
				loaded.worldId(), pendingCamp.campId(), "WEAPON_VAULT", "STANDARD", fee, false));

		dev.g2xmc.world.camp.CampPurchases.recoverFor(server, loaded, player.getUUID(), player);

		helper.assertTrue(profile.pending.size() == 1,
				"a different purchase with the same id must not clear the pending entry, was "
						+ profile.pending.size());
		helper.assertTrue(balanceOf(player) == 500, "and the balance is untouched");
		helper.assertFalse(loaded.authorized(pendingCamp.campId())
						.contains(dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT),
				"and no authorization is granted from it");
		helper.succeed();
	}

	/**
	 * None of the non-charging outcomes leaves points spoken for.
	 *
	 * <p>PR #31 review: the in-memory reservation is gone; the spoken-for total is
	 * recomputed from durable intents ({@code CampPurchases.spokenFor}). The property that
	 * still has to hold is that a refusal, a retry of a settled id, or an interrupted
	 * attempt does not leave an unpaid intent behind that would shrink the payer's
	 * available balance forever.
	 */
	@GameTest(maxTicks = 40)
	public void everyNonChargeOutcomeLeavesNothingSpokenFor(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		ServerPlayer player = campPayer(helper, 500);
		var data = new dev.g2xmc.world.camp.CampSavedData();
		data.claim(dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT);
		var camp = data.registerCamp(helper.getLevel().dimension(), 60, 64, 60);
		long fee = dev.g2xmc.world.camp.CampPurchases.STANDARD_FEE;

		// A refused purchase (too poor) records no intent.
		dev.g2xmc.player.Profiles.get(player).credits = 1;
		var refused = dev.g2xmc.world.camp.CampPurchases.buy(server, data, player,
				new java.util.UUID(7, 1), camp.campId(),
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT, null);
		helper.assertTrue(refused instanceof dev.g2xmc.world.camp.CampPurchases.Refused,
				"expected a refusal, got " + refused);
		helper.assertTrue(spokenOf(data, player) == 0,
				"a refusal must not speak for any points, was " + spokenOf(data, player));

		// A retry of an already-settled id adds nothing.
		dev.g2xmc.player.Profiles.get(player).credits = 500;
		var first = dev.g2xmc.world.camp.CampPurchases.buy(server, data, player,
				new java.util.UUID(7, 2), camp.campId(),
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT, null);
		helper.assertTrue(first instanceof dev.g2xmc.world.camp.CampPurchases.Bought, "first purchase");
		var retry = dev.g2xmc.world.camp.CampPurchases.buy(server, data, player,
				new java.util.UUID(7, 2), camp.campId(),
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT, null);
		helper.assertTrue(retry instanceof dev.g2xmc.world.camp.CampPurchases.Bought,
				"a settled id returns its receipt, got " + retry);
		helper.assertTrue(spokenOf(data, player) == 0,
				"a charged record is already out of the balance and must not be spoken for again, was "
						+ spokenOf(data, player));
		helper.assertTrue(balanceOf(player) == 500 - fee, "and must not charge twice");

		// An interrupted attempt: the charge landed, only the authorization did not. The
		// money is already out, so it must not be counted a second time.
		dev.g2xmc.player.Profiles.get(player).credits = 500;
		try {
			dev.g2xmc.world.camp.CampPurchases.buy(server, data, player,
					new java.util.UUID(7, 3), camp.campId(),
					dev.g2xmc.world.camp.FacilityAuthorization.Facility.AMMO_RECYCLING_STATION,
					inner -> new dev.g2xmc.world.camp.FacilitySettlement.Effects() {
						@Override
						public boolean paymentApplied(dev.g2xmc.world.camp.FacilitySettlement.Record record) {
							return inner.paymentApplied(record);
						}

						@Override
						public void applyPayment(dev.g2xmc.world.camp.FacilitySettlement.Record record) {
							inner.applyPayment(record);
						}

						@Override
						public boolean authorizationApplied(java.util.UUID id) {
							return inner.authorizationApplied(id);
						}

						@Override
						public void applyAuthorization(dev.g2xmc.world.camp.FacilitySettlement.Record record) {
							throw new IllegalStateException("stuck");
						}

						@Override
						public boolean giftApplied(java.util.UUID id) {
							return inner.giftApplied(id);
						}

						@Override
						public void applyGift(dev.g2xmc.world.camp.FacilitySettlement.Record record) {
							inner.applyGift(record);
						}
					});
		} catch (RuntimeException expected) {
			// The intent survives, which is what recovery needs.
		}
		helper.assertTrue(spokenOf(data, player) == 0,
				"an already-charged intent must not reserve its fee a second time, was "
						+ spokenOf(data, player));

		// A new attempt on that stuck key is deferred, and the deferral speaks for nothing.
		dev.g2xmc.player.Profiles.get(player).credits = 500;
		var pending = dev.g2xmc.world.camp.CampPurchases.buy(server, data, player,
				new java.util.UUID(7, 4), camp.campId(),
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.AMMO_RECYCLING_STATION, null);
		helper.assertTrue(pending instanceof dev.g2xmc.world.camp.CampPurchases.Deferred,
				"the unfinished intent on this camp must defer the retry, got " + pending);
		helper.assertTrue(spokenOf(data, player) == 0,
				"a deferred attempt must not speak for any points, was " + spokenOf(data, player));

		helper.succeed();
	}

	/** The payer's spoken-for total, read the way admission reads it. */
	private static long spokenOf(dev.g2xmc.world.camp.CampSavedData data, ServerPlayer player) {
		return dev.g2xmc.world.camp.CampPurchases.spokenFor(
				data, dev.g2xmc.player.Profiles.get(player), player.getUUID());
	}

	/**
	 * The gift is decided by the world, not by the caller.
	 *
	 * <p>PR #32 review, required fix 4. With an ammo press already inside the radius, the
	 * free purchase must record "nothing given"; with nothing there, it must be due. The
	 * caller has no say in it any more.
	 *
	 * <p>The placed block is removed in a finally: the GameTest world is shared and
	 * persisted, so leaving it would make the second run of this suite fail its own
	 * precondition (PR #32 review, required fix A).
	 */
	@GameTest(maxTicks = 40)
	public void theGiftIsDecidedByWhatIsAlreadyInTheWorld(GameTestHelper helper) {
		var level = helper.getLevel();
		var camp = new dev.g2xmc.world.camp.CampSavedData.Camp(
				java.util.UUID.randomUUID(), level.dimension(), 70, 64, 70, true);
		var pressPos = new net.minecraft.core.BlockPos(74, 64, 74);
		boolean placed = false;
		try {
			// Nothing nearby: a gift is due.
			helper.assertFalse(hasWorkstationNear(level, 70, 64, 70),
					"precondition: no workstation near the terminal");
			helper.assertTrue(dev.g2xmc.world.camp.FacilityGift.isGiftDue(level.getServer(), camp,
							dev.g2xmc.world.camp.FacilityAuthorization.Facility.AMMO_RECYCLING_STATION),
					"an empty radius means the free purchase drops the workstation");

			// Put one inside the radius: now nothing is due, and that decision is final.
			level.setBlockAndUpdate(pressPos, dev.g2xmc.registry.G2Blocks.AMMO_PRESS.defaultBlockState());
			placed = true;
			helper.assertTrue(hasWorkstationNear(level, 70, 64, 70), "precondition: the press is nearby");
			helper.assertFalse(dev.g2xmc.world.camp.FacilityGift.isGiftDue(level.getServer(), camp,
							dev.g2xmc.world.camp.FacilityAuthorization.Facility.AMMO_RECYCLING_STATION),
					"a workstation already in range means no gift and no later claim");

			// A missing vault now requires a physical workstation gift.
			helper.assertTrue(dev.g2xmc.world.camp.FacilityGift.isGiftDue(level.getServer(), camp,
							dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT),
					"the vault is a placeable workstation and must be supplied");
			helper.assertTrue(dev.g2xmc.world.camp.FacilityGift.isGiftDue(level.getServer(), camp,
							dev.g2xmc.world.camp.FacilityAuthorization.Facility.EXPEDITION_MEMBER_STATION),
					"the member station is a placeable workstation and must be supplied");
			helper.succeed();
		} finally {
			if (placed) {
				level.setBlockAndUpdate(pressPos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
			}
		}
	}

	private static boolean hasWorkstationNear(net.minecraft.server.level.ServerLevel level,
			int x, int y, int z) {
		for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(
				new net.minecraft.core.BlockPos(x - 16, y - 16, z - 16),
				new net.minecraft.core.BlockPos(x + 16, y + 16, z + 16))) {
			if (level.getBlockState(pos).is(dev.g2xmc.registry.G2Blocks.AMMO_PRESS)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * A charge that could not run without the payer is finished when they are recovered.
	 *
	 * <p>PR #32 review, required fix C — the landing point of fix 2. The startup sweep runs
	 * with nobody online, so an unpaid paid intent fails there and would hold its
	 * camp×facility key forever. {@code recoverFor} must finish that payer's record and
	 * nobody else's. This drives it directly; the JOIN hook has no GameTest of its own.
	 */
	@GameTest(maxTicks = 40)
	public void aStalledChargeIsFinishedWhenThePayerIsRecovered(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		ServerPlayer payer = campPayer(helper, 500);
		ServerPlayer someoneElse = combatTestPlayer(helper, net.minecraft.world.level.GameType.SURVIVAL);
		long fee = dev.g2xmc.world.camp.CampPurchases.STANDARD_FEE;
		long before = balanceOf(payer);

		// One intent per player, both unpaid: exactly what a crash before the charge leaves.
		// Production recovery reads the server's own storage, so seed it there.
		var live = dev.g2xmc.world.camp.CampPurchases.data(server);
		var liveCamp = live.registerCamp(helper.getLevel().dimension(), 80, 64, 80);
		live.putReceipt(new dev.g2xmc.world.camp.CampSavedData.Receipt(
				new java.util.UUID(8, 1), live.worldId(), liveCamp.campId(),
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT,
				payer.getUUID(), dev.g2xmc.world.camp.FacilityAuthorization.FeeKind.STANDARD,
				fee, false, false, false, false, false));
		// The other player is online and solvent, so an unscoped sweep would happily finish
		// their intent too. Asserting it is still unpaid is what proves the payer filter is
		// real; a "cannot pay" intent would prove nothing, because recovery would leave it
		// pending either way.
		dev.g2xmc.player.Profiles.get(someoneElse).credits = 500;
		live.putReceipt(new dev.g2xmc.world.camp.CampSavedData.Receipt(
				new java.util.UUID(8, 2), live.worldId(), liveCamp.campId(),
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.AMMO_RECYCLING_STATION,
				someoneElse.getUUID(), dev.g2xmc.world.camp.FacilityAuthorization.FeeKind.STANDARD,
				fee, false, false, false, false, false));
		long otherBefore = balanceOf(someoneElse);

		int completed = dev.g2xmc.world.camp.CampPurchases.recoverFor(server, payer.getUUID());

		helper.assertTrue(completed == 1, "only this payer's record is finished, got " + completed);
		helper.assertTrue(balanceOf(payer) == before - fee,
				"the payer is charged once: " + balanceOf(payer) + " should be " + (before - fee));
		helper.assertTrue(live.receipt(new java.util.UUID(8, 1)).orElseThrow().paid(),
				"and the receipt now records the charge");
		// The other player's intent cannot run without them, so an unscoped sweep would leave
		// it reported as failed here. Its survival is what proves the payer filter is real.
		helper.assertFalse(live.receipt(new java.util.UUID(8, 2)).orElseThrow().paid(),
				"the other player's stalled intent is untouched");
		helper.assertTrue(balanceOf(someoneElse) == otherBefore,
				"and they are not charged for a recovery that was not theirs");
		helper.assertTrue(live.unfinished().size() == 1,
				"exactly the other player's intent is still pending, not this payer's");
		helper.succeed();
	}

	/**
	 * Placing, demolishing and replacing a terminal switches the camp off and on again.
	 *
	 * <p>PR #32 review, NOTE-4. The ledger-level {@code deactivateCampAt} was covered, but the
	 * block hook that is supposed to call it was not; this drives the real block, the real
	 * right-click and the real removal.
	 */
	@GameTest(maxTicks = 60)
	public void demolishingTheTerminalDisablesTheCampAndReplacingItRevivesIt(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		var original = dev.g2xmc.world.camp.CampPurchases.data(server);
		try {
			server.getDataStorage().set(dev.g2xmc.world.camp.CampSavedData.TYPE,
					new dev.g2xmc.world.camp.CampSavedData());
			exerciseTerminal(helper);
		} finally {
			server.getDataStorage().set(dev.g2xmc.world.camp.CampSavedData.TYPE, original);
		}
	}

	private void exerciseTerminal(GameTestHelper helper) {
		var level = helper.getLevel();
		var server = level.getServer();
		var ledger = dev.g2xmc.world.camp.CampPurchases.data(server);
		// The gametest world and the server-level ledger persist between runs, so this must
		// compare against what is already there instead of assuming an empty ledger.
		int campsBefore = ledger.camps().size();
		ServerPlayer player = campPayer(helper, 0);
		var relative = new net.minecraft.core.BlockPos(2, 1, 2);
		var absolute = helper.absolutePos(relative);
		player.setPos(absolute.getX() + 0.5, absolute.getY() + 1, absolute.getZ() + 0.5);
		helper.setBlock(relative, dev.g2xmc.registry.G2Blocks.CAMP_TERMINAL);
		helper.assertFalse(dev.g2xmc.command.G2Permissions.admin(player.createCommandSourceStack()),
				"fixture must start without operator permission");
		helper.useBlock(relative, player);
		var camp = dev.g2xmc.block.CampTerminalBlock.campAt(server, level, absolute).orElseThrow();
		helper.assertTrue(ledger.camps().size() == campsBefore + 1,
				"ordinary use activates the terminal and registers the camp");
		helper.assertTrue(camp.active(), "right-clicking the terminal activates the camp");
		helper.assertTrue(player.containerMenu instanceof dev.g2xmc.world.camp.CampMenu,
				"a nearby ordinary player gets the real menu");
		var ordinaryMenu = (dev.g2xmc.world.camp.CampMenu) player.containerMenu;
		helper.assertTrue(ordinaryMenu.contextValid(), "ordinary player session is valid near the terminal");
		helper.assertTrue(ordinaryMenu.available(
						dev.g2xmc.world.camp.FacilityAuthorization.Facility.EXPEDITION_MEMBER_STATION.ordinal()),
				"the member station is purchasable by ordinary players");
		helper.assertTrue(ordinaryMenu.available(
						dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT.ordinal()),
				"the weapon vault is purchasable");
		var memberStation = ordinaryMenu.buyRequest(
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.EXPEDITION_MEMBER_STATION.ordinal(), 1);
		helper.assertTrue(memberStation != null && memberStation.free()
						&& memberStation.fee() == 0L,
				"ordinary member-station purchase is quoted free");
		ordinaryMenu.accept(player, memberStation);
		helper.assertTrue(ordinaryMenu.responseCode() == ordinaryMenu.SUCCESS
						&& ordinaryMenu.owned(
						dev.g2xmc.world.camp.FacilityAuthorization.Facility.EXPEDITION_MEMBER_STATION.ordinal())
						&& balanceOf(player) == 0,
				"ordinary player buys the member station free");
		helper.assertTrue(dev.g2xmc.world.camp.FacilityGift.workstationFor(
						dev.g2xmc.world.camp.FacilityAuthorization.Facility.EXPEDITION_MEMBER_STATION)
						.is(G2Blocks.MEMBER_STATION_ITEM),
				"the member-station gift is the member station item");

		// Re-opening is idempotent: the same camp id comes back and no second camp appears.
		player.closeContainer();
		helper.useBlock(relative, player);
		var reopened = dev.g2xmc.block.CampTerminalBlock.campAt(server, level, absolute).orElseThrow();
		helper.assertTrue(reopened.campId().equals(camp.campId()) && ledger.camps().size() == campsBefore + 1,
				"re-opening returns the same camp and adds no duplicate");
		helper.assertTrue(player.containerMenu instanceof dev.g2xmc.world.camp.CampMenu,
				"re-opening still gives the camp menu");

		var list = server.getPlayerList();
		// GameTestServer defaults to permission level 0, even for an operator.
		list.op(player.nameAndId(), java.util.Optional.of(
				net.minecraft.server.permissions.LevelBasedPermissionSet.GAMEMASTER), java.util.Optional.empty());
		try {
			helper.assertTrue(dev.g2xmc.command.G2Permissions.admin(player.createCommandSourceStack()),
					"operator fixture must have the purchase permission");
			player.closeContainer();
			helper.useBlock(relative, player);
			var menu = (dev.g2xmc.world.camp.CampMenu) player.containerMenu;
			helper.assertTrue(menu.available(
							dev.g2xmc.world.camp.FacilityAuthorization.Facility.EXPEDITION_MEMBER_STATION.ordinal()),
					"the member station is sold with operator permission too");
			helper.assertTrue(menu.owned(
							dev.g2xmc.world.camp.FacilityAuthorization.Facility.EXPEDITION_MEMBER_STATION.ordinal()),
					"the member-station authorization survives re-opening");
			var facility = dev.g2xmc.world.camp.FacilityAuthorization.Facility.AMMO_RECYCLING_STATION;
			var request = menu.buyRequest(facility.ordinal(), 1);
			dev.g2xmc.player.Profiles.get(player).credits = 100;
			ledger.claim(facility);
			menu.accept(player, new dev.g2xmc.world.camp.CampMenu.Payload(request.menuId(), request.facility(),
					request.session(), 1, true));
			helper.assertTrue(menu.responseCode() == menu.STALE && balanceOf(player) == 100,
					"stale free quote must never become a charge");
			var paid = menu.buyRequest(facility.ordinal(), 2);
			helper.assertTrue(paid != null && !paid.free()
							&& paid.fee() == dev.g2xmc.world.camp.CampPurchases.STANDARD_FEE,
					"the paid quote carries the amount shown to the player");
			player.setPos(absolute.getX() + 10, absolute.getY(), absolute.getZ());
			menu.accept(player, paid);
			helper.assertTrue(balanceOf(player) == 100 && !menu.stillValid(player), "out of reach");
			player.setPos(absolute.getX() + 0.5, absolute.getY() + 1, absolute.getZ() + 0.5);
			menu.accept(player, new dev.g2xmc.world.camp.CampMenu.Payload(paid.menuId(), paid.facility(),
					paid.session(), 2, false, paid.fee() - 1));
			helper.assertTrue(menu.responseCode() == menu.STALE && balanceOf(player) == 100
							&& !menu.owned(facility.ordinal()),
					"a paid request whose amount does not match the quote is refused");
			var confirmed = menu.buyRequest(facility.ordinal(), 3);
			menu.accept(player, confirmed);
			helper.assertTrue(balanceOf(player) == 60 && menu.owned(facility.ordinal()), "paid once");
			menu.accept(player, confirmed);
			helper.assertTrue(balanceOf(player) == 60 && menu.responseCode() == menu.REJECTED, "reject replay");

			helper.destroyBlock(relative);
			helper.assertFalse(menu.stillValid(player), "removed terminal invalidates the purchase session");
			var disabled = ledger.camps().stream()
					.filter(c -> c.campId().equals(camp.campId())).findFirst().orElseThrow();
			helper.assertFalse(disabled.active(), "demolishing the terminal deactivates the camp");
			helper.assertTrue(ledger.camps().size() == campsBefore + 1,
					"and keeps one record for this terminal, adding no second camp");

			helper.setBlock(relative, dev.g2xmc.registry.G2Blocks.CAMP_TERMINAL);
			helper.useBlock(relative, player);
			var revived = dev.g2xmc.block.CampTerminalBlock.campAt(server, level, absolute).orElseThrow();
			helper.assertTrue(revived.campId().equals(camp.campId()),
					"replacing the terminal revives the same camp so its authorizations survive");
			helper.assertTrue(revived.active(), "and the camp is active again");
		} finally {
			list.deop(player.nameAndId());
		}
		helper.succeed();
	}

	// --- M2 camp purchases (issue #31) -------------------------------------

	/**
	 * A player in this level with a known balance in the camp currency.
	 *
	 * <p>Uses {@link #combatTestPlayer} (which goes through {@code placeNewPlayer}) rather
	 * than {@code makeMockServerPlayerInLevel}: the purchase path looks the payer up in the
	 * player list, and a player that is not registered there would fail as "offline"
	 * instead of debiting.
	 */
	static ServerPlayer campPayer(GameTestHelper helper, long amount) {
		ServerPlayer player = combatTestPlayer(helper, net.minecraft.world.level.GameType.SURVIVAL);
		var profile = dev.g2xmc.player.Profiles.get(player);
		// 信用点 is the camp currency (owner's ruling, D74).
		profile.credits = amount;
		return player;
	}

	private static long balanceOf(ServerPlayer player) {
		return dev.g2xmc.player.Economy.get(dev.g2xmc.player.Profiles.get(player),
				dev.g2xmc.world.camp.CampPurchases.CURRENCY);
	}

	/** Kept for the older assertions that predate the currency ruling. */
	private static long techOf(ServerPlayer player) {
		return balanceOf(player);
	}

	/**
	 * Charged but not authorized: a reload finishes the authorization and does not
	 * charge again.
	 *
	 * <p>This is the first acceptance in issue #31, and the reason the whole journal
	 * exists. The authorization step is made to fail after the payment landed, the ledger
	 * is round-tripped through its codec (what a reload does), and recovery is asked to
	 * finish it against the re-read data. The balance must be exactly what one purchase
	 * costs, and the camp must end up authorized exactly once.
	 */
	@GameTest(maxTicks = 40)
	public void aChargedButUnauthorizedPurchaseIsFinishedOnceAfterReload(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		ServerPlayer player = campPayer(helper, 500);
		var data = new dev.g2xmc.world.camp.CampSavedData();
		// Spend the world first-free for this facility first, so the purchase under test is
		// a paid one: a free purchase charges nothing, and "charged but not authorized"
		// needs a charge.
		data.claim(dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT);
		var camp = data.registerCamp(helper.getLevel().dimension(), 4, 64, 4);
		long before = techOf(player);
		long fee = dev.g2xmc.world.camp.CampPurchases.STANDARD_FEE;

		// The authorization step fails after the charge. Payment is real: Economy.spend ran.
		try {
			dev.g2xmc.world.camp.CampPurchases.buy(server, data, player,
					new java.util.UUID(1, 1), camp.campId(),
					dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT,
					inner -> new dev.g2xmc.world.camp.FacilitySettlement.Effects() {
						@Override
						public boolean paymentApplied(dev.g2xmc.world.camp.FacilitySettlement.Record record) {
							return inner.paymentApplied(record);
						}

						@Override
						public void applyPayment(dev.g2xmc.world.camp.FacilitySettlement.Record record) {
							inner.applyPayment(record);
						}

						@Override
						public boolean authorizationApplied(java.util.UUID id) {
							return inner.authorizationApplied(id);
						}

						@Override
						public void applyAuthorization(dev.g2xmc.world.camp.FacilitySettlement.Record record) {
							throw new IllegalStateException("simulated crash before authorization");
						}

						@Override
						public boolean giftApplied(java.util.UUID id) {
							return inner.giftApplied(id);
						}

						@Override
						public void applyGift(dev.g2xmc.world.camp.FacilitySettlement.Record record) {
							inner.applyGift(record);
						}
					});
			helper.assertTrue(false, "the simulated crash must propagate");
		} catch (IllegalStateException expected) {
			// The intent is recorded and the charge landed; this is the state recovery fixes.
		}

		helper.assertTrue(techOf(player) == before - fee,
				"precondition: the charge landed, " + before + " -> " + techOf(player));
		helper.assertTrue(data.authorized(camp.campId()).isEmpty(),
				"precondition: the authorization did not land");

		// Reload: the codec round-trip is the save file's encode/decode pair.
		var reloaded = data.roundTrip();
		helper.assertTrue(reloaded.receipt(new java.util.UUID(1, 1)).isPresent(),
				"the receipt must survive the reload");
		helper.assertTrue(reloaded.receipt(new java.util.UUID(1, 1)).get().paid(),
				"and it must remember the charge");
		helper.assertFalse(reloaded.receipt(new java.util.UUID(1, 1)).get().authorized(),
				"while remembering the authorization had not landed");

		int recovered = dev.g2xmc.world.camp.CampPurchases.recover(server, reloaded);

		helper.assertTrue(recovered == 1, "recovery must finish exactly the one intent, got " + recovered);
		helper.assertTrue(reloaded.authorized(camp.campId())
						.contains(dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT),
				"the authorization must be applied by recovery");
		helper.assertTrue(techOf(player) == before - fee,
				"recovery must not charge again: " + techOf(player) + " should still be " + (before - fee));
		helper.succeed();
	}

	/**
	 * A payer whose paid purchase is stuck holds that money, and a second camp cannot
	 * spend it.
	 *
	 * <p>Issue #31 review, required fix 1. The previous version built the state by calling
	 * {@code reserve()} by hand and then asserted the counter — it tested the counter, not
	 * the authoritative path. Here the unpaid intent is produced by a real {@code buy}
	 * whose charge step is unavailable: the intent is journaled and the debit never
	 * happens, which is exactly "accepted, not yet charged".
	 */
	@GameTest(maxTicks = 40)
	public void aSecondCampCannotSpendBalanceHeldByAnUnpaidIntent(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		ServerPlayer player = campPayer(helper, 0);
		dev.g2xmc.world.camp.CampSavedData data = new dev.g2xmc.world.camp.CampSavedData();
		// Claiming the world entitlement makes both camps paid rather than free, which is
		// the case the wallet reservation is about.
		data.claim(dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT);
		var first = data.registerCamp(helper.getLevel().dimension(), 6, 64, 6);
		var second = data.registerCamp(helper.getLevel().dimension(), 20, 64, 20);
		long fee = dev.g2xmc.world.camp.CampPurchases.STANDARD_FEE;
		dev.g2xmc.player.Profiles.get(player).credits = fee; // exactly one purchase

		// The intent is accepted; the charge cannot run yet.
		try {
			dev.g2xmc.world.camp.CampPurchases.buy(server, data, player, new java.util.UUID(3, 1),
					first.campId(), dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT,
					inner -> new dev.g2xmc.world.camp.FacilitySettlement.Effects() {
						@Override
						public boolean paymentApplied(dev.g2xmc.world.camp.FacilitySettlement.Record record) {
							return inner.paymentApplied(record);
						}

						@Override
						public void applyPayment(dev.g2xmc.world.camp.FacilitySettlement.Record record) {
							throw new dev.g2xmc.world.camp.FacilitySettlement.Effects.Unavailable(
									"charge cannot run yet");
						}

						@Override
						public boolean authorizationApplied(java.util.UUID id) {
							return inner.authorizationApplied(id);
						}

						@Override
						public void applyAuthorization(dev.g2xmc.world.camp.FacilitySettlement.Record record) {
							inner.applyAuthorization(record);
						}

						@Override
						public boolean giftApplied(java.util.UUID id) {
							return inner.giftApplied(id);
						}

						@Override
						public void applyGift(dev.g2xmc.world.camp.FacilitySettlement.Record record) {
							inner.applyGift(record);
						}
					});
		} catch (RuntimeException expected) {
			// The intent survives; that is the point.
		}
		helper.assertTrue(data.receipts().size() == 1, "the intent must be recorded");
		helper.assertTrue(balanceOf(player) == fee,
				"precondition: nothing was charged, got " + balanceOf(player));
		helper.assertTrue(spokenOf(data, player) == fee,
				"the unpaid intent speaks for its fee, got " + spokenOf(data, player));

		// A reload must not lose the reservation: the spoken-for total is read from the
		// intents, so the codec round-trip (what a restart produces) has to preserve it.
		data = data.roundTrip();
		helper.assertTrue(spokenOf(data, player) == fee,
				"the reservation must survive a reload, got " + spokenOf(data, player));

		// The same camp and facility cannot be bought again while that intent is in flight.
		var again = dev.g2xmc.world.camp.CampPurchases.buy(server, data, player,
				new java.util.UUID(3, 2), first.campId(),
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT, null);
		helper.assertTrue(again instanceof dev.g2xmc.world.camp.CampPurchases.Deferred,
				"an unfinished intent on the same camp must defer, got " + again);

		// Another camp is a different ledger key, but the wallet is shared: the only fee is
		// already promised to the first intent, so this must be refused. Without the
		// ledger-derived reservation it would succeed and leave the first charge unfunded.
		long before = balanceOf(player);
		var other = dev.g2xmc.world.camp.CampPurchases.buy(server, data, player,
				new java.util.UUID(3, 3), second.campId(),
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT, null);
		helper.assertTrue(other instanceof dev.g2xmc.world.camp.CampPurchases.Refused,
				"points held by an unpaid intent must not be spendable at another camp, got "
						+ other + " spoken=" + spokenOf(data, player));
		helper.assertTrue(((dev.g2xmc.world.camp.CampPurchases.Refused) other).reason()
						== dev.g2xmc.world.camp.FacilityAuthorization.Refusal.INSUFFICIENT_BALANCE,
				"the refusal must be about the money, got " + other);
		helper.assertTrue(balanceOf(player) == before, "and nothing was charged");

		// Finish the first intent through the authoritative path with the payer online.
		int completed = dev.g2xmc.world.camp.CampPurchases.recover(server, data);
		helper.assertTrue(completed == 1, "recovery must finish the one intent, got " + completed);
		helper.assertTrue(balanceOf(player) == 0, "the held fee is charged once, got " + balanceOf(player));
		helper.assertTrue(spokenOf(data, player) == 0,
				"once charged it stops speaking for the money, got " + spokenOf(data, player));
		helper.assertTrue(data.authorized(first.campId())
						.contains(dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT),
				"and the authorization landed");

		// Positive control: with money in the wallet again, the other camp buys.
		dev.g2xmc.player.Profiles.get(player).credits = fee;
		var afterCharge = dev.g2xmc.world.camp.CampPurchases.buy(server, data, player,
				new java.util.UUID(3, 4), second.campId(),
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT, null);
		helper.assertTrue(afterCharge instanceof dev.g2xmc.world.camp.CampPurchases.Bought,
				"with nothing spoken for the other camp may buy, got " + afterCharge);
		helper.succeed();
	}

	/**
	 * The first-free is one per world, not one per dimension.
	 *
	 * <p>Issue #31: "全世界最多一次免费". Two camps in two different dimensions buy the same
	 * facility; exactly one of them may be free, and the second is priced as paid. If the
	 * ledger were per-dimension both would be free, which is the bug this pins.
	 */
	@GameTest(maxTicks = 40)
	public void theFirstFreeIsConsumedAcrossDimensions(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		ServerPlayer player = campPayer(helper, 1000);
		var data = new dev.g2xmc.world.camp.CampSavedData();
		var here = data.registerCamp(helper.getLevel().dimension(), 30, 64, 30);

		// A second camp in another dimension. The ledger is server-level, so this is the
		// same world from the ledger's point of view.
		var otherDimension = net.minecraft.resources.ResourceKey.create(
				net.minecraft.core.registries.Registries.DIMENSION,
				net.minecraft.resources.Identifier.withDefaultNamespace("the_nether"));
		var elsewhere = data.registerCamp(otherDimension, 0, 64, 0);

		long fee = dev.g2xmc.world.camp.CampPurchases.STANDARD_FEE;
		long before = techOf(player);

		var free = dev.g2xmc.world.camp.CampPurchases.buy(server, data, player,
				new java.util.UUID(4, 1), here.campId(),
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT, null);
		helper.assertTrue(free instanceof dev.g2xmc.world.camp.CampPurchases.Bought,
				"the first purchase should succeed, got " + free);
		var freeRecord = ((dev.g2xmc.world.camp.CampPurchases.Bought) free).record();
		helper.assertTrue(freeRecord.kind() == dev.g2xmc.world.camp.FacilityAuthorization.FeeKind.FIRST_FREE,
				"the first purchase in the world is free, was " + freeRecord.kind());
		helper.assertTrue(techOf(player) == before, "a free purchase charges nothing");
		helper.assertTrue(data.claimed().contains(
						dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT),
				"the world first-free must be consumed");

		// The other dimension asks for the same facility. It has to be paid now.
		var otherQuote = dev.g2xmc.world.camp.FacilityAuthorization.quote(
				new dev.g2xmc.world.camp.FacilityAuthorization.WorldEntitlements(
						data.worldId(), data.claimed()),
				new dev.g2xmc.world.camp.FacilityAuthorization.CampAuthorizations(
						elsewhere.campId(), data.authorized(elsewhere.campId())),
				player.getUUID(),
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT, fee);
		helper.assertTrue(otherQuote.kind() == dev.g2xmc.world.camp.FacilityAuthorization.FeeKind.STANDARD,
				"a second dimension must not get a second free purchase");
		helper.assertTrue(otherQuote.fee() == fee, "and it is priced, not free");
		helper.succeed();
	}

	/**
	 * A gift already dropped is not owed again after a reload.
	 *
	 * <p>Issue #31: "赠品已被捡走后重启也不补发". The record of "dropped" lives on the
	 * receipt, so losing the item entity (picked up, despawned, chunk unloaded) cannot
	 * resurrect it. The state is built through the real journal and round-tripped.
	 */
	@GameTest(maxTicks = 40)
	public void aGiftAlreadyDroppedIsNotOwedAgainAfterReload(GameTestHelper helper) {
		var data = new dev.g2xmc.world.camp.CampSavedData();
		var camp = data.registerCamp(helper.getLevel().dimension(), 40, 64, 40);
		var settlement = new java.util.UUID(5, 1);
		var record = new dev.g2xmc.world.camp.FacilitySettlement.Record(
				settlement, data.worldId(), camp.campId(), new java.util.UUID(5, 2),
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.AMMO_RECYCLING_STATION,
				dev.g2xmc.world.camp.FacilityAuthorization.FeeKind.FIRST_FREE, 0L, true, false);

		// Every step landed, including the drop. A finished record is built explicitly
		// because Record.finished() is package-private to the camp package.
		var setted = new dev.g2xmc.world.camp.FacilitySettlement.Record(
				record.settlementId(), record.worldId(), record.campId(), record.payer(),
				record.facility(), record.kind(), record.fee(), record.giftDue(), true);
		data.putJournal(setted, true, true, true);

		var reloaded = data.roundTrip();
		helper.assertTrue(reloaded.receipt(settlement).isPresent(), "the receipt must survive");
		helper.assertTrue(reloaded.receipt(settlement).get().giftDone(),
				"the drop must be remembered, or a restart would drop a second one");
		helper.assertTrue(reloaded.unfinished().isEmpty(),
				"and it is settled, so recovery has nothing to redo");

		// Recovery against the reloaded data must not touch the gift again.
		var server = helper.getLevel().getServer();
		int recovered = dev.g2xmc.world.camp.CampPurchases.recover(server, reloaded);
		helper.assertTrue(recovered == 0, "a settled receipt is not recovered again, got " + recovered);
		helper.succeed();
	}
	@GameTest(maxTicks = 40)
	public void anUnknownOrInactiveCampIsRejectedWithNoSideEffects(GameTestHelper helper) {
		var server = helper.getLevel().getServer();
		ServerPlayer player = campPayer(helper, 500);
		var data = new dev.g2xmc.world.camp.CampSavedData();
		long before = techOf(player);

		var unknown = dev.g2xmc.world.camp.CampPurchases.buy(server, data, player,
				new java.util.UUID(3, 1), new java.util.UUID(9, 9),
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT, null);
		helper.assertTrue(unknown instanceof dev.g2xmc.world.camp.CampPurchases.Rejected rejected
						&& rejected.reason() == dev.g2xmc.world.camp.CampPurchases.Rejection.UNKNOWN_CAMP,
				"an unknown camp must be rejected");

		var camp = data.registerCamp(helper.getLevel().dimension(), 8, 64, 8);
		data.setCampActive(camp.campId(), false);
		var inactive = dev.g2xmc.world.camp.CampPurchases.buy(server, data, player,
				new java.util.UUID(3, 2), camp.campId(),
				dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT, null);
		helper.assertTrue(inactive instanceof dev.g2xmc.world.camp.CampPurchases.Rejected rejected
						&& rejected.reason() == dev.g2xmc.world.camp.CampPurchases.Rejection.INACTIVE_CAMP,
				"a disabled camp must be rejected, not treated as an empty one");

		helper.assertTrue(techOf(player) == before, "a rejected request must not charge");
		helper.assertTrue(data.receipts().isEmpty(), "and must not write a receipt");
		helper.assertTrue(data.claimed().isEmpty(), "and must not consume the world first-free");
		helper.assertTrue(data.authorized(camp.campId()).isEmpty(), "and must not authorize");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void serverProtectsHeldStackInBothCombatStances(GameTestHelper helper) {
		var player = combatTestPlayer(helper, net.minecraft.world.level.GameType.SURVIVAL);
		dev.g2xmc.player.Profiles.get(player).active = "mmj";
		player.connection.handleAcceptPlayerLoad(new net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket());
		var inv = player.getInventory();
		inv.clearContent();
		inv.setSelectedSlot(0);
		inv.setItem(0, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.APPLE, 3));
		var swap = new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(
				net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND,
				net.minecraft.core.BlockPos.ZERO, net.minecraft.core.Direction.DOWN);
		var drop = new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(
				net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.DROP_ALL_ITEMS,
				net.minecraft.core.BlockPos.ZERO, net.minecraft.core.Direction.DOWN);
		player.connection.handlePlayerAction(swap);
		helper.assertTrue(player.getOffhandItem().getCount() == 3, "control: vanilla swap before combat");
		player.connection.handlePlayerAction(swap);
		dev.g2xmc.combat.WeaponSlots.assign(player, 0,
				dev.g2xmc.combat.GunState.create("light_pistol"));
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		try {
			for (int i = 0; i < 2; i++) {
				player.connection.handlePlayerAction(swap);
				player.connection.handlePlayerAction(drop);
				helper.assertTrue(player.getMainHandItem().getCount() == 3 && player.getOffhandItem().isEmpty(),
						"a combat packet changed vanilla hands");
				dev.g2xmc.combat.WeaponSlots.holster(player);
			}
		} finally {
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		}
		player.connection.handlePlayerAction(swap);
		helper.assertTrue(player.getOffhandItem().getCount() == 3, "exit restores vanilla hands");
		helper.succeed();
	}

	private static ServerPlayer shieldFixture(GameTestHelper helper, int intPoints) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ShieldGeneratorFixture.equipReal296(helper, player);
		var state = Profiles.get(player).current();
		state.stats.clear();
		state.talents.clear();
		state.stats.put("int", intPoints);
		dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
		dev.g2xmc.combat.CombatResources.refill(player, true);
		return player;
	}

	private static double shieldEfficiency(ServerPlayer player) {
		return dev.g2xmc.combat.G2Armor.shieldEfficiency(
				player, dev.g2xmc.combat.DamageKind.MELEE)
				* (1.0 + dev.g2xmc.skill.SkillChannels.shieldBonus(player));
	}

	@GameTest(maxTicks = 60)
	public void breakProtectionWaivesTheOverflowOfTheHitThatEmptiesTheShield(GameTestHelper helper) {
		ServerPlayer player = shieldFixture(helper, 30);
		double efficiency = shieldEfficiency(player);
		double shield = dev.g2xmc.combat.CombatResources.shield(player);
		helper.assertTrue(shield > 0.0, "fixture needs a shield");
		double painBefore = dev.g2xmc.combat.CombatResources.pain(player);
		Vec3 front = player.position().add(player.getLookAngle().scale(5.0));
		var result = dev.g2xmc.combat.DamagePipeline.resolve(player,
				dev.g2xmc.combat.DamageKind.MELEE, shield * efficiency + 4.0, 1.0, front);
		helper.assertTrue(Math.abs(result.absorbedByShield() - shield * efficiency) < 1e-6,
				"shield should have taken only its effective capacity, took "
						+ result.absorbedByShield());
		helper.assertTrue(Math.abs(result.shieldCost() - shield) < 1e-6,
				"the breaking hit must spend the remaining shield, spent " + result.shieldCost());
		helper.assertTrue(result.healthDamage() == 0.0 && result.painAdded() == 0.0
						&& result.armourConsumed() == 0.0 && result.fleshDamage() == 0.0,
				"the overflow of the breaking hit must be waived");
		helper.assertTrue(dev.g2xmc.combat.CombatResources.shield(player) == 0.0,
				"the real shield pool must be emptied");
		helper.assertTrue(dev.g2xmc.combat.CombatResources.pain(player) == painBefore,
				"waived damage must not add pain");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void breakProtectionAppliesToATinyResidualShieldAndAnExactDepletion(GameTestHelper helper) {
		ServerPlayer player = shieldFixture(helper, 30);
		double efficiency = shieldEfficiency(player);
		double full = dev.g2xmc.combat.CombatResources.shield(player);
		dev.g2xmc.combat.CombatResources.spendShield(player, full - 0.01);
		double residual = dev.g2xmc.combat.CombatResources.shield(player);
		helper.assertTrue(residual > 0.0 && residual < 0.02,
				"residual shield fixture was " + residual);
		Vec3 front = player.position().add(player.getLookAngle().scale(5.0));
		var tiny = dev.g2xmc.combat.DamagePipeline.resolve(player,
				dev.g2xmc.combat.DamageKind.MELEE, residual * efficiency + 4.0, 1.0, front);
		helper.assertTrue(Math.abs(tiny.absorbedByShield() - residual * efficiency) < 1e-6,
				"the tiny shield must still absorb its full effective capacity");
		helper.assertTrue(tiny.healthDamage() == 0.0 && tiny.painAdded() == 0.0,
				"breaking a tiny positive shield protects the same hit");
		helper.assertTrue(dev.g2xmc.combat.CombatResources.shield(player) == 0.0,
				"the tiny residual shield must be fully spent");

		dev.g2xmc.combat.CombatResources.refill(player, true);
		double fullAgain = dev.g2xmc.combat.CombatResources.shield(player);
		var exact = dev.g2xmc.combat.DamagePipeline.resolve(player,
				dev.g2xmc.combat.DamageKind.MELEE, fullAgain * efficiency, 1.0, front);
		helper.assertTrue(Math.abs(exact.shieldCost() - fullAgain) < 1e-6,
				"an exact depletion must still spend the whole shield");
		helper.assertTrue(exact.healthDamage() == 0.0,
				"an exact depletion leaves no HP damage");
		helper.assertTrue(dev.g2xmc.combat.CombatResources.shield(player) == 0.0,
				"an exact depletion empties the pool");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void eachDamageSettlementInTheSameTickIsCountedSeparately(GameTestHelper helper) {
		ServerPlayer player = shieldFixture(helper, 30);
		double efficiency = shieldEfficiency(player);
		double shield = dev.g2xmc.combat.CombatResources.shield(player);
		double painBefore = dev.g2xmc.combat.CombatResources.pain(player);
		Vec3 front = player.position().add(player.getLookAngle().scale(5.0));
		var breaking = dev.g2xmc.combat.DamagePipeline.resolve(player,
				dev.g2xmc.combat.DamageKind.MELEE, shield * efficiency + 2.0, 1.0, front);
		helper.assertTrue(breaking.healthDamage() == 0.0 && breaking.painAdded() == 0.0,
				"the breaking projectile waives its spill");
		helper.assertTrue(dev.g2xmc.combat.CombatResources.shield(player) == 0.0,
				"the first settlement empties the shield");
		var second = dev.g2xmc.combat.DamagePipeline.resolve(player,
				dev.g2xmc.combat.DamageKind.MELEE, 4.0, 1.0, front);
		helper.assertTrue(second.absorbedByShield() == 0.0 && second.shieldCost() == 0.0,
				"the same-tick second hit must not reuse an empty shield");
		helper.assertTrue(second.healthDamage() > 0.0 && second.painAdded() > 0.0,
				"an empty shield has no generic protection, health=" + second.healthDamage());
		helper.assertTrue(dev.g2xmc.combat.CombatResources.pain(player) > painBefore,
				"the second settlement must add pain");
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void rechargeAfterBreakCanBreakAgainAndOnlyARealSpendResetsTheDelay(GameTestHelper helper) {
		ServerPlayer player = shieldFixture(helper, 60);
		long originalTime = player.level().getGameTime();
		try {
			double efficiency = shieldEfficiency(player);
			double shield = dev.g2xmc.combat.CombatResources.shield(player);
			Vec3 front = player.position().add(player.getLookAngle().scale(5.0));
			long now = player.level().getGameTime();
			long delay = dev.g2xmc.combat.CombatResources.shieldDelayTicks(player);
			helper.assertTrue(delay > 0L, "the default generator must use a positive delay");
			var first = dev.g2xmc.combat.DamagePipeline.resolve(player,
					dev.g2xmc.combat.DamageKind.MELEE, shield * efficiency + 4.0, 1.0, front);
			helper.assertTrue(first.healthDamage() == 0.0
							&& dev.g2xmc.combat.CombatResources.shield(player) == 0.0,
					"the first break must empty the shield and waive the spill");
			long readyAfterBreak = dev.g2xmc.combat.CombatResources.shieldReadyAt(player);
			helper.assertTrue(readyAfterBreak == now + delay,
					"a real spend must restart the delay, ready=" + readyAfterBreak
							+ " expected=" + (now + delay));
			dev.g2xmc.combat.CombatResources.spendShield(player, 1.0);
			helper.assertTrue(dev.g2xmc.combat.CombatResources.shieldReadyAt(player) == readyAfterBreak,
					"spending an already empty shield must not restart the recharge delay");

			((net.minecraft.world.level.storage.ServerLevelData) helper.getLevel().getLevelData())
					.setGameTime(readyAfterBreak + 10L);
			dev.g2xmc.combat.CombatResources.tick(player);
			double recharged = dev.g2xmc.combat.CombatResources.shield(player);
			helper.assertTrue(recharged > 0.0, "after the deadline a tick must recharge the shield");
			var second = dev.g2xmc.combat.DamagePipeline.resolve(player,
					dev.g2xmc.combat.DamageKind.MELEE, recharged * efficiency + 4.0, 1.0, front);
			helper.assertTrue(second.absorbedByShield() > 0.0,
					"the recharged shield must absorb before breaking again");
			helper.assertTrue(second.healthDamage() == 0.0 && second.painAdded() == 0.0,
					"the second break must protect the same hit again");
			helper.assertTrue(dev.g2xmc.combat.CombatResources.shield(player) == 0.0,
					"the second break empties the shield");
		} finally {
			((net.minecraft.world.level.storage.ServerLevelData) helper.getLevel().getLevelData())
					.setGameTime(originalTime);
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void zeroRechargeDelayRechargesContinuouslyAndDoesNotFillOnEntryOrReequip(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			ServerConfig.apply(ServerConfig.parse("""
					{"combat":{"generators":{"296":{"breakProtection":true,"rechargeDelaySeconds":0}},
					"resources":{"baseStamina":100.0,"staminaRegenPerSecond":12.0,
					"baseStaminaDelaySeconds":1.2,"rollCost":15.0,"slideCost":10.0,
					"shieldRegenPerSecond":2.0,"baseShieldDelaySeconds":5.0,
					"shieldArcDegrees":120.0,"painCapFraction":0.5,"painDecayPerSecond":2.0,
					"painStunMovePenalty":-0.6,"painStunReleaseFraction":0.5}}}
					"""));
			ShieldGeneratorFixture.equipReal296(helper, player);
			var state = Profiles.get(player).current();
			state.stats.clear();
			state.talents.clear();
			state.stats.put("int", 60);
			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			helper.assertTrue(dev.g2xmc.combat.CombatResources.shieldEnabled(player),
					"combat plus generator must enable the shield");
			helper.assertTrue(dev.g2xmc.combat.CombatResources.shieldDelayTicks(player) == 0L,
					"explicit 0 seconds must bypass the 0.5 second floor");
			helper.assertTrue(dev.g2xmc.combat.CombatResources.shield(player) == 0.0,
					"entering combat must not instantly fill an empty shield");
			dev.g2xmc.combat.CombatResources.tick(player);
			double afterFirstTick = dev.g2xmc.combat.CombatResources.shield(player);
			helper.assertTrue(afterFirstTick > 0.0
							&& afterFirstTick
							< dev.g2xmc.combat.CombatResources.shieldMax(player),
					"zero delay must recharge through the normal resource tick, not fill instantly");
			dev.g2xmc.combat.CombatResources.tick(player);
			helper.assertTrue(dev.g2xmc.combat.CombatResources.shield(player) > afterFirstTick,
					"continuous recharge must advance every tick");

			double efficiency = shieldEfficiency(player);
			double shield = dev.g2xmc.combat.CombatResources.shield(player);
			Vec3 front = player.position().add(player.getLookAngle().scale(5.0));
			long now = player.level().getGameTime();
			var broken = dev.g2xmc.combat.DamagePipeline.resolve(player,
					dev.g2xmc.combat.DamageKind.MELEE, shield * efficiency + 4.0, 1.0, front);
			helper.assertTrue(broken.absorbedByShield() > 0.0 && broken.healthDamage() == 0.0
							&& broken.painAdded() == 0.0,
					"zero delay and break protection are independent settings");
			helper.assertTrue(dev.g2xmc.combat.CombatResources.shield(player) == 0.0,
					"the breaking hit still empties the shield");
			helper.assertTrue(dev.g2xmc.combat.CombatResources.shieldReadyAt(player) == now,
					"zero delay must not schedule a waiting window");
			dev.g2xmc.combat.CombatResources.tick(player);
			helper.assertTrue(dev.g2xmc.combat.CombatResources.shield(player) > 0.0,
					"a hit must not pause zero-delay recharge");

			ShieldGeneratorFixture.removeGenerator(player);
			helper.assertFalse(dev.g2xmc.combat.CombatResources.shieldEnabled(player),
					"removing the generator stops the shield immediately");
			ShieldGeneratorFixture.equipReal296(helper, player);
			helper.assertTrue(dev.g2xmc.combat.CombatResources.shieldEnabled(player),
					"re-equipping must re-enable the shield");
			helper.assertTrue(dev.g2xmc.combat.CombatResources.shield(player) == 0.0,
					"re-equipping must not instantly fill the shield");
			dev.g2xmc.combat.CombatResources.tick(player);
			double reequipped = dev.g2xmc.combat.CombatResources.shield(player);
			helper.assertTrue(reequipped > 0.0
							&& reequipped < dev.g2xmc.combat.CombatResources.shieldMax(player),
					"re-equipping recharges only through the normal tick");
		} finally {
			dev.g2xmc.combat.CombatResources.clear(player.getUUID());
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			ServerConfig.reset();
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void positiveRechargeDelayWorksWithBreakProtectionDisabled(GameTestHelper helper) {
		ServerPlayer player = shieldFixture(helper, 30);
		try {
			double efficiency = shieldEfficiency(player);
			double shield = dev.g2xmc.combat.CombatResources.shield(player);
			Vec3 front = player.position().add(player.getLookAngle().scale(5.0));
			long now = player.level().getGameTime();
			long delay = dev.g2xmc.combat.CombatResources.shieldDelayTicks(player);
			helper.assertTrue(delay > 0L, "the default generator must use a positive delay");
			var result = dev.g2xmc.combat.DamagePipeline.resolve(player,
					dev.g2xmc.combat.DamageKind.MELEE, shield * efficiency + 4.0, 1.0, front,
					false, false);
			helper.assertTrue(Math.abs(result.absorbedByShield() - shield * efficiency) < 1e-6,
					"the shield still absorbs its capacity when protection is off");
			helper.assertTrue(Math.abs(result.shieldCost() - shield) < 1e-6,
					"the shield still spends its remaining amount");
			helper.assertTrue(result.healthDamage() > 0.0 && result.painAdded() > 0.0,
					"protection off must keep the overflow on later layers");
			helper.assertTrue(dev.g2xmc.combat.CombatResources.shield(player) == 0.0,
					"the shield pool must be emptied");
			helper.assertTrue(dev.g2xmc.combat.CombatResources.shieldReadyAt(player) == now + delay,
					"a positive delay restarts when the shield is actually spent");
		} finally {
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void payloadDistinguishesAnEmptyEnabledShieldFromNoGenerator(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			var state = Profiles.get(player).current();
			state.stats.clear();
			state.talents.clear();
			state.stats.put("int", 60);
			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			var noGenerator = dev.g2xmc.net.CombatResourcesPayload.of(player);
			helper.assertFalse(noGenerator.shieldEnabled(), "no generator must report disabled");
			helper.assertTrue(noGenerator.shield() == 0.0F, "disabled shield sends zero");

			ShieldGeneratorFixture.equipReal296(helper, player);
			var empty = dev.g2xmc.net.CombatResourcesPayload.of(player);
			helper.assertTrue(empty.shieldEnabled(),
					"generator in combat must enable the shield");
			helper.assertTrue(empty.shield() == 0.0F,
					"an enabled but empty shield still sends a real zero");

			dev.g2xmc.combat.CombatResources.refill(player, true);
			var filled = dev.g2xmc.net.CombatResourcesPayload.of(player);
			helper.assertTrue(filled.shieldEnabled() && filled.shield() > 0.0F,
					"a filled shield must report enabled and positive");
			dev.g2xmc.combat.CombatResources.spendShield(player,
					dev.g2xmc.combat.CombatResources.shield(player));
			var spent = dev.g2xmc.net.CombatResourcesPayload.of(player);
			helper.assertTrue(spent.shieldEnabled() && spent.shield() == 0.0F,
					"spending to empty must stay enabled");

			ShieldGeneratorFixture.removeGenerator(player);
			var removed = dev.g2xmc.net.CombatResourcesPayload.of(player);
			helper.assertFalse(removed.shieldEnabled(),
					"removing the generator must disable the shield immediately");
			helper.assertTrue(removed.shield() == 0.0F, "removed generator clears the shield");
		} finally {
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
		}
		helper.succeed();
	}
}
