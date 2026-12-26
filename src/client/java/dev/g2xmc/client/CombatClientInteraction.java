package dev.g2xmc.client;

import dev.g2xmc.client.hud.CombatHudState;
import dev.g2xmc.client.hud.FieldCompass;
import dev.g2xmc.hud.FieldHudLayout;
import dev.g2xmc.combat.CombatHandPolicy;
import dev.g2xmc.combat.CombatInteractionPolicy;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.client.player.ClientHotbarScrollEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

/**
 * Client half of the combat takeover (PLAN §8.1, DECISIONS D67).
 *
 * <p>Fabric fires these callbacks on both sides. The client answers with the same
 * {@link CombatHandPolicy} / {@link CombatInteractionPolicy} rules the server
 * uses, so it never predicts an interaction the server refuses.
 */
public final class CombatClientInteraction {
	private CombatClientInteraction() {
	}

	public static void init() {
		HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, vanilla -> (graphics, deltaTracker) -> {
			Minecraft minecraft = Minecraft.getInstance();
			if (minecraft.gui.hud.isHidden()) {
				return;
			}
			// replaceElement rather than removeElement: removal is one-way in Fabric's
			// registry (the layer keeps isRemoved forever), and the hotbar has to come
			// back the moment combat mode ends.
			if (!CombatHandPolicy.hidesHotbar(managedStance())) {
				vanilla.extractRenderState(graphics, deltaTracker);
			}
		});
		HudElementRegistry.replaceElement(VanillaHudElements.CROSSHAIR, CombatClientInteraction::hideDuringCombat);
		HudElementRegistry.replaceElement(VanillaHudElements.HEALTH_BAR, CombatClientInteraction::hideDuringCombat);
		HudElementRegistry.replaceElement(VanillaHudElements.FOOD_BAR, CombatClientInteraction::hideDuringCombat);
		HudElementRegistry.replaceElement(VanillaHudElements.EXPERIENCE_LEVEL,
				CombatClientInteraction::hideDuringCombat);
		HudElementRegistry.replaceElement(VanillaHudElements.INFO_BAR, CombatClientInteraction::compassInfoBar);
		HudElementRegistry.replaceElement(VanillaHudElements.OVERLAY_MESSAGE, vanilla -> offset(vanilla, (w, h) -> 54));
		HudElementRegistry.replaceElement(VanillaHudElements.BOSS_BAR, vanilla -> offset(vanilla,
				(w, h) -> FieldHudLayout.compassVisible(w, h) ? 28 : 0));
		HudElementRegistry.replaceElement(VanillaHudElements.CHAT, vanilla -> offset(vanilla,
				(w, h) -> Minecraft.getInstance().gui.screen() == null
						? -Math.max(0, Math.round(106 * Math.clamp(Math.min(w / 740f, h / 405f), .35f, 1.65f)) - 34) : 0));

		// The scroll wheel changes the held slot, and Fabric exposes this one.
		// The nine number keys have no event, so they are swallowed in
		// MinecraftMixin (issue #55) instead.
		ClientHotbarScrollEvents.ALLOW.register((inventory, currentSlot, newSlot, xOffset, yOffset) ->
				CombatInput.scroll(yOffset));

		UseBlockCallback.EVENT.register((player, level, hand, hitResult) ->
				level.isClientSide()
						? refuseIfManaged(player, CombatInteractionPolicy.refuses(stance(),
								CombatInteractionPolicy.Action.USE, level.getBlockState(hitResult.getBlockPos())))
						: InteractionResult.PASS);

		AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) ->
				level.isClientSide()
						? refuseIfManaged(player, CombatInteractionPolicy.refuses(stance(),
								CombatInteractionPolicy.Action.ATTACK, level.getBlockState(pos)))
						: InteractionResult.PASS);

		UseItemCallback.EVENT.register((player, level, hand) ->
				level.isClientSide() && !CombatHandPolicy.allowsItemUse(stance())
						? refuseIfManaged(player, true)
						: InteractionResult.PASS);

		// Registered here as well as on the server: without the client answer, a left
		// click still predicts ServerboundAttackPacket and is then refused, which is
		// the same predict-then-rollback class of bug as the block callbacks.
		AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) ->
				level.isClientSide() && !CombatHandPolicy.allowsEntityAttack(stance())
						? refuseIfManaged(player, true)
						: InteractionResult.PASS);

		// Right-clicking an entity is its own entry point, so it needs its own answer
		// too — otherwise the client predicts an interaction the server refuses.
		// A player target always passes so the server can judge the revive.
		UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) ->
				level.isClientSide()
						&& !(entity instanceof net.minecraft.world.entity.player.Player)
						&& !CombatHandPolicy.allowsEntityInteraction(stance())
						? refuseIfManaged(player, true)
						: InteractionResult.PASS);
	}

	private static HudElement offset(HudElement vanilla, java.util.function.IntBinaryOperator shift) {
		return (g, dt) -> {
			int dy = CombatHudState.visible(Minecraft.getInstance(), g.guiWidth(), g.guiHeight())
					? shift.applyAsInt(g.guiWidth(), g.guiHeight()) : 0;
			if (dy == 0) {
				vanilla.extractRenderState(g, dt);
				return;
			}
			g.pose().pushMatrix();
			try {
				g.pose().translate(0, dy);
				vanilla.extractRenderState(g, dt);
			} finally {
				g.pose().popMatrix();
			}
		};
	}

	private static HudElement hideDuringCombat(HudElement vanilla) {
		return (graphics, deltaTracker) -> {
			Minecraft minecraft = Minecraft.getInstance();
			if (minecraft.gui.hud.isHidden()) {
				return;
			}
			if (!CombatHudState.visible(minecraft, graphics.guiWidth(), graphics.guiHeight())) {
				vanilla.extractRenderState(graphics, deltaTracker);
			}
		};
	}

	private static HudElement compassInfoBar(HudElement vanilla) {
		return (graphics, deltaTracker) -> {
			Minecraft minecraft = Minecraft.getInstance();
			if (minecraft.gui.hud.isHidden()) {
				return;
			}
			if (CombatHudState.visible(minecraft, graphics.guiWidth(), graphics.guiHeight())) {
				FieldCompass.render(graphics, deltaTracker);
			} else {
				vanilla.extractRenderState(graphics, deltaTracker);
			}
		};
	}

	private static InteractionResult refuseIfManaged(Player player, boolean refuse) {
		if (!CombatHandPolicy.isManagedPlayer(player)) {
			return InteractionResult.PASS;
		}
		return refuse ? InteractionResult.FAIL : InteractionResult.PASS;
	}

	private static CombatHandPolicy.Stance stance() {
		return CombatHandPolicy.stance(ClientCombat.isActive(), ClientCombat.activeSlot());
	}

	private static CombatHandPolicy.Stance managedStance() {
		var player = Minecraft.getInstance().player;
		if (player == null || !CombatHandPolicy.isManagedPlayer(player)) {
			return CombatHandPolicy.Stance.NORMAL;
		}
		return stance();
	}
}
