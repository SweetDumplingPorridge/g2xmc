package dev.g2xmc;

import dev.g2xmc.combat.BossBars;
import dev.g2xmc.command.G2Commands;
import dev.g2xmc.event.G2Events;
import dev.g2xmc.net.SkillCastPayload;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.entity.G2Entities;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.world.PatrolSpawner;
import dev.g2xmc.skill.SkillExecutor;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common entrypoint of the G2 x Minecraft slice.
 *
 * <p>The slice deliberately keeps every subsystem behind a small interface so the
 * full design (see {@code docs/}) can grow in place: registry, profile, skills,
 * progression, combat, noise.
 */
public final class G2xmc implements ModInitializer {
	public static final String MOD_ID = "g2xmc";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		// Fail fast with a clear message if a definition table is missing/broken,
		// before any registry or item touches it.
		dev.g2xmc.data.GameplayData.init();
		G2Components.init();
		G2Items.init();
		G2Blocks.init();
		G2Entities.init();
		BossBars.init();
		ServerState.init();
		Profiles.init();
		G2Events.init();
		G2Commands.init();

		PayloadTypeRegistry.serverboundPlay().register(SkillCastPayload.TYPE, SkillCastPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(dev.g2xmc.net.SkillCooldownPayload.TYPE, dev.g2xmc.net.SkillCooldownPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(dev.g2xmc.net.ProfileSyncPayload.TYPE, dev.g2xmc.net.ProfileSyncPayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(SkillCastPayload.TYPE, (payload, context) ->
				context.server().execute(() -> {
					var player = context.player();
					var def = dev.g2xmc.character.Characters.of(dev.g2xmc.player.Profiles.get(player).active);
					int slot = payload.slot();
					if (slot >= 0 && slot < def.skills().size()) {
						SkillExecutor.cast(player, def.skills().get(slot));
					}
				}));

		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
			PatrolSpawner.onServerTick(server);
			if (server.getTickCount() % 10 == 0) {
				BossBars.tick();
			}
		});

		LOGGER.info("[{}] minimal slice initialised", MOD_ID);
	}
}
