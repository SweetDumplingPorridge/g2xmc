package dev.g2xmc.client;

import dev.g2xmc.G2xmc;
import dev.g2xmc.block.CommissionBoard;
import dev.g2xmc.block.MarkerBlockEntity;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponSlots;
import dev.g2xmc.entity.G2Entities;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.registry.G2Blocks;
import net.fabricmc.fabric.api.client.gametest.v1.world.TestWorldSave;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import dev.g2xmc.entity.Variant;
import dev.g2xmc.world.NecromorphSpawner;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.WorldClocks;
import org.lwjgl.glfw.GLFW;

/** Isolated Fabric test. Timings sample client render work, not monitor FPS. */
final class MarkerClientTest {
	private static final BlockPos ORIGIN = new BlockPos(24, -60, 24);

	static void run(ClientGameTestContext c) {
		InfectedGeometryTest.check();
		if (Boolean.getBoolean("g2xmc.recordRaid")) {
			MarkerRaidClientTest.run(c);
			return;
		}
		TestWorldSave save;
		int ticks;
		try (var world = c.worldBuilder().adjustSettings(settings -> {
			settings.setGameMode(WorldCreationUiState.SelectedGameMode.CREATIVE);
			settings.setSeed("24122026");
		}).create()) {
			c.waitFor(m -> m.player != null && m.gui.screen() == null, 600);
			c.getInput().resizeWindow(1280, 720);
			c.getInput().pressKey(GLFW.GLFW_KEY_F1);
			c.waitTicks(30);
			var server = world.getServer();
			crowd(c, server);
			int angle = site(c, server);
			encounter(c, server, Rotation.values()[angle]);
			ticks = server.computeOnServer(game -> {
				var level = game.overworld();
				var core = (MarkerBlockEntity) level.getBlockEntity(ORIGIN.above());
				core.setActivated(false);
				if (core.remainingTicks() >= MarkerBlockEntity.SUMMON_INTERVAL_SECONDS * 20 || core.getBlockState().getLightEmission() != 0)
					throw new AssertionError("eye did not go dark or clock never ran");
				return core.remainingTicks();
			});
			c.waitTicks(24);
			c.takeScreenshot("inactive");
			save = world.getWorldSave();
		}
		try (var reopened = save.open()) {
			c.waitFor(m -> m.player != null && m.gui.screen() == null, 600);
			reopened.getServer().runOnServer(game -> {
				var core = (MarkerBlockEntity) game.overworld().getBlockEntity(ORIGIN.above());
				if (core == null || core.isActivated() || core.remainingTicks() != ticks)
					throw new AssertionError("reload reset the disabled eye or fraction of a second");
				core.setActivated(true);
				if (core.getBlockState().getLightEmission() != 14) throw new AssertionError("light not restored");
			});
			c.waitTicks(26);
			reopened.getServer().runOnServer(game -> {
				if (nearby(game.overworld()).stream().anyMatch(m -> m.entityTags().contains("g2_elite")))
					throw new AssertionError("guard pair respawned on reload");
			});
		}
	}

	private static void time(ServerLevel level, int ticks) {
		level.getServer().clockManager().setTotalTicks(level.registryAccess().get(WorldClocks.OVERWORLD).orElseThrow(), ticks);
	}

	private static void view(ServerLevel level, double dx, double dy, double dz, float yaw, float pitch) {
		var p = level.getServer().getPlayerList().getPlayers().getFirst();
		p.teleportTo(level, ORIGIN.getX() + .5 + dx, ORIGIN.getY() + dy, ORIGIN.getZ() + .5 + dz,
				Set.of(), yaw, pitch, true);
	}

