package dev.g2xmc.client.hud;

import dev.g2xmc.client.ClientCombat;
import dev.g2xmc.combat.CombatHandPolicy;
import dev.g2xmc.hud.FieldHudLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;

/** Single source of truth for when combat-mode HUD takeover is active. */
public final class CombatHudState {
	private CombatHudState() {
	}

	public static boolean combatMode(Minecraft minecraft) {
		if (minecraft == null || minecraft.player == null || minecraft.level == null) {
			return false;
		}
		return FieldHudLayout.combatApplies(ClientCombat.isActive(),
				CombatHandPolicy.isManagedPlayer(minecraft.player),
				!minecraft.player.isDeadOrDying(), minecraft.player.isSpectator(),
				minecraft.gui.screen() instanceof DeathScreen);
	}

	public static boolean visible(Minecraft minecraft, int width, int height) {
		if (minecraft == null || minecraft.player == null || minecraft.level == null) {
			return false;
		}
		return FieldHudLayout.combatVisible(ClientCombat.isActive(),
				CombatHandPolicy.isManagedPlayer(minecraft.player),
				!minecraft.player.isDeadOrDying(), minecraft.player.isSpectator(),
				minecraft.gui.screen() instanceof DeathScreen,
				minecraft.gui.hud.isHidden(), width, height);
	}
}
