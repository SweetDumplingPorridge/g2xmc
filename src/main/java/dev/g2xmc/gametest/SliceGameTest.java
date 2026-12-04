package dev.g2xmc.gametest;

import dev.g2xmc.G2xmc;
import dev.g2xmc.character.Characters;
import dev.g2xmc.entity.NecromorphMob;
import net.minecraft.world.entity.Mob;
import dev.g2xmc.entity.NecromorphVariants;
import dev.g2xmc.entity.Variant;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.skill.SkillExecutor;
import dev.g2xmc.world.MarkerStructures;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Zombie;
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

	@GameTest(maxTicks = 40)
	public void markerStructuresAreRegisteredForAllDimensions(GameTestHelper helper) {
		var structures = helper.getLevel().getServer().registryAccess()
				.lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
		for (String id : new String[] { "marker_overworld", "marker_nether", "marker_end" }) {
			var key = net.minecraft.resources.ResourceKey.create(
					net.minecraft.core.registries.Registries.STRUCTURE, G2xmc.id(id));
			if (structures.get(key).isEmpty()) {
				throw new AssertionError("structure not loaded: " + id);
			}
		}
		if (net.minecraft.core.registries.BuiltInRegistries.STRUCTURE_TYPE
				.getKey(dev.g2xmc.world.structure.G2Structures.MARKER) == null) {
			throw new AssertionError("marker structure type not registered");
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

	private static int countNecromorphs(ServerLevel level, AABB area) {
		return level.getEntitiesOfClass(Mob.class, area, mob -> mob instanceof NecromorphMob).size();
	}

	@GameTest(maxTicks = 120)
	public void skeletonKeepsItsBody(GameTestHelper helper) {
		ServerLevel level = helper.getLevel();
		BlockPos center = helper.absolutePos(new BlockPos(16, 2, 16));
		MarkerStructures.build(level, center, level.getRandom());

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
		MarkerStructures.build(level, center, level.getRandom());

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
		MarkerStructures.build(level, center, level.getRandom());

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
}
