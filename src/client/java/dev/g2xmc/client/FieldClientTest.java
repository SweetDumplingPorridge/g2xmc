package dev.g2xmc.client;

import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.block.TanukiShop;
import dev.g2xmc.character.CharacterSwitch;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.loot.ArmoryFinds;
import dev.g2xmc.loot.S08FoodItem;
import dev.g2xmc.client.screen.MemberStationScreen;
import dev.g2xmc.combat.Downed;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.HandheldAim;
import dev.g2xmc.net.AimPayload;
import net.minecraft.world.phys.Vec3;
import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.combat.WeaponSlots;
import org.lwjgl.glfw.GLFW;
import dev.g2xmc.entity.FieldCompanion;
import dev.g2xmc.entity.G2Entities;
import dev.g2xmc.entity.Variant;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.NecromorphSpawner;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityBindings;
import dev.g2xmc.world.camp.MemberStationMenu;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;

/** -PfieldTest. Real station widgets and integrated-server navigation. A separate test world
 * supplies the fixture, never the user's save. Durations are whole-server samples. */
final class FieldClientTest {
	private static final BlockPos ORIGIN = new BlockPos(12, -48, 12);
	private static ServerPlayer player(MinecraftServer game) { return game.getPlayerList().getPlayers().getFirst(); }
	private static FieldCompanion unit(MinecraftServer game) { return FieldCompanion.active(player(game)); }

	private static void benchmark(TestServerContext server, String stage) {
		int[] start = server.computeOnServer(game -> new int[]{game.getTickCount(),
				unit(game) == null ? 0 : unit(game).pathCount(), unit(game) == null ? 0 : unit(game).scanCount()});
		server.waitFor(game -> game.getTickCount() >= start[0] + 200, 450);
		server.runOnServer(game -> {
			var times = game.getTickTimesNanos().clone();
			Arrays.sort(times);
			var ally = unit(game);
			if (ally != null) G2xmc.LOGGER.info("FIELD {} actor={} owner={} hold={} done={} target={}", stage, ally.position(),
					player(game).position(), ally.holding(), ally.getNavigation().isDone(), ally.getNavigation().getTargetPos());
			if (ally == null && !stage.equals("solo")) throw new AssertionError("lost ally: " + stage);
			int paths = ally == null ? 0 : ally.pathCount()-start[1];
			int scans = ally == null ? 0 : ally.scanCount()-start[2];
			G2xmc.LOGGER.info(String.format(Locale.ROOT, "FIELD %s ticks=%d median=%.3f p95=%.3f ms paths=%d scans=%d chunks=%d",
					stage, game.getTickCount()-start[0], times[49]/1e6, times[94]/1e6, paths, scans,
					game.overworld().getChunkSource().getLoadedChunksCount()));
			int bound = (game.getTickCount() - start[0] + 9)/10 + 1;
			if (paths > bound || scans > bound) throw new AssertionError("unbounded search: " + stage);
		});
	}