	private static int site(ClientGameTestContext c, TestServerContext server) {
		int rotation = server.computeOnServer(game -> {
			var level = game.overworld();
			var p = level.getServer().getPlayerList().getPlayers().getFirst();
			p.getAbilities().flying = true;
			p.onUpdateAbilities();
			view(level, 0, 4, -40, 0, 0);
			time(level, 3500);
			if (!dev.g2xmc.world.MarkerStructures.build(level, ORIGIN)) throw new AssertionError("assembly");
			if (!(level.getBlockEntity(ORIGIN.above()) instanceof dev.g2xmc.block.MarkerBlockEntity))
				throw new AssertionError("eye not at " + ORIGIN.above());
			for (int i = 0; i < 4; i++) {
				var offset = new BlockPos(-5, 0, 2).rotate(net.minecraft.world.level.block.Rotation.values()[i]);
				if (level.getBlockState(ORIGIN.offset(offset)).is(net.minecraft.world.level.block.Blocks.CHEST)) return i;
			}
			throw new AssertionError("missing chest");
		});
		for (int distance : new int[]{40, 20, 8}) {
			var d = new BlockPos(0, 0, -distance).rotate(net.minecraft.world.level.block.Rotation.values()[rotation]);
			server.runOnServer(game -> view(game.overworld(), d.getX(), distance == 40 ? 3 : 0, d.getZ(),
					rotation * 90, distance == 40 ? -4 : distance == 20 ? -14 : -5));
			c.waitTicks(45);
			c.takeScreenshot("marker-day-" + distance);
		}
		for (int hour : new int[]{12000, 17800}) {
			server.runOnServer(game -> {
				time(game.overworld(), hour);
				if (hour == 12000) {
					view(game.overworld(), 19, 1, -2, 84, -10);
				} else {
					var d = new BlockPos(-6, 0, -16).rotate(Rotation.values()[rotation]);
					view(game.overworld(), d.getX(), 1, d.getZ(), rotation * 90 - 20, -12);
				}
			});
			c.waitTicks(36);
			c.takeScreenshot(hour == 12000 ? "marker-sunset" : "marker-night");
		}
		return rotation;
	}

	private static List<Mob> nearby(ServerLevel level) {
		return level.getEntitiesOfClass(Mob.class, AABB.ofSize(Vec3.atCenterOf(ORIGIN), 44, 20, 44),
				m -> m instanceof NecromorphMob);
	}

	private static BlockPos at(Rotation r, int x, int z) {
		return ORIGIN.offset(new BlockPos(x, 0, z).rotate(r));
	}

