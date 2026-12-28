package dev.g2xmc.loot;

import java.util.List;

import dev.g2xmc.combat.GunState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

public final class ArmoryFindsGameTest {
	@GameTest(maxTicks = 60)
	public void allFieldSuppliesReachableAndOnlyOnce(GameTestHelper helper) {
		var draws = RandomSource.create(5467);
		var found = new java.util.BitSet();
		for (var table : List.of(new ArmoryFinds.Supplies(1,0,0), new ArmoryFinds.Supplies(0,1,0),
				new ArmoryFinds.Supplies(0,0,1))) {
			for (int i=0; i<10000; i++) found.set(table.roll(draws));
		}
		helper.assertTrue(found.cardinality() == 496 && found.nextSetBit(0) == 944 && found.nextClearBit(944) == 1440,
				"443 valuables, 43 research and 10 classified documents");
		for (int id=1387; id<=1439; id++)
			helper.assertTrue(dev.g2xmc.data.TechDataRules.points(id) >= 250, "missing tech value " + id);
		var p = helper.makeMockServerPlayerInLevel();
		var drops = new java.util.ArrayList<net.minecraft.world.item.ItemStack>();
		for (int i=0; i<32 && drops.isEmpty(); i++) {
			BlockPos pos = helper.absolutePos(new BlockPos(5, 3+i, 6));
			ArmoryFinds.resolve(p, draws, pos, drops::add);
			int size = drops.size();
			ArmoryFinds.resolve(p, draws, pos, drops::add);
			helper.assertTrue(drops.size() == size, "re-opening must not roll supplies again");
		}
		helper.assertTrue(drops.size() == 1 && !drops.getFirst().isEmpty(), "one actual item");
		helper.succeed();
	}

	private static RandomSource hit(double probability) {
		for (long seed = 1L; seed < 100_000L; seed++) {
			if (RandomSource.create(seed).nextDouble() < probability) {
				return RandomSource.create(seed);
			}
		}
		throw new IllegalStateException("no hit seed");
	}

	private static RandomSource miss(double probability) {
		for (long seed = 1L; seed < 100_000L; seed++) {
			if (RandomSource.create(seed).nextDouble() >= probability) {
				return RandomSource.create(seed);
			}
		}
		throw new IllegalStateException("no miss seed");
	}

	private static List<GunState> ordinaryGuns(ServerPlayer player) {
		return Profiles.get(player).loadout.armory().guns().stream()
				.filter(g -> g.origin() != GunState.Origin.EXCLUSIVE).toList();
	}

	@GameTest(maxTicks = 40)
	public void firstResolveGrantsOneSearchGunAndSettlesTheContainer(GameTestHelper helper) {
		ArmoryFinds.init();
		double probability = ArmoryFinds.config().fieldSiteProbability();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		BlockPos pos = helper.absolutePos(new BlockPos(3, 2, 3));

		helper.assertTrue(ArmoryFinds.resolve(player, hit(probability), pos),
				"the first effective resolve must roll a gun when the roll hits");
		List<GunState> guns = ordinaryGuns(player);
		helper.assertTrue(guns.size() == 1, "exactly one gun is granted, got " + guns.size());
		GunState found = guns.get(0);
		helper.assertTrue(found.origin() == GunState.Origin.SEARCH,
				"a search find carries SEARCH origin, was " + found.origin());
		helper.assertTrue(found.magazine() == 0, "a stored search gun is empty-chambered");
		helper.assertTrue(ArmoryFinds.searchableModels().contains(found.model()),
				"the rolled model must be a common gun, was " + found.model());

		helper.assertFalse(ArmoryFinds.resolve(player, hit(probability), pos),
				"the same container must never grant again");
		helper.assertTrue(ordinaryGuns(player).size() == 1,
				"no duplicate gun from one container");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void aMissSettlesTheContainerAndPlayerSideMarkerPreventsDuplicates(GameTestHelper helper) {
		double probability = ArmoryFinds.config().fieldSiteProbability();
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		BlockPos missed = helper.absolutePos(new BlockPos(4, 2, 3));
		helper.assertFalse(ArmoryFinds.resolve(player, miss(probability), missed),
				"a miss grants nothing");
		helper.assertFalse(ArmoryFinds.resolve(player, hit(probability), missed),
				"a missed container is already settled and must not reroll");
		helper.assertTrue(ordinaryGuns(player).isEmpty(),
				"no gun was granted by the miss or the later hit roll");

		BlockPos ordered = helper.absolutePos(new BlockPos(5, 2, 3));
		PlayerProfile profile = Profiles.get(player);
		profile.campGifts.add(ArmoryFinds.playerMarker(
				ArmoryFinds.discoveryId(helper.getLevel().dimension(), ordered)));
		helper.assertFalse(ArmoryFinds.resolve(player, hit(probability), ordered),
				"a player-side discovery record prevents a regrant when the container save did not land");
		helper.assertTrue(ordinaryGuns(player).isEmpty(),
				"no duplicate gun after the player-side marker");
		helper.succeed();
	}
}
