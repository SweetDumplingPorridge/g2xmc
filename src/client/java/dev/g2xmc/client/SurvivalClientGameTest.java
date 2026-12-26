package dev.g2xmc.client;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.server.permissions.Permissions;
import org.lwjgl.glfw.GLFW;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.net.WeaponHudPayload;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.loot.ArmoryFinds;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.nbt.NbtOps;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.player.EmergencySlot;
import dev.g2xmc.player.Profiles;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import dev.g2xmc.world.camp.CampMenu;
import dev.g2xmc.world.camp.StarterCamp;
import dev.g2xmc.world.camp.SignalCompassItem;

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
		click(context, 427, 95);
		context.takeScreenshot("growth-stats");
		click(context, 681, 127);
		context.waitFor(client -> ClientProfile.statePoints() == 1, 50);
		click(context, 634, 95);
		context.takeScreenshot("growth-skills");
		click(context, 657, 180);
		context.waitTicks(4);
		context.waitFor(client -> ClientProfile.skillPoints() == 2 && ClientProfile.skills().isEmpty(), 50);
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitForScreen(null);
	}

	private static void useBlock(ClientGameTestContext context, BlockPos pos, Direction face) {
		context.runOnClient(client -> {
			var hit = new BlockHitResult(Vec3.atCenterOf(pos), face, pos, false);
			var using = client.player.getMainHandItem().toString();
			var target = client.level.getBlockState(pos.relative(face));
			var result = client.gameMode.useItemOn(client.player, InteractionHand.MAIN_HAND, hit);
			dev.g2xmc.G2xmc.LOGGER.info("Test use {} at {} facing {} into {}, sneaking {} result {}", using, pos, face, target,
					client.player.isSecondaryUseActive(), result);
		});
		context.waitTicks(5);
	}

	private static void selectItem(ClientGameTestContext context, net.minecraft.world.item.Item item) {
		context.waitFor(client -> {
			var inventory = client.player.getInventory();
			for (int i = 0; i < 9; i++) {
				if (inventory.getItem(i).is(item)) return true;
			}
			return false;
		}, 100);
		context.runOnClient(client -> {
			var inventory = client.player.getInventory();
			for (int i = 0; i < 9; i++) {
				if (inventory.getItem(i).is(item)) {
					inventory.setSelectedSlot(i);
					return;
				}
			}
		});
		context.waitTicks(4);
	}

	private static void camp(ClientGameTestContext context, TestServerContext server) {
		var input = context.getInput();
		context.runOnClient(client -> {
			client.options.guiScale().set(1);
			client.resizeGui();
		});
		input.resizeWindow(854, 480);
		selectItem(context, SignalCompassItem.ITEM);
		input.holdKey(GLFW.GLFW_KEY_LEFT_SHIFT);
		context.waitTicks(5);
		context.runOnClient(client -> client.gameMode.useItem(client.player, InteractionHand.MAIN_HAND));
		context.waitTicks(5);
		input.releaseKey(GLFW.GLFW_KEY_LEFT_SHIFT);
		context.waitFor(client -> {
			var target = SignalCompassClient.currentFor(client);
			return target != null && target.exploring() && target.hasTarget();
		}, 180);
		context.takeScreenshot("signal");
		BlockPos terminal = context.computeOnClient(client -> {
			var target = SignalCompassClient.currentFor(client);
			return new BlockPos(target.x(), target.y(), target.z());
		});
		// Skip walking on the flat fixture. Use the compass target and the generated terminal.
		server.runOnServer(game -> {
			var level = game.overworld();
			if (!terminal.equals(StarterCamp.placedTerminal(level))
					|| !level.getBlockState(terminal).is(G2Blocks.CAMP_TERMINAL)) {
				throw new AssertionError("missing starter terminal at " + terminal);
			}
			var player = game.getPlayerList().getPlayers().getFirst();
			player.teleportTo(terminal.getX() + 0.5, terminal.getY() + 1, terminal.getZ() + 0.5);
		});
		context.waitFor(client -> client.player.blockPosition().equals(terminal.above()), 100);
		input.lookAt(0, 90);
		context.waitTicks(5);
		useBlock(context, terminal, Direction.UP);
		context.waitFor(client -> client.player.containerMenu instanceof CampMenu menu && menu.contextValid(), 80);
		context.waitFor(client -> ClientProfile.skills().getOrDefault("aya_active", 0) == 1
				&& ClientProfile.skills().getOrDefault("aya_ultimate", 0) == 0, 50);
		context.takeScreenshot("first-camp");
		for (int facility : new int[]{1, 2, 0}) {
			click(context, 425, 213 + facility * 34);
			context.waitFor(client -> client.player.containerMenu instanceof CampMenu menu
					&& menu.owned(facility), 80);
		}
		context.takeScreenshot("camp-authorized");
		input.pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitForScreen(null);
		selectItem(context, G2Blocks.WEAPON_VAULT_ITEM);
		context.waitTicks(20);
		context.takeScreenshot("camp-gifts");
		input.holdKey(GLFW.GLFW_KEY_LEFT_SHIFT);
		context.waitTicks(5);
		useBlock(context, terminal, Direction.EAST);
		input.releaseKey(GLFW.GLFW_KEY_LEFT_SHIFT);
		BlockPos vault = terminal.east();
		context.waitFor(client -> client.level.getBlockState(vault).is(G2Blocks.WEAPON_VAULT), 60);

		BlockPos press = placeStation(context, terminal, G2Blocks.AMMO_PRESS_ITEM, G2Blocks.AMMO_PRESS);
		BlockPos station = placeStation(context, terminal, G2Blocks.MEMBER_STATION_ITEM, G2Blocks.MEMBER_STATION);
		useBlock(context, station, Direction.UP);
		context.waitFor(client -> client.gui.screen() instanceof dev.g2xmc.client.screen.MemberStationScreen, 80);
		context.takeScreenshot("growth-roster");
		for (int round = 0; round < 2; round++) {
			selectCharacter(context, 191, "mmj", round == 0);
			selectCharacter(context, 341, "ten", false);
			selectCharacter(context, 291, "res", false);
			selectCharacter(context, 141, "aya", false);
			context.waitFor(client -> ClientProfile.statePoints() == 1 && ClientProfile.skillPoints() == 2
					&& ClientProfile.skills().getOrDefault("aya_active", 0) == 1
					&& ClientProfile.skills().getOrDefault("aya_ultimate", 0) == 0, 50);
		}
		server.runOnServer(game -> {
			var player = game.getPlayerList().getPlayers().getFirst();
			var guns = dev.g2xmc.player.Profiles.get(player).loadout.armory().guns();
			if (guns.stream().filter(gun -> gun.model().equals("light_pistol")).count() != 1) {
				throw new AssertionError("switching through the roster granted duplicate pistols");
			}
		});
		selectCharacter(context, 191, "mmj", false);
		input.pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitForScreen(null);
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			var part = dev.g2xmc.attachment.AttachmentMarket.offers().stream()
					.map(offer -> dev.g2xmc.attachment.Attachments.byId(offer.itemId()))
					.filter(def -> def.slot() != dev.g2xmc.attachment.AttachmentSlot.MAG
							&& dev.g2xmc.attachment.AttachmentCompatibility.allows(
									dev.g2xmc.combat.GunState.create("smg"), def)).findFirst().orElseThrow();
			var stack = dev.g2xmc.attachment.AttachmentItems.stackOf(part);
			stack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
					net.minecraft.network.chat.Component.literal("Field kit 07"));
			p.getInventory().add(stack);
		});
		useBlock(context, vault, Direction.UP);
		context.waitFor(client -> client.gui.screen() instanceof dev.g2xmc.client.screen.ArmoryScreen, 80);
		int row = server.computeOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			var guns = dev.g2xmc.player.Profiles.get(p).loadout.armory().guns();
			for (int i = 0; i < guns.size(); i++) {
				if (guns.get(i).model().equals("smg")) return i;
			}
			throw new AssertionError("no starter gun");
		});
		click(context, 345, 175 + row * 30);
		context.takeScreenshot("armory");
		click(context, 514, 259);
		context.waitTicks(5);
		server.runOnServer(game -> {
			var gun = Profiles.get(game.getPlayerList().getPlayers().getFirst()).loadout.armory().guns().get(row);
			if (gun.attachments().isEmpty()) throw new AssertionError("could not install on stored gun");
		});
		click(context, 475, 285);
		context.waitTicks(6);
		context.takeScreenshot("equipped");
		input.pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitForScreen(null);
		input.pressKey(GLFW.GLFW_KEY_X);
		context.waitFor(client -> ClientCombat.isActive(), 100);
		input.pressKey(GLFW.GLFW_KEY_1);
		context.waitFor(client -> ClientCombat.activeSlot() == 0 && ClientCombat.reserve(0) == 35, 80);
		context.waitTicks(25);
		context.takeScreenshot("smg-ready");
		input.pressKey(GLFW.GLFW_KEY_R);
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).reload() > .35, 40);
		context.takeScreenshot("smg-reload");
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).rack() > .3f && ClientCombat.magazines(0) == 0, 110);
		context.takeScreenshot("smg-chamber");
		context.waitFor(client -> ClientCombat.magazines(0) == 35 && ClientCombat.reserve(0) == 0, 120);
		weaponViews(context);
		input.lookAt(0, -20);
		context.waitTicks(5);
		input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitFor(client -> ClientCombat.magazines(0) < 35, 40);
		input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(10);
		context.takeScreenshot("after-fire");
		// Supply consumables and an injury in the fixture. Treatment still runs through T.
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			p.setHealth(12);
			p.getFoodData().setFoodLevel(12);
			p.getInventory().setItem(19, new ItemStack(G2Items.catalogueItem(EmergencySlot.BANDAGE_GLOBAL_ID)));
			if (!EmergencySlot.swap(p, 19)) throw new AssertionError("bandage fixture");
		});
		context.waitFor(client -> client.player.getHealth() == 12, 60);
		input.pressKey(GLFW.GLFW_KEY_T);
		context.waitFor(client -> client.player.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION), 100);
		context.takeScreenshot("bandage");
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			if (!EmergencySlot.get(p).isEmpty()) throw new AssertionError("bandage not consumed");
		});
		int remaining = context.computeOnClient(client -> ClientCombat.magazines(0));
		if (remaining <= 0) throw new AssertionError("expected a partial magazine");
		input.pressKey(GLFW.GLFW_KEY_X);
		context.waitFor(client -> !ClientCombat.isActive(), 100);
		recycle(context, server, press);
		useBlock(context, vault, Direction.UP);
		context.waitFor(client -> client.gui.screen() instanceof dev.g2xmc.client.screen.ArmoryScreen, 80);
		click(context, 345, 175 + row * 30);
		click(context, 479, 305);
		context.waitTicks(10);
		server.runOnServer(game -> {
			var player = game.getPlayerList().getPlayers().getFirst();
			var loadout = dev.g2xmc.player.Profiles.get(player).loadout;
			var smgs = loadout.armory().guns().stream().filter(gun -> gun.model().equals("smg")).toList();
			if (smgs.size() != 1 || loadout.occupied(0) || smgs.getFirst().magazine() != 0
					|| dev.g2xmc.combat.WeaponReserve.of(smgs.getFirst()) != remaining + 6) {
				throw new AssertionError("storing should return the " + remaining + " unfired rounds exactly once");
			}
		});
		context.takeScreenshot("stored");
		click(context, 514, 259);
		context.waitTicks(5);
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			var gun = Profiles.get(p).loadout.armory().guns().get(row);
			if (!gun.attachments().isEmpty()) throw new AssertionError("could not remove from stored gun");
			int returned = 0;
			for (int i = 0; i < 36; i++) {
				ItemStack stack = p.getInventory().getItem(i);
				if ("Field kit 07".equals(stack.getHoverName().getString())) returned += stack.getCount();
			}
			if (returned != 1) throw new AssertionError("named attachment not returned once");
		});
		context.waitFor(client -> hasFieldKit(client.player.getInventory()), 50);
		click(context, 514, 259);
		context.waitFor(client -> !hasFieldKit(client.player.getInventory()), 50);
		context.waitTicks(6);
		input.pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitForScreen(null);
		searchAndTrade(context, server, terminal, vault);
		context.waitTicks(20);
	}

	private static boolean hasFieldKit(net.minecraft.world.entity.player.Inventory inventory) {
		for (int i = 0; i < 36; i++) {
			if ("Field kit 07".equals(inventory.getItem(i).getHoverName().getString())) return true;
		}
		return false;
	}

	private static void searchAndTrade(ClientGameTestContext context, TestServerContext server,
			BlockPos terminal, BlockPos vault) {
		BlockPos chest = terminal.south(2).above();
		var before = audit(server);
		server.runOnServer(game -> {
			var level = game.overworld();
			level.setBlockAndUpdate(chest.above(), Blocks.AIR.defaultBlockState());
			level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
			var box = (RandomizableContainerBlockEntity) level.getBlockEntity(chest);
			// Fixed field-site loot roll for a second SMG. The ordinary chest opening must grant it.
			box.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, ArmoryFinds.FIELD_SITE_LOOT_TABLE), 1587724486L);
		});
		context.waitFor(client -> client.level.getBlockState(chest).is(Blocks.CHEST), 80);
		useBlock(context, chest, Direction.UP);
		context.waitFor(client -> client.player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu, 80);
		context.takeScreenshot("searched");
		// Field sites also pay credits on opening. Only the later sale may grant research points.
		var opened = audit(server);
		if (opened.credits() <= before.credits() || opened.tech() != before.tech()) {
			throw new AssertionError("unexpected field-site payment: " + opened);
		}
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitForScreen(null);
		server.runOnServer(game -> {
			var guns = Profiles.get(game.getPlayerList().getPlayers().getFirst()).loadout.armory().guns();
			if (guns.size() != 5 || guns.getLast().origin() != GunState.Origin.SEARCH
					|| !guns.getLast().model().equals("smg")) {
				throw new AssertionError("expected a new search SMG on page two, got " + guns);
			}
		});
		useBlock(context, vault, Direction.UP);
		context.waitFor(client -> client.gui.screen() instanceof dev.g2xmc.client.screen.ArmoryScreen, 80);
		click(context, 425, 293);
		context.waitTicks(6);
		click(context, 345, 175);
		click(context, 542, 305);
		context.takeScreenshot("exchange-confirm");
		if (!audit(server).equals(opened)) throw new AssertionError("premature exchange");
		click(context, 542, 305);
		context.waitTicks(8);
		var after = audit(server);
		if (!after.equals(new InventoryAudit(before.character(), opened.credits(), before.tech() + 100,
				before.scrap(), before.loadout()))) {
			throw new AssertionError("exchange changed more than the duplicate and its price: " + after);
		}
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitForScreen(null);
	}

	private record InventoryAudit(String character, long credits, long tech, long scrap, net.minecraft.nbt.Tag loadout) {}

	private static InventoryAudit audit(TestServerContext server) {
		return server.computeOnServer(game -> {
			var player = game.getPlayerList().getPlayers().getFirst();
			var profile = Profiles.get(player);
			var ops = player.registryAccess().createSerializationContext(NbtOps.INSTANCE);
			var inventory = WeaponLoadout.CODEC.encodeStart(ops, profile.loadout).getOrThrow();
			return new InventoryAudit(profile.active, profile.credits, profile.tech, profile.scrap, inventory);
		});
	}

	private static BlockPos placeStation(ClientGameTestContext context, BlockPos terminal,
			net.minecraft.world.item.Item item, net.minecraft.world.level.block.Block block) {
		selectItem(context, item);
		var input = context.getInput();
		input.holdKey(GLFW.GLFW_KEY_LEFT_SHIFT);
		context.waitTicks(5);
		// Find a clear surface on the camp floor, avoiding the hay bales and fence posts.
		BlockPos pos = context.computeOnClient(client -> {
			for (var candidate : BlockPos.betweenClosed(terminal.offset(-2, 0, -2), terminal.offset(2, 0, 2))) {
				if (client.level.getBlockState(candidate).isAir() && !client.level.getBlockState(candidate.below()).isAir()) {
					return candidate.immutable();
				}
			}
			throw new AssertionError("no space for station");
		});
		useBlock(context, pos.below(), Direction.UP);
		input.releaseKey(GLFW.GLFW_KEY_LEFT_SHIFT);
		context.waitFor(client -> client.level.getBlockState(pos).is(block), 60);
		return pos;
	}

	/** Exercise every client model without adding guns to the survival profile. */
	private static void weaponViews(ClientGameTestContext context) {
		var saved = context.computeOnClient(client -> new WeaponHudPayload(
				java.util.stream.IntStream.range(0, WeaponLoadout.SIZE).mapToObj(i ->
						new WeaponHudPayload.Slot(ClientCombat.reserve(i), ClientCombat.weaponVisual(i))).toList(),
				ClientCombat.spread(), ClientCombat.effectiveRange(), ClientCombat.level(), ClientCombat.ascension(),
				ClientCombat.experiencePercent(), ClientCombat.aid()));
		var input = context.getInput();
		if (saved.range() <= 0 || saved.spread() <= 0) throw new AssertionError("missing hip spread");
		input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		context.waitFor(client -> ClientCombat.isAiming() && MotionView.frame(client.player.getId(), 0).aim() > .96f
				&& ClientCombat.spread() < saved.spread(), 40);
		context.waitTicks(7);
		try {
			for (String id : new String[]{"light_pistol", "pistol_heavy", "revolve", "camera", "shotgun", "ar", "rf", "lmg", "smg"}) {
				context.runOnClient(client -> {
					var slots = new java.util.ArrayList<>(saved.slots());
					slots.set(0, new WeaponHudPayload.Slot(0, dev.g2xmc.G2xmc.id(id)));
					ClientCombat.applyWeaponHud(new WeaponHudPayload(slots));
				});
				context.waitTicks(3);
				context.runOnClient(client -> {
					if (!id.equals(MotionView.frame(client.player.getId(), 0).weapon()) || CombatHands.model(id).isEmpty()) {
						throw new AssertionError("unavailable weapon view " + id);
					}
				});
				context.takeScreenshot("aim-" + id);
			}
		} finally {
			context.runOnClient(client -> ClientCombat.applyWeaponHud(saved));
		}
		input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		context.waitFor(client -> !ClientCombat.isAiming() && ClientCombat.spread() >= saved.spread()
				&& MotionView.frame(client.player.getId(), 0).aim() < .02f, 40);
		context.waitTicks(7);
		context.takeScreenshot("hip-after-aim");
	}

	private static void recycle(ClientGameTestContext context, TestServerContext server, BlockPos press) {
		var input = context.getInput();
		// Real item pickup, without depending on a random mob drop during a UI test.
		long prior = server.computeOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			p.getInventory().add(new ItemStack(Items.BREAD));
			var level = game.overworld();
			var drop = new net.minecraft.world.entity.item.ItemEntity(level, p.getX(), p.getY(), p.getZ(),
					new ItemStack(G2Items.AMMO_RECYCLABLE, 3));
			drop.setNoPickUpDelay();
			level.addFreshEntity(drop);
			return Profiles.get(p).scrap;
		});
		selectItem(context, Items.BREAD);
		input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		context.waitFor(client -> client.player.getFoodData().getFoodLevel() >= 17, 80);
		input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		selectItem(context, G2Items.AMMO_RECYCLABLE);
		useBlock(context, press, Direction.UP);
		context.waitFor(client -> client.player.getMainHandItem().isEmpty(), 60);
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			if (Profiles.get(p).scrap != prior + 3) throw new AssertionError("recycle value");
		});
		useBlock(context, press, Direction.UP);
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			if (Profiles.get(p).scrap != prior || dev.g2xmc.combat.WeaponReserve.of(Profiles.get(p).loadout.get(0)) != 6) {
				throw new AssertionError("expected six pressed rounds for three scrap");
			}
		});
		context.takeScreenshot("pressed");
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		TestWorldSave save;
		InventoryAudit expected;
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
			context.getInput().pressKey(GLFW.GLFW_KEY_U);
			context.waitFor(client -> client.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.BookViewScreen, 60);
			context.takeScreenshot("guide");
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitForScreen(null);
			growth(context);
			context.getInput().pressKey(GLFW.GLFW_KEY_E);
			context.waitTicks(6);
			context.takeScreenshot("inventory");
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitForScreen(null);
			world.getServer().runOnServer(server -> {
				var player = server.getPlayerList().getPlayers().getFirst();
				net.minecraft.world.entity.ExperienceOrb.award(server.overworld(), player.position(), 153);
				player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
						net.minecraft.world.effect.MobEffects.ABSORPTION, 600, 0));
			});
			context.getInput().pressKey(GLFW.GLFW_KEY_X);
			context.waitFor(client -> ClientCombat.isActive() && client.player.experienceLevel >= 9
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
			context.waitFor(client -> ClientCombat.shieldEnabled() && ClientCombat.arc() > 0, 50);
			if (context.computeOnClient(c -> ClientCombat.shieldPercent() != 0 || ClientCombat.shield() != 0)) {
				throw new AssertionError("equipping a fresh generator must respect its delay");
			}
			context.waitFor(c -> ClientCombat.shieldPercent() > 0 && ClientCombat.shield() > 0, 200);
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
			context.getInput().pressKey(GLFW.GLFW_KEY_TAB);
			context.waitFor(client -> ShoulderCamera.left(), 30);
			context.waitTicks(8);
			context.takeScreenshot("left-shoulder");
			context.getInput().pressKey(GLFW.GLFW_KEY_TAB);
			context.waitFor(client -> !ShoulderCamera.left(), 30);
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
			// Stand against a two-block wall. The camera must retract and recover without changing Z.
			world.getServer().runOnServer(server -> {
				for (int y = 0; y <= 2; y++) server.overworld().setBlockAndUpdate(
						origin.offset(0, y, -1), Blocks.STONE.defaultBlockState());
			});
			input.pressKey(GLFW.GLFW_KEY_Z);
			context.waitFor(c -> ShoulderCamera.tight() && !c.gameRenderer.mainCamera().isDetached(), 50);
			context.takeScreenshot("tight");
			world.getServer().runOnServer(server -> {
				for (int y = 0; y <= 2; y++) server.overworld().setBlockAndUpdate(
						origin.offset(0, y, -1), Blocks.AIR.defaultBlockState());
			});
			context.waitFor(c -> !ShoulderCamera.tight() && c.gameRenderer.mainCamera().isDetached(), 50);
			context.waitTicks(8);
			context.takeScreenshot("clear");
			input.pressKey(GLFW.GLFW_KEY_Z);
			context.waitFor(c -> c.options.getCameraType().isFirstPerson(), 30);
			singleBlockVault(context, world.getServer(), origin, false);
			singleBlockVault(context, world.getServer(), origin, true);
			world.getServer().runOnServer(server -> {
				var p = server.getPlayerList().getPlayers().getFirst();
				for (int z = 2; z <= 3; z++) p.level().setBlockAndUpdate(origin.offset(0, 0, z),
						Blocks.STONE.defaultBlockState());
				p.teleportTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
			});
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
			input.pressKey(GLFW.GLFW_KEY_SLASH);
			context.waitFor(c -> c.gui.screen() instanceof net.minecraft.client.gui.screens.ChatScreen, 20);
			input.typeChars("g2 help");
			input.pressKey(GLFW.GLFW_KEY_ENTER);
			context.waitFor(c -> c.gui.screen() == null && ClientCombat.isActive(), 20);
			context.waitTicks(5);
			context.takeScreenshot("combat-help");
			context.waitTicks(2);
			input.lookAt(180, 24);
			input.pressKey(GLFW.GLFW_KEY_R);
			context.waitFor(c -> ClientCombat.magazines(2) > 0, 130);
			input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.waitFor(c -> MotionView.frame(c.player.getId(), 0).kick() > 0, 60);
			input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.takeScreenshot("flash");
			context.waitTicks(8);
			// Isolate the replacement fire path before the actual first camp visit.
			world.getServer().runOnServer(server -> {
				if (!dev.g2xmc.skill.AyaKit.cast(server.getPlayerList().getPlayers().getFirst(), true)) {
					throw new AssertionError("could not set up high-speed photography");
				}
			});
			context.waitTicks(35);
			int film = context.computeOnClient(c -> ClientCombat.magazines(2));
			input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.waitFor(c -> MotionView.frame(c.player.getId(), 0).kick() > 0, 40);
			input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			if (context.computeOnClient(c -> ClientCombat.magazines(2)) != film) {
				throw new AssertionError("high-speed photography consumed film");
			}
			context.takeScreenshot("high-speed-flash");
			context.waitTicks(85);
			// Separate the flat-ground animation from the ledge test.
			input.lookAt(180, 0);
			input.holdKey(GLFW.GLFW_KEY_W);
			context.waitFor(c -> c.player.onGround() && c.player.getY() < origin.getY() + .1, 60);
			input.releaseKey(GLFW.GLFW_KEY_W);
			input.pressKey(GLFW.GLFW_KEY_Z);
			context.waitTicks(8);
			input.pressKey(GLFW.GLFW_KEY_C);
			context.waitFor(c -> MotionView.frame(c.player.getId(), 0).roll() < .5, 30);
			context.waitFor(c -> {
				float roll = MotionView.frame(c.player.getId(), 0).roll();
				return roll >= .34f && roll < .65f;
			}, 20);
			context.takeScreenshot("roll");
			context.waitTicks(65);
			input.holdKey(GLFW.GLFW_KEY_W);
			input.holdKey(GLFW.GLFW_KEY_LEFT_SHIFT);
			context.waitFor(c -> c.player.isSprinting(), 30);
			float before = context.computeOnClient(c -> ClientCombat.stamina());
			context.waitFor(c -> ClientCombat.stamina() < before, 40);
			input.pressKey(GLFW.GLFW_KEY_C);
			context.waitFor(c -> MotionView.frame(c.player.getId(), 0).slide() > .6, 30);
			input.releaseKey(GLFW.GLFW_KEY_W);
			input.releaseKey(GLFW.GLFW_KEY_LEFT_SHIFT);
			context.takeScreenshot("slide");
			context.waitTicks(50);
			input.pressKey(GLFW.GLFW_KEY_Z);
			context.waitFor(c -> c.options.getCameraType().isFirstPerson(), 30);
			context.getInput().pressKey(GLFW.GLFW_KEY_I);
			context.waitFor(client -> client.gui.screen() instanceof dev.g2xmc.client.screen.CombatBackpackScreen, 100);
			context.takeScreenshot("combat-backpack");
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitForScreen(null);
			context.getInput().pressKey(GLFW.GLFW_KEY_X);
			context.waitFor(client -> !ClientCombat.isActive(), 100);
			context.waitTicks(5);
			context.takeScreenshot("vanilla-restored");
			camp(context, world.getServer());
			expected = audit(world.getServer());
			dev.g2xmc.G2xmc.LOGGER.info("Survival before save {}", expected);
			save = world.getWorldSave();
		}
		try (var reopened = save.open()) {
			context.waitFor(client -> client.player != null && client.gui.screen() == null, 600);
			context.waitTicks(20);
			var actual = audit(reopened.getServer());
			if (!expected.equals(actual)) throw new AssertionError("changed on reload: " + actual);
			context.takeScreenshot("reloaded");
			reopened.getServer().runOnServer(game -> game.getPlayerList().getPlayers().getFirst().kill(game.overworld()));
			context.waitFor(client -> client.player != null && !client.player.isAlive(), 120);
			context.waitTicks(24);
			context.takeScreenshot("death");
			context.runOnClient(client -> client.player.respawn());
			context.waitFor(client -> client.player != null && client.player.isAlive() && client.gui.screen() == null, 500);
			context.waitTicks(20);
			context.takeScreenshot("respawn");
			if (context.computeOnClient(client -> ClientCombat.isActive() || ClientCombat.shieldEnabled())) {
				throw new AssertionError("stale combat HUD after respawn");
			}
			skillViews(context, reopened.getServer());
		}
		naturalCamp(context);
	}

	/** Place the post-respawn fixture on open ground. All casts still go through Q/G. */
	private static void singleBlockVault(ClientGameTestContext context, TestServerContext server,
			BlockPos base, boolean tap) {
		var input = context.getInput();
		server.runOnServer(s -> {
			var p = s.getPlayerList().getPlayers().getFirst();
			for (int z = 1; z <= 3; z++) {
				p.level().setBlockAndUpdate(base.offset(0, 0, z),
						(z == 1 ? Blocks.STONE : Blocks.AIR).defaultBlockState());
			}
			p.teleportTo(base.getX() + 0.5, base.getY(), base.getZ() + 0.5);
		});
		input.lookAt(0f, 30f);
		context.waitTicks(5);
		input.holdKey(GLFW.GLFW_KEY_LEFT_CONTROL);
		input.holdKey(GLFW.GLFW_KEY_W);
		context.waitFor(c -> c.player.onGround() && c.player.isShiftKeyDown()
				&& c.player.horizontalCollision, 40);
		context.waitTicks(4);
		context.runOnClient(c -> dev.g2xmc.G2xmc.LOGGER.info("Single vault tap={} pos={} input={} plan={}",
				tap, c.player.position(), c.player.input.keyPresses, dev.g2xmc.combat.TacticalVault.canVault(c.player)));
		if (tap) input.pressKey(GLFW.GLFW_KEY_SPACE);
		else input.holdKeyFor(GLFW.GLFW_KEY_SPACE, 3);
		context.waitTicks(2);
		boolean accepted = server.computeOnServer(s -> {
			var p = s.getPlayerList().getPlayers().getFirst();
			dev.g2xmc.G2xmc.LOGGER.info("Single vault server pos={} input={} busy={}", p.position(),
					p.getLastClientInput(), dev.g2xmc.combat.TacticalVault.busy(p));
			return dev.g2xmc.combat.TacticalVault.busy(p);
		});
		context.waitTicks(11);
		input.releaseKey(GLFW.GLFW_KEY_W);
		input.releaseKey(GLFW.GLFW_KEY_LEFT_CONTROL);
		context.waitTicks(3);
		if (!accepted || !context.computeOnClient(c -> c.player.onGround() && c.player.blockPosition()
				.equals(base.offset(0, 1, 1)))) {
			throw new AssertionError("Ctrl+W against one block failed (tap=" + tap + ", accepted=" + accepted
					+ ", base=" + base + ", pos=" + context.computeOnClient(c -> c.player.position()) + ")");
		}
		context.takeScreenshot(tap ? "vault-single-tap" : "vault-single-hold");
	}

	private static void skillViews(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(game -> {
			var player = game.getPlayerList().getPlayers().getFirst();
			dev.g2xmc.character.CharacterSwitch.switchTo(player, "aya", false);
			player.teleportTo(-24.5, player.getY(), 12.5);
			player.getFoodData().setFoodLevel(20);
			Profiles.get(player).current().level = 29;
			dev.g2xmc.player.Progression.publish(player);
		});
		var input = context.getInput();
		input.lookAt(0, 0);
		context.waitFor(c -> c.player.onGround() && c.player.getX() < -20
				&& ClientProfile.skills().getOrDefault("aya_active", 0) == 1, 100);
		input.pressKey(GLFW.GLFW_KEY_X);
		context.waitFor(c -> ClientCombat.isActive() && ClientCombat.stamina() >= 30, 80);
		context.waitTicks(4);
		input.pressKey(GLFW.GLFW_KEY_G);
		context.waitTicks(5);
		if (context.computeOnClient(c -> MotionView.skillCamera() || c.gameRenderer.mainCamera().isDetached())) {
			throw new AssertionError("level 29 locked ultimate changed perspective");
		}
		input.pressKey(GLFW.GLFW_KEY_Q);
		context.waitFor(c -> MotionView.skillCamera() && c.options.getCameraType().isFirstPerson()
				&& c.gameRenderer.mainCamera().isDetached() && !ShoulderCamera.firstPerson(), 30);
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).spinning(), 15);
		context.takeScreenshot("wind-spin");
		context.waitTicks(2);
		context.takeScreenshot("wind-trail");
		context.waitFor(c -> !MotionView.skillCamera() && !c.gameRenderer.mainCamera().isDetached()
				&& ShoulderCamera.firstPerson(), 55);
		context.takeScreenshot("wind-return");
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			dev.g2xmc.skill.SkillExecutor.reduce(p, "aya_active", 100000);
			dev.g2xmc.combat.CombatResources.restoreStamina(p, 100);
		});
		context.waitFor(c -> c.player.onGround() && ClientCombat.stamina() >= 30, 60);
		input.holdKeyFor(GLFW.GLFW_KEY_SPACE, 3);
		context.waitFor(c -> !c.player.onGround(), 15);
		input.pressKey(GLFW.GLFW_KEY_Q);
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).spinning() && MotionView.skillCamera(), 20);
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).roll() < .65f
				&& c.gameRenderer.mainCamera().isDetached() && MotionView.skillCamera(), 65);
		context.takeScreenshot("wind-landing");
		context.waitFor(c -> !MotionView.skillCamera() && !c.gameRenderer.mainCamera().isDetached(), 50);
		input.pressKey(GLFW.GLFW_KEY_X);
		context.waitFor(c -> !ClientCombat.isActive(), 80);
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			dev.g2xmc.character.CharacterSwitch.switchTo(p, "ten", false);
			Profiles.get(p).current().level = 30;
			dev.g2xmc.player.Progression.publish(p);
		});
		context.waitFor(c -> ClientProfile.skills().getOrDefault("ten_ultimate", 0) == 1, 80);
		input.pressKey(GLFW.GLFW_KEY_X);
		context.waitFor(c -> ClientCombat.isActive(), 80);
		// CombatInput clears held keys when it takes ownership on the next client tick.
		context.waitTicks(4);
		input.pressKey(GLFW.GLFW_KEY_G);
		context.waitTicks(2);
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			if (!dev.g2xmc.skill.TenKit.ultimateActive(p)) {
				throw new AssertionError("G was not accepted by server, character=" + Profiles.get(p).active
						+ " rank=" + dev.g2xmc.skill.SkillProgression.level(p, "ten_ultimate")
						+ " cooldown=" + dev.g2xmc.skill.SkillExecutor.remaining(p, "ten_ultimate"));
			}
		});
		context.waitFor(c -> MotionView.skillCamera() && c.gameRenderer.mainCamera().isDetached()
				&& MotionView.frame(c.player.getId(), 0).intro() < .8f, 40);
		context.waitTicks(4);
		context.takeScreenshot("ten-intro");
		context.waitFor(c -> !MotionView.skillCamera() && !c.gameRenderer.mainCamera().isDetached(), 40);
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			if (!dev.g2xmc.skill.TenKit.ultimateActive(p) || dev.g2xmc.skill.TenKit.invulnerable(p)) {
				throw new AssertionError("Ten must retain the buff without opening invulnerability");
			}
		});
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).boosted()
				&& MotionView.frame(c.player.getId(), 0).sceneTicks() > 0, 25);
		context.takeScreenshot("ten-sustained");
		input.pressKey(GLFW.GLFW_KEY_3);
		context.waitFor(c -> ClientCombat.activeSlot() == WeaponLoadout.SIDEARM, 35);
		context.waitTicks(10);
		if (context.computeOnClient(c -> ClientCombat.magazines(2) == 0)) {
			input.pressKey(GLFW.GLFW_KEY_R);
			context.waitFor(c -> ClientCombat.magazines(2) >= 2, 120);
		}
		for (int shot = 0; shot < 2; shot++) {
			input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.waitFor(c -> MotionView.frame(c.player.getId(), 0).kick() > 0, 30);
			input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			if (context.computeOnClient(c -> MotionView.frame(c.player.getId(), 0).leftShot()) != (shot == 0)) {
				throw new AssertionError("paired revolvers failed to alternate on accepted shot " + shot);
			}
			context.takeScreenshot(shot == 0 ? "ten-left" : "ten-right");
			context.waitTicks(10);
		}
		input.pressKey(GLFW.GLFW_KEY_F);
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).strike().equals("gun_kata"), 30);
		context.takeScreenshot("ten-kata");
		context.waitTicks(14);
		input.pressKey(GLFW.GLFW_KEY_Z);
		context.waitFor(c -> c.gameRenderer.mainCamera().isDetached(), 30);
		input.pressKey(GLFW.GLFW_KEY_Q);
		context.waitFor(c -> MotionView.skillCamera() && MotionView.frame(c.player.getId(), 0).sweep(), 35);
		context.waitTicks(4);
		context.takeScreenshot("ten-open-sky");
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).finishing(), 60);
		context.takeScreenshot("ten-finish");
		context.waitFor(c -> !MotionView.skillCamera(), 65);
		if (context.computeOnClient(c -> c.options.getCameraType().isFirstPerson() || !c.gameRenderer.mainCamera().isDetached())) {
			throw new AssertionError("cast changed a manually selected third-person view");
		}
		input.pressKey(GLFW.GLFW_KEY_Z);
		context.waitFor(c -> c.options.getCameraType().isFirstPerson(), 30);
		input.pressKey(GLFW.GLFW_KEY_X);
		context.waitFor(c -> !ClientCombat.isActive(), 80);
		moreSkills(context, server);
	}

	private static void moreSkills(ClientGameTestContext context, TestServerContext server) {
		var input = context.getInput();
		for (String id : new String[]{"mmj", "nue", "yuk"}) {
			server.runOnServer(game -> {
				var p = game.getPlayerList().getPlayers().getFirst();
				dev.g2xmc.character.CharacterSwitch.switchTo(p, id, false);
				Profiles.get(p).current().level = 60;
				dev.g2xmc.combat.CombatResources.refill(p, true);
				dev.g2xmc.player.Progression.publish(p);
			});
			context.waitFor(c -> ClientProfile.skills().getOrDefault(id + "_ultimate", 0) == 2, 80);
			input.pressKey(GLFW.GLFW_KEY_X);
			context.waitFor(c -> ClientCombat.isActive(), 80);
			context.waitTicks(6);
			if (id.equals("yuk")) break;
			String model = id.equals("mmj") ? "sword" : "trident";
			if (id.equals("mmj")) {
				input.pressKey(GLFW.GLFW_KEY_Z);
				context.waitFor(c -> c.gameRenderer.mainCamera().isDetached(), 30);
				input.pressKey(GLFW.GLFW_KEY_C);
			} else {
				input.pressKey(GLFW.GLFW_KEY_F);
			}
			context.waitFor(c -> MotionView.frame(c.player.getId(), 0).heldModel().equals(model), 30);
			context.waitTicks(2);
			context.takeScreenshot(id + "-" + model);
			context.waitTicks(24);
			if (id.equals("mmj")) {
				input.pressKey(GLFW.GLFW_KEY_Z);
				context.waitFor(c -> !c.gameRenderer.mainCamera().isDetached(), 30);
				input.pressKey(GLFW.GLFW_KEY_F);
				context.waitFor(c -> MotionView.frame(c.player.getId(), 0).strike().equals("sword"), 30);
				context.waitTicks(2);
				context.takeScreenshot("mmj-first-person");
				context.waitTicks(14);
			}
			input.pressKey(GLFW.GLFW_KEY_X);
			context.waitFor(c -> !ClientCombat.isActive(), 80);
		}
		input.lookAt(0, 0);
		context.waitTicks(5);
		if (!context.computeOnClient(c -> dev.g2xmc.client.hud.G2Hud.ultraReady())) {
			throw new AssertionError("unlocked ultimate must read ULTRA");
		}
		context.takeScreenshot("ultra-ready");
		input.pressKey(GLFW.GLFW_KEY_3);
		context.waitFor(c -> ClientCombat.activeSlot() == WeaponLoadout.SIDEARM, 40);
		context.waitTicks(15);
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			var gun = dev.g2xmc.combat.WeaponSlots.loadout(p).get(WeaponLoadout.SIDEARM);
			if (!"light_pistol".equals(gun.model())) throw new AssertionError("Yuuka sidearm must be light pistol");
			gun.setMagazine(1);
			dev.g2xmc.net.CombatSyncPayload.send(p);
		});
		context.waitFor(c -> ClientCombat.magazines(2) == 1, 50);
		input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitFor(c -> ClientCombat.magazines(2) == 0, 50);
		input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitTicks(11);
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).heldModel().equals("light_pistol_open"), 15);
		context.takeScreenshot("pistol-open");
		input.pressKey(GLFW.GLFW_KEY_R);
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).rack() > .3f, 90);
		context.takeScreenshot("pistol-rack");
		context.waitFor(c -> ClientCombat.magazines(2) > 0 && MotionView.frame(c.player.getId(), 0).heldModel().equals("light_pistol"), 40);
		int full = context.computeOnClient(c -> ClientCombat.magazines(2));
		input.pressKey(GLFW.GLFW_KEY_R);
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).reload() > .45f, 30);
		context.waitTicks(3);
		context.takeScreenshot("pistol-tactical");
		context.waitFor(c -> ClientCombat.magazines(2) == full + 1, 90);
		input.pressKey(GLFW.GLFW_KEY_F);
		context.waitFor(c -> !MotionView.vines(c.player.getId(), c.level.getGameTime()).isEmpty(), 25);
		context.waitTicks(7);
		input.lookAt(0, 27);
		context.waitTicks(4);
		context.takeScreenshot("yuk-vines");
		input.lookAt(0, 0);
		context.waitTicks(6);
		double start = context.computeOnClient(c -> c.player.getZ());
		input.pressKey(GLFW.GLFW_KEY_Q);
		context.waitFor(c -> MotionView.rooted() && c.gameRenderer.mainCamera().isDetached(), 25);
		input.holdKey(GLFW.GLFW_KEY_W);
		context.takeScreenshot("yuk-charge");
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).scene().equals("beam"), 25);
		context.waitTicks(5);
		context.takeScreenshot("yuk-beam");
		input.pressKey(GLFW.GLFW_KEY_Q);
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).scene().equals("recover"), 15);
		context.takeScreenshot("yuk-recover");
		input.releaseKey(GLFW.GLFW_KEY_W);
		context.waitFor(c -> !MotionView.rooted() && !c.gameRenderer.mainCamera().isDetached(), 30);
		if (context.computeOnClient(c -> Math.abs(c.player.getZ() - start) > .055)) {
			throw new AssertionError("laser moved while W was held");
		}
		input.pressKey(GLFW.GLFW_KEY_G);
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).suit() && c.gameRenderer.mainCamera().isDetached(), 45);
		context.waitTicks(10);
		if (context.computeOnClient(c -> dev.g2xmc.client.hud.G2Hud.ultraReady())) {
			throw new AssertionError("cooling ultimate must not read ULTRA");
		}
		context.takeScreenshot("yuk-exo");
		input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).kick() > 0, 40);
		input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		context.takeScreenshot("yuk-cannon");
		input.pressKey(GLFW.GLFW_KEY_X);
		context.waitFor(c -> !ClientCombat.isActive() && !MotionView.skillCamera(), 80);
	}

	private static void naturalCamp(ClientGameTestContext context) {
		// Fabric's default flat test world disables structures. Also exercise a real, cold generation grid.
		try (var world = context.worldBuilder().adjustSettings(settings -> {
			settings.setWorldType(new WorldCreationUiState.WorldTypeEntry(settings.getSettings()
					.worldgenLoadContext().lookupOrThrow(Registries.WORLD_PRESET)
					.getOrThrow(net.minecraft.world.level.levelgen.presets.WorldPresets.NORMAL)));
			settings.setGenerateStructures(true);
			settings.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
			settings.setAllowCommands(false);
			settings.setSeed("24122026");
		}).create()) {
			context.waitFor(c -> c.player != null && c.gui.screen() == null, 1000);
			context.waitTicks(50);
			var server = world.getServer();
			server.runOnServer(game -> {
				var level = game.overworld();
				if (!StarterCamp.ensure(level)) throw new AssertionError("starter camp unavailable");
				var player = game.getPlayerList().getPlayers().getFirst();
				for (var pos : dev.g2xmc.world.camp.SignalCompassData.data(game).terminalPositions(level.dimension())) {
					dev.g2xmc.world.camp.FacilityBindings.activate(level, pos);
				}
				SignalCompassItem.toggle(player);
			});
			context.waitFor(c -> {
				var signal = SignalCompassClient.currentFor(c);
				return signal != null && signal.approximate();
			}, 580);
			context.takeScreenshot("camp-search");
			var anchor = context.computeOnClient(c -> {
				var signal = SignalCompassClient.currentFor(c);
				return new BlockPos(signal.x(), signal.y(), signal.z());
			});
			server.runOnServer(game -> {
				if (game.overworld().hasChunkAt(anchor)) throw new AssertionError("search loaded a cold chunk");
				var player = game.getPlayerList().getPlayers().getFirst();
				player.teleportTo(anchor.getX() + .5, anchor.getY() + 3, anchor.getZ() + .5);
			});
			context.waitFor(c -> {
				var signal = SignalCompassClient.currentFor(c);
				return signal != null && signal.exploring() && signal.hasTarget() && !signal.approximate()
						&& Math.abs(signal.x() - anchor.getX()) <= 12 && Math.abs(signal.z() - anchor.getZ()) <= 12
						&& c.level.getBlockState(new BlockPos(signal.x(), signal.y(), signal.z())).is(G2Blocks.CAMP_TERMINAL);
			}, 600);
			context.takeScreenshot("camp-found");
		}
	}
}