	private static void encounter(ClientGameTestContext c, TestServerContext server, Rotation r) {
		var input = c.getInput();
		float yaw = r.ordinal() * 90f;
		BlockPos start = at(r, -2, -7);
		BlockPos cage = at(r, -4, -2);
		BlockPos crate = at(r, -5, 2);
		server.runOnServer(game -> {
			var level = game.overworld();
			var p = game.getPlayerList().getPlayers().getFirst();
			time(level, 3000);
			var crowd = nearby(level);
			if (crowd.stream().filter(m -> m.entityTags().contains("g2_elite")).count() != 2)
				throw new AssertionError("expected one guard pair " + crowd);
			// The combat AI has its own tests. Isolate input and obstacle visibility.
			crowd.forEach(Mob::discard);
			p.setGameMode(GameType.SURVIVAL);
			p.teleportTo(level, start.getX()+.5, start.getY(), start.getZ()+.5, Set.of(), yaw, 0, true);
			var kit = WeaponSlots.loadout(p);
			kit.equip(0, GunState.create("smg"));
			kit.get(0).setMagazine(30);
			dev.g2xmc.player.Progression.setLevel(dev.g2xmc.player.Profiles.get(p), 30, true);
			CommissionBoard.onOpen(p);
			boolean taken = false;
			for (int i = 0; i < CommissionBoard.size(p)-1; i++) {
				int row = CommissionBoard.row(i);
				String text = CommissionBoard.label(p, row).getString();
				if (text.contains("中大型尸变体") && CommissionBoard.select(p, row)) {
					taken = true;
					G2xmc.LOGGER.info("Marker route accepted {}", text);
					break;
				}
			}
			if (!taken) throw new AssertionError("no hunt");
			dev.g2xmc.net.CombatSyncPayload.send(p);
		});
		input.pressKey(GLFW.GLFW_KEY_F1);
		c.waitTicks(12);
		input.pressKey(GLFW.GLFW_KEY_X);
		c.waitFor(m -> ClientCombat.isActive(), 80);
		input.pressKey(GLFW.GLFW_KEY_1);
		c.waitFor(m -> ClientCombat.activeSlot() == 0 && ClientCombat.magazines(0) > 0, 60);
		input.lookAt(yaw, 0);
		c.waitTicks(8);
		c.takeScreenshot("approach");
		input.holdKey(GLFW.GLFW_KEY_LEFT_CONTROL);
		input.holdKey(GLFW.GLFW_KEY_W);
		input.holdKeyFor(GLFW.GLFW_KEY_SPACE, 3);
		c.waitFor(m -> m.player.getY() > ORIGIN.getY() + .95, 28);
		input.releaseKey(GLFW.GLFW_KEY_W);
		input.releaseKey(GLFW.GLFW_KEY_LEFT_CONTROL);
		c.waitTicks(8);
		c.takeScreenshot("over-cover");
		var firing = at(r, -4, -5);
		server.runOnServer(game -> game.getPlayerList().getPlayers().getFirst().teleportTo(game.overworld(),
				firing.getX()+.5, firing.getY(), firing.getZ()+.5, Set.of(), yaw, 21, true));
		c.waitTicks(8);
		input.lookAt(yaw, 21);
		for (String side : List.of("first", "right", "left")) {
			if (side.equals("right")) input.pressKey(GLFW.GLFW_KEY_Z);
			if (side.equals("left")) input.pressKey(GLFW.GLFW_KEY_TAB);
			c.waitTicks(11);
			c.takeScreenshot("lane-" + side);
		}
		input.pressKey(GLFW.GLFW_KEY_TAB);
		input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		try {
			c.waitFor(m -> m.level.getBlockState(cage).isAir(), 75);
		} finally {
			input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		}
		c.takeScreenshot("breach");
		input.pressKey(GLFW.GLFW_KEY_Z);
		input.lookAt(yaw, 0);
		input.holdKey(GLFW.GLFW_KEY_W);
		try {
			c.waitFor(m -> m.player.position().distanceToSqr(Vec3.atCenterOf(crate)) < 6, 60);
		} finally {
			input.releaseKey(GLFW.GLFW_KEY_W);
		}
		c.waitTicks(4);
		Vec3 target = c.computeOnClient(m -> Vec3.atCenterOf(crate).subtract(m.player.getEyePosition()));
		input.lookAt((float)Math.toDegrees(Math.atan2(-target.x, target.z)),
				(float)Math.toDegrees(Math.atan2(-target.y, target.horizontalDistance())));
		c.waitTicks(5);
		input.pressKey(GLFW.GLFW_KEY_E);
		c.waitFor(m -> m.player.containerMenu instanceof net.minecraft.world.inventory.ChestMenu, 60);
		c.waitTicks(5);
		c.takeScreenshot("supply");
		input.pressKey(GLFW.GLFW_KEY_ESCAPE);
		c.waitForScreen(null);
		input.lookAt(yaw, 0);
		input.holdKey(GLFW.GLFW_KEY_S);
		try {
			c.waitFor(m -> m.player.position().distanceToSqr(Vec3.atCenterOf(ORIGIN)) > 87, 90);
		} finally {
			input.releaseKey(GLFW.GLFW_KEY_S);
		}
		c.takeScreenshot("retreat");
		input.pressKey(GLFW.GLFW_KEY_X);
		c.waitFor(m -> !ClientCombat.isActive(), 60);
		input.pressKey(GLFW.GLFW_KEY_F1);
		var eye = at(r, 0, -4);
		server.runOnServer(game -> game.getPlayerList().getPlayers().getFirst().teleportTo(game.overworld(),
				eye.getX()+.5, eye.getY(), eye.getZ()+.5, Set.of(), yaw, 0, true));
		c.waitTicks(12);
		c.takeScreenshot("active");
	}

