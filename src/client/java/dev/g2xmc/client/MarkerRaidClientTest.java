package dev.g2xmc.client;

import dev.g2xmc.G2xmc;
import dev.g2xmc.block.CommissionBoard;
import dev.g2xmc.combat.WeaponSlots;
import dev.g2xmc.entity.G2Entities;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.entity.Necromorphs;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.Progression;
import dev.g2xmc.workstation.WorkstationMenu;
import dev.g2xmc.world.camp.StarterCamp;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.JigsawReplacementProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

/** Controlled replay of the same southern firing lane in all three camera modes.
 * Set -Dg2xmc.recordRaid=true on runMarkerClient to capture the frame series. */
final class MarkerRaidClientTest {
	private final ClientGameTestContext c;
	private final TestServerContext server;
	private final BlockPos origin;
	private final int ticket;
	private String view;

	static void run(ClientGameTestContext c) {
		try (var world = c.worldBuilder().adjustSettings(settings -> {
			settings.setGameMode(WorldCreationUiState.SelectedGameMode.SURVIVAL);
			settings.setAllowCommands(false);
			settings.setSeed("24122026");
		}).create()) {
			c.waitFor(m -> m.player != null && m.gui.screen() == null, 600);
			c.waitTicks(45);
			var raid = new MarkerRaidClientTest(c, world.getServer());
			SoundEventListener cues = (sound, event, range) -> {
				if (sound.getIdentifier().equals(SoundEvents.RAVAGER_ATTACK.location())
						|| sound.getIdentifier().equals(SoundEvents.IRON_GOLEM_ATTACK.location())) {
					G2xmc.LOGGER.info("Marker brace {} pitch {}", sound.getIdentifier(), sound.getPitch());
				}
			};
			c.runOnClient(m -> m.getSoundManager().addListener(cues));
			try {
				for (String mode : List.of("first", "right", "left")) raid.assault(mode);
			} finally {
				c.runOnClient(m -> m.getSoundManager().removeListener(cues));
			}
		}
	}

	private MarkerRaidClientTest(ClientGameTestContext c, TestServerContext server) {
		this.c = c;
		this.server = server;
		BlockPos terminal = server.computeOnServer(game -> {
			if (!StarterCamp.ensure(game.overworld())) throw new AssertionError("no camp");
			Progression.setLevel(Profiles.get(game.getPlayerList().getPlayers().getFirst()), 30, true);
			return StarterCamp.placedTerminal(game.overworld());
		});
		SurvivalClientGameTest.induction(c, server);
		SurvivalClientGameTest.useBlock(c, terminal.offset(-1,0,1), Direction.UP);
		c.waitFor(m -> m.player.containerMenu instanceof WorkstationMenu menu && menu.dailyLimit() == 3
				&& menu.getSlot(6).hasItem(), 80);
		int index = c.computeOnClient(m -> {
			for (int i = 0; i < 6; i++) {
				if (m.player.containerMenu.getSlot(CommissionBoard.row(i)).getItem()
						.getHoverName().getString().contains("精英阻击")) return i;
			}
			throw new AssertionError("no elite contract");
		});
		ticket = CommissionBoard.row(index);
		SurvivalClientGameTest.click(c, 602, 126 + index * 44);
		SurvivalClientGameTest.click(c, 280, 389);
		c.waitFor(m -> m.player.containerMenu instanceof WorkstationMenu menu && menu.taskProgress(ticket) == 0, 80);
		c.takeScreenshot("accepted-hunt");
		SurvivalClientGameTest.closeStation(c);
		origin = new BlockPos(terminal.getX()+2, -60, terminal.getZ()+39);
		c.getInput().resizeWindow(960, 540);
		c.runOnClient(m -> { m.options.guiScale().set(2); m.resizeGui(); });
	}

	private List<Mob> actors(ServerLevel level) {
		return level.getEntitiesOfClass(Mob.class, AABB.ofSize(Vec3.atCenterOf(origin), 46, 20, 46),
				m -> m instanceof NecromorphMob);
	}

	private void frame() {
		c.waitTicks(2);
		c.takeScreenshot("raid-" + view);
	}

	private void until(String step, BooleanSupplier ready, int frames) {
		for (int i=0; i<frames; i++) {
			if (ready.getAsBoolean()) return;
			frame();
		}
		throw new AssertionError(view + " " + step + " " + c.computeOnClient(m -> m.player.position()
				+ " at " + m.player.getYRot() + " " + m.player.getXRot() + " ammo " + ClientCombat.magazines(0)));
	}

