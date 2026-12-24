package dev.g2xmc.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.server.permissions.Permissions;
import org.lwjgl.glfw.GLFW;

/** Real survival client, no console commands, using the same bindings as a new installation. */
public final class SurvivalClientGameTest implements FabricClientGameTest {
	private static void click(ClientGameTestContext context, int x, int y) {
		context.runOnClient(client -> {
			var screen = client.gui.screen();
			if (screen == null || !screen.mouseClicked(new net.minecraft.client.input.MouseButtonEvent(
					x, y, new net.minecraft.client.input.MouseButtonInfo(GLFW.GLFW_MOUSE_BUTTON_LEFT, 0)), false)) {
				throw new AssertionError("click missed at " + x + ", " + y);
			}
		});
		context.waitTicks(4);
	}

	private static void selectCharacter(ClientGameTestContext context, int y, String id, boolean screenshot) {
		click(context, 423, y);
		if (screenshot) context.takeScreenshot("growth-confirm");
		click(context, 512, 280);
		context.waitFor(client -> id.equals(ClientProfile.active()), 50);
	}

	private static void growth(ClientGameTestContext context) {
		context.runOnClient(client -> {
			client.options.guiScale().set(1);
			client.resizeGui();
		});
		context.getInput().resizeWindow(854, 480);
		context.waitTicks(5);
		context.getInput().pressKey(GLFW.GLFW_KEY_K);
		context.waitFor(client -> client.gui.screen() instanceof dev.g2xmc.client.screen.TalentScreen, 80);
		context.waitTicks(6);
		context.takeScreenshot("growth-talents");
		click(context, 495, 95);
		context.takeScreenshot("growth-stats");
		click(context, 681, 127);
		context.waitFor(client -> ClientProfile.statePoints() == 1, 50);
		click(context, 634, 95);
		context.takeScreenshot("growth-skills");
		click(context, 657, 180);
		context.waitFor(client -> ClientProfile.skillPoints() == 1 && !ClientProfile.skills().isEmpty(), 50);
		click(context, 357, 95);
		context.takeScreenshot("growth-roster");
		for (int round = 0; round < 2; round++) {
			selectCharacter(context, 191, "mmj", round == 0);
			selectCharacter(context, 341, "ten", false);
			selectCharacter(context, 291, "res", false);
			selectCharacter(context, 141, "aya", false);
			context.waitFor(client -> ClientProfile.statePoints() == 1 && ClientProfile.skillPoints() == 2
					&& ClientProfile.skills().isEmpty(), 50);
		}
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitForScreen(null);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		try (var world = context.worldBuilder().adjustSettings(settings -> {
			settings.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
			settings.setAllowCommands(false);
			settings.setSeed("24122026");
		}).create()) {
			context.waitFor(client -> client.player != null && client.gui.screen() == null, 600);
			context.runOnClient(client -> {
				if (client.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
					throw new AssertionError("survival fixture has command permission");
				}
			});
			context.waitTicks(30);
			context.takeScreenshot("survival");
			growth(context);
			world.getServer().runOnServer(server -> {
				var player = server.getPlayerList().getPlayers().getFirst();
				var guns = dev.g2xmc.player.Profiles.get(player).loadout.armory().guns();
				if (guns.stream().filter(gun -> gun.model().equals("light_pistol")).count() != 1) {
					throw new AssertionError("switching through the roster granted duplicate pistols");
				}
			});
			context.getInput().pressKey(GLFW.GLFW_KEY_E);
			context.waitTicks(6);
			context.takeScreenshot("inventory");
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitForScreen(null);
			world.getServer().runOnServer(server -> {
				var player = server.getPlayerList().getPlayers().getFirst();
				player.giveExperiencePoints(153);
				player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
						net.minecraft.world.effect.MobEffects.ABSORPTION, 600, 0));
			});
			context.getInput().pressKey(GLFW.GLFW_KEY_X);
			context.waitFor(client -> ClientCombat.isActive() && client.player.experienceLevel > 0
					&& client.player.getAbsorptionAmount() > 0, 100);
			context.waitTicks(10);
			context.takeScreenshot("combat");
			world.getServer().runOnServer(server -> {
				var player = server.getPlayerList().getPlayers().getFirst();
				if (!dev.g2xmc.equipment.GearSlots.replace(player, dev.g2xmc.equipment.GearSlots.GENERATOR,
						dev.g2xmc.equipment.GearFactory.create(296, 12345L))) {
					throw new AssertionError("test generator could not be equipped");
				}
			});
			context.waitFor(client -> ClientCombat.shieldEnabled(), 50);
			context.runOnClient(client -> {
				client.options.guiScale().set(1);
				client.resizeGui();
			});
			for (int width : new int[]{260, 309, 310, 624, 899, 900}) {
				context.getInput().resizeWindow(width, width < 624 ? 230 : 410);
				context.waitTicks(4);
				if (context.computeOnClient(client -> client.getWindow().getGuiScaledWidth()) != width) {
					throw new AssertionError("incorrect GUI width " + width);
				}
				context.takeScreenshot("combat-" + width);
			}
			context.getInput().pressKey(GLFW.GLFW_KEY_Z);
			context.waitTicks(5);
			context.waitFor(client -> !client.options.getCameraType().isFirstPerson(), 30);
			context.takeScreenshot("third-person");
			context.getInput().pressKey(GLFW.GLFW_KEY_Z);
			context.waitFor(client -> client.options.getCameraType().isFirstPerson(), 30);
			context.getInput().resizeWindow(854, 480);
			context.runOnClient(client -> {
				client.options.guiScale().set(2);
				client.resizeGui();
			});
			context.getInput().pressKey(GLFW.GLFW_KEY_F1);
			context.waitTicks(3);
			context.waitFor(client -> client.gui.hud.isHidden(), 30);
			context.takeScreenshot("hud-hidden");
			context.getInput().pressKey(GLFW.GLFW_KEY_F1);
			context.waitFor(client -> !client.gui.hud.isHidden(), 30);
			var origin = world.getServer().computeOnServer(server -> {
				var p = server.getPlayerList().getPlayers().getFirst();
				var base = p.blockPosition();
				for (int z = 1; z <= 3; z++) {
					p.level().setBlockAndUpdate(base.offset(0, 0, z),
							net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
				}
				p.teleportTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
				return base;
			});
			var input = context.getInput();
			input.lookAt(0f, 0f);
			context.waitTicks(6);
			input.holdKey(GLFW.GLFW_KEY_LEFT_CONTROL);
			input.holdKey(GLFW.GLFW_KEY_W);
			context.waitTicks(2);
			input.holdKeyFor(GLFW.GLFW_KEY_SPACE, 3);
			if (!world.getServer().computeOnServer(server -> dev.g2xmc.combat.TacticalVault.busy(
					server.getPlayerList().getPlayers().getFirst()))) {
				throw new AssertionError("combat vault was not accepted from keyboard input");
			}
			context.waitTicks(11);
			input.releaseKey(GLFW.GLFW_KEY_W);
			input.releaseKey(GLFW.GLFW_KEY_LEFT_CONTROL);
			context.waitFor(client -> client.player.onGround()
					&& Math.abs(client.player.getY() - origin.getY() - 1.0) < 0.01, 20);
			context.takeScreenshot("vault-landed");
			context.getInput().pressKey(GLFW.GLFW_KEY_I);
			context.waitFor(client -> client.gui.screen() instanceof dev.g2xmc.client.screen.CombatBackpackScreen, 100);
			context.takeScreenshot("combat-backpack");
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitForScreen(null);
			context.getInput().pressKey(GLFW.GLFW_KEY_X);
			context.waitFor(client -> !ClientCombat.isActive(), 100);
			context.waitTicks(5);
			context.takeScreenshot("vanilla-restored");
		}
	}
}
