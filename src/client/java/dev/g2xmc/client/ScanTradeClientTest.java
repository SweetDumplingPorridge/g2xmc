package dev.g2xmc.client;

import dev.g2xmc.block.TradeMenu;
import dev.g2xmc.client.screen.GearScreen;
import dev.g2xmc.client.screen.TradeScreen;
import dev.g2xmc.client.screen.WorkstationScreen;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.workstation.WorkstationBlocks;
import dev.g2xmc.workstation.WorkstationMenu;
import dev.g2xmc.world.camp.SignalCompassState.Mode;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.lwjgl.glfw.GLFW;
import static dev.g2xmc.client.SurvivalClientGameTest.click;

/** Isolated, unprivileged, real-client checks for menu replacement, field pulses and checkout. */
final class ScanTradeClientTest {
	private ScanTradeClientTest() {}

	private static boolean glowing(Minecraft client, BlockPos pos) {
		for (var entity : client.level.entitiesForRendering())
			if (entity instanceof Display.BlockDisplay && entity.blockPosition().equals(pos)
					&& entity.isCurrentlyGlowing()) return true;
		return false;
	}

	static void run(ClientGameTestContext c) {
		try (var world = c.worldBuilder().adjustSettings(settings -> {
			settings.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
			settings.setAllowCommands(false);
			settings.setSeed("24122026");
		}).create()) {
			c.waitFor(m -> m.player != null && m.gui.screen() == null, 700);
			var keys = c.getInput();
			keys.resizeWindow(1708, 960);
			c.runOnClient(m -> { m.options.guiScale().set(2); m.resizeGui(); });
			c.waitTicks(30);
			var server = world.getServer();
			var marker = server.computeOnServer(game -> {
				var p = game.getPlayerList().getPlayers().getFirst();
				var pos = p.blockPosition().south(5).above();
				p.level().setBlockAndUpdate(pos, G2Blocks.MARKER.defaultBlockState());
				p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
				p.getInventory().setItem(9, new ItemStack(G2Items.catalogueItem(787), 5));
				p.getInventory().setItem(10, new ItemStack(Items.DIAMOND_HELMET));
				p.getInventory().setItem(11, new ItemStack(G2Items.catalogueItem(805), 2));
				return pos;
			});
			keys.lookAt(marker);
			keys.pressKey(GLFW.GLFW_KEY_E);
			c.waitFor(m -> m.gui.screen() instanceof GearScreen, 80);
			c.waitTicks(5);
			c.runOnClient(m -> {
				var s = m.player.containerMenu.getSlot(13);
				var e = new MouseButtonEvent(271 + s.x + 7, 134 + s.y + 7,
						new MouseButtonInfo(GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_MOD_SHIFT));
				m.gui.screen().mouseClicked(e, false);
				m.gui.screen().mouseReleased(e);
			});
			server.waitFor(game -> {
				var p = game.getPlayerList().getPlayers().getFirst();
				return p.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET) && p.getInventory().getItem(10).is(Items.IRON_HELMET);
			}, 60);
			click(c, 435, 146);
			c.waitFor(m -> SignalCompassClient.currentFor(m).mode() == Mode.ACTIVE, 60);
			click(c, 435, 146);
			c.waitFor(m -> SignalCompassClient.currentFor(m).mode() == Mode.MARKER, 60);
			c.runOnClient(m -> {
				var stack = m.player.containerMenu.getSlot(12).getItem();
				var text = net.minecraft.client.gui.screens.Screen.getTooltipFromItem(m, stack).stream()
						.map(net.minecraft.network.chat.Component::getString).toList();
				if (text.stream().noneMatch(s -> s.contains("25 / 件") && s.contains("125 信用点"))
						|| text.stream().noneMatch(s -> s.contains("75 / 件") && s.contains("375 弹药原料")))
					throw new AssertionError("price tooltip missing " + text);
			});
			keys.setCursorPos(804, 410);
			c.waitTicks(2);
			c.takeScreenshot("scan-pack");
			click(c, 479, 312);
			c.takeScreenshot("scan-crafting");
			keys.pressKey(GLFW.GLFW_KEY_ESCAPE);
			c.waitTicks(4);
			if (c.computeOnClient(m -> m.gui.screen() instanceof GearScreen)) keys.pressKey(GLFW.GLFW_KEY_ESCAPE);
			c.waitForScreen(null);
			keys.pressKey(GLFW.GLFW_KEY_V);
			c.waitFor(m -> SignalCompassClient.currentFor(m).readyAt() > 0, 45);
			c.waitFor(m -> glowing(m, marker), 45);
			c.waitTicks(6);
			c.takeScreenshot("scan-outline");
			c.waitFor(m -> !glowing(m, marker), 140);
			c.takeScreenshot("scan-after");
			long start = server.computeOnServer(game -> {
				var p = game.getPlayerList().getPlayers().getFirst();
				var pos = p.blockPosition().east(2);
				p.level().setBlockAndUpdate(pos, WorkstationBlocks.MARKET.defaultBlockState());
				if (!WorkstationMenu.openFor(p, pos)) throw new AssertionError("market");
				return Profiles.get(p).credits;
			});
			c.waitFor(m -> m.gui.screen() instanceof WorkstationScreen, 60);
			c.waitTicks(5);
			click(c, 198, 390);
			c.waitFor(m -> m.gui.screen() instanceof TradeScreen && m.player.containerMenu instanceof TradeMenu t && t.unit(9) > 0, 60);
			click(c, 215, 181);
			c.runOnClient(m -> m.gui.screen().mouseClicked(new MouseButtonEvent(266, 181,
					new MouseButtonInfo(GLFW.GLFW_MOUSE_BUTTON_RIGHT, 0)), false));
			long sum = c.computeOnClient(m -> {
				var t = (TradeMenu)m.player.containerMenu;
				return t.unit(9) * 5 + t.unit(11);
			});
			c.waitTicks(2);
			c.takeScreenshot("scan-order");
			click(c, 536, 329);
			c.waitFor(m -> m.player.containerMenu instanceof TradeMenu t && t.receipt() == sum, 60);
			c.takeScreenshot("scan-paid");
			server.runOnServer(game -> {
				var p = game.getPlayerList().getPlayers().getFirst();
				if (Profiles.get(p).credits != start + sum || !p.getInventory().getItem(9).isEmpty()
						|| p.getInventory().getItem(11).getCount() != 1 || !p.getInventory().getItem(10).is(Items.IRON_HELMET))
					throw new AssertionError("unexpected cart settlement");
			});
			click(c, 215, 329);
			c.waitFor(m -> m.gui.screen() instanceof WorkstationScreen, 60);
			keys.pressKey(GLFW.GLFW_KEY_ESCAPE);
			c.waitForScreen(null);

			long scrap = server.computeOnServer(game -> {
				var p = game.getPlayerList().getPlayers().getFirst();
				p.level().setBlockAndUpdate(marker, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
				var pos = p.blockPosition().east(2);
				p.level().setBlockAndUpdate(pos, G2Blocks.DISASSEMBLY_MACHINE.defaultBlockState());
				var machine = (dev.g2xmc.block.DisassemblyMachineBlockEntity)p.level().getBlockEntity(pos);
				p.getInventory().setItem(9, new ItemStack(G2Items.catalogueItem(787), 3));
				p.getInventory().setItem(11, ItemStack.EMPTY);
				var named = new ItemStack(G2Items.catalogueItem(787), 2);
				named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Keep"));
				p.getInventory().setItem(12, named);
				if (!dev.g2xmc.player.DisassemblyMenu.openFor(p, machine)) throw new AssertionError("disassembly");
				return Profiles.get(p).scrap;
			});
			c.waitFor(m -> m.gui.screen() instanceof dev.g2xmc.client.screen.DisassemblyScreen, 60);
			c.waitTicks(4);
			click(c, 365, 192);
			c.waitFor(m -> m.gui.screen() instanceof TradeScreen && m.player.containerMenu instanceof TradeMenu t
					&& t.kind() == TradeMenu.Kind.PACK && t.unit(9) > 0, 60);
			click(c, 320, 329);
			keys.setCursorPos(428, 364);
			c.waitTicks(3);
			c.takeScreenshot("scan-recycle");
			click(c, 536, 329);
			c.waitFor(m -> m.player.containerMenu instanceof TradeMenu t && t.receipt() == 225, 60);
			server.runOnServer(game -> {
				var p = game.getPlayerList().getPlayers().getFirst();
				if (Profiles.get(p).scrap != scrap + 225 || !p.getInventory().getItem(9).isEmpty()
						|| p.getInventory().getItem(12).getCount() != 2 || !p.getInventory().getItem(10).is(Items.IRON_HELMET))
					throw new AssertionError("quick selection must protect named items and equipment");
			});
			keys.pressKey(GLFW.GLFW_KEY_ESCAPE);
			c.waitForScreen(null);
			keys.pressKey(GLFW.GLFW_KEY_X);
			c.waitFor(m -> ClientCombat.isActive(), 80);
			// The first combat tick deliberately clears keys held on entry.
			c.waitTicks(5);
			keys.pressKey(GLFW.GLFW_KEY_I);
			c.waitFor(m -> m.gui.screen() instanceof dev.g2xmc.client.screen.CombatBackpackScreen, 80);
			c.waitTicks(4);
			// 854x480, second cell in the first inventory row, slot 10.
			c.runOnClient(m -> m.gui.screen().mouseClicked(new MouseButtonEvent(338, 76,
					new MouseButtonInfo(GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_MOD_SHIFT)), false));
			server.waitFor(game -> {
				var p = game.getPlayerList().getPlayers().getFirst();
				return p.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET)
						&& p.getInventory().getItem(10).is(Items.DIAMOND_HELMET);
			}, 60);
			c.takeScreenshot("scan-combat-pack");
			keys.pressKey(GLFW.GLFW_KEY_ESCAPE);
			c.waitForScreen(null);
		}
	}
}
