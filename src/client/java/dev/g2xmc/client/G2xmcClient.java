package dev.g2xmc.client;

import dev.g2xmc.client.screen.CampScreen;
import dev.g2xmc.world.camp.CampMenu;
import com.mojang.blaze3d.platform.InputConstants;

import dev.g2xmc.G2xmc;
import dev.g2xmc.client.screen.FieldGuideScreen;
import net.minecraft.network.chat.Component;
import dev.g2xmc.attachment.AttachmentAccess;
import dev.g2xmc.equipment.EquipmentAffix;
import dev.g2xmc.equipment.EquipmentQuality;
import dev.g2xmc.client.screen.AttachmentScreen;
import dev.g2xmc.client.screen.CombatBackpackInput;
import dev.g2xmc.client.screen.CombatBackpackScreen;
import dev.g2xmc.client.screen.DisassemblyScreen;
import dev.g2xmc.combat.CombatBackpackMenu;
import dev.g2xmc.player.DisassemblyMenu;
import net.minecraft.client.gui.screens.MenuScreens;
import dev.g2xmc.net.CombatActionPayload;
import dev.g2xmc.net.DodgePayload;
import dev.g2xmc.net.SkillCastPayload;
import dev.g2xmc.net.WeaponHudPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import dev.g2xmc.client.hud.G2Hud;
import dev.g2xmc.client.hud.NoiseHudOverlay;
import dev.g2xmc.client.hud.SkillCooldownState;
import dev.g2xmc.noise.NoiseHudView;
import dev.g2xmc.entity.G2Entities;
import dev.g2xmc.net.CombatSyncPayload;
import dev.g2xmc.net.SkillCooldownPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client entrypoint: skill keys, combat-mode keys and the HUD.
 *
 * <p>Every key only sends an intent; the server decides whether it is legal.
 */
public final class G2xmcClient implements ClientModInitializer {
	private static final Logger LOGGER = LoggerFactory.getLogger(G2xmc.MOD_ID + "/client");

	private static KeyMapping skillOne;
	private static KeyMapping skillTwo;
	private static KeyMapping combatToggle;
	private static KeyMapping combatFire;
	private static KeyMapping combatReload;
	private static KeyMapping combatRoll;
	private static KeyMapping combatAim;
	private static KeyMapping combatSwap;
	private static KeyMapping combatHolster;
	private static KeyMapping combatMelee;
	private static KeyMapping talentScreen;
	private static KeyMapping fieldGuide;
	private static boolean guideHintShown;