	private void move(int key, String step, BooleanSupplier ready) {
		c.getInput().holdKey(key);
		try {
			until(step, ready, 85);
		} finally {
			c.getInput().releaseKey(key);
		}
	}

	private void aim(Vec3 point) {
		Vec3 d = c.computeOnClient(m -> point.subtract(m.player.getEyePosition()));
		c.getInput().lookAt((float)Math.toDegrees(Math.atan2(-d.x, d.z)),
				(float)Math.toDegrees(Math.atan2(-d.y, d.horizontalDistance())));
	}

	private void shoot(String step, BooleanSupplier done) {
		c.getInput().holdMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		try {
			until(step, done, 40);
		} finally {
			c.getInput().releaseMouse(GLFW.GLFW_MOUSE_BUTTON_LEFT);
		}
	}

	private void assault(String mode) {
		view = mode;
		var input = c.getInput();
		var crate = origin.offset(-5, 0, 2);
		var cage = origin.offset(-4, 0, -2);
		int before = server.computeOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			var level = game.overworld();
			var kit = WeaponSlots.loadout(p);
			var gun = kit.armory().guns().stream().filter(g -> g.model().equals("smg")).findFirst().orElseThrow();
			kit.equip(0, gun);
			kit.get(0).setMagazine(35);
			dev.g2xmc.combat.WeaponReserve.set(kit.get(0), 105);
			// The only position reset is at the camp gate before each take.
			p.teleportTo(level, origin.getX()-1.5, -60, origin.getZ()-34.5, Set.of(), 0, 0, true);
			actors(level).forEach(Mob::discard);
			level.setBlockAndUpdate(origin.above(), Blocks.AIR.defaultBlockState());
			level.setBlockAndUpdate(crate, Blocks.AIR.defaultBlockState());
			var base = origin.offset(-7, -4, -7);
			var template = game.getStructureManager().get(G2xmc.id("marker/marker")).orElseThrow();
			var settings = new StructurePlaceSettings().addProcessor(JigsawReplacementProcessor.INSTANCE);
			if (!template.placeInWorld(level, base, base, settings, level.getRandom(), 2)) throw new AssertionError("marker");
			dev.g2xmc.net.CombatSyncPayload.send(p);
			return CommissionBoard.displayProgress(p, ticket);
		});
		c.waitTicks(12);
		input.pressKey(GLFW.GLFW_KEY_X);
		c.waitFor(m -> ClientCombat.isActive(), 80);
		input.pressKey(GLFW.GLFW_KEY_1);
		c.waitFor(m -> ClientCombat.activeSlot() == 0 && ClientCombat.magazines(0) > 0, 60);
		if (!mode.equals("first")) {
			input.pressKey(GLFW.GLFW_KEY_Z);
			c.waitFor(m -> !m.options.getCameraType().isFirstPerson(), 30);
			if (mode.equals("left")) input.pressKey(GLFW.GLFW_KEY_TAB);
			c.waitFor(m -> ShoulderCamera.left() == mode.equals("left"), 30);
		}
		input.lookAt(0, -5);
		move(GLFW.GLFW_KEY_W, "approach", () -> c.computeOnClient(m -> m.player.getZ() > origin.getZ()-21));
		until("guard wave", () -> server.computeOnServer(g -> actors(g.overworld()).stream()
				.filter(Necromorphs::isElite).count() == 2), 20);
		// Fix starting distance and orientation. Leave the charging AI and
		// damage live, park the other guard away from the narrow approach.
		int guard = server.computeOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			var group = actors(game.overworld());
			var heavy = group.stream().filter(m -> m.getType() == G2Entities.NECROMORPH_BRUTE).findFirst().orElseThrow();
			for (var mob : group) if (mob != heavy) mob.setNoAi(true);
			heavy.snapTo(origin.getX()-1.5, -60, origin.getZ()-10, 180, 0);
			heavy.setYHeadRot(180);
			heavy.setYBodyRot(180);
			heavy.setTarget(p);
			return heavy.getId();
		});
		input.lookAt(0, 4);
		frame();
		until("charging", () -> server.computeOnServer(game -> game.overworld().getEntity(guard)
				instanceof NecromorphMob.Striker s && s.strikeStart() >= 0), 65);
		for (int i=0; i<5; i++) frame();
		input.holdMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		shoot("guard", () -> {
			var center = server.computeOnServer(g -> {
				var body = g.overworld().getEntity(guard);
				return body == null || !body.isAlive() ? null : body.getBoundingBox().getCenter();
			});
			if (center == null) return true;
			aim(center);
			return false;
		});
		input.releaseMouse(GLFW.GLFW_MOUSE_BUTTON_RIGHT);
		server.runOnServer(game -> {
			var p = game.getPlayerList().getPlayers().getFirst();
			int progress = CommissionBoard.displayProgress(p, ticket);
			if (before < 100 && progress <= before) throw new AssertionError("elite commission did not advance");
			G2xmc.LOGGER.info("Marker raid {} elite progress {} -> {}", mode, before, progress);
			actors(game.overworld()).forEach(Mob::discard);
		});
		input.lookAt(0, 0);
		input.pressKey(GLFW.GLFW_KEY_R);
		move(GLFW.GLFW_KEY_W, "cover", () -> c.computeOnClient(m -> m.player.getZ() >= origin.getZ()-7));
		input.holdKey(GLFW.GLFW_KEY_LEFT_CONTROL);
		input.holdKey(GLFW.GLFW_KEY_W);
		input.holdKeyFor(GLFW.GLFW_KEY_SPACE, 3);
		until("vault", () -> c.computeOnClient(m -> m.player.getY() > -59.05), 14);
		input.releaseKey(GLFW.GLFW_KEY_W);
		input.releaseKey(GLFW.GLFW_KEY_LEFT_CONTROL);
		for (int i=0; i<4; i++) frame();
		// Centre the player on the one-block lane. Sampling only on screenshot
		// frames can overshoot into the buttress on slower clients.
		input.lookAt(0, 0);
		input.holdKey(GLFW.GLFW_KEY_D);
		c.waitFor(m -> m.player.getX() < origin.getX()-3.1, 42);
		input.releaseKey(GLFW.GLFW_KEY_D);
		c.waitTicks(6);
		// Step off the cover before crouching; vanilla sneak protects ledges.
		input.holdKey(GLFW.GLFW_KEY_LEFT_CONTROL);
		for (int tick = 0; tick < 24; tick++) {
			double dx = c.computeOnClient(m -> m.player.getX()) - (origin.getX()-3.5);
			if (Math.abs(dx) < .095) break;
			input.holdKeyFor(dx > 0 ? GLFW.GLFW_KEY_D : GLFW.GLFW_KEY_A, 1);
		}
		input.releaseKey(GLFW.GLFW_KEY_LEFT_CONTROL);
		aim(Vec3.atCenterOf(cage));
		shoot("cage", () -> {
			aim(Vec3.atCenterOf(cage));
			return c.computeOnClient(m -> m.level.getBlockState(cage).isAir());
		});
		move(GLFW.GLFW_KEY_W, "loot", () -> {
			// Correct lateral drift from the final shot / camera spring as we walk.
			double dx = c.computeOnClient(m -> m.player.getX()) - (origin.getX()-3.5);
			input.lookAt((float) Math.toDegrees(Math.atan2(dx, 1.25)), 6);
			return c.computeOnClient(m -> m.player.position().distanceToSqr(Vec3.atCenterOf(crate)) < 6);
		});
		c.waitTicks(3);
		aim(Vec3.atCenterOf(crate));
		c.waitTicks(5);
		input.pressKey(GLFW.GLFW_KEY_E);
		until("open", () -> c.computeOnClient(m -> m.player.containerMenu instanceof ChestMenu), 18);
		for (int i=0; i<5; i++) frame();
		input.pressKey(GLFW.GLFW_KEY_ESCAPE);
		c.waitForScreen(null);
		input.lookAt(0, -8);
		move(GLFW.GLFW_KEY_S, "retreat", () -> c.computeOnClient(m -> m.player.getZ() < origin.getZ()-11));
		frame();
		if (mode.equals("left")) input.pressKey(GLFW.GLFW_KEY_TAB);
		if (!mode.equals("first")) input.pressKey(GLFW.GLFW_KEY_Z);
		input.pressKey(GLFW.GLFW_KEY_X);
		c.waitFor(m -> !ClientCombat.isActive(), 70);
	}
}
