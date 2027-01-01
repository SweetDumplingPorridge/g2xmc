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

	private static KeyMapping combatToggle;
	private static KeyMapping fieldGuide;
	private static boolean guideHintShown;

	@Override
	public void onInitializeClient() {
		MenuScreens.register(CombatBackpackMenu.TYPE, CombatBackpackScreen::new);
		MenuScreens.register(DisassemblyMenu.TYPE, DisassemblyScreen::new);
		MenuScreens.register(CampMenu.TYPE, CampScreen::new);
		dev.g2xmc.client.screen.ArmoryScreen.register();
		dev.g2xmc.client.screen.MemberStationScreen.register();
		MemberSwitchDebug.init();
		MenuScreens.register(dev.g2xmc.equipment.GearBackpackMenu.TYPE, dev.g2xmc.client.screen.GearBackpackScreen::new);
		MenuScreens.register(dev.g2xmc.block.TradeMenu.TYPE, dev.g2xmc.client.screen.TradeScreen::new);
		MenuScreens.register(dev.g2xmc.block.AmmoMenu.TYPE, dev.g2xmc.client.screen.AmmoScreen::new);
		MenuScreens.register(dev.g2xmc.equipment.GearMenu.TYPE, dev.g2xmc.client.screen.GearScreen::new);
		ClientVanillaArmorEntryNetwork.register();
		ClientAttachments.ensureInit();
		dev.g2xmc.client.SignalCompassClient.init();
		dev.g2xmc.workstation.WorkstationClient.init();
		CombatBackpackInput.init();
		InventoryEmergencySlotClient.init();
		CombatInput.init();
		ClientTickEvents.START_CLIENT_TICK.register(CombatInput::beforeTick);
		combatToggle = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.g2xmc.combat_toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_X,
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
		// A new ammo overlay arrives with each shot. Keep the alarm on its own timer.
		net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.ALLOW_GAME.register((message, overlay) -> {
			if (overlay && message.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents key
					&& "message.g2xmc.horde".equals(key.getKey())) {
				combatHud.warnHorde();
				return false;
			}
			return true;
		});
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
			long base = dev.g2xmc.player.RecycleAmount.of(stack);
			if (globalId > 0 || base > 0) {
				long sale = dev.g2xmc.block.TanukiShop.sellValue(stack);
				if (dev.g2xmc.player.RecallLoss.unique(stack)) base = 0;
				lines.add(Component.literal(sale > 0 ? "出售  " + price(sale, stack.getCount()) + " 信用点" : "不可出售")
						.withStyle(sale > 0 ? net.minecraft.ChatFormatting.GOLD : net.minecraft.ChatFormatting.GRAY));
				lines.add(Component.literal(base > 0 ? "基础回收  " + price(base, stack.getCount()) + " 弹药原料" : "不可回收")
						.withStyle(base > 0 ? net.minecraft.ChatFormatting.AQUA : net.minecraft.ChatFormatting.GRAY));
			}
			if (dev.g2xmc.loot.S08FoodHeal.isHealingFood(globalId)) {
				int special003Level = dev.g2xmc.client.screen.ClientTalent.snapshot().levels().stream()
						.filter(entry -> dev.g2xmc.loot.S08FoodTooltip.S3_TALENT_ID.equals(entry.id()))
						.mapToInt(entry -> entry.level())
						.max()
						.orElse(0);
				dev.g2xmc.loot.S08FoodTooltip.healingLine(globalId, special003Level > 0,
						dev.g2xmc.client.screen.ClientTalent.foodGain())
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

		ClientPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.CombatPickupReceiptPayload.TYPE,
				(payload, context) -> context.client().execute(() -> {
					if (context.client().gui.screen() instanceof CombatBackpackScreen screen) {
						screen.acceptPickupReceipt(payload);
					}
				}));

		ClientPlayNetworking.registerGlobalReceiver(SkillCooldownPayload.TYPE, (payload, context) ->
				context.client().execute(() -> SkillCooldownState.start(payload.skillId(), payload.ticks())));

		ClientPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.ProfileSyncPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientProfile.apply(payload)));

		ClientPlayNetworking.registerGlobalReceiver(CombatSyncPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientCombat.apply(payload.active(), payload.activeSlot(),
						payload.aiming(), payload.magazines(), payload.capacities(), payload.names(),
						payload.automatic())));

		ClientPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.CombatResourcesPayload.TYPE,
				(payload, context) -> context.client().execute(() -> ClientCombat.applyResources(
						payload.stamina(), payload.staminaMax(), payload.shield(), payload.shieldEnabled(), payload.arc(), payload.shieldPercent(),
						payload.painPercent(), payload.guarding(), payload.foodHundredths() / 100f,
						payload.saturationHundredths() / 100f)));

		ClientPlayNetworking.registerGlobalReceiver(WeaponHudPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientCombat.applyWeaponHud(payload)));
		ClientPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.AimPayload.TYPE, (payload, context) ->
				context.client().execute(() -> ClientAim.accept(context.client(), payload)));
		ClientPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.MotionCuePayload.TYPE, (payload, context) ->
				context.client().execute(() -> dev.g2xmc.client.MotionView.accept(payload)));

		ClientPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.DailyTracker.TYPE, (payload, context) ->
				context.client().execute(() -> combatHud.daily(payload)));
		ClientPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.ShotHitPayload.TYPE, (payload, context) ->
				context.client().execute(() -> combatHud.confirmHit(context.client(), payload)));
		ClientPlayNetworking.registerGlobalReceiver(dev.g2xmc.net.RadarSweep.TYPE, (payload, context) ->
				context.client().execute(() -> combatHud.receiveSweep(context.client(), payload)));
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
		CameraFlash.init();
		Flashlight.init();
		WindStreaks.init();
		SkillEffects.init();
		net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents.ENTITY_UNLOAD.register(
				(entity, level) -> MotionView.forget(entity.getId()));
		// Combat mode owns the hotbar and the world: hide the hotbar, refuse hand
		// interactions, and refuse hand attacks (PLAN §8.1, DECISIONS D67).
		CombatClientInteraction.init();

		EntityRendererRegistry.register(G2Entities.FIELD_COMPANION, FieldCompanionRenderer::new);
		EntityRendererRegistry.register(G2Entities.NECROMORPH_BRUTE, ctx -> new NecromorphRenderer<>(ctx, dev.g2xmc.entity.Variant.BRUTE, .65f));
		EntityRendererRegistry.register(G2Entities.NECROMORPH, ctx -> new NecromorphRenderer<>(ctx, dev.g2xmc.entity.Variant.MELEE, .45f));
		EntityRendererRegistry.register(G2Entities.NECROMORPH_SKELETON, NecromorphSkeletonRenderer::new);
		EntityRendererRegistry.register(G2Entities.NECROMORPH_SPIDER, NecromorphSpiderRenderer::new);
		EntityRendererRegistry.register(G2Entities.NECROMORPH_CREEPER, NecromorphCreeperRenderer::new);
		EntityRendererRegistry.register(G2Entities.NECROMORPH_ENDERMAN, NecromorphEndermanRenderer::new);

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			CombatInput.afterMovement(client);
			G2ModelExporter.tick();
			G2SelfCheck.tick();
			AttachmentScreen.tickAccess(client);
			while (attachments.consumeClick()) {
				if (!CombatInput.managed(client)) AttachmentScreen.open(client);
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
				if (!CombatInput.managed(client) && client.gui.screen() == null) {
					FieldGuideScreen.open(client);
				}
			}
			while (combatToggle.consumeClick()) {
				if (client.gui.screen() == null && client.isWindowActive()) {
					ClientPlayNetworking.send(new CombatActionPayload(CombatActionPayload.TOGGLE, 0));
				}
			}
		});

		// Cooldowns advance with the client level, not with the wall clock: a
		// paused game stops ticking the level, and the server stops counting too.
		// `ClientTickEvents.END_CLIENT_TICK` would fire during the pause menu.
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			if (level.tickRateManager().runsNormally()) {
				MotionView.sampleVault(Minecraft.getInstance());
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
			CombatInput.reset();
			combatHud.resetWeaponSelection();
			NoiseHudView.clear();
			CameraFlash.clear();
			Flashlight.clear();
			MotionView.clear();
		});

		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> client.execute(() -> {
			combatHud.daily(null);
			SkillCooldownState.clear();
			ClientCombat.reset();
			CombatInput.reset();
			combatHud.resetWeaponSelection();
			DangerZoneRenderer.clear();
			CameraFlash.clear();
			Flashlight.clear();
			MotionView.clear();
			NoiseHudView.clear();
			dev.g2xmc.client.screen.ClientTalent.reset();
			combatHud.receiveSweep(client, null);
		}));

		LOGGER.info("[{}] client initialised (combat controls enabled)", G2xmc.MOD_ID);
	}

	private static String price(long unit, int count) {
		return count <= 1 ? Long.toString(unit) : unit + " / 件   整组 "
				+ (unit > Long.MAX_VALUE / count ? "超限" : Long.toString(unit * count));
	}
}