	private static void crowd(ClientGameTestContext c, TestServerContext server) {
		int[] ids = server.computeOnServer(game -> {
			var level = game.overworld();
			time(level, 12200);
			view(level, 0, 0, -12, 0, 2);
			int[] actors = new int[24];
			var types = List.of(G2Entities.NECROMORPH, G2Entities.NECROMORPH_SKELETON, G2Entities.NECROMORPH_SPIDER,
					G2Entities.NECROMORPH_CREEPER, G2Entities.NECROMORPH_ENDERMAN, G2Entities.NECROMORPH_BRUTE);
			var roles = List.of(Variant.MELEE, Variant.RANGED, Variant.LEAPER, Variant.BOMBER, Variant.STALKER, Variant.BRUTE);
			for (int i = 0; i < actors.length; i++) {
				int row = i / 6, col = i % 6;
				var pos = ORIGIN.offset(col * 3 - 8 + row % 2, 0, row * 3);
				var mob = NecromorphSpawner.spawnBody(level, pos, types.get(col), roles.get(col), row == 2, false);
				if (mob == null) throw new AssertionError("cannot create " + i);
				mob.setBaby(false);
				mob.setNoAi(true);
				mob.setPersistenceRequired();
				mob.setSilent(true);
				mob.setInvulnerable(true);
				mob.snapTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, 180, 0);
				mob.setYHeadRot(180);
				mob.setYBodyRot(180);
				actors[i] = mob.getId();
			}
			return actors;
		});
		c.waitFor(m -> Arrays.stream(ids).allMatch(id -> m.level.getEntity(id) != null), 180);
		c.waitTicks(60);
		c.takeScreenshot("crowd");
		for (int trial = 0; trial < 3; trial++) {
			long[] ns = new long[100];
			for (int i = 0; i < ns.length; i++) {
				c.waitTicks(1);
				ns[i] = c.computeOnClient(m -> m.getFrameTimeNs());
			}
			Arrays.sort(ns);
			G2xmc.LOGGER.info("Marker crowd 24 trial {} ns median {} p95 {}", trial, ns[49], ns[94]);
		}
		SoundEventListener voices = (sound, event, range) -> {
			if (sound.getSource() == SoundSource.HOSTILE) {
				G2xmc.LOGGER.info("Marker voice {} pitch {}", sound.getIdentifier(), sound.getPitch());
			}
		};
		c.runOnClient(m -> m.getSoundManager().addListener(voices));
		for (int k = 0; k < 6; k++) {
			int i = k;
			server.runOnServer(game -> {
				var level = game.overworld();
				time(level, 3600);
				view(level, 0, i == 4 ? .42 : 0, -5, 0, i == 2 ? 13 : i == 4 ? 0 : 4);
				for (int j = 0; j < ids.length; j++) {
					var entity = level.getEntity(ids[j]);
					double x = j == i ? -1.35 : j == i + 12 ? 1.35 : j - 11;
					entity.snapTo(ORIGIN.getX()+.5+x, ORIGIN.getY(), ORIGIN.getZ()+.5+(j == i || j == i+12 ? 0 : -9), 180, 0);
					entity.setYHeadRot(180);
					((Mob) entity).setYBodyRot(180);
				}
				var elite = (Mob) level.getEntity(ids[i+12]);
				elite.setSilent(false);
				if (i == 3) elite.makeSound(SoundEvents.CREEPER_HURT);
				else elite.playAmbientSound();
				elite.setSilent(true);
			});
			c.waitTicks(18);
			c.takeScreenshot("body-" + i);
		}
		c.runOnClient(m -> m.getSoundManager().removeListener(voices));
		server.runOnServer(game -> {
			for (int id : ids) game.overworld().getEntity(id).discard();
		});
	}
}
