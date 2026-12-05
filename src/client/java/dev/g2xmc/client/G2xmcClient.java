package dev.g2xmc.client;

import com.mojang.blaze3d.platform.InputConstants;

import dev.g2xmc.G2xmc;
import dev.g2xmc.net.SkillCastPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import dev.g2xmc.client.hud.G2Hud;
import dev.g2xmc.client.hud.SkillCooldownState;
import dev.g2xmc.net.SkillCooldownPayload;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.client.KeyMapping;
import dev.g2xmc.entity.G2Entities;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client entrypoint: two skill keys. Everything else (damage, cooldowns, exp)
 * is resolved on the server.
 */
public final class G2xmcClient implements ClientModInitializer {
	private static final Logger LOGGER = LoggerFactory.getLogger(G2xmc.MOD_ID + "/client");

	private static KeyMapping skillOne;
	private static KeyMapping skillTwo;

	@Override
	public void onInitializeClient() {
		skillOne = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.g2xmc.skill_one", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R,
				KeyMapping.Category.GAMEPLAY));
		skillTwo = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.g2xmc.skill_two", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V,
				KeyMapping.Category.GAMEPLAY));

		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, G2xmc.id("skill_hud"), new G2Hud());

		ClientPlayNetworking.registerGlobalReceiver(SkillCooldownPayload.TYPE, (payload, context) ->
				context.client().execute(() -> SkillCooldownState.start(payload.skillId(), payload.ticks())));

		ClientPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.ProfileSyncPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientProfile.apply(payload.active(), payload.unlockedSkills())));

		EntityRendererRegistry.register(G2Entities.NECROMORPH, NecromorphRenderer::new);
		EntityRendererRegistry.register(G2Entities.NECROMORPH_SKELETON, NecromorphSkeletonRenderer::new);
		EntityRendererRegistry.register(G2Entities.NECROMORPH_SPIDER, NecromorphSpiderRenderer::new);
		EntityRendererRegistry.register(G2Entities.NECROMORPH_CREEPER, NecromorphCreeperRenderer::new);
		EntityRendererRegistry.register(G2Entities.NECROMORPH_ENDERMAN, NecromorphEndermanRenderer::new);

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			G2ModelExporter.tick();
			G2SelfCheck.tick();
			if (client.player == null) {
				return;
			}
			while (skillOne.consumeClick()) {
				ClientPlayNetworking.send(new SkillCastPayload(0));
			}
			while (skillTwo.consumeClick()) {
				ClientPlayNetworking.send(new SkillCastPayload(1));
			}
		});

		// Cooldowns advance with the client level, not with the wall clock: a
		// paused game stops ticking the level, and the server stops counting too.
		// `ClientTickEvents.END_CLIENT_TICK` would fire during the pause menu.
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.tickRateManager().runsNormally()) {
				SkillCooldownState.tick();
			}
		});

		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) ->
				client.execute(SkillCooldownState::clear));

		LOGGER.info("[{}] client initialised (R = skill 1, V = skill 2)", G2xmc.MOD_ID);
	}
}
