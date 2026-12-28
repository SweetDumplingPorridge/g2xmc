package dev.g2xmc.loot;

import java.util.List;

import dev.g2xmc.G2xmc;
import dev.g2xmc.attachment.AttachmentChestLoot;
import dev.g2xmc.attachment.AttachmentItems;
import dev.g2xmc.attachment.AttachmentNetwork;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.gametest.MockConnection;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.storage.loot.LootTable;

public final class FieldSiteChestSearchGameTest {
	private static final int SEED_ATTEMPTS = 512;

	private static ResourceKey<LootTable> fieldSite() {
		return ResourceKey.create(Registries.LOOT_TABLE, G2xmc.id("chests/field_site"));
	}

	private static RandomizableContainerBlockEntity placeChest(GameTestHelper helper, BlockPos relative) {
		helper.setBlock(relative, Blocks.CHEST);
		var blockEntity = helper.getLevel().getBlockEntity(helper.absolutePos(relative));
		helper.assertTrue(blockEntity instanceof RandomizableContainerBlockEntity,
				"the test chest must have a randomizable container block entity");
		return (RandomizableContainerBlockEntity) blockEntity;
	}

	private static void clear(RandomizableContainerBlockEntity chest) {
		for (int slot = 0; slot < chest.getContainerSize(); slot++) {
			chest.setItem(slot, ItemStack.EMPTY);
		}
	}

	private static void resetSearch(GameTestHelper helper, ServerPlayer player) {
		Profiles.set(player, new PlayerProfile());
		helper.getLevel().getServer().getDataStorage()
				.set(ArmoryFinds.FoundData.TYPE, new ArmoryFinds.FoundData());
	}

	private static int attachments(RandomizableContainerBlockEntity chest) {
		int count = 0;
		for (int slot = 0; slot < chest.getContainerSize(); slot++) {
			if (AttachmentItems.of(chest.getItem(slot)) != null) {
				count++;
			}
		}
		return count;
	}

	private static boolean hasItems(RandomizableContainerBlockEntity chest) {
		for (int slot = 0; slot < chest.getContainerSize(); slot++) {
			if (!chest.getItem(slot).isEmpty()) {
				return true;
			}
		}
		return false;
	}

	private static void remove(GameTestHelper helper, ServerPlayer player) {
		player.closeContainer();
		player.disconnect();
		helper.getLevel().getServer().getPlayerList().remove(player);
	}

	private static List<GunState> ordinaryGuns(ServerPlayer player) {
		return Profiles.get(player).loadout.armory().guns().stream()
				.filter(g -> g.origin() != GunState.Origin.EXCLUSIVE).toList();
	}

