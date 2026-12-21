package dev.g2xmc.client;

import com.mojang.blaze3d.platform.InputConstants;

import dev.g2xmc.net.SkillCastPayload;
import dev.g2xmc.skill.SkillLayout;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/**
 * Existing R and V meanings are preserved for slots 0 and 1. Slot 2 gets one
 * rebindable default key (N), chosen to avoid vanilla and existing mod binds.
 */
public final class SkillKeyBindings {
	private static final String[] TRANSLATION = {
			"key.g2xmc.skill_one", "key.g2xmc.skill_two", "key.g2xmc.skill_three"
	};
	private static final int[] DEFAULTS = {
			GLFW.GLFW_KEY_R, GLFW.GLFW_KEY_V, GLFW.GLFW_KEY_N
	};
	private static final KeyMapping[] MAPPINGS = new KeyMapping[SkillLayout.BOUND_KEY_SLOTS];

	private SkillKeyBindings() {
	}

	public static void init() {
		for (int slot = 0; slot < MAPPINGS.length; slot++) {
			if (MAPPINGS[slot] != null) {
				continue;
			}
			MAPPINGS[slot] = KeyMappingHelper.registerKeyMapping(new KeyMapping(
					TRANSLATION[slot], InputConstants.Type.KEYSYM, DEFAULTS[slot],
					KeyMapping.Category.GAMEPLAY));
		}
	}

	public static void tick() {
		for (int slot = 0; slot < MAPPINGS.length; slot++) {
			KeyMapping mapping = MAPPINGS[slot];
			if (mapping == null) {
				continue;
			}
			while (mapping.consumeClick()) {
				ClientPlayNetworking.send(new SkillCastPayload(slot));
			}
		}
	}

	/** Current player-bound text for HUD; extra variable-length slots are not invented. */
	public static String label(int slot) {
		if (slot < 0 || slot >= TRANSLATION.length) {
			return "—";
		}
		return Component.keybind(TRANSLATION[slot]).getString();
	}
}
