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
import dev.g2xmc.equipment.GearFactory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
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
import dev.g2xmc.world.camp.FieldScan;

/** Real survival client, no console commands, using the same bindings as a new installation. */
public final class SurvivalClientGameTest implements FabricClientGameTest {
	private static void quickMove(ClientGameTestContext context, int index) {
		context.runOnClient(c -> c.gameMode.handleContainerInput(c.player.containerMenu.containerId,
				index, 0, net.minecraft.world.inventory.ContainerInput.QUICK_MOVE, c.player));
		context.waitTicks(6);
	}

	static void click(ClientGameTestContext context, int x, int y) {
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

	private static void gearTooltip(Minecraft client) {
		assertGearPoint(client, new ItemStack(G2Items.LUCKY_CHARM), "vit", "+4");
		ItemStack gloves = GearFactory.create(1, 1);
		assertGearPoint(client, gloves, "dex", "+1");
		assertGearPoint(client, gloves, "int", "-1");

		// The same formal knife's STR should change in place, without a stale +1 line.
		ItemStack knife = GearFactory.create(112, 42);
		assertGearPoint(client, knife, "str", "+1");
		if (!GearFactory.upgrade(knife, 1440)) throw new AssertionError("STR upgrade refused");
		assertGearPoint(client, knife, "str", "+2");
		if (!GearFactory.clear(knife)) throw new AssertionError("STR upgrade not removed");
		assertGearPoint(client, knife, "str", "+1");
	}

	private static void assertGearPoint(Minecraft client, ItemStack stack, String stat, String delta) {
		String name = Component.translatable("growth.g2xmc.stat." + stat + ".name").getString();
		var lines = Screen.getTooltipFromItem(client, stack).stream().map(Component::getString).toList();
		var points = lines.stream().filter(line -> line.contains(name)).toList();
		if (points.size() != 1 || !points.getFirst().endsWith(delta)) {
			throw new AssertionError("Missing or duplicate " + name + " " + delta + " in " + lines);
		}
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

	static void useBlock(ClientGameTestContext context, BlockPos pos, Direction face) {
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

	static void selectItem(ClientGameTestContext context, net.minecraft.world.item.Item item) {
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
		input.pressKey(GLFW.GLFW_KEY_V);
		context.waitFor(client -> {
			var target = SignalCompassClient.currentFor(client);
			return target != null && target.mode() == dev.g2xmc.world.camp.SignalCompassState.Mode.UNEXPLORED && target.hasTarget();
		}, 180);
		context.takeScreenshot("signal");
		BlockPos terminal = server.computeOnServer(game -> StarterCamp.placedTerminal(game.overworld()));
		// Only the test server reads coordinates. The player follows an approximate bearing.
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
		input.pressKey(GLFW.GLFW_KEY_D);
		context.waitTicks(3);
		context.takeScreenshot("travel");
		input.pressKey(GLFW.GLFW_KEY_A);
		context.waitTicks(3);
		for (int facility : new int[]{1, 2, 0}) {
			click(context, 349, 200 + facility * 26);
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
		click(context, 345, 190 + row * 27);
		context.takeScreenshot("armory");
		click(context, 500, 292);
		context.waitTicks(5);
		server.runOnServer(game -> {
			var gun = Profiles.get(game.getPlayerList().getPlayers().getFirst()).loadout.armory().guns().get(row);
			if (gun.attachments().isEmpty()) throw new AssertionError("could not install on stored gun");
		});
		click(context, 455, 238);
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
		click(context, 345, 190 + row * 27);
		click(context, 451, 336);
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
		click(context, 500, 292);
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
		click(context, 500, 292);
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
		server.runOnServer(s -> {
			var p = s.getPlayerList().getPlayers().getFirst();
			p.teleportTo(chest.getX() + .5, chest.getY() + 1, chest.getZ() + .5);
		});
		var searchInput = context.getInput();
		context.waitTicks(8);
		searchInput.lookAt(0, 90);
		searchInput.pressKey(GLFW.GLFW_KEY_X);
		context.waitFor(c -> ClientCombat.isActive(), 80);
		context.waitTicks(5);
		searchInput.pressKey(GLFW.GLFW_KEY_E);
		context.waitFor(client -> client.player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu, 80);
		context.waitTicks(5);
		context.takeScreenshot("searched");
		int loot = context.computeOnClient(c -> java.util.stream.IntStream.range(0, 27)
				.filter(i -> c.player.containerMenu.getSlot(i).hasItem()).findFirst().orElseThrow());
		ItemStack found = context.computeOnClient(c -> c.player.containerMenu.getSlot(loot).getItem().copy());
		quickMove(context, loot);
		server.runOnServer(game -> {
			var menu = game.getPlayerList().getPlayers().getFirst().containerMenu;
			if (!(menu instanceof net.minecraft.world.inventory.ChestMenu) || menu.getSlot(loot).hasItem()
					|| menu.slots.stream().skip(27).noneMatch(s -> ItemStack.matches(s.getItem(), found))) {
				throw new AssertionError("field loot did not reach inventory");
			}
		});
		// Field sites also pay credits on opening. Only the later sale may grant research points.
		var opened = audit(server);
		if (opened.credits() <= before.credits() || opened.tech() != before.tech()) {
			throw new AssertionError("unexpected field-site payment: " + opened);
		}
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitForScreen(null);
		context.waitTicks(3);
		searchInput.pressKey(GLFW.GLFW_KEY_X);
		context.waitFor(c -> !ClientCombat.isActive(), 80);
		server.runOnServer(game -> {
			var guns = Profiles.get(game.getPlayerList().getPlayers().getFirst()).loadout.armory().guns();
			if (guns.size() != 5 || guns.getLast().origin() != GunState.Origin.SEARCH
					|| !guns.getLast().model().equals("smg")) {
				throw new AssertionError("expected a new search SMG on page two, got " + guns);
			}
		});
		useBlock(context, vault, Direction.UP);
		context.waitFor(client -> client.gui.screen() instanceof dev.g2xmc.client.screen.ArmoryScreen, 80);
		click(context, 418, 295);
		context.waitTicks(6);
		click(context, 345, 190);
		click(context, 542, 336);
		context.takeScreenshot("exchange-confirm");
		if (!audit(server).equals(opened)) throw new AssertionError("premature exchange");
		click(context, 542, 336);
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
					new ItemStack(G2Items.catalogueItem(787), 3));
			drop.setNoPickUpDelay();
			level.addFreshEntity(drop);
			return Profiles.get(p).scrap;
		});
		selectItem(context, Items.BREAD);
		input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		context.waitFor(client -> client.player.getFoodData().getFoodLevel() >= 17, 80);
		input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		selectItem(context, G2Items.catalogueItem(787));
		useBlock(context, press, Direction.UP);
		context.waitFor(c -> c.gui.screen() instanceof dev.g2xmc.client.screen.TradeScreen
				&& c.player.containerMenu instanceof dev.g2xmc.block.TradeMenu t
				&& t.kind() == dev.g2xmc.block.TradeMenu.Kind.PRESS && t.revision() > 0, 60);
		context.waitTicks(4);
		int selected = context.computeOnClient(c -> c.player.getInventory().getSelectedSlot());
		click(context, 216 + selected * 26, 264);
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			if (p.getMainHandItem().getCount() != 3 || Profiles.get(p).scrap != prior)
				throw new AssertionError("recycling preview mutated inventory");
		});
		click(context, 536, 329);
		context.waitFor(c -> c.player.containerMenu instanceof dev.g2xmc.block.TradeMenu t && t.receipt() == 225, 60);
		input.pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitForScreen(null);
		context.waitFor(client -> client.player.getMainHandItem().isEmpty(), 60);
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			if (Profiles.get(p).scrap != prior + 225) throw new AssertionError("recycle value");
		});
		useBlock(context, press, Direction.UP);
		context.waitFor(c -> c.gui.screen() instanceof dev.g2xmc.client.screen.AmmoScreen, 60);
		context.waitTicks(6);
		context.takeScreenshot("ammo-quote");
		click(context, 250, 230);
		context.waitTicks(6);
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			if (Profiles.get(p).scrap != prior + 222 || dev.g2xmc.combat.WeaponReserve.of(Profiles.get(p).loadout.get(0)) != 6) {
				throw new AssertionError("expected six pressed rounds for three scrap");
			}
		});
		context.takeScreenshot("pressed");
		input.pressKey(GLFW.GLFW_KEY_D);
		context.waitFor(c -> c.player.containerMenu instanceof dev.g2xmc.block.TradeMenu t
				&& t.kind() == dev.g2xmc.block.TradeMenu.Kind.PRESS, 60);
		input.pressKey(GLFW.GLFW_KEY_A);
		context.waitFor(c -> c.gui.screen() instanceof dev.g2xmc.client.screen.AmmoScreen, 60);
		server.runOnServer(game -> {
			if (!(game.overworld().getBlockEntity(press) instanceof dev.g2xmc.block.DisassemblyMachineBlockEntity))
				throw new AssertionError("press lacks its hopper input");
		});
		input.pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitForScreen(null);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		if (Boolean.getBoolean("g2xmc.testScanTrade")) {
			ScanTradeClientTest.run(context);
			return;
		}
		if (Boolean.getBoolean("g2xmc.testField")) {
			FieldClientTest.run(context);
			return;
		}
		if (Boolean.getBoolean("g2xmc.testMarker")) {
			MarkerClientTest.run(context);
			return;
		}
		TestWorldSave save;
		InventoryAudit expected;
		try (var world = context.worldBuilder().adjustSettings(settings -> {
			settings.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
			settings.setAllowCommands(false);
			settings.setSeed("24122026");
		}).create()) {
			context.waitFor(client -> client.player != null && client.gui.screen() == null, 600);
			context.runOnClient(client -> {
				gearTooltip(client);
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
			context.waitFor(c -> c.gui.screen() instanceof dev.g2xmc.client.screen.GearScreen, 60);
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
			// Fresh lateral input and C arrive before LocalPlayer.tick in the same frame.
			double startX = context.computeOnClient(c -> c.player.getX());
			input.holdKey(GLFW.GLFW_KEY_A);
			input.pressKey(GLFW.GLFW_KEY_C);
			context.waitTicks(4);
			input.releaseKey(GLFW.GLFW_KEY_A);
			context.waitTicks(15);
			if (context.computeOnClient(c -> c.player.getX() - startX < 1.5)) {
				throw new AssertionError("A+C in one tick rolled toward the crosshair");
			}
			world.getServer().runOnServer(s -> s.getPlayerList().getPlayers().getFirst()
					.teleportTo(origin.getX() + .5, origin.getY(), origin.getZ() + .5));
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
			recordedVault(context, world.getServer(), origin);
			approachVault(context, world.getServer(), origin);
			world.getServer().runOnServer(s -> s.getPlayerList().getPlayers().getFirst()
					.teleportTo(origin.getX() + .5, origin.getY(), origin.getZ() + .66));
			context.waitTicks(5);
			input.lookAt(18f, 36f);
			context.waitTicks(4);
			input.pressKey(GLFW.GLFW_KEY_LEFT_ALT);
			context.waitFor(c -> c.player.onGround() && c.player.getY() > origin.getY() + .99, 30);
			context.waitTicks(10);
			context.takeScreenshot("vault-oblique-alt");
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
			testLamp(context, world.getServer());
			input.lookAt(180, 24);
			// The earlier lateral roll already restored one shot via the Aya passive.
			int beforeReload = context.computeOnClient(c -> ClientCombat.magazines(2));
			input.pressKey(GLFW.GLFW_KEY_R);
			context.waitFor(c -> ClientCombat.magazines(2) > beforeReload, 130);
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
			context.waitTicks(5);
			context.takeScreenshot("combat-gear");
			int worn = context.computeOnClient(c -> java.util.stream.IntStream.range(0, 12)
					.filter(i -> !((dev.g2xmc.combat.CombatBackpackMenu)c.player.containerMenu).worn(i).isEmpty()).findFirst().orElseThrow());
			var gear = context.computeOnClient(c -> ((dev.g2xmc.combat.CombatBackpackMenu)c.player.containerMenu).worn(worn).copy());
			// At 854 × 480 with GUI scale 2 the compact 427 × 240 layout uses three equipment columns.
			click(context, 17 + 20*(worn % 3), 137 + 20*(worn / 3));
			context.waitFor(c -> ((dev.g2xmc.combat.CombatBackpackMenu)c.player.containerMenu).worn(worn).isEmpty(), 40);
			int packed = world.getServer().computeOnServer(game -> {
				var menu = game.getPlayerList().getPlayers().getFirst().containerMenu;
				return java.util.stream.IntStream.range(0, 36)
						.filter(i -> ItemStack.matches(menu.getSlot(i).getItem(), gear)).findFirst().orElseThrow();
			});
			context.runOnClient(c -> c.gui.screen().mouseClicked(new net.minecraft.client.input.MouseButtonEvent(
					124 + packed % 9 * 21, 70 + (packed / 9 + 3) % 4 * 21,
					new net.minecraft.client.input.MouseButtonInfo(GLFW.GLFW_MOUSE_BUTTON_LEFT, GLFW.GLFW_MOD_SHIFT)), false));
			context.waitFor(c -> ItemStack.matches(((dev.g2xmc.combat.CombatBackpackMenu)c.player.containerMenu).worn(worn), gear)
					&& c.player.containerMenu.getSlot(packed).getItem().isEmpty(), 45);
			world.getServer().runOnServer(game -> {
				var p = game.getPlayerList().getPlayers().getFirst();
				if (!ItemStack.matches(dev.g2xmc.equipment.GearMenu.worn(p, worn), gear)
						|| !p.getInventory().getItem(packed).isEmpty()) throw new AssertionError("field re-equip lost stack components");
			});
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
			workstationViews(context, reopened.getServer());
		}
		naturalCamp(context);
		localCommands(context);
	}

	/** Separate world. No JVM opt-in, no grants in the survival fixtures. */
	private static void localCommands(ClientGameTestContext context) {
		try (var world = context.worldBuilder().adjustSettings(settings -> {
			settings.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
			settings.setAllowCommands(true);
			settings.setSeed("24122026");
		}).create()) {
			context.waitFor(c -> c.player != null && c.gui.screen() == null
					&& c.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER), 600);
			var input = context.getInput();
			input.pressKey(GLFW.GLFW_KEY_SLASH);
			context.waitForScreen(net.minecraft.client.gui.screens.ChatScreen.class);
			input.typeChars("g2 level set 90");
			input.pressKey(GLFW.GLFW_KEY_ENTER);
			context.waitForScreen(null);
			context.waitTicks(15);
			world.getServer().runOnServer(game -> {
				var p = game.getPlayerList().getPlayers().getFirst();
				if (Profiles.get(p).current().level != 90) throw new AssertionError("local /g2 level set 90");
			});
			context.takeScreenshot("local-level-set");
			context.runOnClient(client -> {
				client.options.guiScale().set(1);
				client.resizeGui();
			});
			input.resizeWindow(854, 480);
			context.waitTicks(5);
			input.pressKey(GLFW.GLFW_KEY_K);
			context.waitFor(c -> c.gui.screen() instanceof dev.g2xmc.client.screen.TalentScreen, 80);
			context.waitTicks(6);
			input.setCursorPos(224, 144);
			click(context, 224, 144);
			context.waitTicks(5);
			context.takeScreenshot("radar-learned");
			click(context, 259, 144);
			for (int x : new int[]{350, 476, 602}) {
				for (int i = 0; i < 3; i++) {
					click(context, x, 144);
					context.waitTicks(3); // Stay within the four talent requests per second budget.
				}
			}
			input.setCursorPos(476, 144);
			context.waitTicks(7);
			context.takeScreenshot("first-layer");
			world.getServer().runOnServer(game -> {
				var state = Profiles.get(game.getPlayerList().getPlayers().getFirst()).current();
				if (state.talentLevel("special_001") != 1 || state.talentLevel("special_002") != 0
						|| state.talentLevel("battle_004") != 3 || state.talentLevel("survival_007") != 3
						|| state.talentLevel("support_010") != 3 || state.skillPoints != 81) {
					throw new AssertionError("first layer clicks " + state.talents + " available " + state.skillPoints);
				}
			});
			input.pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitForScreen(null);

			// Inspect small/large scrolls, upgrade parts and bottles at real inventory scale.
			int[] icons = {1, 2, 3, 4, 5, 6, 1247, 1252, 1254,
					1478, 1485, 1489, 1493, 1497, 1504, 1508, 1512, 1256,
					1440, 1447, 1451, 1455, 1459, 1466, 1470, 1474, 1290};
			world.getServer().runOnServer(game -> {
				var inv = game.getPlayerList().getPlayers().getFirst().getInventory();
				for (int i = 0; i < icons.length; i++) inv.setItem(i + 9, new ItemStack(G2Items.catalogueItem(icons[i])));
			});
			context.waitFor(c -> c.player.getInventory().getItem(35).is(G2Items.catalogueItem(1290)), 60);
			context.runOnClient(c -> {
				c.options.guiScale().set(2);
				c.resizeGui();
			});
			input.pressKey(GLFW.GLFW_KEY_E);
			context.waitTicks(7);
			input.setCursorPos(10, 10);
			context.waitTicks(3);
			context.takeScreenshot("catalogue-icons");
			context.runOnClient(c -> {
				var atlas = c.getAtlasManager().getAtlasOrThrow(net.minecraft.data.AtlasIds.ITEMS);
				for (int uid = 1; uid <= G2Items.CATALOGUE_ITEM_COUNT; uid++) {
					if ((uid >= 1247 && uid <= 1292) || (uid >= 1440 && uid <= 1515)) continue;
					var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(G2Items.catalogueItem(uid));
					checkSprite(atlas, key.withPrefix("item/catalogue/"));
				}
				checkSprite(atlas, dev.g2xmc.G2xmc.id("item/catalogue/scroll_small"));
				checkSprite(atlas, dev.g2xmc.G2xmc.id("item/catalogue/scroll_large"));
			});
			int[][] extraIcons = {
					{9, 16, 24, 39, 56, 92, 237, 258, 299,
							330, 377, 390, 415, 440, 450, 472, 500, 584,
							113, 130, 159, 185, 217, 458, 636, 1128, 1417},
					{667, 1516, 668, 669, 681, 702, 719, 734, 739,
							912, 943, 785, 793, 860, 865, 884, 1054, 1150,
							1194, 1227, 1296, 1301, 1318, 1340, 1360, 1430, 1431}
			};
			for (int[] samples : extraIcons) {
				world.getServer().runOnServer(game -> {
					var inv = game.getPlayerList().getPlayers().getFirst().getInventory();
					for (int i = 0; i < samples.length; i++) inv.setItem(i + 9, new ItemStack(G2Items.catalogueItem(samples[i])));
				});
				context.waitFor(c -> c.player.getInventory().getItem(35).is(G2Items.catalogueItem(samples[26])), 60);
				context.waitTicks(3);
				context.takeScreenshot("inventory-sprites-" + samples[0]);
			}
			input.pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitForScreen(null);
			context.runOnClient(c -> {
				c.options.guiScale().set(1);
				c.resizeGui();
			});
			input.pressKey(GLFW.GLFW_KEY_X);
			context.waitFor(c -> ClientCombat.isActive(), 60);
			world.getServer().runOnServer(game -> {
				var p = game.getPlayerList().getPlayers().getFirst();
				var food = p.getFoodData();
				food.setFoodLevel(20);
				food.setSaturation(0);
				food.addExhaustion(2);
			});
			context.waitFor(c -> c.player.getFoodData().getFoodLevel() == 20
					&& Math.abs(ClientCombat.food(-1) - 19.5f) < .02f, 60);
			context.takeScreenshot("fractional-food");
			input.pressKey(GLFW.GLFW_KEY_X);
			context.waitFor(c -> !ClientCombat.isActive(), 60);
			if (context.computeOnClient(c -> ClientCombat.food(-1) != -1)) {
				throw new AssertionError("fractional HUD leaked out of combat");
			}
		}
	}

	private static void checkSprite(net.minecraft.client.renderer.texture.TextureAtlas atlas,
			net.minecraft.resources.Identifier id) {
		var sprite = atlas.getSprite(id).contents();
		if (!sprite.name().equals(id) || sprite.width() != 64 || sprite.height() != 64) {
			throw new AssertionError("Expected 64px item sprite " + id + ", got " + sprite.name());
		}
	}

	/** Place the post-respawn fixture on open ground. All casts still go through Q/G. */
	// 03:39 recording, 11.77 s: crouched against an ammo press below a dirt bank.
	private static void recordedVault(ClientGameTestContext context, TestServerContext server, BlockPos base) {
		var input = context.getInput();
		server.runOnServer(s -> {
			var p = s.getPlayerList().getPlayers().getFirst();
			p.teleportTo(base.getX() + .5, base.getY(), base.getZ() + .5);
			p.level().setBlockAndUpdate(base.offset(0, 0, 1), G2Blocks.AMMO_PRESS.defaultBlockState());
			for (int y = 0; y <= 1; y++)
				p.level().setBlockAndUpdate(base.offset(0, y, 2), Blocks.DIRT.defaultBlockState());
		});
		input.pressKey(GLFW.GLFW_KEY_Z);
		context.waitFor(c -> c.gameRenderer.mainCamera().isDetached(), 35);
		input.lookAt(3, -10);
		input.holdKey(GLFW.GLFW_KEY_LEFT_CONTROL);
		input.holdKey(GLFW.GLFW_KEY_W);
		try {
			context.waitFor(c -> c.player.horizontalCollision && c.player.isShiftKeyDown(), 40);
			context.waitTicks(12);
			input.pressKey(GLFW.GLFW_KEY_SPACE);
			context.waitFor(c -> MotionView.frame(c.player.getId(), 0).vault() < .55f, 20);
			boolean moving = false;
			for (int i = 0; i < 6; i++) {
				moving |= context.computeOnClient(c -> {
					var a = c.player.getPosition(0).add(MotionView.vaultOffset(c.player, 0));
					var b = c.player.getPosition(1).add(MotionView.vaultOffset(c.player, 1));
					var mid = c.player.getPosition(.5f).add(MotionView.vaultOffset(c.player, .5f));
					return a.distanceToSqr(b) > .001 && mid.distanceToSqr(a.lerp(b, .5)) < 1e-8;
				});
				if (i == 2) context.takeScreenshot("vault-turn");
				context.waitTicks(1);
			}
			if (!moving) throw new AssertionError("vault render position must interpolate between server samples");
			context.waitFor(c -> c.player.onGround() && c.player.blockPosition().equals(base.offset(0, 1, 1))
					&& MotionView.frame(c.player.getId(), 0).vault() == 1, 30);
		} finally {
			input.releaseKey(GLFW.GLFW_KEY_W);
			input.releaseKey(GLFW.GLFW_KEY_LEFT_CONTROL);
		}
		input.pressKey(GLFW.GLFW_KEY_Z);
		context.waitFor(c -> c.options.getCameraType().isFirstPerson(), 30);
		server.runOnServer(s -> {
			s.overworld().setBlockAndUpdate(base.offset(0, 0, 1), Blocks.STONE.defaultBlockState());
			for (int y = 0; y <= 1; y++)
				s.overworld().setBlockAndUpdate(base.offset(0, y, 2), Blocks.AIR.defaultBlockState());
		});
	}

	private static void testLamp(ClientGameTestContext context, TestServerContext server) {
		var input = context.getInput();
		input.lookAt(0, 0);
		var blockLight = net.minecraft.world.level.LightLayer.BLOCK;
		var wall = server.computeOnServer(s -> {
			var player = s.getPlayerList().getPlayers().getFirst();
			var target = player.blockPosition().offset(0, 1, 5);
			for (int x = -2; x <= 2; x++) for (int y = -1; y <= 2; y++)
				player.level().setBlockAndUpdate(target.offset(x, y, 0), Blocks.STONE.defaultBlockState());
			return target;
		});
		var front = wall.offset(0, 0, -1);
		var behind = wall.offset(0, 0, 1);
		context.waitFor(c -> c.level.getBlockState(wall).is(Blocks.STONE), 40);
		context.waitTicks(5);
		int original = context.computeOnClient(c -> c.level.getBrightness(blockLight, front));
		input.pressKey(GLFW.GLFW_KEY_4);
		context.waitFor(c -> Flashlight.isEnabled() && c.level.getBrightness(blockLight, front) == 15, 30);
		context.waitTicks(3);
		context.runOnClient(c -> {
			if (original >= 15 || !c.level.getBlockState(front).isAir()
					|| c.level.getBrightness(blockLight, behind) >= 13
					|| c.level.getBrightness(blockLight, front.offset(1, 0, 0)) != 14) {
				throw new AssertionError("block light must spread around the wall without replacing air");
			}
		});
		server.runOnServer(s -> {
			if (s.overworld().getBrightness(blockLight, front) != original
					|| !s.overworld().getBlockState(front).isAir()) throw new AssertionError("light leaked to server");
		});
		context.takeScreenshot("field-light");
		input.lookAt(180, 0);
		context.waitFor(c -> c.level.getBrightness(blockLight, front) < 15, 25);
		input.lookAt(0, 0);
		context.waitFor(c -> c.level.getBrightness(blockLight, front) == 15, 25);
		input.pressKey(GLFW.GLFW_KEY_4);
		context.waitFor(c -> !Flashlight.isEnabled() && c.level.getBrightness(blockLight, front) == original, 30);
		server.runOnServer(s -> {
			for (int x = -2; x <= 2; x++) for (int y = -1; y <= 2; y++)
				s.overworld().setBlockAndUpdate(wall.offset(x, y, 0), Blocks.AIR.defaultBlockState());
		});
		context.waitTicks(2);
	}

	private static void approachVault(ClientGameTestContext context, TestServerContext server, BlockPos base) {
		var input = context.getInput();
		server.runOnServer(s -> {
			var p = s.getPlayerList().getPlayers().getFirst();
			p.teleportTo(base.getX() + .5, base.getY(), base.getZ() - 1.6);
		});
		input.lookAt(0, 0);
		context.waitTicks(6);
		input.holdKey(GLFW.GLFW_KEY_LEFT_CONTROL);
		input.holdKey(GLFW.GLFW_KEY_W);
		try {
			context.waitFor(c -> c.player.onGround() && c.player.isShiftKeyDown()
					&& c.player.getZ() > base.getZ() - .42 && c.player.getZ() < base.getZ(), 80);
			context.runOnClient(c -> {
				if (c.player.horizontalCollision || dev.g2xmc.combat.TacticalVault.canVault(c.player)
						|| !dev.g2xmc.combat.TacticalVault.approachingEdge(c.player)) {
					throw new AssertionError("must tap before direct vault range " + c.player.position());
				}
				dev.g2xmc.G2xmc.LOGGER.info("Vault approach tap at {}", c.player.position());
			});
			input.pressKey(GLFW.GLFW_KEY_SPACE);
			context.waitTicks(10);
			if (!server.computeOnServer(s -> dev.g2xmc.combat.TacticalVault.busy(s.getPlayerList().getPlayers().getFirst()))) {
				throw new AssertionError("early tap did not start a buffered vault");
			}
			context.waitTicks(7);
		} finally {
			input.releaseKey(GLFW.GLFW_KEY_W);
			input.releaseKey(GLFW.GLFW_KEY_LEFT_CONTROL);
		}
		context.runOnClient(c -> dev.g2xmc.G2xmc.LOGGER.info("Vault approach landing at {} ground={}",
				c.player.position(), c.player.onGround()));
		context.waitFor(c -> c.player.onGround() && c.player.blockPosition().equals(base.offset(0, 1, 1)), 20);
		context.takeScreenshot("vault-approach");
	}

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
		context.waitTicks(tap ? 24 : 4);
		context.runOnClient(c -> dev.g2xmc.G2xmc.LOGGER.info("Single vault tap={} pos={} input={} plan={}",
				tap, c.player.position(), c.player.input.keyPresses, dev.g2xmc.combat.TacticalVault.canVault(c.player)));
		if (tap) input.pressKey(GLFW.GLFW_KEY_SPACE);
		else input.holdKeyFor(GLFW.GLFW_KEY_SPACE, 3);
		context.waitTicks(2);
		if (tap) context.takeScreenshot("vault-hands");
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

	private static void workstationViews(ClientGameTestContext context, TestServerContext server) {
		for (var block : java.util.List.of(dev.g2xmc.workstation.WorkstationBlocks.BOARD,
				dev.g2xmc.workstation.WorkstationBlocks.WEAPON, dev.g2xmc.workstation.WorkstationBlocks.MARKET,
				dev.g2xmc.workstation.WorkstationBlocks.ARMOR, dev.g2xmc.workstation.WorkstationBlocks.RESPEC,
				dev.g2xmc.workstation.WorkstationBlocks.WAREHOUSE, G2Blocks.DISASSEMBLY_MACHINE)) {
			server.runOnServer(game -> {
				var p = game.getPlayerList().getPlayers().getFirst();
				var pos = p.blockPosition().east(2);
				p.level().setBlockAndUpdate(pos, block.defaultBlockState());
				boolean opened = block == G2Blocks.DISASSEMBLY_MACHINE
						? dev.g2xmc.player.DisassemblyMenu.openFor(p, (dev.g2xmc.block.DisassemblyMachineBlockEntity) p.level().getBlockEntity(pos))
						: dev.g2xmc.workstation.WorkstationMenu.openFor(p, pos);
				if (!opened) throw new AssertionError("station preview: " + block);
			});
			context.waitFor(c -> c.gui.screen() instanceof dev.g2xmc.client.screen.WorkstationScreen
					|| c.gui.screen() instanceof dev.g2xmc.client.screen.DisassemblyScreen, 50);
			context.waitTicks(5);
			if (block == dev.g2xmc.workstation.WorkstationBlocks.WEAPON) {
				click(context, 692, 391);
				context.waitFor(c -> c.player.containerMenu instanceof dev.g2xmc.workstation.WorkstationMenu m && m.page() == 1, 40);
				click(context, 393, 136);
			}
			context.takeScreenshot("station-" + net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).getPath());
			if (block == dev.g2xmc.workstation.WorkstationBlocks.MARKET) {
				click(context, 198, 390);
				context.waitFor(c -> c.gui.screen() instanceof dev.g2xmc.client.screen.TradeScreen
						&& c.player.containerMenu instanceof dev.g2xmc.block.TradeMenu m
						&& m.kind() == dev.g2xmc.block.TradeMenu.Kind.SALE && m.revision() > 0, 40);
				context.takeScreenshot("station-market-sale");
			}
			context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
			context.waitForScreen(null);
			context.waitTicks(3);
		}
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			var base = p.blockPosition();
			var stations = java.util.List.of(G2Blocks.CAMP_TERMINAL, dev.g2xmc.workstation.WorkstationBlocks.BOARD,
					G2Blocks.MEMBER_STATION, G2Blocks.TRAVEL_BEACON, dev.g2xmc.workstation.WorkstationBlocks.RESPEC,
					dev.g2xmc.workstation.WorkstationBlocks.MARKET, G2Blocks.WEAPON_VAULT, G2Blocks.AMMO_PRESS,
					G2Blocks.DISASSEMBLY_MACHINE, dev.g2xmc.workstation.WorkstationBlocks.ARMOR,
					dev.g2xmc.workstation.WorkstationBlocks.WEAPON, dev.g2xmc.workstation.WorkstationBlocks.WAREHOUSE);
			for (int x = -4; x <= 4; x++) for (int z = 1; z <= 6; z++) for (int y = -1; y < 5; y++) {
				var b = y == -1 || z == 6 ? Blocks.POLISHED_ANDESITE : Blocks.AIR;
				if (z == 5 && y <= 0 || z == 4 && y == -1) b = Blocks.SEA_LANTERN;
				p.level().setBlockAndUpdate(base.offset(x, y, z), b.defaultBlockState());
			}
			for (int i = 0; i < stations.size(); i++) {
				p.level().setBlockAndUpdate(base.offset(i % 6 - 3, i < 6 ? 1 : 0, i < 6 ? 5 : 4),
						stations.get(i).defaultBlockState());
			}
			p.teleportTo(base.getX(), base.getY(), base.getZ() + .5);
		});
		context.getInput().lookAt(0, 7);
		context.waitTicks(24);
		context.takeScreenshot("station-gallery");
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			for (int i : new int[]{-1, 1}) net.minecraft.world.entity.EntityTypes.ZOMBIE.spawn(p.level(),
					p.blockPosition().offset(i * 8, 0, i * 5), net.minecraft.world.entity.EntitySpawnReason.EVENT);
			var talents = Profiles.get(p).current().talents;
			var previous = talents.put("special_037", 1);
			dev.g2xmc.talent.TalentActions.second(p, 600);
			if (previous == null) talents.remove("special_037");
			else talents.put("special_037", previous);
		});
		context.waitTicks(6);
		context.takeScreenshot("talent-radar");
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
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).spinning(), 32);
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
		ayaSpellSounds(context, server);
		input.pressKey(GLFW.GLFW_KEY_X);
		context.waitFor(c -> !ClientCombat.isActive(), 80);
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			dev.g2xmc.character.CharacterSwitch.switchTo(p, "ten", false);
			Profiles.get(p).current().level = 30;
			dev.g2xmc.skill.CampSkillsGameTest.invest(Profiles.get(p).current(), 30);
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
		input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		for (int shot = 0; shot < 2; shot++) {
			boolean left = shot == 0;
			context.waitFor(c -> MotionView.frame(c.player.getId(), 0).kick() > 0
					&& MotionView.frame(c.player.getId(), 0).leftShot() == left, 40);
			if (!left) input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			if (context.computeOnClient(c -> MotionView.frame(c.player.getId(), 0).leftShot()) != (shot == 0)) {
				throw new AssertionError("paired revolvers failed to alternate on accepted shot " + shot);
			}
			context.takeScreenshot(shot == 0 ? "ten-left" : "ten-right");
			if (!left) context.waitTicks(10);
		}
		input.pressKey(GLFW.GLFW_KEY_F);
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).strike().equals("gun_kata"), 30);
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).kata()
				&& MotionView.frame(c.player.getId(), 0).extension() > .8, 24);
		context.takeScreenshot("ten-kata");
		context.waitTicks(16);
		input.pressKey(GLFW.GLFW_KEY_Z);
		context.waitFor(c -> c.gameRenderer.mainCamera().isDetached(), 30);
		// Tenshi passively inserts a round every ten ticks while alone. Start full so the
		// melee receipt cannot be confused with the refill that happens during its recovery.
		context.waitFor(c -> ClientCombat.magazines(2) > 0 && ClientCombat.magazines(2) == ClientCombat.capacity(2), 140);
		int rounds = context.computeOnClient(c -> ClientCombat.magazines(2));
		input.pressKey(GLFW.GLFW_KEY_F);
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).kata()
				&& MotionView.frame(c.player.getId(), 0).extension() > .8, 30);
		context.takeScreenshot("ten-kata-body");
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			if (Profiles.get(p).loadout.get(WeaponLoadout.SIDEARM).magazine() != rounds)
				throw new AssertionError("gun kata spent ammo at impact");
		});
		context.waitTicks(18);
		if (context.computeOnClient(c -> ClientCombat.magazines(2)) != rounds)
			throw new AssertionError("gun kata must not consume revolver rounds");
		var shots = new java.util.ArrayList<Long>();
		net.minecraft.client.sounds.SoundEventListener gunListener = (sound, event, range) -> {
			if (sound.getIdentifier().equals(dev.g2xmc.G2xmc.id("revolve_fire"))) {
				shots.add(net.minecraft.client.Minecraft.getInstance().level.getGameTime());
			}
		};
		context.runOnClient(c -> c.getSoundManager().addListener(gunListener));
		try {
			input.pressKey(GLFW.GLFW_KEY_Q);
			context.waitFor(c -> MotionView.skillCamera() && MotionView.frame(c.player.getId(), 0).sweep(), 35);
			context.waitTicks(4);
			context.takeScreenshot("ten-open-sky");
			context.waitFor(c -> MotionView.frame(c.player.getId(), 0).finishing(), 60);
			context.takeScreenshot("ten-finish");
			context.runOnClient(c -> {
				if (shots.size() != 12) throw new AssertionError("expected one shot per Open Sky pulse " + shots);
			});
		} finally {
			context.runOnClient(c -> c.getSoundManager().removeListener(gunListener));
		}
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

	private static void ayaSpellSounds(ClientGameTestContext context, TestServerContext server) {
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			Profiles.get(p).current().level = 30;
			dev.g2xmc.skill.CampSkillsGameTest.invest(Profiles.get(p).current(), 30);
			dev.g2xmc.player.Progression.publish(p);
		});
		context.waitFor(c -> ClientProfile.skills().getOrDefault("aya_ultimate", 0) == 1, 80);
		var cues = new java.util.ArrayList<String>();
		net.minecraft.client.sounds.SoundEventListener listener = (sound, event, range) -> {
			String id = sound.getIdentifier().toString();
			if (id.startsWith("g2xmc:ultra_")) {
				cues.add(id);
				dev.g2xmc.G2xmc.LOGGER.info("Aya spell cue {} at client tick {}", id,
						net.minecraft.client.Minecraft.getInstance().level.getGameTime());
			}
		};
		context.runOnClient(c -> c.getSoundManager().addListener(listener));
		try {
			context.getInput().pressKey(GLFW.GLFW_KEY_G);
			context.waitFor(c -> MotionView.frame(c.player.getId(), 0).photo(), 40);
			context.waitTicks(15);
			context.runOnClient(c -> {
				if (!cues.equals(java.util.List.of("g2xmc:ultra_charge"))) {
					throw new AssertionError("one charge and no burst during windup " + cues);
				}
			});
			// Do not fire. The charge itself must trigger exactly one burst.
			context.waitTicks(25);
			context.runOnClient(c -> {
				if (!cues.equals(java.util.List.of("g2xmc:ultra_charge", "g2xmc:ultra_burst"))) {
					throw new AssertionError("spell sound sequence " + cues);
				}
			});
			context.waitFor(c -> !MotionView.skillCamera(), 110);
		} finally {
			context.runOnClient(c -> c.getSoundManager().removeListener(listener));
		}
	}

	private static void reisenActions(ClientGameTestContext context, TestServerContext server) {
		var input = context.getInput();
		input.pressKey(GLFW.GLFW_KEY_3);
		context.waitFor(c -> ClientCombat.activeSlot() == WeaponLoadout.SIDEARM, 40);
		context.waitTicks(14);
		input.pressKey(GLFW.GLFW_KEY_F);
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).elbow(), 30);
		context.waitTicks(2);
		context.takeScreenshot("res-elbow");
		context.waitTicks(10);
		input.pressKey(GLFW.GLFW_KEY_5);
		context.waitFor(c -> ClientCombat.activeSlot() < 0, 40);
		input.holdKey(GLFW.GLFW_KEY_F);
		try {
			context.waitFor(c -> MotionView.frame(c.player.getId(), 0).jab(), 30);
			context.waitFor(c -> MotionView.frame(c.player.getId(), 0).jab()
					&& MotionView.frame(c.player.getId(), 0).combo() == 1, 30);
			context.takeScreenshot("res-jabs");
		} finally {
			input.releaseKey(GLFW.GLFW_KEY_F);
		}
		context.waitTicks(10);
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			dev.g2xmc.combat.CombatResources.refill(p, true);
		});
		input.pressKey(GLFW.GLFW_KEY_Q);
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).escape(), 30);
		context.waitTicks(7);
		context.takeScreenshot("res-backroll");
		context.waitFor(c -> !MotionView.skillCamera() && c.player.onGround(), 60);
		input.pressKey(GLFW.GLFW_KEY_G);
		context.waitFor(c -> MotionView.frame(c.player.getId(), 0).rocket(), 30);
		context.waitTicks(3);
		context.takeScreenshot("res-rocket");
		context.waitFor(c -> !MotionView.skillCamera(), 40);
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			var gun = GunState.create("shotgun");
			gun.setMagazine(1);
			dev.g2xmc.combat.WeaponReserve.set(gun, 5);
			if (!dev.g2xmc.combat.WeaponSlots.assign(p, 0, gun)) throw new AssertionError("shotgun fixture");
		});
		input.pressKey(GLFW.GLFW_KEY_1);
		context.waitFor(c -> ClientCombat.activeSlot() == 0 && ClientCombat.magazines(0) == 1, 40);
		context.waitTicks(14);
		input.pressKey(GLFW.GLFW_KEY_R);
		context.waitFor(c -> ClientCombat.magazines(0) >= 2 && MotionView.frame(c.player.getId(), 0).reload() > .6, 35);
		context.takeScreenshot("shotgun-shell");
		input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		try {
			context.waitFor(c -> MotionView.frame(c.player.getId(), 0).pump() > .45f, 40);
			context.takeScreenshot("shotgun-pump");
		} finally {
			input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		}
	}

	private static void pistolSounds(ClientGameTestContext context, TestServerContext server) {
		var input = context.getInput();
		var heard = new java.util.ArrayList<String>();
		net.minecraft.client.sounds.SoundEventListener listener = (sound, event, range) -> {
			String name = sound.getIdentifier().toString();
			if (name.startsWith("g2xmc:light_pistol_") || name.equals("g2xmc:slide_release")) heard.add(name.substring(6));
		};
		context.runOnClient(c -> c.getSoundManager().addListener(listener));
		var muzzle = dev.g2xmc.attachment.AttachmentSlot.MUZZLE;
		var original = server.computeOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			return dev.g2xmc.combat.WeaponSlots.loadout(p).get(WeaponLoadout.SIDEARM).attachments();
		});
		try {
			for (var part : java.util.List.of(dev.g2xmc.attachment.Attachments.SUPPRESSOR.id(),
					dev.g2xmc.attachment.Attachments.original(26))) {
				server.runOnServer(game -> {
					var p = game.getPlayerList().getPlayers().getFirst();
					var gun = dev.g2xmc.combat.WeaponSlots.loadout(p).get(WeaponLoadout.SIDEARM);
					gun.setAttachments(original.without(muzzle).with(muzzle, part));
					gun.setMagazine(2);
					dev.g2xmc.net.CombatSyncPayload.send(p);
				});
				context.waitFor(c -> ClientCombat.magazines(2) == 2, 50);
				input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
				context.waitFor(c -> ClientCombat.magazines(2) == 1, 50);
				input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
				context.waitTicks(11);
			}
			server.runOnServer(game -> {
				var p = game.getPlayerList().getPlayers().getFirst();
				var gun = dev.g2xmc.combat.WeaponSlots.loadout(p).get(WeaponLoadout.SIDEARM);
				if (!"light_pistol".equals(gun.model())) throw new AssertionError("Yuuka sidearm must be light pistol");
				gun.setAttachments(original.without(muzzle));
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
			input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.waitFor(c -> heard.contains("light_pistol_dry"), 25);
			input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.waitTicks(8);
			context.runOnClient(c -> {
				if (ClientCombat.magazines(2) != 0) throw new AssertionError("dry trigger changed ammunition");
			});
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
			context.waitTicks(4);
			context.runOnClient(c -> {
				dev.g2xmc.G2xmc.LOGGER.info("Pistol audio events {}", heard);
				if (!heard.equals(java.util.List.of("light_pistol_suppressed", "light_pistol_suppressed",
						"light_pistol_fire", "light_pistol_dry", "light_pistol_reload", "slide_release",
						"light_pistol_reload"))) throw new AssertionError("pistol sound sequence " + heard);
			});
		} finally {
			input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
			context.runOnClient(c -> c.getSoundManager().removeListener(listener));
			server.runOnServer(game -> {
				var p = game.getPlayerList().getPlayers().getFirst();
				dev.g2xmc.combat.WeaponSlots.loadout(p).get(WeaponLoadout.SIDEARM).setAttachments(original);
				dev.g2xmc.net.CombatSyncPayload.send(p);
			});
		}
	}

	private static void moreSkills(ClientGameTestContext context, TestServerContext server) {
		var input = context.getInput();
		for (String id : new String[]{"mmj", "nue", "res", "yuk"}) {
			server.runOnServer(game -> {
				var p = game.getPlayerList().getPlayers().getFirst();
				dev.g2xmc.character.CharacterSwitch.switchTo(p, id, false);
				Profiles.get(p).current().level = 60;
				dev.g2xmc.skill.CampSkillsGameTest.invest(Profiles.get(p).current(), 60);
				dev.g2xmc.combat.CombatResources.refill(p, true);
				dev.g2xmc.player.Progression.publish(p);
			});
			context.waitFor(c -> ClientProfile.skills().getOrDefault(id + "_ultimate", 0) == 2, 80);
			input.pressKey(GLFW.GLFW_KEY_X);
			context.waitFor(c -> ClientCombat.isActive(), 80);
			context.waitTicks(6);
			if (id.equals("yuk")) break;
			if (id.equals("res")) {
				reisenActions(context, server);
				input.pressKey(GLFW.GLFW_KEY_X);
				context.waitFor(c -> !ClientCombat.isActive(), 80);
				continue;
			}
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
				input.pressKey(GLFW.GLFW_KEY_Q);
				context.waitFor(c -> ClientCombat.guarding() && MotionView.frame(c.player.getId(), 0).guard(), 40);
				context.waitTicks(8);
				server.runOnServer(game -> {
					var p = game.getPlayerList().getPlayers().getFirst();
					float hp = p.getHealth();
					p.hurtServer(p.level(), p.damageSources().generic(), 6);
					if (p.getHealth() != hp) throw new AssertionError("guard lost health");
				});
				context.waitFor(c -> ClientCombat.guarding() && ClientCombat.painPercent() > 0, 30);
				context.waitTicks(6);
				context.takeScreenshot("mmj-guard");
				input.pressKey(GLFW.GLFW_KEY_Q);
				context.waitFor(c -> !ClientCombat.guarding() && !MotionView.frame(c.player.getId(), 0).guard(), 40);
				context.waitFor(c -> MotionView.skillCamera() && c.gameRenderer.mainCamera().isDetached()
						&& MotionView.frame(c.player.getId(), 0).heldModel().equals("sword"), 8);
				context.waitFor(c -> {
					var f = MotionView.frame(c.player.getId(), 0);
					return f.counter() && f.counterTurn() > 70 && f.counterTurn() < 275
							&& f.offhandModel().equals("guard") && f.bladeReach() > .95f && !ClientCombat.guarding();
				}, 10);
				context.takeScreenshot("mmj-guard-sweep");
				context.waitFor(c -> {
					var f = MotionView.frame(c.player.getId(), 0);
					return f.counter() && f.counterTurn() == 360 && f.stow() > 0 && f.offhandModel().equals("guard")
							&& f.heldModel().equals("sword") && MotionView.skillCamera();
				}, 15);
				context.takeScreenshot("mmj-guard-stow");
				context.waitFor(c -> !MotionView.skillCamera() && !c.gameRenderer.mainCamera().isDetached(), 40);
				context.runOnClient(c -> {
					var f = MotionView.frame(c.player.getId(), 0);
					if (f.counter() || !f.offhandModel().isEmpty() || f.heldModel().equals("sword")) {
						throw new AssertionError("sword or shield survived the counter");
					}
				});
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
		pistolSounds(context, server);
		input.pressKey(GLFW.GLFW_KEY_F);
		context.waitFor(c -> !MotionView.vines(c.player.getId(), c.level.getGameTime()).isEmpty(), 25);
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			for (int x = -4; x <= 4; x++) for (int z = 4; z <= 8; z++)
				p.level().setBlockAndUpdate(p.blockPosition().offset(x, -1, z), Blocks.WATER.defaultBlockState());
		});
		context.waitTicks(7);
		input.lookAt(0, 27);
		context.waitTicks(4);
		context.takeScreenshot("yuk-vines");
		input.lookAt(0, 0);
		context.waitTicks(6);
		double start = context.computeOnClient(c -> c.player.getZ());
		var sounds = new java.util.ArrayList<net.minecraft.client.resources.sounds.SoundInstance>();
		net.minecraft.client.sounds.SoundEventListener beamListener = (sound, event, range) -> {
			if (sound.getIdentifier().equals(dev.g2xmc.G2xmc.id("laser_fire"))) sounds.add(sound);
		};
		context.runOnClient(c -> c.getSoundManager().addListener(beamListener));
		try {
			input.holdKey(GLFW.GLFW_KEY_Q);
			context.waitFor(c -> MotionView.rooted() && c.gameRenderer.mainCamera().isDetached(), 25);
			input.holdKey(GLFW.GLFW_KEY_W);
			context.takeScreenshot("yuk-charge");
			context.waitFor(c -> MotionView.frame(c.player.getId(), 0).scene().equals("beam"), 25);
			context.waitTicks(5);
			context.takeScreenshot("yuk-beam");
			context.waitTicks(7);
			context.runOnClient(c -> {
				if (sounds.size() != 1 || !sounds.getFirst().isLooping()) {
					throw new AssertionError("expected one sustained beam sound, got " + sounds);
				}
			});
			input.releaseKey(GLFW.GLFW_KEY_Q);
			context.waitFor(c -> MotionView.frame(c.player.getId(), 0).scene().equals("recover"), 15);
			context.takeScreenshot("yuk-recover");
			context.waitFor(c -> !sounds.getFirst().isLooping(), 5);
		} finally {
			context.runOnClient(c -> c.getSoundManager().removeListener(beamListener));
		}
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

	static void closeStation(ClientGameTestContext context) {
		context.getInput().pressKey(GLFW.GLFW_KEY_ESCAPE);
		context.waitForScreen(null);
		context.waitTicks(4);
	}

	private static void collect(ClientGameTestContext context, BlockPos board, int step) {
		useBlock(context, board, Direction.UP);
		context.waitFor(c -> c.player.containerMenu instanceof dev.g2xmc.workstation.WorkstationMenu m
				&& m.stationKind() == dev.g2xmc.workstation.WorkstationMenu.BOARD && m.quoteRevision() > 0
				&& m.taskProgress(0) == (step == 0 ? -1 : 100), 70);
		click(context, 610, 135);
		context.waitTicks(3);
		context.takeScreenshot("induction-" + step);
		click(context, 340, 365);
		context.waitFor(c -> c.player.containerMenu instanceof dev.g2xmc.workstation.WorkstationMenu m
				&& m.responseCode() == dev.g2xmc.workstation.WorkstationMenu.RESPONSE_OK, 70);
		if (step == 3) {
			context.waitFor(c -> c.player.containerMenu instanceof dev.g2xmc.workstation.WorkstationMenu m
					&& m.dailyLimit() == 3 && m.paidCount() == 0 && m.taskProgress(0) == -2
					&& m.getSlot(2).hasItem() && !m.getSlot(7).hasItem(), 50);
			context.takeScreenshot("daily-offers");
		}
		closeStation(context);
	}

	/** No grants or direct quest calls. Use the generated board and the three actual terminal gifts. */
	static void induction(ClientGameTestContext context, TestServerContext server) {
		var input = context.getInput();
		context.runOnClient(c -> { c.options.guiScale().set(1); c.resizeGui(); });
		input.resizeWindow(854, 480);
		BlockPos terminal = server.computeOnServer(game -> {
			var pos = StarterCamp.placedTerminal(game.overworld());
			var p = game.getPlayerList().getPlayers().getFirst();
			p.teleportTo(pos.getX() + .5, pos.getY() + 1, pos.getZ() + .5);
			return pos;
		});
		BlockPos board = terminal.offset(-1, 0, 1);
		context.waitFor(c -> c.level.getBlockState(board).is(dev.g2xmc.workstation.WorkstationBlocks.BOARD)
				&& c.player.blockPosition().equals(terminal.above()), 300);
		input.pressKey(GLFW.GLFW_KEY_9);
		input.lookAt(-22, 23);
		context.waitTicks(12);
		context.takeScreenshot("induction-camp");
		collect(context, board, 0);
		useBlock(context, terminal, Direction.UP);
		context.waitFor(c -> c.player.containerMenu instanceof CampMenu m && m.contextValid(), 80);
		for (int facility : new int[]{1, 2, 0}) {
			click(context, 349, 200 + facility * 26);
			context.waitFor(c -> c.player.containerMenu instanceof CampMenu m && m.owned(facility), 80);
		}
		closeStation(context);
		var vault = placeStation(context, terminal, G2Blocks.WEAPON_VAULT_ITEM, G2Blocks.WEAPON_VAULT);
		var press = placeStation(context, terminal, G2Blocks.AMMO_PRESS_ITEM, G2Blocks.AMMO_PRESS);
		var roster = placeStation(context, terminal, G2Blocks.MEMBER_STATION_ITEM, G2Blocks.MEMBER_STATION);
		input.pressKey(GLFW.GLFW_KEY_9);
		context.waitTicks(6);
		useBlock(context, vault, Direction.UP);
		context.waitFor(c -> c.gui.screen() instanceof dev.g2xmc.client.screen.ArmoryScreen, 70);
		closeStation(context);
		collect(context, board, 1);
		useBlock(context, press, Direction.UP);
		context.waitFor(c -> c.gui.screen() instanceof dev.g2xmc.client.screen.AmmoScreen, 70);
		closeStation(context);
		collect(context, board, 2);
		useBlock(context, roster, Direction.UP);
		context.waitFor(c -> c.gui.screen() instanceof dev.g2xmc.client.screen.MemberStationScreen, 70);
		closeStation(context);
		useBlock(context, terminal.offset(-2, 0, 1), Direction.UP);
		context.waitFor(c -> c.player.containerMenu instanceof dev.g2xmc.workstation.WorkstationMenu m
				&& m.stationKind() == dev.g2xmc.workstation.WorkstationMenu.WAREHOUSE, 70);
		closeStation(context);
		long before = server.computeOnServer(g -> Profiles.get(g.getPlayerList().getPlayers().getFirst()).credits);
		collect(context, board, 3);
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			var profile = Profiles.get(p);
			var guns = profile.loadout.armory().guns().stream().filter(gun ->
					gun.origin() == dev.g2xmc.combat.GunState.Origin.STARTER).toList();
			if (guns.size() != 5 || guns.stream().map(dev.g2xmc.combat.GunState::model).distinct().count() != 5
					|| guns.stream().flatMap(g -> g.parts().stream()).anyMatch(s -> !s.isEmpty()))
				throw new AssertionError("induction must leave exactly five bare starter guns");
			if (profile.credits != before + 10 * dev.g2xmc.world.camp.CampPurchases.data(game).standardFee())
				throw new AssertionError("wrong authorization allowance");
			long count = p.getInventory().getNonEquipmentItems().stream().filter(s ->
					s.getItem() instanceof net.minecraft.world.item.BlockItem b
					&& b.getBlock() instanceof dev.g2xmc.block.StationBlock).count();
			if (count != 11) throw new AssertionError("induction station set " + count);
			for (int slot = 0; slot < 12; slot++) {
				var gear = dev.g2xmc.equipment.GearMenu.worn(p, slot);
				if (dev.g2xmc.equipment.EquipmentQuality.of(gear).orElseThrow() != dev.g2xmc.equipment.EquipmentQuality.BAD)
					throw new AssertionError("induction tier mismatch at " + slot);
			}
		});
		useBlock(context, roster, Direction.UP);
		context.waitFor(c -> c.gui.screen() instanceof dev.g2xmc.client.screen.MemberStationScreen
				&& !c.player.containerMenu.getSlot(6).getItem().isEmpty(), 70);
		context.takeScreenshot("induction-outfit");
		closeStation(context);
		useBlock(context, terminal.offset(-3, 0, -1), Direction.UP);
		context.waitFor(c -> c.player.containerMenu instanceof CampMenu m && m.travelOnly(), 70);
		context.takeScreenshot("induction-beacon");
		closeStation(context);
	}

	private static int recyclingRow(ClientGameTestContext context) {
		return context.computeOnClient(c -> {
			for (int i = 0; i < 6; i++) {
				int slot = dev.g2xmc.block.CommissionBoard.row(i);
				if (c.player.containerMenu.getSlot(slot).getItem().getHoverName().getString().contains("每日委托 4801"))
					return i;
			}
			throw new AssertionError("no recycling offer");
		});
	}

	/** Controlled stack of real salvage, settled against the live character's recycling modifiers. */
	private static long recycleSample(TestServerContext server, int amount) {
		return server.computeOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			int slot = p.getInventory().getFreeSlot();
			if (slot < 0) throw new AssertionError("no space for recycling sample");
			var stack = new ItemStack(G2Items.catalogueItem(787), amount);
			p.getInventory().setItem(slot, stack);
			if (dev.g2xmc.player.RecycleAmount.of(stack) != 75L) throw new AssertionError("copper key set");
			long expected = dev.g2xmc.block.DisassemblyMachineBlockEntity.scrapWithGear(p, stack, 75L) * amount;
			long before = Profiles.get(p).scrap;
			if (!dev.g2xmc.block.AmmoPressBlock.recycle(p, p.getInventory().getItem(slot))
					|| !p.getInventory().getItem(slot).isEmpty() || Profiles.get(p).scrap != before + expected)
				throw new AssertionError("could not recycle salvage");
			return expected;
		});
	}

	private static int dailyRowY(ClientGameTestContext context, int index) {
		return context.computeOnClient(c -> {
			int rows = 0;
			while (rows < 8 && c.player.containerMenu.getSlot(dev.g2xmc.block.CommissionBoard.row(rows)).hasItem()) rows++;
			return 126 + index * (266 / rows);
		});
	}

	private static int startDaily(ClientGameTestContext context, TestServerContext server) {
		BlockPos board = server.computeOnServer(game -> StarterCamp.placedTerminal(game.overworld()).offset(-1, 0, 1));
		useBlock(context, board, Direction.UP);
		context.waitFor(c -> c.player.containerMenu instanceof dev.g2xmc.workstation.WorkstationMenu m
				&& m.dailyLimit() == 3 && m.getSlot(2).hasItem(), 80);
		int index = recyclingRow(context);
		int slot = dev.g2xmc.block.CommissionBoard.row(index);
		click(context, 602, dailyRowY(context, index));
		click(context, 280, 389);
		context.waitFor(c -> c.player.containerMenu instanceof dev.g2xmc.workstation.WorkstationMenu m
				&& m.taskProgress(slot) == 0, 80);
		int percent = (int) (recycleSample(server, 1) * 100 / 2000);
		context.waitFor(c -> c.player.containerMenu instanceof dev.g2xmc.workstation.WorkstationMenu m
				&& m.taskProgress(slot) == percent, 80);
		context.takeScreenshot("daily-active");
		click(context, 280, 389);
		context.takeScreenshot("daily-abandon-confirm");
		closeStation(context);
		context.waitTicks(12);
		context.takeScreenshot("daily-tracker");
		return percent;
	}

	private static void dailyTalent(ClientGameTestContext context, TestServerContext server, long tech) {
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			dev.g2xmc.player.Progression.setLevel(Profiles.get(p), 30, true);
			for (var id : java.util.List.of("battle_004", "battle_005", "support_035")) {
				for (int n = 0; n < 3; n++) {
					if (dev.g2xmc.talent.TalentProgression.spend(p, id) != dev.g2xmc.talent.TalentProgression.Result.SPENT)
						throw new AssertionError("cannot learn " + id);
				}
			}
		});
		context.waitFor(c -> c.player.containerMenu instanceof dev.g2xmc.workstation.WorkstationMenu m
				&& m.dailyLimit() == 6 && m.getSlot(8).hasItem() && m.balance(true) == tech + 300 && m.paidCount() == 1, 80);
		// The server sends a new quote before the screen lays out eight rows.
		// A click on an unrendered revision is deliberately rejected by both views.
		context.waitTicks(4);
		context.takeScreenshot("daily-expanded");
		click(context, 602, 354);
		click(context, 280, 389);
		context.waitFor(c -> c.player.containerMenu instanceof dev.g2xmc.workstation.WorkstationMenu m
				&& m.taskProgress(8) == 0, 80);
		context.getInput().resizeWindow(1280, 720);
		context.runOnClient(c -> {
			c.options.guiScale().set(2);
			c.resizeGui();
		});
		context.waitTicks(8);
		context.takeScreenshot("daily-talent");
		context.getInput().resizeWindow(854, 480);
		context.waitTicks(8);
		context.takeScreenshot("daily-compact");
		context.runOnClient(c -> {
			c.options.guiScale().set(1);
			c.resizeGui();
		});
		context.waitTicks(4);
	}

	private static void naturalCamp(ClientGameTestContext context) {
		TestWorldSave save;
		InventoryAudit rewards;
		int percent;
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
			});
			// Exercise the first activation from the player screen before the compass test
			// marks every nearby site active to force a cold-chunk search.
			induction(context, server);
			percent = startDaily(context, server);
			rewards = audit(server);
			save = world.getWorldSave();
		}
		try (var reopened = save.open()) {
			context.waitFor(c -> c.player != null && c.gui.screen() == null, 1000);
			context.waitTicks(30);
			var server = reopened.getServer();
			BlockPos board = server.computeOnServer(game -> StarterCamp.placedTerminal(game.overworld()).offset(-1, 0, 1));
			context.waitFor(c -> c.level.getBlockState(board).is(dev.g2xmc.workstation.WorkstationBlocks.BOARD), 200);
			useBlock(context, board, Direction.UP);
			context.waitFor(c -> c.player.containerMenu instanceof dev.g2xmc.workstation.WorkstationMenu m
					&& m.stationKind() == dev.g2xmc.workstation.WorkstationMenu.BOARD && m.quoteRevision() > 0, 80);
			int index = recyclingRow(context);
			int slot = dev.g2xmc.block.CommissionBoard.row(index);
			if (!context.computeOnClient(c -> c.player.containerMenu instanceof dev.g2xmc.workstation.WorkstationMenu m
					&& m.dailyLimit() == 3 && m.paidCount() == 0 && m.taskProgress(slot) == percent
					&& m.getSlot(0).getItem().getHoverName().getString().startsWith("每日委托"))
					|| !rewards.equals(audit(server)))
				throw new AssertionError("completed induction, accepted job or armory changed on reload");
			click(context, 602, dailyRowY(context, index));
			context.takeScreenshot("induction-reloaded");
			closeStation(context);
			server.runOnServer(game -> {
				var p = game.getPlayerList().getPlayers().getFirst();
				long today = dev.g2xmc.block.CommissionBoard.currentDay(p);
				var clock = game.overworld().registryAccess().get(net.minecraft.world.clock.WorldClocks.OVERWORLD).orElseThrow();
				game.clockManager().addTicks(clock, 24000);
				dev.g2xmc.event.G2Events.tickCommissions(game);
				if (dev.g2xmc.block.CommissionBoard.currentDay(p) != today + 1
						|| dev.g2xmc.block.CommissionBoard.displayProgress(p, 0) != percent
						|| dev.g2xmc.block.CommissionBoard.paid(p) != 0)
					throw new AssertionError("first day progress lost at rollover");
			});
			var tomorrow = audit(server);
			if (tomorrow.tech != rewards.tech + 200 || tomorrow.credits != rewards.credits || tomorrow.scrap != rewards.scrap)
				throw new AssertionError("world day bonus");
			long material = 0;
			for (int i = 0; i < 7; i++) material += recycleSample(server, 4);
			context.waitTicks(12);
			var after = audit(server);
			if (after.credits != tomorrow.credits + 2000 || after.tech != tomorrow.tech + 100 || after.scrap != tomorrow.scrap + material)
				throw new AssertionError("daily job did not pay while away from the board " + after.credits + "/" + after.tech);
			useBlock(context, board, Direction.UP);
			context.waitFor(c -> c.player.containerMenu instanceof dev.g2xmc.workstation.WorkstationMenu m
					&& m.paidCount() == 1 && m.taskProgress(0) == 101, 80);
			click(context, 602, 126);
			context.takeScreenshot("daily-paid");
			dailyTalent(context, server, after.tech);
			closeStation(context);
			server.runOnServer(game -> {
				var level = game.overworld();
				var player = game.getPlayerList().getPlayers().getFirst();
				for (var pos : dev.g2xmc.world.camp.SignalCompassData.data(game).terminalPositions(level.dimension())) {
					dev.g2xmc.world.camp.FacilityBindings.activate(level, pos);
				}
				if (!FieldScan.scan(player)) throw new AssertionError("unavailable scanner");
			});
			context.waitFor(c -> {
				var signal = SignalCompassClient.currentFor(c);
				return signal != null && signal.approximate();
			}, 580);
			context.takeScreenshot("camp-search");
			if (context.computeOnClient(c -> SignalCompassClient.currentFor(c).highlight() != null))
				throw new AssertionError("remote scan leaked a position");
			var anchor = server.computeOnServer(game -> {
				var player = game.getPlayerList().getPlayers().getFirst();
				var candidate = dev.g2xmc.world.camp.SignalCompassData.data(game).searchAnchor(game.overworld(), player.blockPosition());
				if (candidate == null || game.overworld().hasChunkAt(candidate)) throw new AssertionError("search loaded a cold chunk");
				player.teleportTo(candidate.getX() + .5, candidate.getY() + 3, candidate.getZ() + .5);
				return candidate;
			});
			context.waitFor(c -> c.player.blockPosition().distSqr(anchor) < 100, 600);
			server.waitFor(game -> {
				var target = dev.g2xmc.world.camp.SignalCompassTargets.resolve(game.overworld(), anchor, true);
				return target != null && Math.abs(target.getX() - anchor.getX()) <= 12
						&& Math.abs(target.getZ() - anchor.getZ()) <= 12 && game.overworld().hasChunkAt(target);
			}, 600);
			var found = server.computeOnServer(game -> dev.g2xmc.world.camp.SignalCompassTargets.resolve(game.overworld(), anchor, true));
			if (found == null || Math.abs(found.getX() - anchor.getX()) > 12 || Math.abs(found.getZ() - anchor.getZ()) > 12)
				throw new AssertionError("no camp near bearing");
			context.waitFor(c -> c.level.getBlockState(found).is(G2Blocks.CAMP_TERMINAL), 600);
			context.takeScreenshot("camp-found");
			visitNaturalCamp(context, server, found, board);
			markUnderAwning(context, server, 1);
			server.runOnServer(game -> {
				var clock = game.overworld().registryAccess().get(net.minecraft.world.clock.WorldClocks.OVERWORLD).orElseThrow();
				game.clockManager().addTicks(clock, 24000);
				dev.g2xmc.event.G2Events.tickCommissions(game);
			});
		}
		try (var resumed = save.open()) {
			context.waitFor(c -> c.player != null && c.gui.screen() == null, 1000);
			context.waitTicks(20);
			markUnderAwning(context, resumed.getServer(), 0);
		}
	}

	/** Real generated terrain, client picks the offer and interacts. Travel, time and the empty slot are controlled. */
	private static void visitNaturalCamp(ClientGameTestContext context, TestServerContext server, BlockPos terminal, BlockPos board) {
		server.runOnServer(game -> game.getPlayerList().getPlayers().getFirst()
				.teleportTo(terminal.getX()+.5, terminal.getY()+1, terminal.getZ()+.5));
		server.waitFor(game -> dev.g2xmc.block.CommissionSiteGameTest.learnedSupply(
				game.getPlayerList().getPlayers().getFirst(), terminal), 160);
		var start = server.computeOnServer(game -> StarterCamp.placedTerminal(game.overworld()));
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			p.teleportTo(start.getX()+.5, start.getY()+1, start.getZ()+.5);
			var clock = game.overworld().registryAccess().get(net.minecraft.world.clock.WorldClocks.OVERWORLD).orElseThrow();
			game.clockManager().addTicks(clock, 24000);
		});
		context.waitFor(c -> c.player.blockPosition().equals(start.above()) && c.level.hasChunkAt(board)
				&& c.level.getBlockState(board).is(dev.g2xmc.workstation.WorkstationBlocks.BOARD), 600);
		useBlock(context, board, Direction.UP);
		context.waitFor(c -> c.player.containerMenu instanceof dev.g2xmc.workstation.WorkstationMenu m
				&& m.dailyLimit() == 6 && m.getSlot(8).hasItem() && m.quoteRevision() > 0, 100);
		int index = context.computeOnClient(c -> {
			for (int i = 0; i < 8; i++) {
				var item = c.player.containerMenu.getSlot(dev.g2xmc.block.CommissionBoard.row(i)).getItem();
				if (item.getHoverName().getString().contains("每日委托 4401")) return i;
			}
			throw new AssertionError("no resource contract for a known natural camp");
		});
		context.waitTicks(5);
		click(context, 602, dailyRowY(context, index));
		context.takeScreenshot("daily-site-offer");
		click(context, 280, 389);
		int slot = dev.g2xmc.block.CommissionBoard.row(index);
		context.waitFor(c -> c.player.containerMenu instanceof dev.g2xmc.workstation.WorkstationMenu m
				&& m.taskProgress(slot) == 0, 100);
		closeStation(context);
		var pile = server.computeOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			var pos = dev.g2xmc.block.CommissionSiteGameTest.acceptedPile(p);
			dev.g2xmc.G2xmc.LOGGER.info("FIELD natural site {} board {} pile {} seed=24122026", terminal, board, pos);
			var inventory = p.getInventory();
			if (!inventory.getItem(8).isEmpty()) {
				int free = inventory.getFreeSlot();
				if (free < 0) throw new AssertionError("no free slot");
				inventory.setItem(free, inventory.getItem(8));
				inventory.setItem(8, ItemStack.EMPTY);
			}
			p.teleportTo(pos.getX()+.5, pos.getY()+1, pos.getZ()+.5);
			return pos;
		});
		context.waitFor(c -> c.player.blockPosition().equals(pile.above()) && c.level.getBlockState(pile).is(Blocks.HAY_BLOCK), 600);
		var keys = context.getInput();
		keys.pressKey(GLFW.GLFW_KEY_9);
		keys.holdKey(GLFW.GLFW_KEY_LEFT_SHIFT);
		try {
			keys.lookAt(0, 90);
			context.waitTicks(10);
			useBlock(context, pile, Direction.UP);
			server.waitFor(game -> dev.g2xmc.block.CommissionBoard.units(game.getPlayerList().getPlayers().getFirst(), slot) == 1, 80);
			useBlock(context, pile.below(), Direction.UP);
			if (server.computeOnServer(game -> dev.g2xmc.block.CommissionBoard.units(
					game.getPlayerList().getPlayers().getFirst(), slot)) != 1) throw new AssertionError("pile replay");
			context.takeScreenshot("daily-site-mark");
		} finally {
			keys.releaseKey(GLFW.GLFW_KEY_LEFT_SHIFT);
		}
	}

	private static void markUnderAwning(ClientGameTestContext context, TestServerContext server, int part) {
		var target = server.computeOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			var site = dev.g2xmc.block.CommissionSiteGameTest.remainingMark(p, part);
			var feet = site.feet();
			p.teleportTo(feet.getX()+.5, feet.getY(), feet.getZ()+.5);
			return site;
		});
		var pos = target.block();
		context.waitFor(c -> c.player.blockPosition().equals(target.feet())
				&& c.level.getBlockState(pos).is(part == 1 ? Blocks.HAY_BLOCK : Blocks.CHEST), 120);
		var input = context.getInput();
		input.pressKey(GLFW.GLFW_KEY_9);
		input.holdKey(GLFW.GLFW_KEY_LEFT_SHIFT);
		try {
			context.waitTicks(6);
			input.lookAt(pos);
			context.waitTicks(6);
			useBlock(context, pos, Direction.UP);
			if (!context.computeOnClient(c -> c.gui.screen() == null))
				throw new AssertionError("mark opened a container");
		} finally {
			input.releaseKey(GLFW.GLFW_KEY_LEFT_SHIFT);
		}
		if (part == 1) {
			server.runOnServer(game -> dev.g2xmc.block.CommissionSiteGameTest.remainingMark(
					game.getPlayerList().getPlayers().getFirst(), 0));
			return;
		}
		server.waitFor(game -> dev.g2xmc.block.CommissionBoard.paid(game.getPlayerList().getPlayers().getFirst()) == 1, 100);
		context.waitTicks(8);
		useBlock(context, pos, Direction.UP);
		context.waitFor(c -> c.player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu, 80);
		context.takeScreenshot("daily-site-reloaded-chest");
		server.runOnServer(game -> {
			var player = game.getPlayerList().getPlayers().getFirst();
			if (dev.g2xmc.block.CommissionBoard.paid(player) != 1 || !game.overworld().getBlockState(pos.above(2))
					.is(Blocks.WOOL.red())) throw new AssertionError("expected one paid job and an intact canopy");
			dev.g2xmc.G2xmc.LOGGER.info("FIELD 4401 saved at 2/3, paid once on reload, opened chest under wool at {}", pos);
		});
	}
}
