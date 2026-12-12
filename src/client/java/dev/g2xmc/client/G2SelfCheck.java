package dev.g2xmc.client;

import dev.g2xmc.G2xmc;
import dev.g2xmc.registry.G2Components;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Mob;

/**
 * Dev-only in-game self check: logs client state and writes vanilla screenshots
 * so rendering can be inspected without manual input.
 *
 * <p>Enabled with {@code G2XMC_SELFCHECK=1}.
 */
public final class G2SelfCheck {
	private static int ticks;

	private G2SelfCheck() {
	}

	public static void tick() {
		if (!"1".equals(System.getenv("G2XMC_SELFCHECK"))) {
			return;
		}
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.level == null) {
			return;
		}
		ticks++;
		if (ticks != 80 && ticks != 420) {
			return;
		}
		var held = minecraft.player.getMainHandItem();
		int nearbyMobs = minecraft.level.getEntitiesOfClass(Mob.class,
				minecraft.player.getBoundingBox().inflate(32.0)).size();
		G2xmc.LOGGER.info("[selfcheck] tick={} held={} mag={} char={} dash_unlocked={} mobs<32={}"
				+ " combat={} stamina={}/{} shield={}",
				ticks,
				BuiltInRegistries.ITEM.getKey(held.getItem()),
				held.getOrDefault(G2Components.MAGAZINE, -1),
				ClientProfile.active(),
				ClientProfile.isUnlocked("wind_dash"),
				nearbyMobs,
				ClientCombat.isActive(),
				ClientCombat.stamina(),
				ClientCombat.staminaMax(),
				ClientCombat.shield());
		Screenshot.grab(minecraft, false);
	}
}
