package dev.g2xmc.combat;

import java.util.UUID;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.network.CommonListenerCookie;

import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;

public final class CombatContainerBoundaryGameTest {
	private static final class VanillaLikeMenu extends AbstractContainerMenu {
		private VanillaLikeMenu(int id, Inventory inventory) {
			super(CombatBackpackMenu.TYPE, id);
		}

		@Override
		public ItemStack quickMoveStack(Player player, int slot) {
			return ItemStack.EMPTY;
		}

		@Override
		public boolean stillValid(Player player) {
			return true;
		}
	}

	private static ServerPlayer managedPlayer(GameTestHelper helper) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(
				new GameProfile(UUID.randomUUID(), "container-check"), false);
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
				cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		helper.assertTrue(CombatHandPolicy.isManagedPlayer(player), "survival player must be managed");
		return player;
	}

	@GameTest(maxTicks = 60)
	public void combatClosesStaleVanillaMenuButKeepsBackpack(GameTestHelper helper) {
		ServerPlayer player = managedPlayer(helper);
		WeaponSlots.setCombat(player, true);
		player.containerMenu = new VanillaLikeMenu(77, player.getInventory());

		CombatInteractionLock.enforceNoVanillaMenu(player);
		helper.assertTrue(player.containerMenu == player.inventoryMenu,
				"a vanilla container left open when combat starts must be closed");

		player.containerMenu = CombatBackpackMenu.forServer(78, player);
		CombatInteractionLock.enforceNoVanillaMenu(player);
		helper.assertTrue(player.containerMenu instanceof CombatBackpackMenu,
				"the server-owned combat backpack must survive the sweep");

		player.containerMenu = player.inventoryMenu;
		WeaponSlots.setCombat(player, false);
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void normalAndUnmanagedMenusAreNotClosed(GameTestHelper helper) {
		ServerPlayer player = managedPlayer(helper);
		player.setGameMode(GameType.CREATIVE);
		WeaponSlots.setCombat(player, true);
		VanillaLikeMenu creativeMenu = new VanillaLikeMenu(79, player.getInventory());
		player.containerMenu = creativeMenu;
		CombatInteractionLock.enforceNoVanillaMenu(player);
		helper.assertTrue(player.containerMenu == creativeMenu,
				"creative players remain exempt from the container lock");

		player.containerMenu = player.inventoryMenu;
		WeaponSlots.setCombat(player, false);
		player.setGameMode(GameType.SURVIVAL);
		VanillaLikeMenu normalMenu = new VanillaLikeMenu(80, player.getInventory());
		player.containerMenu = normalMenu;
		CombatInteractionLock.enforceNoVanillaMenu(player);
		helper.assertTrue(player.containerMenu == normalMenu,
				"normal mode must leave vanilla containers untouched");

		player.containerMenu = player.inventoryMenu;
		helper.succeed();
	}
}