	@Override
	public void onInitializeClient() {
		MenuScreens.register(CombatBackpackMenu.TYPE, CombatBackpackScreen::new);
		MenuScreens.register(DisassemblyMenu.TYPE, DisassemblyScreen::new);
		MenuScreens.register(CampMenu.TYPE, CampScreen::new);
		MenuScreens.register(dev.g2xmc.equipment.GearMenu.TYPE, dev.g2xmc.client.screen.GearScreen::new);
		ClientVanillaArmorEntryNetwork.register();
		dev.g2xmc.workstation.WorkstationClient.init();
		CombatBackpackInput.init();
		skillOne = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.g2xmc.skill_one", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R,
				KeyMapping.Category.GAMEPLAY));
		skillTwo = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.g2xmc.skill_two", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V,
				KeyMapping.Category.GAMEPLAY));
		// Y toggles combat mode; B fires the active weapon slot, G reloads, Z aims,
		// C cycles the weapon slots, H is the quick melee and Left Alt rolls.
		// Chosen to avoid the vanilla defaults (WASD/space/attack/use/swap-offhand F).
		combatToggle = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.g2xmc.combat_toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y,
				KeyMapping.Category.GAMEPLAY));
		combatFire = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.g2xmc.combat_fire", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B,
				KeyMapping.Category.GAMEPLAY));
		combatReload = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.g2xmc.combat_reload", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G,
				KeyMapping.Category.GAMEPLAY));
		combatRoll = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.g2xmc.combat_roll", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT,
				KeyMapping.Category.GAMEPLAY));
		combatAim = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.g2xmc.combat_aim", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z,
				KeyMapping.Category.GAMEPLAY));
		combatSwap = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.g2xmc.combat_swap", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_C,
				KeyMapping.Category.GAMEPLAY));
		combatMelee = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.g2xmc.combat_melee", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H,
				KeyMapping.Category.GAMEPLAY));
		// X sheathes every weapon, which is the only way back to doors and levers in
		// combat mode (PLAN §8.1, DECISIONS D67). Chosen to avoid the taken keys
		// (F/G/Z/C/H/Y/Alt/T) and the vanilla bindings those overlap with.
		combatHolster = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.g2xmc.combat_holster", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X,
				KeyMapping.Category.GAMEPLAY));
		// T is the vanilla chat key; a real-client test opened ChatScreen instead of
		// the talent matrix. K is unbound by vanilla and by our other combat keys.
		talentScreen = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.g2xmc.talent_screen", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K,
				KeyMapping.Category.GAMEPLAY));

		fieldGuide = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				FieldGuideScreen.KEY, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_U,
				KeyMapping.Category.GAMEPLAY));

		KeyMapping attachments = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.g2xmc.attachments", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J,
				KeyMapping.Category.GAMEPLAY));
		ClientPlayNetworking.registerGlobalReceiver(AttachmentAccess.TYPE, (payload, context) ->
				AttachmentScreen.access(context.client(), context.player(), context.player().connection, payload.available()));
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> AttachmentScreen.reset());

		G2Hud combatHud = new G2Hud();
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, G2xmc.id("skill_hud"), combatHud);
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, G2xmc.id("noise_hud"),
				NoiseHudOverlay.create());
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
			EquipmentQuality.of(stack).ifPresent(quality ->
					lines.add(Component.translatable("tooltip.g2xmc.gear.quality",
							Component.translatable(quality.translationKey()))
							.withStyle(style -> style.withColor(quality.color()))));
			dev.g2xmc.equipment.EquipmentTooltip.append(stack, lines);
			if (!stack.has(dev.g2xmc.registry.G2Components.GEAR_ROLL)) {
				EquipmentAffix.of(stack).ifPresent(affix ->
						lines.add(Component.translatable("tooltip.g2xmc.gear.legacy_affix",
								affix.vitality())));
			}
			int globalId = dev.g2xmc.registry.G2Items.catalogueId(stack.getItem());
			if (dev.g2xmc.loot.S08FoodTooltip.isListed(globalId)) {
				int special003Level = dev.g2xmc.client.screen.ClientTalent.snapshot().levels().stream()
						.filter(entry -> dev.g2xmc.loot.S08FoodTooltip.S3_TALENT_ID.equals(entry.id()))
						.mapToInt(entry -> entry.level())
						.max()
						.orElse(0);
				dev.g2xmc.loot.S08FoodTooltip.lineFor(globalId, special003Level)
						.ifPresent(line -> lines.add(
								net.minecraft.network.chat.Component.literal(line)));
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.NoiseHudPayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					long now = context.client().level == null
							? 0L : context.client().level.getGameTime();
					NoiseHudView.apply(payload, now);
				}));

		ClientPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.CombatEatProgressPayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					if (context.client().gui.screen() instanceof CombatBackpackScreen screen) {
						screen.acceptProgress(payload);
					}
				}));

		ClientPlayNetworking.registerGlobalReceiver(SkillCooldownPayload.TYPE, (payload, context) ->
				context.client().execute(() -> SkillCooldownState.start(payload.skillId(), payload.ticks())));

		ClientPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.ProfileSyncPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientProfile.apply(payload.active(), payload.unlockedSkills())));

		ClientPlayNetworking.registerGlobalReceiver(CombatSyncPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientCombat.apply(payload.active(), payload.activeSlot(),
						payload.aiming(), payload.magazines(), payload.capacities(), payload.names(),
						payload.automatic())));

		ClientPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.CombatResourcesPayload.TYPE,
				(payload, context) -> context.client().execute(() -> ClientCombat.applyResources(
						payload.stamina(), payload.staminaMax(), payload.shield())));

		ClientPlayNetworking.registerGlobalReceiver(WeaponHudPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientCombat.applyWeaponHud(payload)));

		ClientPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.DangerZonePayload.TYPE, (payload, context) ->
				context.client().execute(() -> DangerZoneRenderer.apply(payload)));

		// Talent snapshot: update the model, and refresh the screen if it is open so
		// a spend is reflected without closing/reopening.
		ClientPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.TalentSyncPayload.TYPE, (payload, context) ->
				context.client().execute(() -> {
					dev.g2xmc.client.screen.ClientTalent.apply(payload);
					if (context.client().gui.screen() instanceof dev.g2xmc.client.screen.TalentScreen screen) {
						screen.apply(payload);
					}
				}));

		DangerZoneRenderer.init();
		// Combat mode owns the hotbar and the world: hide the hotbar, refuse hand
		// interactions, and refuse hand attacks (PLAN §8.1, DECISIONS D67).
		CombatClientInteraction.init();

		EntityRendererRegistry.register(G2Entities.NECROMORPH, NecromorphRenderer::new);
		EntityRendererRegistry.register(G2Entities.NECROMORPH_SKELETON, NecromorphSkeletonRenderer::new);
		EntityRendererRegistry.register(G2Entities.NECROMORPH_SPIDER, NecromorphSpiderRenderer::new);
		EntityRendererRegistry.register(G2Entities.NECROMORPH_CREEPER, NecromorphCreeperRenderer::new);
		EntityRendererRegistry.register(G2Entities.NECROMORPH_ENDERMAN, NecromorphEndermanRenderer::new);

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			G2ModelExporter.tick();
			G2SelfCheck.tick();
			AttachmentScreen.tickAccess(client);
			while (attachments.consumeClick()) {
				AttachmentScreen.open(client);
			}
			if (client.player == null) {
				return;
			}
			if (!guideHintShown && client.level != null) {
				guideHintShown = true;
				client.gui.hud.getChat().addClientSystemMessage(Component.translatable(
						"guide.g2xmc.hint", Component.keybind(FieldGuideScreen.KEY)));
			}
			while (fieldGuide.consumeClick()) {
				if (client.gui.screen() == null) {
					FieldGuideScreen.open(client);
				}
			}
			while (skillOne.consumeClick()) {
				ClientPlayNetworking.send(new SkillCastPayload(0));
			}
			while (skillTwo.consumeClick()) {
				ClientPlayNetworking.send(new SkillCastPayload(1));
			}
			while (combatToggle.consumeClick()) {
				ClientPlayNetworking.send(new CombatActionPayload(CombatActionPayload.TOGGLE, 0));
			}
			int weaponSlot = ClientCombat.firingSlot();
			// Held-fire weapons send one "fire" per client tick while the key is
			// down; the server's FireRateGate decides the actual cadence, so a
			// spamming client cannot fire faster than the definition allows.
			if (ClientCombat.isActive() && weaponSlot >= 0 && ClientCombat.isAutomatic(weaponSlot)
					&& combatFire.isDown()) {
				ClientPlayNetworking.send(new CombatActionPayload(CombatActionPayload.FIRE, weaponSlot));
			}
			while (combatFire.consumeClick()) {
				if (ClientCombat.isActive() && weaponSlot >= 0 && !ClientCombat.isAutomatic(weaponSlot)) {
					ClientPlayNetworking.send(new CombatActionPayload(CombatActionPayload.FIRE, weaponSlot));
				}
			}
			while (combatReload.consumeClick()) {
				if (ClientCombat.isActive() && weaponSlot >= 0) {
					ClientPlayNetworking.send(new CombatActionPayload(CombatActionPayload.RELOAD, weaponSlot));
				}
			}
			while (combatAim.consumeClick()) {
				if (ClientCombat.isActive()) {
					// The server owns the aim state; the client only asks to flip it.
					ClientPlayNetworking.send(new CombatActionPayload(CombatActionPayload.AIM,
							ClientCombat.isAiming() ? 0 : 1));
				}
			}
			while (combatSwap.consumeClick()) {
				if (ClientCombat.isActive()) {
					ClientPlayNetworking.send(new CombatActionPayload(CombatActionPayload.CYCLE, 0));
				}
			}
			while (combatHolster.consumeClick()) {
				if (ClientCombat.isActive()) {
					ClientPlayNetworking.send(new CombatActionPayload(CombatActionPayload.HOLSTER, 0));
				}
			}
			while (combatMelee.consumeClick()) {
				if (ClientCombat.isActive()) {
					ClientPlayNetworking.send(new CombatActionPayload(CombatActionPayload.MELEE, 0));
				}
			}
			while (combatRoll.consumeClick()) {
				// Sprint + roll key slides; the server decides whether it is legal.
				ClientPlayNetworking.send(new DodgePayload());
			}
			while (talentScreen.consumeClick()) {
				dev.g2xmc.client.screen.TalentScreen.open();
			}
		});

		// Cooldowns advance with the client level, not with the wall clock: a
		// paused game stops ticking the level, and the server stops counting too.
		// `ClientTickEvents.END_CLIENT_TICK` would fire during the pause menu.
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.tickRateManager().runsNormally()) {
				SkillCooldownState.tick();
				combatHud.tickWeaponSelection(Minecraft.getInstance());
				NoiseHudView.tick(level.getGameTime());
			}
		});

		// A level transition keeps the same combat loadout and connection. The server
		// re-publishes weapon HUD data; do not clear it here and race that snapshot.
		// Disconnect and inactive combat snapshots still clear it. The noise debug
		// cache is cleared on a level change because the new dimension/lifecycle must
		// not inherit the old world's readout.
		ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, level) -> {
			combatHud.resetWeaponSelection();
			NoiseHudView.clear();
		});

		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(() -> {
			SkillCooldownState.clear();
			ClientCombat.reset();
			combatHud.resetWeaponSelection();
			DangerZoneRenderer.clear();
			NoiseHudView.clear();
			dev.g2xmc.client.screen.ClientTalent.reset();
		}));

		LOGGER.info("[{}] client initialised (R/V skills, Y combat, B fire, G reload, Z aim, C swap, H melee, Alt roll)",
				G2xmc.MOD_ID);
	}
}
