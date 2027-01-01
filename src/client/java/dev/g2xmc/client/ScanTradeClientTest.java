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
		InfectedGeometryTest.check();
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
				// A live marker can spawn archers while the order screen is open.
				p.setInvulnerable(true);
				Profiles.get(p).current().talents.put("special_014", 1);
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
			// Ctrl deposits into the open extension and Shift exchanges directly with the worn helmet.
			c.waitFor(m -> ((dev.g2xmc.equipment.GearMenu)m.player.containerMenu).extra.capacity() >= 4, 40);
			modifiedClick(c, 422, 206, GLFW.GLFW_MOD_CONTROL);
			c.waitFor(m -> ((dev.g2xmc.equipment.GearMenu)m.player.containerMenu).extra.stack(0).is(Items.IRON_HELMET), 50);
			c.takeScreenshot("pack-extension");
			modifiedClick(c, 599, 187, GLFW.GLFW_MOD_SHIFT);
			c.waitFor(m -> ((dev.g2xmc.equipment.GearMenu)m.player.containerMenu).extra.stack(0).is(Items.DIAMOND_HELMET), 50);
			modifiedClick(c, 599, 187, GLFW.GLFW_MOD_SHIFT);
			c.waitFor(m -> ((dev.g2xmc.equipment.GearMenu)m.player.containerMenu).extra.stack(0).is(Items.IRON_HELMET), 50);
			modifiedClick(c, 599, 187, 0);
			server.runOnServer(game -> {
				var p = game.getPlayerList().getPlayers().getFirst();
				var inventory = p.getInventory();
				if (!dev.g2xmc.player.BackpackStorage.of(p).isEmpty() || !p.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND_HELMET))
					throw new AssertionError("extension exchange");
				for (int i=0; i<36; i++) if (inventory.getItem(i).is(Items.IRON_HELMET) && i!=10) {
					inventory.setItem(10, inventory.getItem(i));
					inventory.setItem(i, ItemStack.EMPTY);
					break;
				}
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
			c.waitFor(m -> MotionView.frame(m.player.getId(), 0).draw() > 0, 10);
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
			modifiedClick(c, 338, 76, GLFW.GLFW_MOD_CONTROL);
			c.waitFor(m -> ((dev.g2xmc.combat.CombatBackpackMenu)m.player.containerMenu).extra.stack(0).is(Items.DIAMOND_HELMET), 50);
			c.takeScreenshot("scan-combat-pack");
			modifiedClick(c, 336, 243, GLFW.GLFW_MOD_SHIFT);
			c.waitFor(m -> ((dev.g2xmc.combat.CombatBackpackMenu)m.player.containerMenu).worn(4).is(Items.DIAMOND_HELMET), 50);
			keys.pressKey(GLFW.GLFW_KEY_ESCAPE);
			c.waitForScreen(null);

			// A wall clips just the right shoulder. The centre ray remains completely free.
			server.runOnServer(game -> {
				var p = game.getPlayerList().getPlayers().getFirst();
				var base = new BlockPos(0, 201, 0);
				for (int dx = -2; dx <= 2; dx++)
					for (int dz = -4; dz <= 1; dz++)
						game.overworld().setBlockAndUpdate(base.offset(dx, -1, dz),
								net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
				for (int dy = 0; dy <= 2; dy++)
					for (int dz = -4; dz <= 0; dz++)
						game.overworld().setBlockAndUpdate(base.offset(-1, dy, dz),
								net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
				p.teleportTo(.5, 201, .5);
				p.setInvulnerable(false);
			});
			c.waitFor(m -> m.player.getY() > 200 && m.player.onGround(), 80);
			keys.lookAt(0, 0);
			keys.pressKey(GLFW.GLFW_KEY_Z);
			c.waitFor(m -> m.gameRenderer.mainCamera().isDetached(), 60);
			c.waitTicks(24);
			var anchor = c.computeOnClient(m -> m.gameRenderer.mainCamera().position());
			double drift = 0, nearest = anchor.z;
			for (int i = 0; i < 24; i++) {
				c.waitTicks(1);
				var pos = c.computeOnClient(m -> m.gameRenderer.mainCamera().position());
				nearest = Math.max(nearest, pos.z);
				if (pos.x < .14) throw new AssertionError("stationary camera clipped wall or collapsed " + pos);
				drift = Math.max(drift, anchor.distanceTo(pos));
			}
			keys.holdKey(GLFW.GLFW_KEY_F);
			long first;
			long next;
			try {
				c.waitTicks(4);
				first = server.computeOnServer(game -> game.overworld().getGameTime()
						+ dev.g2xmc.combat.QuickMelee.remaining(game.getPlayerList().getPlayers().getFirst(), game.overworld().getGameTime()));
				c.waitFor(m -> {
					var f = MotionView.frame(m.player.getId(), 0);
					return !f.strike().isEmpty() && f.linked() && f.windup() == 0;
				}, 28);
				c.waitTicks(6);
				next = 0;
				for (int i = 0; i < 10; i++) {
					c.waitTicks(1);
					next = Math.max(next, server.computeOnServer(game -> dev.g2xmc.combat.QuickMelee.remaining(
							game.getPlayerList().getPlayers().getFirst(), game.overworld().getGameTime())));
				}
			} finally {
				keys.releaseKey(GLFW.GLFW_KEY_F);
			}
			c.waitTicks(30);
			long after = server.computeOnServer(game -> dev.g2xmc.combat.QuickMelee.remaining(
					game.getPlayerList().getPlayers().getFirst(), game.overworld().getGameTime()));
			if (drift > .015 || nearest > -2 || next <= 0 || after != 0)
				throw new AssertionError("wall drift " + drift + ", held F first deadline " + first
						+ ", later cooldown " + next + ", released " + after);
			for (boolean ultimate : new boolean[]{false, true}) {
				server.runOnServer(game -> {
					var p = game.getPlayerList().getPlayers().getFirst();
					Profiles.get(p).active = "mmj";
					if (!dev.g2xmc.skill.MmjKit.cast(p, ultimate)) throw new AssertionError("sword skill setup");
				});
				c.waitFor(m -> {
					var f = MotionView.frame(m.player.getId(), 0);
					return ultimate ? f.cleaving() : f.guard();
				}, 50);
				if (!ultimate) server.runOnServer(game -> {
					if (!dev.g2xmc.skill.MmjKit.cast(game.getPlayerList().getPlayers().getFirst(), false))
						throw new AssertionError("release guard");
				});
				keys.holdKey(GLFW.GLFW_KEY_F);
				try {
					c.waitFor(m -> {
						var f = MotionView.frame(m.player.getId(), 0);
						if (!f.strike().equals("sword")) return false;
						if (!f.linked() || f.windup() > 0 || f.counter() || f.cleaving() || f.draw() > 0)
							throw new AssertionError("sword redrawn after ultimate=" + ultimate + " " + f);
						return true;
					}, 130);
					c.takeScreenshot(ultimate ? "cleave-link" : "counter-link");
				} finally {
					keys.releaseKey(GLFW.GLFW_KEY_F);
				}
				c.waitTicks(45);
			}
		}
	}

	private static void modifiedClick(ClientGameTestContext c, int x, int y, int mods) {
		c.runOnClient(m -> {
			var e = new MouseButtonEvent(x, y, new MouseButtonInfo(GLFW.GLFW_MOUSE_BUTTON_LEFT, mods));
			m.gui.screen().mouseClicked(e, false);
			m.gui.screen().mouseReleased(e);
		});
		c.waitTicks(4);
	}
}