	@GameTest(maxTicks = 60)
	public void fullPackDropsOnePersonalFindWithoutRerollingTheChest(GameTestHelper h) {
		ServerPlayer player = MockConnection.survival(h);
		var level = h.getLevel();
		var data = level.getServer().getDataStorage();
		var original = data.computeIfAbsent(ArmoryFinds.FoundData.TYPE);
		try {
			resetSearch(h, player);
			for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Blocks.STONE, 64));
			for (int i = 0; i < 36; i++) {
				var relative = new BlockPos(i%6 + 1, 2, i/6 + 1);
				var pos = h.absolutePos(relative);
				if (ArmoryFinds.supplyAt(level, pos) == 0) continue;
				var chest = placeChest(h, relative);
				var bounds = new net.minecraft.world.phys.AABB(pos.above());
				for (int attempt = 0; attempt < 3; attempt++) {
					if (attempt == 2) data.set(ArmoryFinds.FoundData.TYPE, new ArmoryFinds.FoundData());
					clear(chest);
					chest.setLootTable(fieldSite(), 0x5EA2C000L);
					chest.unpackLootTable(player);
					h.assertTrue(hasItems(chest) && player.getInventory().getFreeSlot() < 0,
							"chest intact, player inventory intact");
					var items = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, bounds);
					h.assertTrue(items.size() == 1 && items.getFirst().getItem().getCount() == 1,
							"one drop at chest even after simulation of late world save, got " + items.size());
				}
				h.succeed();
				return;
			}
			h.fail("no seeded field supply in fixture");
		} finally {
			data.set(ArmoryFinds.FoundData.TYPE, original);
			remove(h, player);
		}
	}

	@GameTest(maxTicks = 60)
	public void normalChestOpenGrantsOneSearchGunAndSettlesTheContainer(GameTestHelper helper) {
		ArmoryFinds.init();
		AttachmentChestLoot.init();
		ServerPlayer player = MockConnection.survival(helper);
		var server = helper.getLevel().getServer();
		var original = server.getDataStorage().computeIfAbsent(ArmoryFinds.FoundData.TYPE);
		BlockPos relative = new BlockPos(2, 2, 2);
		BlockPos pos = helper.absolutePos(relative);
		try {
			helper.assertFalse(player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
					"the chest opener must be an ordinary survival player");
			RandomizableContainerBlockEntity chest = placeChest(helper, relative);
			boolean granted = false;
			for (int attempt = 0; attempt < SEED_ATTEMPTS && !granted; attempt++) {
				resetSearch(helper, player);
				clear(chest);
				long seed = 0x5EA2C000L + attempt;
				chest.setLootTable(fieldSite(), seed);
				chest.unpackLootTable(player);
				helper.assertTrue(hasItems(chest),
						"the real field-site loot table must generate chest contents for attempt " + attempt);
				List<GunState> guns = ordinaryGuns(player);
				if (guns.isEmpty()) {
					continue;
				}
				granted = true;
				helper.assertTrue(guns.size() == 1,
						"one first search can grant exactly one gun, got " + guns.size());
				GunState gun = guns.get(0);
				helper.assertTrue(gun.origin() == GunState.Origin.SEARCH,
						"a chest find must use SEARCH origin, was " + gun.origin());
				helper.assertTrue(gun.magazine() == 0, "a stored search gun is empty-chambered");
				helper.assertTrue(ArmoryFinds.searchableModels().contains(gun.model()),
						"the found gun must be a searchable model, was " + gun.model());
				var data = server.getDataStorage().computeIfAbsent(ArmoryFinds.FoundData.TYPE);
				helper.assertTrue(data.resolved(ArmoryFinds.discoveryId(
								helper.getLevel().dimension(), pos)),
						"the first effective search must settle the container record");
				clear(chest);
				chest.setLootTable(fieldSite(), seed);
				chest.unpackLootTable(player);
				helper.assertTrue(ordinaryGuns(player).size() == 1,
						"reopening a settled container must not grant a second gun");
			}
			helper.assertTrue(granted,
					"fixed seeds must exercise the 5% field-site gun roll through a real chest");
		} finally {
			server.getDataStorage().set(ArmoryFinds.FoundData.TYPE, original);
			remove(helper, player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void normalChestOpenCanAppendMarkedAttachmentWithoutAdminOptIn(GameTestHelper helper) {
		AttachmentChestLoot.init();
		String previous = System.getProperty(AttachmentNetwork.ENTRY_PROPERTY);
		ServerPlayer player = MockConnection.survival(helper);
		var server = helper.getLevel().getServer();
		var original = server.getDataStorage().computeIfAbsent(ArmoryFinds.FoundData.TYPE);
		try {
			System.clearProperty(AttachmentNetwork.ENTRY_PROPERTY);
			RandomizableContainerBlockEntity chest = placeChest(helper, new BlockPos(2, 2, 2));
			boolean found = false;
			for (int attempt = 0; attempt < SEED_ATTEMPTS && !found; attempt++) {
				resetSearch(helper, player);
				clear(chest);
				chest.setLootTable(fieldSite(), 0x5EA2C000L + attempt);
				chest.unpackLootTable(player);
				for (int slot = 0; slot < chest.getContainerSize(); slot++) {
					ItemStack stack = chest.getItem(slot);
					if (AttachmentItems.of(stack) == null) {
						continue;
					}
					found = true;
					helper.assertTrue(stack.getCount() == 1,
							"a field-site attachment drop must be a single part, got " + stack);
					CustomData data = stack.get(DataComponents.CUSTOM_DATA);
					helper.assertTrue(data != null
									&& data.copyTag().getBooleanOr("g2xmc_search", false),
							"a field-site attachment must carry the search marker");
				}
			}
			helper.assertTrue(found,
					"fixed seeds must exercise the field-site attachment roll for a normal player");
		} finally {
			if (previous == null) {
				System.clearProperty(AttachmentNetwork.ENTRY_PROPERTY);
			} else {
				System.setProperty(AttachmentNetwork.ENTRY_PROPERTY, previous);
			}
			server.getDataStorage().set(ArmoryFinds.FoundData.TYPE, original);
			remove(helper, player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void ownerlessChestGenerationGrantsNothingAndLaterPlayerCannotReroll(GameTestHelper helper) {
		ArmoryFinds.init();
		AttachmentChestLoot.init();
		ServerPlayer player = MockConnection.survival(helper);
		try {
			RandomizableContainerBlockEntity chest = placeChest(helper, new BlockPos(2, 2, 2));
			clear(chest);
			chest.setLootTable(fieldSite(), 0x0FFEE01L);
			chest.unpackLootTable(null);
			helper.assertTrue(hasItems(chest),
					"the ownerless loot generation must still fill the real chest");
			helper.assertTrue(attachments(chest) == 0,
					"ownerless chest generation must not append an attachment");
			helper.assertTrue(ordinaryGuns(player).isEmpty(),
					"ownerless chest generation must not grant a gun");
			helper.assertTrue(chest.getLootTable() == null,
					"vanilla must clear the loot table after ownerless generation");
			clear(chest);
			chest.unpackLootTable(player);
			helper.assertTrue(ordinaryGuns(player).isEmpty(),
					"a later player open of the spent chest must not grant a gun");
			helper.assertTrue(attachments(chest) == 0,
					"a later player open of the spent chest must not append an attachment");
		} finally {
			remove(helper, player);
		}
		helper.succeed();
	}
}
