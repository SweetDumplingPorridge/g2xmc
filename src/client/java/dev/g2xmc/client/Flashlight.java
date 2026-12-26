package dev.g2xmc.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.lighting.LayerLightEventListener;
import net.minecraft.world.phys.Vec3;

/** Virtual emitters in the local block-light engine. No level or chunk block edits. */
public final class Flashlight {
	private static final double RANGE = 16;
	private static boolean enabled;
	private static volatile Lights lights;

	private record Lights(LayerLightEventListener engine, BlockPos spot, BlockPos near) {
		void update() {
			engine.checkBlock(spot);
			if (near != null) engine.checkBlock(near);
		}
	}

	private Flashlight() {}

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(Flashlight::tick);
	}

	public static void toggle(Player player) {
		if (enabled) clear();
		else enabled = player != null && player.isAlive() && !player.isSpectator();
	}

	public static boolean isEnabled() { return enabled; }

	public static void clear() {
		enabled = false;
		replace(null);
	}

	private static void replace(Lights next) {
		Lights old = lights;
		if (java.util.Objects.equals(old, next)) return;
		// Retire the old emission before asking vanilla to propagate decreases.
		lights = next;
		if (old != null) old.update();
		if (next != null) next.update();
	}

	public static int emission(Object engine, long pos) {
		Lights active = lights;
		if (active == null || engine != active.engine) return 0;
		if (pos == active.spot.asLong()) return 15;
		return active.near != null && pos == active.near.asLong() ? 9 : 0;
	}

	private static void tick(Minecraft client) {
		if (!enabled) return;
		var level = client.level;
		var player = client.player;
		if (level == null || player == null || !player.isAlive() || player.isSpectator() || !ClientCombat.isActive()) {
			clear();
			return;
		}
		var engine = level.getLightEngine().getLayerListener(LightLayer.BLOCK);
		Vec3 eye = player.getEyePosition();
		Vec3 dir = player.getLookAngle();
		var hit = level.clip(new ClipContext(eye, eye.add(dir.scale(RANGE)),
				ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
		// Keep the source on the viewer's side of even a very thin obstacle.
		double distance = Math.max(0, eye.distanceTo(hit.getLocation()) - .05);
		BlockPos spot = BlockPos.containing(eye.add(dir.scale(distance)));
		if (!level.isInWorldBounds(spot) || !level.hasChunkAt(spot) || level.getBlockState(spot).isSolidRender()) {
			replace(null);
			return;
		}
		BlockPos near = distance > 8 ? BlockPos.containing(eye.add(dir.scale(3))) : null;
		if (near != null && level.getBlockState(near).isSolidRender()) near = null;
		if (lights != null && lights.engine == engine && lights.spot.equals(spot)
				&& java.util.Objects.equals(lights.near, near)) {
			// An incoming authoritative light section can replace client light.
			if (engine.getLightValue(spot) < 15) engine.checkBlock(spot);
			if (near != null && engine.getLightValue(near) < 9) engine.checkBlock(near);
			return;
		}
		replace(new Lights(engine, spot, near));
	}
}
