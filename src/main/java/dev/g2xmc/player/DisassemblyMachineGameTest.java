package dev.g2xmc.player;

import java.util.Optional;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import dev.g2xmc.block.DisassemblyMachineBlockEntity;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.registry.G2Items;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** D128: placed workstation gate checks and per-player menu isolation. */
public final class DisassemblyMachineGameTest {
	private static ServerPlayer survivalPlayer(GameTestHelper helper, String name) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(
				new GameProfile(UUID.randomUUID(), name), false);
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
				cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		return player;
	}

	static ServerPlayer operator(GameTestHelper helper, DisassemblyMachineBlockEntity machine) {
		ServerPlayer player = survivalPlayer(helper, "machine-admin");
		var pos = machine.getBlockPos();
		player.setPos(pos.getX() + 1.5, pos.getY(), pos.getZ() + 0.5);
		helper.getLevel().getServer().getPlayerList().op(player.nameAndId(),
				Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
		return player;
	}

	static void releaseOperator(ServerPlayer player) {
		var list = player.level().getServer().getPlayerList();
		list.deop(player.nameAndId());
		player.closeContainer();
		player.disconnect();
		list.remove(player);
	}

	@GameTest(maxTicks = 60)
	public void placedBlockRejectsNonAdminAndOpensForGamemaster(GameTestHelper helper) {
		ServerPlayer player = survivalPlayer(helper, "disassembly-block-player");
		BlockPos relative = new BlockPos(2, 2, 2);
		BlockPos pos = helper.absolutePos(relative);
		helper.setBlock(relative, G2Blocks.DISASSEMBLY_MACHINE);
		player.setPos(pos.getX() + 1.5, pos.getY(), pos.getZ() + 0.5);
		BlockState state = helper.getLevel().getBlockState(pos);
		helper.assertTrue(state.is(G2Blocks.DISASSEMBLY_MACHINE),
				"the workstation block must be placed in the world");
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
		try {
			InteractionResult denied = state.useWithoutItem(helper.getLevel(), player, hit);
			helper.assertTrue(denied == InteractionResult.FAIL,
					"a non-admin interaction must be refused, got " + denied);
			helper.assertTrue(player.containerMenu == player.inventoryMenu,
					"a refused interaction must not open a menu");
			helper.assertTrue(helper.getLevel().getBlockState(pos).is(G2Blocks.DISASSEMBLY_MACHINE),
					"the placed block must remain after a refused interaction");

			var playerList = helper.getLevel().getServer().getPlayerList();
			var identity = player.nameAndId();
			DisassemblyMenu openedMenu;
			// GameTestServer's default operator permission is ALL (level 0), so grant
			// the gamemaster level explicitly instead of relying on the default op entry.
			playerList.op(identity, Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
			try {
				helper.assertTrue(player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
						"the operator fixture must hold the gamemaster permission");
				InteractionResult opened = state.useWithoutItem(helper.getLevel(), player, hit);
				helper.assertTrue(opened == InteractionResult.SUCCESS_SERVER,
						"an administrator interaction must open the workstation, got " + opened);
				helper.assertTrue(player.containerMenu instanceof DisassemblyMenu,
						"the server must open the real disassembly menu");
				helper.assertTrue(player.containerMenu.stillValid(player),
						"the opened menu must be valid for its owner");
				openedMenu = (DisassemblyMenu) player.containerMenu;
			} finally {
				playerList.deop(identity);
			}
			var machine = helper.getBlockEntity(relative, DisassemblyMachineBlockEntity.class);
			var input = new ItemStack(G2Items.JUNK_VALUABLE);
			new RecycleAmount(5).setOn(input);
			machine.setItem(0, input);
			long balance = Profiles.get(player).scrap;
			helper.assertFalse(openedMenu.accept(player, openedMenu.disassembleRequest(0)),
					"revoking operator rights must invalidate pending machine clicks");
			helper.assertTrue(!openedMenu.stillValid(player) && machine.getItem(0) == input
							&& input.getCount() == 1 && Profiles.get(player).scrap == balance,
					"revocation must leave machine input and player balance untouched");
			helper.assertTrue(helper.getLevel().getBlockState(pos).is(G2Blocks.DISASSEMBLY_MACHINE),
					"the block must remain until its own removal");
			helper.succeed();
		} finally {
			player.closeContainer();
			player.disconnect();
			player.level().getServer().getPlayerList().remove(player);
		}
	}

	@GameTest(maxTicks = 60)
	public void twoPlayersUseSeparateMenusAndLedgers(GameTestHelper helper) {
		BlockPos firstRel = new BlockPos(2, 2, 2);
		BlockPos secondRel = new BlockPos(4, 2, 4);
		helper.setBlock(firstRel, G2Blocks.DISASSEMBLY_MACHINE);
		helper.setBlock(secondRel, G2Blocks.DISASSEMBLY_MACHINE);
		DisassemblyMachineBlockEntity firstMachine =
				helper.getBlockEntity(firstRel, DisassemblyMachineBlockEntity.class);
		DisassemblyMachineBlockEntity secondMachine =
				helper.getBlockEntity(secondRel, DisassemblyMachineBlockEntity.class);
		helper.assertTrue(firstMachine != null && secondMachine != null,
				"both machine containers must exist");
		ServerPlayer first = operator(helper, firstMachine);
		ServerPlayer second = operator(helper, secondMachine);
		first.getInventory().clearContent();
		second.getInventory().clearContent();
		Profiles.setLedger(first, new DisassemblyLedger());
		Profiles.setLedger(second, new DisassemblyLedger());
		Profiles.get(first).scrap = 0;
		Profiles.get(second).scrap = 0;
		try {
			ItemStack firstInput = new ItemStack(G2Items.JUNK_VALUABLE, 1);
			new RecycleAmount(5).setOn(firstInput);
			firstMachine.setItem(0, firstInput);
			ItemStack secondInput = new ItemStack(G2Items.JUNK_VALUABLE, 1);
			new RecycleAmount(5).setOn(secondInput);
			secondMachine.setItem(0, secondInput);
			helper.assertTrue(DisassemblyMenu.openFor(first, firstMachine)
							&& DisassemblyMenu.openFor(second, secondMachine),
					"both players must be able to open their own workstation menus");
			DisassemblyMenu firstMenu = (DisassemblyMenu) first.containerMenu;
			DisassemblyMenu secondMenu = (DisassemblyMenu) second.containerMenu;
			helper.assertTrue(firstMenu != secondMenu
							&& firstMenu.stillValid(first) && secondMenu.stillValid(second),
					"each player must receive a distinct valid menu instance");

			var firstRequest = firstMenu.disassembleRequest(0);
			var secondRequest = secondMenu.disassembleRequest(0);
			helper.assertTrue(firstMenu.accept(first, firstRequest)
							&& secondMenu.accept(second, secondRequest),
					"both players' first requests must dismantle independently");
			helper.assertTrue(firstMachine.getItem(0).isEmpty()
							&& secondMachine.getItem(0).isEmpty()
							&& Profiles.get(first).scrap == 5L
							&& Profiles.get(second).scrap == 5L,
					"each player must consume only their own machine item and receive five scrap");

			helper.assertTrue(firstMenu.accept(first, firstRequest),
					"replaying the first player's request must return the receipt");
			helper.assertTrue(Profiles.get(first).scrap == 5L && Profiles.get(second).scrap == 5L,
					"replay must not cross-credit the second player or double-credit the first, got "
							+ Profiles.get(first).scrap + " / " + Profiles.get(second).scrap);
			helper.assertTrue(Profiles.ledger(first).completed(firstMenu.requestId(firstRequest.request())) != null
							&& Profiles.ledger(second).completed(secondMenu.requestId(secondRequest.request())) != null,
					"each player's ledger must hold its own receipt");
			first.closeContainer();
			second.closeContainer();
			helper.succeed();
		} finally {
			first.closeContainer();
			second.closeContainer();
			Profiles.setLedger(first, new DisassemblyLedger());
			Profiles.setLedger(second, new DisassemblyLedger());
			first.getInventory().clearContent();
			second.getInventory().clearContent();
			releaseOperator(first);
			releaseOperator(second);
		}
	}
}