	static void run(ClientGameTestContext c) {
		TestWorldSave save;
		UUID rifle;
		int expected;
		Balance balance;
		try (var world = c.worldBuilder().adjustSettings(settings -> {
			settings.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
			settings.setAllowCommands(false);
			settings.setSeed("24122026");
		}).create()) {
			c.waitFor(m -> m.player != null && m.gui.screen() == null, 700);
			c.runOnClient(m -> { m.options.guiScale().set(1); m.resizeGui(); });
			c.getInput().resizeWindow(854, 480);
			var server = world.getServer();
			rifle = server.computeOnServer(game -> {
				var level = game.overworld();
				var p = player(game);
				for (int x = -12; x <= 12; x++) for (int z = -12; z <= 14; z++)
					level.setBlockAndUpdate(ORIGIN.offset(x, -1, z), Blocks.STONE.defaultBlockState());
				level.setBlockAndUpdate(ORIGIN.west(2), G2Blocks.CAMP_TERMINAL.defaultBlockState());
				level.setBlockAndUpdate(ORIGIN.west(), G2Blocks.MEMBER_STATION.defaultBlockState());
				var id = FacilityBindings.activate(level, ORIGIN.west(2));
				CampPurchases.data(game).authorize(id, Facility.EXPEDITION_MEMBER_STATION);
				if (!FacilityBindings.bind(level, ORIGIN.west(), Facility.EXPEDITION_MEMBER_STATION))
					throw new AssertionError("member station fixture");
				p.teleportTo(ORIGIN.getX()+.5, ORIGIN.getY(), ORIGIN.getZ()+.5);
				var gun = GunState.create("ar", GunState.Origin.SEARCH);
				var rack = Profiles.get(p).loadout;
				rack.armory().add(gun);
				rack.equip(0, gun);
				WeaponReserve.set(rack.get(0), 60);
				CharacterSwitch.switchTo(p, "mmj", false);
				return gun.id();
			});
			c.waitTicks(40);
			balance = supplies(c, server);
			benchmark(server, "solo");
			server.runOnServer(game -> {
				if (!MemberStationMenu.open(player(game), ORIGIN.west())) throw new AssertionError("open");
			});
			c.waitFor(m -> m.gui.screen() instanceof MemberStationScreen, 80);
			c.waitTicks(5);
			c.takeScreenshot("field-station");
			SurvivalClientGameTest.click(c, 547, 139);
			c.waitForScreen(null);
			server.waitFor(game -> unit(game) != null && unit(game).weapon() != null, 80);
			server.runOnServer(game -> {
				var ally = unit(game);
				if (!ally.weapon().id().equals(rifle)) throw new AssertionError("wrong reserve rifle");
				ally.command(player(game), InteractionHand.MAIN_HAND);
				if (!ally.holding()) throw new AssertionError("hold");
			});
			benchmark(server, "hold");
			server.runOnServer(game -> {
				unit(game).command(player(game), InteractionHand.MAIN_HAND);
				var p = player(game);
				p.teleportTo(p.getX(), p.getY(), p.getZ()+8);
			});
			benchmark(server, "follow");
			passage(server);
			shore(server);
			server.runOnServer(game -> {
				var ally = unit(game);
				var p = player(game);
				if (ally.distanceToSqr(p) > 10) throw new AssertionError("did not reach owner, d=" + ally.distanceTo(p));
				ally.setPos(p.getX(), p.getY(), p.getZ()-6);
				for (int x = -10; x <= 10; x++) for (int y = 0; y < 3; y++)
					game.overworld().setBlockAndUpdate(ORIGIN.offset(x,y,5), Blocks.STONE.defaultBlockState());
				if (!WeaponSlots.setCombat(p, true) || !Downed.enter(p)) throw new AssertionError("downing");
			});
			c.waitFor(m -> m.player.getAttached(Downed.WINDOW) != null && m.player.getAttached(Downed.WINDOW).held()
					&& m.player.hasAttached(Downed.RESCUE_START), 15);
			c.takeScreenshot("field-rescue");
			server.waitFor(game -> !Downed.isDowned(player(game)), 30);
			server.runOnServer(game -> {
				if (!Downed.enter(player(game)) || !unit(game).rescuing()) throw new AssertionError("repeat rescue");
				for (int x = -10; x <= 10; x++) for (int y = 0; y < 3; y++)
					game.overworld().setBlockAndUpdate(ORIGIN.offset(x,y,5), Blocks.AIR.defaultBlockState());
			});
			server.waitFor(game -> !Downed.isDowned(player(game)), 60);
			server.runOnServer(game -> {
				var p = player(game);
				if (p.getHealth() <= 1 || p.hasAttached(Downed.RESCUE_START)) throw new AssertionError("no actual rescue");
				if (!WeaponSlots.setCombat(p, false)) throw new AssertionError("unable to exit combat");
				unit(game).setPos(p.getX()+2, p.getY(), p.getZ()-1);
				p.setYRot(180);
				for (int i = 0; i < 12; i++) {
					var mob = NecromorphSpawner.spawnBody(game.overworld(), ORIGIN.offset(i%4*2-3,0,i/4-4),
							G2Entities.NECROMORPH, Variant.MELEE, false, false);
					if (mob == null) throw new AssertionError("could not stage hostiles");
					mob.setSilent(true);
					mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
					mob.setHealth(500);
					mob.setNoAi(true);
					mob.setPersistenceRequired();
					dev.g2xmc.hearing.HearingController.retaliate(mob, p);
				}
			});
			c.getInput().lookAt(-140, 12);
			c.waitTicks(7);
			c.takeScreenshot("field-cover");
			c.getInput().lookAt(180, 4);
			benchmark(server, "twelve-hostiles");
			// Same crowd with navigation and vision enabled. A trench separates the two sides.
			server.runOnServer(game -> {
				var level = game.overworld();
				for (int x=-12; x<=12; x++) for (int z=2; z<=4; z++)
					for (int y=-4; y<0; y++) level.setBlockAndUpdate(ORIGIN.offset(x,y,z), Blocks.AIR.defaultBlockState());
				var crowd = level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
						player(game).getBoundingBox().inflate(24), m -> m instanceof dev.g2xmc.entity.NecromorphMob);
				if (crowd.size()<10) throw new AssertionError("missing combat crowd");
				crowd.forEach(m -> {
					m.setNoAi(false);
					m.setYRot(0);
					m.setYHeadRot(0);
				});
			});
			benchmark(server, "moving-crowd");
			server.runOnServer(game -> {
				for (int x=-12; x<=12; x++) for (int z=2; z<=4; z++)
					game.overworld().setBlockAndUpdate(ORIGIN.offset(x,-1,z), Blocks.STONE.defaultBlockState());
			});
			expected = server.computeOnServer(game -> {
				var p = player(game);
				var pool = Profiles.get(p).loadout.armory().find(rifle);
				int left = WeaponReserve.of(pool);
				if (left != 60 || unit(game).weapon().shots() == 0) throw new AssertionError("did not fire");
				return left;
			});
			c.takeScreenshot("field-encounter");
			// Deterministic danger above the original 12-point threshold. The AI makes its normal decision.
			server.runOnServer(game -> {
				var p = player(game);
				var profile = Profiles.get(p);
				profile.campVisited = true;
				profile.of("aya").skills.put("aya_ultimate", 1);
				var ally = unit(game);
				ally.setPos(p.getX()+1.8, p.getY(), p.getZ()-2);
				var enemies = game.overworld().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
						p.getBoundingBox().inflate(30), m -> m instanceof dev.g2xmc.entity.NecromorphMob && m.isAlive());
				int i = 0;
				for (var mob : enemies) {
					mob.setNoAi(true);
					mob.setPos(p.getX() + (i%4)*2 - 3, p.getY(), p.getZ() - 6 - 2*(i/4));
					dev.g2xmc.entity.Necromorphs.makeElite(mob);
					dev.g2xmc.hearing.HearingController.retaliate(mob,p);
					i++;
				}
			});
			c.getInput().lookAt(-140, 8);
			server.waitFor(game -> "camera".equals(unit(game).heldModel()), 100);
			c.waitTicks(4);
			c.takeScreenshot("field-ai-camera");
			server.runOnServer(game -> {
				var p = player(game);
				if (!WeaponSlots.setCombat(p, true) || !Downed.enter(p) || unit(game).skills().busy())
					throw new AssertionError("cast must give priority to a rescue");
			});
			server.waitFor(game -> !Downed.isDowned(player(game)), 60);
			server.runOnServer(game -> {
				var p = player(game);
				if (dev.g2xmc.skill.SkillTimers.remaining(p, "aya", "aya_ultimate") <= 0
						|| !"ar".equals(unit(game).heldModel())) throw new AssertionError("interruption or cooldown");
				WeaponSlots.setCombat(p, false);
			});
			save = world.getWorldSave();
		}
		try (var reopened = save.open()) {
			c.waitFor(m -> m.player != null && m.gui.screen() == null, 700);
			c.waitTicks(20);
			reopened.getServer().runOnServer(game -> {
				var rack = Profiles.get(player(game)).loadout;
				var gun = rack.armory().find(rifle);
				if (unit(game) != null || rack.onLoan(rifle) || gun.isEmpty() || WeaponReserve.of(gun) != expected)
					throw new AssertionError("relogin changed gun or reserve: " + WeaponReserve.of(gun) + "/" + expected);
				if (!balance.equals(Balance.read(player(game)))) throw new AssertionError("balance changed on relog");
				G2xmc.LOGGER.info("FIELD reloaded. Return conserved {} of 60 rounds, {}", expected, balance);
			});
			precision(c, reopened.getServer());
		}
	}

	private record Balance(long credits, long tech) {
		static Balance read(ServerPlayer p) {
			var profile = Profiles.get(p);
			return new Balance(profile.credits, profile.tech);
		}
	}

	/** Generate two genuine field-site finds. Only the fixture location and starting purse are controlled. */
	private static Balance supplies(ClientGameTestContext c, TestServerContext server) {
		int[] ids = server.computeOnServer(game -> {
			var p = player(game);
			Profiles.get(p).credits = 100000;
			var level = game.overworld();
			var result = new int[2];
			for (int i=0; i<400 && (result[0]==0 || result[1]==0); i++) {
				var pos = ORIGIN.offset(3+i%20, 0, i/20-10);
				int expected = ArmoryFinds.supplyAt(level, pos);
				int index = expected < 1387 ? 0 : 1;
				if (expected == 0 || result[index] != 0) continue;
				level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
				var box = (net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity)level.getBlockEntity(pos);
				box.setLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
						ArmoryFinds.FIELD_SITE_LOOT_TABLE), 1587724486L);
				box.unpackLootTable(p);
				for (int slot=0; slot<9; slot++) {
					if (p.getInventory().getItem(slot).is(G2Items.catalogueItem(expected))) result[index] = expected;
				}
				if (result[index]==0) throw new AssertionError("no find for " + pos);
			}
			if (result[0]==0 || result[1]==0) throw new AssertionError("missing seeded finds");
			return result;
		});
		SurvivalClientGameTest.selectItem(c, G2Items.catalogueItem(ids[0]));
		int food = server.computeOnServer(game -> {
			var p = player(game);
			var profile = Profiles.get(p);
			long original = profile.credits;
			if (!TanukiShop.apply(p, TanukiShop.sellSlot(p)) || profile.credits <= original
					|| !p.getMainHandItem().isEmpty()) throw new AssertionError("sale " + ids[0]);
			long sold = profile.credits;
			int slot = TanukiShop.sellSlot(p)-1;
			TanukiShop.label(p, slot);
			var offer = TanukiShop.preview(p, slot).getItem();
			if (!(offer instanceof S08FoodItem) || !TanukiShop.apply(p, slot) || profile.credits >= sold)
				throw new AssertionError("purchase");
			return G2Items.catalogueId(offer);
		});
		var input = c.getInput();
		input.lookAt(0, -70);
		SurvivalClientGameTest.selectItem(c, G2Items.catalogueItem(ids[1]));
		long tech = server.computeOnServer(game -> Profiles.get(player(game)).tech);
		input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		try {
			server.waitFor(game -> Profiles.get(player(game)).tech > tech, 40);
		} finally {
			input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		}
		server.runOnServer(game -> {
			var p = player(game);
			if (Profiles.get(p).tech != tech + dev.g2xmc.data.TechDataRules.points(ids[1])
					|| !p.getMainHandItem().isEmpty()) throw new AssertionError("redeem once");
			p.setHealth(4);
			p.getFoodData().setFoodLevel(10);
		});
		SurvivalClientGameTest.selectItem(c, G2Items.catalogueItem(food));
		input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		try {
			server.waitFor(game -> player(game).getHealth()>4 && player(game).getMainHandItem().isEmpty(), 80);
		} finally {
			input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		}
		return server.computeOnServer(game -> {
			G2xmc.LOGGER.info("FIELD sold {}, redeemed {}, ate {}, {}", ids[0], ids[1], food, Balance.read(player(game)));
			return Balance.read(player(game));
		});
	}

	private static void passage(TestServerContext server) {
		server.runOnServer(game -> {
			var level = game.overworld();
			if (unit(game).distanceToSqr(player(game)) > 10) throw new AssertionError("initial follow failed");
			// One-block-wide passage, a wooden door, a stair and a one-block step down.
			for (int z=1; z<7; z++) for (int x : new int[]{-1,1}) for (int y=0; y<4; y++)
				level.setBlockAndUpdate(ORIGIN.offset(x,y,z), Blocks.STONE.defaultBlockState());
			var door = ORIGIN.south(2);
			var oak = Blocks.OAK_DOOR.defaultBlockState();
			level.setBlock(door, oak, 2);
			level.setBlock(door.above(), oak.setValue(net.minecraft.world.level.block.DoorBlock.HALF,
					net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 2);
			level.setBlockAndUpdate(ORIGIN.south(4), Blocks.STONE_STAIRS.defaultBlockState()
					.setValue(net.minecraft.world.level.block.StairBlock.FACING, net.minecraft.core.Direction.SOUTH));
			level.setBlockAndUpdate(ORIGIN.south(5), Blocks.STONE.defaultBlockState());
			unit(game).snapTo(ORIGIN.getX()+.5, ORIGIN.getY(), ORIGIN.getZ()+.5, 0, 0);
		});
		server.waitFor(game -> unit(game) != null && unit(game).distanceToSqr(player(game)) <= 10, 110);
		server.runOnServer(game -> {
			var level = game.overworld();
			var actor = unit(game);
			if (actor.getZ()<ORIGIN.getZ()+5 || Math.abs(actor.getX()-player(game).getX())>.85)
				throw new AssertionError("failed to pass the door");
			G2xmc.LOGGER.info("FIELD passage clear {}", actor.position());
			for (int z=1; z<7; z++) for (int x=-1; x<=1; x++) for (int y=0; y<4; y++)
				level.setBlockAndUpdate(ORIGIN.offset(x,y,z), Blocks.AIR.defaultBlockState());
		});
	}

	private static void shore(TestServerContext server) {
		// The direct line ends at a five-block drop. Leave a stone bank next to
		// water on one side and lava on the other. Let vanilla navigation choose.
		server.runOnServer(game -> {
			var level = game.overworld();
			for (int z = 3; z <= 4; z++) {
				for (int x = -1; x <= 1; x++) for (int y = -5; y < 0; y++)
					level.setBlockAndUpdate(ORIGIN.offset(x, y, z), Blocks.AIR.defaultBlockState());
				level.setBlockAndUpdate(ORIGIN.offset(-3, -1, z), Blocks.WATER.defaultBlockState());
				level.setBlockAndUpdate(ORIGIN.offset(3, -1, z), Blocks.LAVA.defaultBlockState());
			}
			var ally = unit(game);
			ally.getNavigation().stop();
			ally.snapTo(ORIGIN.getX()+.5, ORIGIN.getY(), ORIGIN.getZ()+.5, 0, 0);
		});
		server.waitFor(game -> {
			var ally = unit(game);
			if (ally == null || ally.isInLava() || ally.isOnFire() || ally.getY() < ORIGIN.getY() - 1.1)
				throw new AssertionError("companion fell off the bank or entered lava");
			return ally.getZ() > ORIGIN.getZ() + 5 && ally.distanceToSqr(player(game)) <= 10;
		}, 140);
		server.runOnServer(game -> {
			G2xmc.LOGGER.info("FIELD shore clear {}", unit(game).position());
			for (int z = 3; z <= 4; z++) for (int x = -3; x <= 3; x++)
				game.overworld().setBlockAndUpdate(ORIGIN.offset(x, -1, z), Blocks.STONE.defaultBlockState());
		});
	}

	private static void precision(ClientGameTestContext c, TestServerContext server) {
		var input = c.getInput();
		input.resizeWindow(854, 480);
		var target = server.computeOnServer(game -> {
			var level = game.overworld();
			var p = player(game);
			for (var m : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
					p.getBoundingBox().inflate(20))) m.discard();
			p.teleportTo(level, ORIGIN.getX()+.5, ORIGIN.getY(), ORIGIN.getZ()+.5, java.util.Set.of(), 0, 0, true);
			var rack = WeaponSlots.loadout(p);
			rack.equip(0, GunState.create("smg"));
			rack.get(0).setMagazine(20);
			rack.get(2).setMagazine(6);
			var victim = NecromorphSpawner.spawnBody(level, ORIGIN.south(5), G2Entities.NECROMORPH, Variant.MELEE, false, false);
			if (victim == null) throw new AssertionError("missing target");
			victim.setNoAi(true);
			victim.setBaby(false);
			victim.setSilent(true);
			victim.setNoGravity(true);
			victim.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
			victim.setHealth(500);
			victim.setYRot(0);
			victim.yBodyRot = 0;
			victim.setYHeadRot(0);
			dev.g2xmc.net.CombatSyncPayload.send(p);
			return victim.getUUID();
		});
		c.waitTicks(12);
		input.pressKey(GLFW.GLFW_KEY_X);
		c.waitFor(m -> ClientCombat.isActive(), 80);
		for (int slot : new int[]{0,2}) {
			input.pressKey(slot == 0 ? GLFW.GLFW_KEY_1 : GLFW.GLFW_KEY_3);
			c.waitFor(m -> ClientCombat.activeSlot() == slot && ClientCombat.magazines(slot) > 0, 80);
			c.waitTicks(18);
			for (String side : java.util.List.of("first","right","left","tight")) {
				if (side.equals("right")) input.pressKey(GLFW.GLFW_KEY_Z);
				if (side.equals("left")) input.pressKey(GLFW.GLFW_KEY_TAB);
				if (side.equals("tight")) wall(server, true);
				c.waitTicks(10);
				if (side.equals("tight")) c.waitFor(m -> ShoulderCamera.tight(), 40);
				if (side.equals("left")) c.waitFor(m -> ShoulderCamera.left(), 40);
				boolean ads = side.equals("left") || side.equals("first");
				if (ads) input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
				try {
					input.lookAt(0, 0);
					c.waitTicks(12);
					if (ads) {
						c.runOnClient(m -> G2xmc.LOGGER.info("FIELD ADS {} requested={} focus={} gui={} held={}",
								side, ClientCombat.isAiming(), m.isWindowActive(), m.gui.screen(), ClientCombat.activeSlot()));
						c.waitFor(m -> ClientCombat.isAiming() && ClientCombat.spread() < .001, 40);
					}
					double dx = c.computeOnClient(m -> {
						var camera = m.gameRenderer.mainCamera();
						double x = camera.position().x - m.player.getX();
						double expected = side.equals("left") ? .72 : side.equals("right") ? -.72 : 0;
						if (Math.abs(x - expected) > .03 || Math.abs(camera.forwardVector().x()) > .01)
							throw new AssertionError("view " + side + " offset=" + x + " forward=" + camera.forwardVector());
						return x;
					});
					int bullets = c.computeOnClient(m -> ClientCombat.magazines(slot));
					float hp = server.computeOnServer(game -> {
						var mob = (net.minecraft.world.entity.Mob)game.overworld().getEntity(target);
						if (mob == null) throw new AssertionError("target vanished");
						mob.setPos(ORIGIN.getX()+.5 + dx, ORIGIN.getY()+.5, ORIGIN.getZ()+3.5);
						mob.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
						mob.yBodyRot = 0;
						return mob.getHealth();
					});
					c.waitTicks(6);
					var sample = c.computeOnClient(m -> {
						var camera = m.gameRenderer.mainCamera();
						var start = camera.position();
						var end = start.add(new net.minecraft.world.phys.Vec3(camera.forwardVector()).scale(12));
						boolean centred = m.level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
								m.player.getBoundingBox().inflate(9)).stream().anyMatch(e -> e.getUUID().equals(target)
								&& e.getBoundingBox().clip(start, end).isPresent());
						if (!centred) throw new AssertionError("mob not under reticle " + side);
						var marker = cursor(m, "steady " + slot + " " + side);
						if (marker > 2) throw new AssertionError("unsettled indicator " + marker);
						lastShot = null;
						var predicted = MotionView.frame(m.player.getId(), 1).muzzle().hit().point();
						return new Sample(start, new Vec3(camera.leftVector()), new Vec3(camera.upVector()),
								new Vec3(camera.forwardVector()), camera.getFov(), m.getWindow().getGuiScaledWidth(),
								m.getWindow().getGuiScaledHeight(), predicted);
					});
					input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
					try {
						c.waitFor(m -> ClientCombat.magazines(slot) < bullets, 25);
					} finally {
						input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
					}
					c.waitFor(m -> lastShot != null, 20);
					c.runOnClient(m -> sample.check(slot, side, ads));
					c.takeScreenshot("field-hit-" + slot + "-" + side);
					server.runOnServer(game -> {
						var mob = (net.minecraft.world.entity.Mob)game.overworld().getEntity(target);
						G2xmc.LOGGER.info("FIELD shot slot={} view={} ADS={} loss={}", slot, side, ads, hp-mob.getHealth());
						if (mob.getHealth() >= hp) throw new AssertionError("stationary shot missed " + side);
					});
					if (slot == 2 && side.equals("right")) {
						// Synchronize a deliberately wrong heading. Turn onto the same target
						// and fire a single semi-auto shot before a separate movement tick.
						input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
						input.lookAt(60, 0);
						c.waitTicks(16);
						c.waitFor(m -> ClientCombat.isAiming() && ClientCombat.spread() < .001, 40);
						var mid = server.computeOnServer(game -> {
							var path = NecromorphSpawner.spawnBody(game.overworld(), ORIGIN.offset(-2,0,4),
									G2Entities.NECROMORPH, Variant.MELEE, false, false);
							if (path == null) throw new AssertionError("missing intermediate target");
							path.setNoAi(true);
							path.setBaby(false);
							path.setSilent(true);
							path.setNoGravity(true);
							path.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
							path.setHealth(500);
							path.setPos(ORIGIN.getX()+.5-2, ORIGIN.getY()+.5, ORIGIN.getZ()+4.5);
							return path.getUUID();
						});
						int rounds = c.computeOnClient(m -> ClientCombat.magazines(slot));
						float prior = server.computeOnServer(game -> {
							if (Math.abs(player(game).getYRot()-60)>1) throw new AssertionError("turn setup");
							var mob = (net.minecraft.world.entity.Mob)game.overworld().getEntity(target);
							mob.setPos(ORIGIN.getX()+.5+dx, ORIGIN.getY()+.5, ORIGIN.getZ()+3.5);
							mob.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
							return mob.getHealth();
						});
						c.waitTicks(4);
						c.runOnClient(m -> cursor(m, "before snap"));
						input.lookAt(0,0);
						input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
						c.waitTicks(1);
						c.runOnClient(m -> cursor(m, "first tick"));
						c.waitTicks(1);
						c.runOnClient(m -> cursor(m, "following"));
						try {
							c.waitFor(m -> ClientCombat.magazines(slot) < rounds, 25);
						} finally {
							input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
						}
						server.runOnServer(game -> {
							var mob = (net.minecraft.world.entity.Mob)game.overworld().getEntity(target);
							var path = (net.minecraft.world.entity.Mob)game.overworld().getEntity(mid);
							G2xmc.LOGGER.info("FIELD snap 60deg yaw={} pathLoss={} centreLoss={}",player(game).getYRot(),
									500-path.getHealth(),prior-mob.getHealth());
							if (Math.abs(player(game).getYRot()) > 2 || path.getHealth() >= 500 || mob.getHealth() < prior)
								throw new AssertionError("first bullet must follow the turning barrel");
							path.discard();
						});
						c.waitTicks(16);
						c.runOnClient(m -> {
							if (cursor(m, "settled") > 2) throw new AssertionError("post-turn centre");
						});
						input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
						try {
							c.waitFor(m -> ClientCombat.magazines(slot) == rounds-2, 25);
						} finally {
							input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
							input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
						}
						server.runOnServer(game -> {
							var mob = (net.minecraft.world.entity.Mob)game.overworld().getEntity(target);
							if (mob.getHealth() >= prior) throw new AssertionError("settled shot missed");
						});
					}
				} finally {
					if (ads) input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
				}
				c.waitTicks(10);
			}
			wall(server, false);
			c.waitTicks(12);
			input.pressKey(GLFW.GLFW_KEY_TAB);
			input.pressKey(GLFW.GLFW_KEY_Z);
			c.waitFor(m -> m.options.getCameraType().isFirstPerson(), 40);
		}
	}

	private static void wall(TestServerContext server, boolean blocked) {
		server.runOnServer(game -> {
			for (int x = -2; x <= 2; x++) for (int y = 0; y < 4; y++)
				game.overworld().setBlockAndUpdate(ORIGIN.offset(x,y,-1),
						(blocked ? Blocks.STONE : Blocks.AIR).defaultBlockState());
		});
	}

	private static double cursor(net.minecraft.client.Minecraft m, String name) {
		var frame = MotionView.frame(m.player.getId(), 1);
		if (frame == null || frame.muzzle() == null) throw new AssertionError("missing aim " + name);
		var hit = frame.muzzle().hit();
		int width = m.getWindow().getGuiScaledWidth(), height = m.getWindow().getGuiScaledHeight();
		var mark = ClientAim.project(m.gameRenderer.mainCamera(), hit.point(), width, height);
		double error = Math.hypot(mark.x()-width*.5, mark.y()-height*.5);
		G2xmc.LOGGER.info("FIELD cursor {} model={} err={} point={} blocked={}", name, frame.weapon(), error,
				hit.point(), hit.blocked());
		return error;
	}

	// Written and read on the client thread only. The test freezes the pre-recoil camera
	// so the next frame's kick cannot be mistaken for a shot prediction error.
	private static AimPayload lastShot;

	static void shot(AimPayload p) {
		lastShot = p;
		G2xmc.LOGGER.info("FIELD muzzle tick={} model={} E={} dir={} point={}", p.tick(), p.model(), p.ergonomics(),
				"revolve".equals(p.model()) && !p.nextLeft() ? p.axes().left() : p.axes().right(), p.impact());
	}

	private record Sample(Vec3 eye, Vec3 left, Vec3 up, Vec3 forward, float fov, int width, int height, Vec3 prediction) {
		private HandheldAim.ScreenPoint project(Vec3 point) {
			var d = point.subtract(eye);
			return HandheldAim.project(-d.dot(left), -d.dot(up), d.dot(forward), width, height, fov);
		}

		void check(int slot, String view, boolean ads) {
			var predicted = project(prediction);
			var confirmed = project(lastShot.impact());
			double error = Math.hypot(predicted.x() - confirmed.x(), predicted.y() - confirmed.y());
			G2xmc.LOGGER.info("FIELD projection slot={} view={} zeroSpread={} error={}", slot, view, ads, error);
			if (lastShot.slot() != slot || confirmed.outside() || ads && error > 2)
				throw new AssertionError("shot outside expected projection " + view + " " + error);
		}
	}
}
