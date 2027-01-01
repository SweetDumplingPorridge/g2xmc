package dev.g2xmc.workstation;

import java.util.Optional;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import dev.g2xmc.G2xmc;
import dev.g2xmc.block.PersonalStorage;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.combat.WeaponSlots;
import dev.g2xmc.combat.WeaponSwap;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.registry.G2Items;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** WP5: the six real workstation blocks open and invalidate their linked menus. */
public final class WorkstationGameTest {
	private static final BlockPos BLOCK_RELATIVE = new BlockPos(2, 2, 2);
	private static final BlockPos SECOND_RELATIVE = new BlockPos(4, 2, 2);

	static ServerPlayer connectedPlayer(GameTestHelper helper, String name) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(
				new GameProfile(UUID.randomUUID(), name), false);
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
				cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		return player;
	}

	static void setAdmin(GameTestHelper helper, ServerPlayer player, boolean admin) {
		var playerList = helper.getLevel().getServer().getPlayerList();
		if (admin) {
			playerList.op(player.nameAndId(),
					Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
		} else {
			playerList.deop(player.nameAndId());
		}
	}

	static void release(GameTestHelper helper, ServerPlayer player) {
		if (player == null) {
			return;
		}
		var playerList = helper.getLevel().getServer().getPlayerList();
		try {
			player.closeContainer();
		} finally {
			try {
				playerList.deop(player.nameAndId());
			} finally {
				player.disconnect();
				playerList.remove(player);
			}
		}
	}

	private static void standAbove(ServerPlayer player, BlockPos pos) {
		player.setPos(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);
	}

	private static BlockHitResult hitAt(BlockPos pos) {
		return new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
	}

	private static Block workstationBlock(WorkstationKind kind) {
		return switch (kind) {
			case MARKET -> WorkstationBlocks.MARKET;
			case WAREHOUSE -> WorkstationBlocks.WAREHOUSE;
			case RESPEC -> WorkstationBlocks.RESPEC;
			case WEAPON -> WorkstationBlocks.WEAPON;
			case ARMOR -> WorkstationBlocks.ARMOR;
			case BOARD -> WorkstationBlocks.BOARD;
		};
	}

	private static Block registeredBlockForKind(GameTestHelper helper, int kind) {
		Block found = null;
		for (Block block : BuiltInRegistries.BLOCK) {
			if (block != null && WorkstationActions.kind(block.defaultBlockState()) == kind) {
				helper.assertTrue(found == null,
						"more than one registered workstation block for kind " + kind);
				found = block;
			}
		}
		helper.assertTrue(found != null,
				"no registered workstation block for kind " + kind);
		return found;
	}

	private static WorkstationMenu openFromBlock(GameTestHelper helper,
			ServerPlayer player, BlockPos pos) {
		BlockState state = helper.getLevel().getBlockState(pos);
		InteractionResult result = state.useWithoutItem(helper.getLevel(), player, hitAt(pos));
		helper.assertTrue(result == InteractionResult.SUCCESS_SERVER,
				"expected SUCCESS_SERVER from the workstation block at " + pos + ", got " + result);
		helper.assertTrue(player.containerMenu instanceof WorkstationMenu,
				"the workstation block must open the real WorkstationMenu");
		WorkstationMenu menu = (WorkstationMenu) player.containerMenu;
		helper.assertTrue(menu.stillValid(player),
				"the workstation menu opened from the block must be valid");
		return menu;
	}

	@GameTest(maxTicks = 40)
	public void sixWorkstationBlocksAreRegisteredAndMapToMenuKinds(GameTestHelper helper) {
		WorkstationKind[] kinds = WorkstationKind.values();
		helper.assertTrue(kinds.length == 6, "expected six workstation kinds, got " + kinds.length);
		int[] menuKinds = {
				WorkstationMenu.MARKET, WorkstationMenu.WAREHOUSE, WorkstationMenu.RESPEC,
				WorkstationMenu.WEAPON, WorkstationMenu.ARMOR, WorkstationMenu.BOARD
		};
		int discovered = 0;
		for (Block block : BuiltInRegistries.BLOCK) {
			if (block instanceof WorkstationBlock) {
				discovered++;
			}
		}
		helper.assertTrue(discovered == kinds.length,
				"expected exactly " + kinds.length + " registered workstation blocks, found "
						+ discovered);

		for (WorkstationKind kind : kinds) {
			helper.assertTrue(WorkstationKind.byId(kind.id()) == kind,
					kind + " must resolve from its stable id " + kind.id());
			Block block = registeredBlockForKind(helper, kind.id());
			helper.assertTrue(block instanceof WorkstationBlock,
					kind + " must be backed by a WorkstationBlock");
			WorkstationBlock station = (WorkstationBlock) block;
			helper.assertTrue(station.kind() == kind,
					kind + " block must hold its own kind, got " + station.kind());
			helper.assertTrue(station == workstationBlock(kind),
					"WorkstationBlocks." + kind + " must be the registered block");
			helper.assertTrue(BuiltInRegistries.BLOCK.getValue(G2xmc.id(kind.blockId())) == station,
					"registry id g2xmc:" + kind.blockId() + " must point at its workstation block");
			helper.assertTrue(menuKinds[kind.ordinal()] == kind.id(),
					"WorkstationMenu constant must match the stable kind id for " + kind);
			var item = BuiltInRegistries.ITEM.getValue(G2xmc.id(kind.blockId()));
			helper.assertTrue(item instanceof BlockItem blockItem && blockItem.getBlock() == station,
					"block item g2xmc:" + kind.blockId() + " must be registered for " + kind);
		}
		helper.assertTrue(WorkstationKind.byId(-1) == null && WorkstationKind.byId(6) == null,
				"unknown workstation ids must not resolve");
		helper.assertTrue(WorkstationActions.kind(Blocks.STONE.defaultBlockState()) == -1,
				"a non-workstation block must not report a workstation kind");
		helper.succeed();
	}

	@GameTest(maxTicks = 160)
	public void eachWorkstationBlockOpensItsOwnMenuForAnOrdinaryPlayer(GameTestHelper helper) {
		BlockPos pos = helper.absolutePos(BLOCK_RELATIVE);
		ServerPlayer player = connectedPlayer(helper, "workstation-block-ordinary");
		try {
			setAdmin(helper, player, false);
			helper.assertFalse(player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
					"the block fixture must start without gamemaster permission");
			for (WorkstationKind kind : WorkstationKind.values()) {
				Block block = workstationBlock(kind);
				helper.setBlock(BLOCK_RELATIVE, block);
				BlockState state = helper.getLevel().getBlockState(pos);
				helper.assertTrue(state.is(block),
						kind + " block must be placed in the world");
				standAbove(player, pos);

				player.closeContainer();
				WorkstationMenu menu = openFromBlock(helper, player, pos);
				helper.assertTrue(helper.getLevel().getBlockState(pos).is(block),
						kind + ": an opened block use must keep the block");
				int kindId = kind.id();
				int count = Math.max(0, WorkstationActions.size(player, kindId));
				helper.assertTrue(count > 0,
						kind + ": the real provider must expose at least one menu row");
				int expectedPages = (count + WorkstationMenu.PAGE_SIZE - 1)
						/ WorkstationMenu.PAGE_SIZE;
				helper.assertTrue(menu.page() == 0 && menu.pages() == expectedPages,
						kind + ": expected page 0/" + expectedPages + ", got "
								+ menu.page() + "/" + menu.pages());
				helper.assertTrue(menu.responseCode() == WorkstationMenu.RESPONSE_NONE,
						kind + ": a freshly opened block menu must start with RESPONSE_NONE");

				int shown = 0;
				for (int i = 0; i < WorkstationMenu.PAGE_SIZE; i++) {
					ItemStack stack = menu.getSlot(i).getItem();
					if (i < count) {
						shown++;
						helper.assertFalse(stack.isEmpty(),
								kind + ": page 0 row " + i + " must contain an action entry");
						String expected = WorkstationActions.label(player, kindId, i).getString();
						helper.assertFalse(expected.isBlank(),
								kind + ": the routed provider label " + i + " must not be blank");
						String actual = stack.getHoverName().getString();
						helper.assertTrue(actual.equals(expected),
								kind + ": menu row " + i + " must show the routed label '"
										+ expected + "', got '" + actual + "'");
					} else {
						helper.assertTrue(stack.isEmpty(),
								kind + ": page 0 row " + i + " must be empty past count " + count);
					}
				}
				helper.assertTrue(shown == Math.min(count, WorkstationMenu.PAGE_SIZE),
						kind + ": page 0 must show " + Math.min(count, WorkstationMenu.PAGE_SIZE)
								+ " rows, got " + shown);
				helper.assertFalse(menu.getSlot(0).mayPickup(player),
						kind + ": menu entries must not be removable");
				helper.assertFalse(menu.getSlot(0).mayPlace(new ItemStack(Items.STONE)),
						kind + ": menu entries must not accept placed items");
				player.closeContainer();
			}
			helper.succeed();
		} finally {
			release(helper, player);
		}
	}

	@GameTest(maxTicks = 80)
	public void blockOpenedWarehouseMenuPagesThroughRoutedEntries(GameTestHelper helper) {
		BlockPos pos = helper.absolutePos(BLOCK_RELATIVE);
		ServerPlayer player = connectedPlayer(helper, "workstation-block-pages");
		try {
			setAdmin(helper, player, true);
			helper.setBlock(BLOCK_RELATIVE, WorkstationBlocks.WAREHOUSE);
			standAbove(player, pos);
			WorkstationMenu menu = openFromBlock(helper, player, pos);
			int kind = WorkstationKind.WAREHOUSE.id();
			int count = WorkstationActions.size(player, kind);
			int pages = (count + WorkstationMenu.PAGE_SIZE - 1) / WorkstationMenu.PAGE_SIZE;
			helper.assertTrue(pages > 1,
					"the warehouse must expose multiple pages, got " + pages);

			WorkstationNetwork.Payload request = menu.pageRequest(1);
			helper.assertTrue(request != null, "page request must be created");
			helper.assertTrue(menu.accept(player, request),
					"the block-opened warehouse menu must accept the page request");
			helper.assertTrue(menu.page() == 1 && menu.pages() == pages,
					"expected page 1/" + pages + ", got " + menu.page() + "/" + menu.pages());
			for (int slot = 0; slot < WorkstationMenu.PAGE_SIZE; slot++) {
				int index = WorkstationMenu.PAGE_SIZE + slot;
				ItemStack stack = menu.getSlot(slot).getItem();
				if (index < count) {
					helper.assertFalse(stack.isEmpty(),
							"page 1 slot " + slot + " must contain routed row " + index);
					helper.assertTrue(stack.getHoverName().getString()
									.equals(WorkstationActions.label(player, kind, index).getString()),
							"page 1 slot " + slot + " must show the routed label " + index);
				} else {
					helper.assertTrue(stack.isEmpty(),
							"page 1 slot " + slot + " must be empty past the warehouse row count");
				}
			}

			player.closeContainer();
			menu = openFromBlock(helper, player, pos);
			WorkstationNetwork.Payload clampRequest = menu.pageRequest(999);
			helper.assertTrue(clampRequest != null, "clamped page request must be created");
			helper.assertTrue(menu.accept(player, clampRequest),
					"an oversized page request must be accepted and clamped");
			helper.assertTrue(menu.page() == pages - 1,
					"an oversized page must clamp to " + (pages - 1) + ", got " + menu.page());
			player.closeContainer();
			helper.succeed();
		} finally {
			release(helper, player);
		}
	}

	@GameTest(maxTicks = 80)
	public void blockUseChecksDistanceAndCombatStateInvalidatesOpenMenu(GameTestHelper helper) {
		BlockPos pos = helper.absolutePos(BLOCK_RELATIVE);
		ServerPlayer player = connectedPlayer(helper, "workstation-distance-ordinary");
		try {
			setAdmin(helper, player, false);
			helper.setBlock(BLOCK_RELATIVE, WorkstationBlocks.MARKET);
			BlockState state = helper.getLevel().getBlockState(pos);
			standAbove(player, pos);

			player.setPos(pos.getX() + 9.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);
			InteractionResult tooFar = state.useWithoutItem(helper.getLevel(), player, hitAt(pos));
			helper.assertTrue(tooFar == InteractionResult.FAIL,
					"a player more than eight blocks away must be refused, got " + tooFar);
			helper.assertTrue(player.containerMenu == player.inventoryMenu,
					"a refused far block use must not open a menu");
			helper.assertFalse(WorkstationMenu.openFor(player, pos),
					"openFor must enforce the eight-block reach as well");

			standAbove(player, pos);
			WorkstationMenu menu = openFromBlock(helper, player, pos);
			dev.g2xmc.combat.CombatState.set(player.getUUID(), true);
			try {
				helper.assertFalse(menu.stillValid(player),
						"entering combat must invalidate the open block menu");
				player.closeContainer();
				InteractionResult inCombat = state.useWithoutItem(helper.getLevel(), player, hitAt(pos));
				helper.assertTrue(inCombat == InteractionResult.FAIL,
						"an in-combat player must not open the workstation, got " + inCombat);
				helper.assertTrue(player.containerMenu == player.inventoryMenu,
						"an in-combat player must not receive a menu");
			} finally {
				dev.g2xmc.combat.CombatState.clear(player.getUUID());
			}

			menu = openFromBlock(helper, player, pos);
			player.setPos(pos.getX() + 9.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D);
			helper.assertFalse(menu.stillValid(player),
					"moving more than eight blocks away must invalidate the open block menu");
			WorkstationNetwork.Payload farRequest = menu.pageRequest(0);
			helper.assertTrue(farRequest != null, "post-move request must be created");
			helper.assertFalse(menu.accept(player, farRequest),
					"a request from beyond reach must be rejected");
			player.closeContainer();
			helper.succeed();
		} finally {
			release(helper, player);
		}
	}

	@GameTest(maxTicks = 120)
	public void replacingOrBreakingTheBlockInvalidatesItsMenu(GameTestHelper helper) {
		BlockPos pos = helper.absolutePos(BLOCK_RELATIVE);
		ServerPlayer player = connectedPlayer(helper, "workstation-block-swap");
		try {
			setAdmin(helper, player, true);
			WorkstationKind[] kinds = WorkstationKind.values();
			for (WorkstationKind kind : kinds) {
				WorkstationKind swapKind = kinds[(kind.ordinal() + 1) % kinds.length];
				Block block = workstationBlock(kind);
				Block swap = workstationBlock(swapKind);
				helper.setBlock(BLOCK_RELATIVE, block);
				standAbove(player, pos);
				WorkstationMenu menu = openFromBlock(helper, player, pos);
				helper.assertTrue(WorkstationActions.kind(helper.getLevel().getBlockState(pos))
								== kind.id(),
						kind + ": the placed block must route to its own kind");

				helper.setBlock(BLOCK_RELATIVE, swap);
				helper.assertTrue(helper.getLevel().getBlockState(pos).is(swap),
						kind + ": the workstation block must be replaceable by " + swapKind);
				helper.assertFalse(menu.stillValid(player),
						kind + ": replacing the block with " + swapKind
								+ " must invalidate the open menu");
				WorkstationNetwork.Payload afterSwap = menu.pageRequest(0);
				helper.assertTrue(afterSwap != null, kind + ": post-swap request must be created");
				helper.assertFalse(menu.accept(player, afterSwap),
						kind + ": a request after the block swap must be rejected");

				player.closeContainer();
				menu = openFromBlock(helper, player, pos);
				int swapId = swapKind.id();
				helper.assertTrue(WorkstationActions.kind(helper.getLevel().getBlockState(pos))
								== swapId,
						kind + ": the replacement block must route to " + swapKind);
				helper.assertTrue(menu.getSlot(0).getItem().getHoverName().getString()
								.equals(WorkstationActions.label(player, swapId, 0).getString()),
						kind + ": the reopened menu must belong to the replacement "
								+ swapKind + " block");
				helper.assertTrue(menu.stillValid(player),
						kind + ": the reopened replacement menu must be valid");

				helper.setBlock(BLOCK_RELATIVE, Blocks.AIR);
				helper.assertTrue(helper.getLevel().getBlockState(pos).is(Blocks.AIR),
						kind + ": breaking the block must leave air");
				helper.assertFalse(menu.stillValid(player),
						kind + ": removing the block must invalidate the open menu");
				WorkstationNetwork.Payload afterBreak = menu.applyRequest(0);
				helper.assertTrue(afterBreak != null,
						kind + ": post-removal request must be created");
				helper.assertFalse(menu.accept(player, afterBreak),
						kind + ": a request after removing the block must be rejected");
				player.closeContainer();

				helper.setBlock(BLOCK_RELATIVE, Blocks.STONE);
				BlockState stone = helper.getLevel().getBlockState(pos);
				helper.assertTrue(WorkstationActions.kind(stone) == -1,
						kind + ": stone must not route to a workstation kind");
				InteractionResult result = WorkstationMenu.use(helper.getLevel(), pos, player);
				helper.assertTrue(result == InteractionResult.PASS,
						kind + ": a non-workstation block must pass through, got " + result);
				helper.assertTrue(player.containerMenu == player.inventoryMenu,
						kind + ": a non-workstation block must not open a workstation menu");
			}
			helper.succeed();
		} finally {
			release(helper, player);
		}
	}

	@GameTest(maxTicks = 100)
	public void twoAdminsGetSeparateMenusBoundToTheirOwnBlocks(GameTestHelper helper) {
		BlockPos firstPos = helper.absolutePos(BLOCK_RELATIVE);
		BlockPos secondPos = helper.absolutePos(SECOND_RELATIVE);
		ServerPlayer first = connectedPlayer(helper, "workstation-two-first");
		ServerPlayer second = connectedPlayer(helper, "workstation-two-second");
		try {
			setAdmin(helper, first, true);
			setAdmin(helper, second, true);
			helper.setBlock(BLOCK_RELATIVE, WorkstationBlocks.MARKET);
			helper.setBlock(SECOND_RELATIVE, WorkstationBlocks.BOARD);
			standAbove(first, firstPos);
			standAbove(second, secondPos);

			WorkstationMenu firstMenu = openFromBlock(helper, first, firstPos);
			WorkstationMenu secondMenu = openFromBlock(helper, second, secondPos);
			helper.assertTrue(firstMenu != secondMenu,
					"two administrators must receive distinct menu instances");
			helper.assertTrue(firstMenu.stillValid(first) && secondMenu.stillValid(second),
					"each player's block menu must be valid for its owner");
			helper.assertFalse(firstMenu.stillValid(second),
					"the first player's menu must not be valid for the second player");
			helper.assertFalse(secondMenu.stillValid(first),
					"the second player's menu must not be valid for the first player");

			int marketKind = WorkstationKind.MARKET.id();
			int boardKind = WorkstationKind.BOARD.id();
			helper.assertTrue(firstMenu.getSlot(0).getItem().getHoverName().getString()
							.equals(WorkstationActions.label(first, marketKind, 0).getString()),
					"the first menu must be linked to the market block");
			helper.assertTrue(secondMenu.getSlot(0).getItem().getHoverName().getString()
							.equals(WorkstationActions.label(second, boardKind, 0).getString()),
					"the second menu must be linked to the board block");

			WorkstationNetwork.Payload otherRequest = secondMenu.pageRequest(0);
			helper.assertTrue(otherRequest != null, "other menu request must be created");
			helper.assertFalse(firstMenu.accept(second, otherRequest),
					"another player's packet must not enter the first player's block menu");
			helper.assertFalse(secondMenu.accept(first, otherRequest),
					"a non-owner must not use the second player's block menu");

			helper.setBlock(BLOCK_RELATIVE, Blocks.AIR);
			helper.assertFalse(firstMenu.stillValid(first),
					"removing the first block must invalidate its owner's menu");
			helper.assertTrue(secondMenu.stillValid(second),
					"removing the first block must leave the other player's menu valid");
			first.closeContainer();
			second.closeContainer();
			helper.succeed();
		} finally {
			release(helper, second);
			release(helper, first);
		}
	}

	@GameTest(maxTicks = 40)
	public void survivalPressRecyclesCastsAndLoadsOnce(GameTestHelper helper) {
		ServerPlayer player = connectedPlayer(helper, "press-survival");
		try (var fixture = dev.g2xmc.gametest.CampFacilityFixture.press(helper)) {
			player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			player.getInventory().clearContent();
			helper.assertFalse(dev.g2xmc.command.G2Permissions.admin(player.createCommandSourceStack()),
					"the survival press fixture must not have trial access");
			BlockPos local = new BlockPos(2, 2, 2);
			helper.setBlock(local, G2Blocks.AMMO_PRESS);
			BlockPos pos = helper.absolutePos(local);
			player.setPos(pos.getX() + 1.5, pos.getY(), pos.getZ() + 0.5);
			var hit = hitAt(pos);
			var hand = InteractionHand.MAIN_HAND;
			Runnable click = () -> player.gameMode.useItemOn(player, helper.getLevel(), player.getItemInHand(hand), hand, hit);

			helper.assertTrue(!BuiltInRegistries.ITEM.containsKey(G2xmc.id("light_pistol")),
					"vanilla item registry must not contain a gun item");
			PlayerProfile profile = Profiles.get(player);
			profile.scrap = Long.MAX_VALUE - 2;
			ItemStack batch = new ItemStack(G2Items.AMMO_RECYCLABLE, 3);
			player.setItemInHand(hand, batch);
			click.run();
			helper.assertTrue(profile.scrap == Long.MAX_VALUE - 2 && batch.getCount() == 3 && player.getItemInHand(hand) == batch,
					"a partial credit must leave the whole stack in hand and the balance unchanged");

			profile.scrap = Long.MAX_VALUE - 3;
			click.run();
			helper.assertTrue(profile.scrap == Long.MAX_VALUE && player.getItemInHand(hand).isEmpty(),
					"an exact fit must consume the stack and fill the balance");

			profile.scrap = 0;
			player.setItemInHand(hand, new ItemStack(G2Items.AMMO_RECYCLABLE, 3));
			click.run();
			helper.assertTrue(player.getItemInHand(hand).isEmpty() && profile.scrap == 3,
					"three recyclables must pay three material");
			GunState pistol = GunState.create("light_pistol");
			pistol.setMagazine(0);
			WeaponReserve.set(pistol, 0);
			helper.assertTrue(WeaponSlots.assign(player, 1, pistol),
					"debug assign must place the pistol in a carried slot");
			WeaponSwap.equip(player, 1);
			player.setItemInHand(hand, ItemStack.EMPTY);
			click.run();
			helper.assertTrue(player.containerMenu instanceof dev.g2xmc.block.AmmoMenu && profile.scrap == 3,
					"opening the press must only quote prices");
			var press = (dev.g2xmc.block.AmmoMenu) player.containerMenu;
			helper.assertTrue(press.clickMenuButton(player, 4), "accept the standard batch on the second card");
			GunState stored = profile.loadout.get(1);
			helper.assertTrue(profile.scrap == 0 && WeaponReserve.of(stored) == 6,
					"one paid batch gives six rounds");
			helper.assertFalse(press.clickMenuButton(player, 4), "retry must require the price");
			player.closeContainer();
			stored = profile.loadout.get(1);
			helper.assertTrue(profile.scrap == 0 && WeaponReserve.of(stored) == 6,
					"no free rounds on retry");
			helper.assertTrue(WeaponSlots.reload(player, 1), "load the crafted rounds");
			GunState loaded = profile.loadout.get(1);
			helper.assertTrue(loaded.magazine() == 6 && WeaponReserve.of(loaded) == 0,
					"reload must consume the exact reserve once");

			GunState spare = GunState.create("ar"); // Pistol is on reload cooldown.
			WeaponReserve.set(spare, 6);
			helper.assertTrue(WeaponSlots.assign(player, 0, spare),
					"debug assign must place the spare gun in a carried slot");
			WeaponSwap.equip(player, 0);
			dev.g2xmc.block.AmmoPressBlock.clearTarget(player);
			player.setItemInHand(hand, ItemStack.EMPTY);
			player.setShiftKeyDown(true);
			profile.scrap = Long.MAX_VALUE;
			click.run();
			GunState spareStored = profile.loadout.get(0);
			helper.assertTrue(WeaponReserve.of(spareStored) == 6
							&& profile.scrap == Long.MAX_VALUE,
					"an unpayable manual unload must leave the reserve intact");
			profile.scrap = 0;
			click.run();
			spareStored = profile.loadout.get(0);
			helper.assertTrue(WeaponReserve.of(spareStored) == 0 && profile.scrap == 2,
					"sneak-use on the press must unload six rounds with one material lost");
		} finally {
			release(helper, player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void warehouseBlockMenuDispatchesDepositToTheRoutedProvider(GameTestHelper helper) {
		BlockPos pos = helper.absolutePos(BLOCK_RELATIVE);
		ServerPlayer player = connectedPlayer(helper, "workstation-warehouse-deposit");
		try {
			player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
			setAdmin(helper, player, false);
			player.getInventory().clearContent();
			player.setAttached(PersonalStorage.ATTACHMENT, new PersonalStorage());
			// Supply the block item directly for the placement fixture.
			helper.setBlock(BLOCK_RELATIVE.below(), Blocks.STONE);
			player.setPos(pos.getX() + 1.5, pos.getY(), pos.getZ() + 0.5);
			InteractionHand main = InteractionHand.MAIN_HAND;
			ItemStack station = new ItemStack(WorkstationBlocks.WAREHOUSE);
			player.setItemInHand(main, station);
			player.gameMode.useItemOn(player, helper.getLevel(), station, main, hitAt(pos.below()));
			helper.assertTrue(player.getMainHandItem().isEmpty()
							&& helper.getLevel().getBlockState(pos).is(WorkstationBlocks.WAREHOUSE),
					"survival placement must consume exactly one supplied warehouse");
			player.gameMode.useItemOn(player, helper.getLevel(), ItemStack.EMPTY, main, hitAt(pos));
			helper.assertTrue(player.containerMenu instanceof WorkstationMenu,
					"an ordinary player must be able to open the placed warehouse");
			player.closeContainer();
			ItemStack hand = new ItemStack(Items.IRON_INGOT, 3);
			hand.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
					net.minecraft.network.chat.Component.literal("Reserve"));
			String expectedName = hand.getHoverName().getString();
			player.setItemInHand(InteractionHand.MAIN_HAND, hand);

			WorkstationMenu menu = openFromBlock(helper, player, pos);
			int kind = WorkstationKind.WAREHOUSE.id();
			String before = WorkstationActions.label(player, kind, 1).getString();
			WorkstationNetwork.Payload request = menu.applyRequest(0);
			helper.assertTrue(request != null, "deposit request must be created");
			helper.assertTrue(menu.accept(player, request),
					"the warehouse block menu must dispatch the deposit action");
			helper.assertTrue(menu.responseCode() == WorkstationMenu.RESPONSE_OK,
					"a successful deposit must set RESPONSE_OK, got " + menu.responseCode());
			helper.assertTrue(player.getMainHandItem().isEmpty(),
					"the deposit action must move the main-hand stack into storage");
			String after = WorkstationActions.label(player, kind, 1).getString();
			helper.assertTrue(!after.equals(before) && after.contains("3")
							&& after.contains(expectedName),
					"warehouse row 1 must show the deposited stack, was " + after);
			helper.assertTrue(menu.getSlot(1).getItem().getHoverName().getString().equals(after),
					"the block-opened menu must refresh the deposited row label");
			player.closeContainer();
			menu = openFromBlock(helper, player, pos);
			helper.assertTrue(menu.accept(player, menu.applyRequest(1))
							&& player.getInventory().getItem(0) == hand && hand.getCount() == 3
							&& hand.getHoverName().getString().equals(expectedName)
							&& WorkstationActions.label(player, kind, 1).getString().equals(before),
					"withdrawing must return the original named stack once and clear its row");
			player.closeContainer();
			helper.succeed();
		} finally {
			if (player != null) {
				player.getInventory().clearContent();
			}
			release(helper, player);
		}
	}

	@GameTest
	public void starterBoardPaysOneWorldLedgerAndSixCharacterKits(GameTestHelper helper) {
		var p = connectedPlayer(helper, "cadet");
		try {
			p.getInventory().clearContent();
			var profile = Profiles.get(p);
			var rack = profile.loadout.armory();
			int board = WorkstationMenu.BOARD;
			helper.assertTrue(WorkstationActions.apply(p, board, 0), "accept");
			helper.assertFalse(WorkstationActions.apply(p, board, 0), "cannot skip armory");
			profile.campVisited = true;
			rack.add(GunState.create("smg", GunState.Origin.STARTER));
			rack.markClaimed();
			helper.assertTrue(WorkstationActions.apply(p, board, 0), "first pair");
			helper.assertFalse(WorkstationActions.apply(p, board, 0), "cannot skip ammo press");
			Induction.visit(p, Induction.Visit.AMMO);
			helper.assertTrue(WorkstationActions.apply(p, board, 0), "second pair");
			var guns = rack.guns().stream().filter(g -> g.origin() == GunState.Origin.STARTER).toList();
			helper.assertTrue(guns.size() == 5 && guns.stream().map(GunState::model).distinct().count() == 5
					&& guns.stream().allMatch(g -> g.parts().stream().allMatch(ItemStack::isEmpty)), "five bare guns");
			Induction.visit(p, Induction.Visit.ROSTER);
			helper.assertTrue(Induction.displayProgress(p, 0) == 50, "partial checklist");
			Induction.visit(p, Induction.Visit.STORAGE);
			var bag = p.getInventory().getNonEquipmentItems();
			for (int i = 0; i < bag.size(); i++) bag.set(i, new ItemStack(Items.STONE));
			long before = profile.credits;
			helper.assertFalse(Induction.apply(p, 0), "inventory space is checked before settlement");
			helper.assertTrue(profile.credits == before && Induction.size(p) == 1, "no partial credit");
			p.getInventory().clearContent();
			var head = net.minecraft.world.entity.EquipmentSlot.HEAD;
			p.setItemSlot(head, new ItemStack(Items.IRON_HELMET));
			helper.assertTrue(Induction.apply(p, 0), "complete");
			helper.assertTrue(p.getItemBySlot(head).is(Items.IRON_HELMET), "preserve existing gear");
			helper.assertTrue(bag.stream().filter(s -> !s.isEmpty()).count() == Induction.stations().size()+1,
					"one displaced gift goes into the backpack");
			for (Block station : Induction.stations()) {
				helper.assertTrue(bag.stream().filter(s -> s.is(station.asItem())).count() == 1, "station " + station);
			}
			helper.assertTrue(profile.credits - before ==
					dev.g2xmc.world.camp.CampPurchases.data(p.level().getServer()).standardFee() * 10, "ten distinct license fees");
			for (var id : dev.g2xmc.data.GameplayData.characters().keySet()) {
				if (!id.equals(profile.active)) dev.g2xmc.character.CharacterSwitch.switchTo(p, id, false);
				helper.assertTrue(profile.active.equals(id), "switch to " + id);
				for (var piece : dev.g2xmc.equipment.GearSlots.get(p).slots()) {
					helper.assertTrue(dev.g2xmc.equipment.EquipmentQuality.of(piece).orElseThrow()
							== dev.g2xmc.equipment.EquipmentQuality.BAD, "all custom slots gray including shield");
				}
				for (var slot : java.util.List.of(head, net.minecraft.world.entity.EquipmentSlot.CHEST,
						net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET)) {
					helper.assertFalse(p.getItemBySlot(slot).isEmpty(), "mapped slot " + slot);
				}
				helper.assertFalse(Induction.deliverKit(p), "no duplicate kit");
				helper.assertFalse(Induction.apply(p, 0), "no replay");
				helper.assertTrue(Induction.size(p) == 0 && WorkstationActions.size(p, board) == 4
						&& WorkstationActions.label(p, board, 0).getString().contains("每日委托"),
						"retire induction and offer daily jobs");
			}
			var state = Induction.state(p);
			var ops = com.mojang.serialization.JsonOps.INSTANCE;
			var json = Induction.State.CODEC.encodeStart(ops, state).getOrThrow();
			helper.assertTrue(state.issued().size() == 6 && Induction.State.CODEC.parse(ops, json).getOrThrow().equals(state),
					"all six claims and the retired board survive persistence");
			helper.succeed();
		} finally {
			release(helper, p);
		}
	}

	@GameTest
	public void inductionReservesOnlyOccupiedSlotsWithAFullBag(GameTestHelper helper) {
		var p = connectedPlayer(helper, "deferred");
		try {
			var profile = Profiles.get(p);
			profile.campVisited = true;
			profile.loadout.armory().markClaimed();
			helper.assertTrue(Induction.apply(p, 0), "accept");
			for (var visit : Induction.Visit.values()) Induction.visit(p, visit);
			helper.assertTrue(Induction.apply(p, 0) && Induction.apply(p, 0), "armory and press");
			p.getInventory().clearContent();
			var bag = p.getInventory().getNonEquipmentItems();
			for (int i = Induction.stations().size(); i < bag.size(); i++) bag.set(i, new ItemStack(Items.STONE));
			var head = net.minecraft.world.entity.EquipmentSlot.HEAD;
			var helmet = new ItemStack(Items.IRON_HELMET);
			p.setItemSlot(head, helmet);
			helper.assertTrue(Induction.apply(p, 0), "exactly enough space for stations");
			var state = Induction.state(p);
			helper.assertTrue(Integer.bitCount(state.issued().get(profile.active)) == 11 && p.getItemBySlot(head) == helmet,
					"free slots equipped and helmet left alone");
			helper.assertFalse(Induction.deliverKit(p), "no room for the one pending gift");
			int free = bag.size() - 1;
			bag.set(free, ItemStack.EMPTY);
			helper.assertTrue(Induction.deliverKit(p) && !bag.get(free).isEmpty() && p.getItemBySlot(head) == helmet,
					"one previously pending gift goes to bag");
			helper.assertFalse(Induction.deliverKit(p), "partial receipts cannot be repeated");
			helper.succeed();
		} finally {
			release(helper, p);
		}
	}

	@GameTest
	public void talentItemReceiptsSurviveRepeatedActions(GameTestHelper helper) {
		var p = connectedPlayer(helper, "retained");
		try {
			var profile = Profiles.get(p);
			profile.current().talents.put("support_047", 2);
			profile.current().talents.put("special_049", 1);
			profile.current().talents.put("support_023", 3);
			for (int i = 9; i <= 11; i++) p.getInventory().setItem(i, new ItemStack(Items.STONE, i));
			p.getInventory().getItem(9).set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
					net.minecraft.network.chat.Component.literal("named sample"));
			var saved = p.getInventory().getItem(9).copy();
			dev.g2xmc.talent.TalentInventory.protect(p);
			helper.assertTrue(p.getInventory().getItem(9).isEmpty() && p.getInventory().getItem(10).isEmpty()
					&& p.getInventory().getItem(11).getCount() == 11, "only two slots protected");
			dev.g2xmc.talent.TalentInventory.restore(p);
			dev.g2xmc.talent.TalentInventory.restore(p);
			helper.assertTrue(ItemStack.matches(p.getInventory().getItem(9), saved)
					&& p.getInventory().getItem(10).getCount() == 10, "retains exact components");
			long tech = profile.tech;
			dev.g2xmc.talent.TalentInventory.market(p, 1999);
			helper.assertTrue(profile.tech == tech, "not yet");
			dev.g2xmc.talent.TalentInventory.market(p, 2002);
			helper.assertTrue(profile.tech == tech + 1000, "two market grants, one credit carried");
			helper.assertTrue(dev.g2xmc.equipment.GearMenu.openFor(p), "gear menu");
			var menu = (dev.g2xmc.equipment.GearMenu) p.containerMenu;
			var stack = new ItemStack(Items.STONE, 4);
			new dev.g2xmc.player.RecycleAmount(100L).setOn(stack);
			menu.setCarried(stack);
			long scrap = profile.scrap;
			helper.assertTrue(menu.clickMenuButton(p, 1) && menu.proceeds() == 180, "45 percent preview");
			stack.shrink(1);
			helper.assertFalse(menu.clickMenuButton(p, 2), "stale quantity cannot destroy");
			helper.assertTrue(menu.clickMenuButton(p, 1) && menu.clickMenuButton(p, 2), "confirm");
			helper.assertTrue(menu.getCarried().isEmpty() && profile.scrap == scrap + 135
					&& !menu.clickMenuButton(p, 2), "paid once for actual stack");
			helper.succeed();
		} finally {
			release(helper, p);
		}
	}

	@GameTest
	public void nonHotbarStorageAndPlateReturnUseTheOriginalStacks(GameTestHelper helper) {
		var p = connectedPlayer(helper, "transfer");
		try {
			var pos = helper.absolutePos(BLOCK_RELATIVE);
			standAbove(p, pos);
			helper.setBlock(BLOCK_RELATIVE, WorkstationBlocks.WAREHOUSE);
			p.getInventory().clearContent();
			var ingots = new ItemStack(Items.IRON_INGOT, 17);
			ingots.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
					net.minecraft.network.chat.Component.literal("original"));
			p.getInventory().setItem(26, ingots);
			var menu = openFromBlock(helper, p, pos);
			var request = menu.depositRequest(26);
			ingots.shrink(1);
			helper.assertFalse(menu.accept(p, request), "stale content rejected");
			p.closeContainer();
			menu = openFromBlock(helper, p, pos);
			request = menu.depositRequest(26);
			helper.assertTrue(menu.accept(p, request) && !menu.accept(p, request), "one deposit");
			helper.assertTrue(p.getInventory().getItem(26).isEmpty(), "grid slot cleared");
			helper.assertTrue(PersonalStorage.apply(p, 1) && p.getInventory().getItem(0) == ingots,
					"the original stack comes back");
			p.closeContainer();
			helper.setBlock(BLOCK_RELATIVE, WorkstationBlocks.ARMOR);
			var slot = net.minecraft.world.entity.EquipmentSlot.CHEST;
			var chest = new ItemStack(Items.IRON_CHESTPLATE);
			p.setItemSlot(slot, chest);
			menu = openFromBlock(helper, p, pos);
			helper.assertFalse(menu.accept(p, menu.depositRequest(0)), "not a warehouse");
			helper.assertTrue(menu.accept(p, menu.unequipRequest()) && p.getItemBySlot(slot).isEmpty()
					&& p.getInventory().getItem(1) == chest, "plate returned intact");
			helper.succeed();
		} finally {
			release(helper, p);
		}
	}
}
