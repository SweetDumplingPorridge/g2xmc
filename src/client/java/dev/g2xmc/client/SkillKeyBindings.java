package dev.g2xmc.client;

import dev.g2xmc.combat.CombatBindings.Action;
import net.minecraft.network.chat.Component;

/** Show the user's actual binding for the active skill and ultimate. */
public final class SkillKeyBindings {
	private SkillKeyBindings() {}

	public static String label(int slot) {
		return switch (slot) {
			case 0 -> Component.keybind(Action.SKILL.id).getString();
			case 1 -> Component.keybind(Action.ULTIMATE.id).getString();
			default -> "—";
		};
	}
}
