package dev.g2xmc.client;

import dev.g2xmc.combat.CombatHandPolicy;
import dev.g2xmc.combat.CombatInteractionPolicy;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.client.player.ClientHotbarScrollEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;

/**
 * Client half of the combat takeover (PLAN §8.1, DECISIONS D67).
 *
 * <h2>Why the client has to answer too</h2>
 * Fabric fires these callbacks on both sides. If only the server refused, the
 * client would predict first and be rolled back: the ghost block and the
 * "Mismatch in destroy block pos" spam that issue #22 B was about. Answering
 * {@link InteractionResult#FAIL} here makes Fabric skip the prediction and the
 * packet, so there is nothing to roll back.
 *
 * <h2>Logical side matters on a hosted world</h2>
 * These four events are common: an integrated (LAN) server runs the client and
 * the server in one process, so a listener without a logical-side check would
 * answer using the <em>host's</em> {@link ClientCombat} mirror while the game is
 * deciding a guest's interaction. Every listener therefore returns {@code PASS}
 * unless {@code level.isClientSide()}, so this class only ever speaks for the
 * local player; the server half stays the authority for everyone.
 *
 * <p>The decision is not duplicated: the stance comes from {@link ClientCombat}
 * (written only by the server's snapshot), the verdict from the same
 * {@link CombatInteractionPolicy} / {@link CombatHandPolicy} functions the server
 * uses, and the creative/spectator exemption from the same rule. A tampered client
 * can therefore only make itself predict an action the server refuses; it can
 * never make the server allow one.
 */
public final class CombatClientInteraction {
	private CombatClientInteraction() {
	}

	public static void init() {
		HudElementRegistry.replaceElement(VanillaHudElements.HOTBAR, vanilla -> (graphics, deltaTracker) -> {
			// replaceElement rather than removeElement: removal is one-way in Fabric's
			// registry (the layer keeps isRemoved forever), and the hotbar has to come
			// back the moment combat mode ends.
			if (!CombatHandPolicy.hidesHotbar(managedStance())) {
				vanilla.extractRenderState(graphics, deltaTracker);
			}
		});

		// The scroll wheel changes the held slot, and Fabric exposes this one.
		// The nine number keys have no event, so they are swallowed in
		// MinecraftMixin (issue #55) instead.
		ClientHotbarScrollEvents.ALLOW.register((inventory, currentSlot, newSlot, xOffset, yOffset) ->
				CombatHandPolicy.allowsHotbarSwitch(managedStance()));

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
		//
		// A player target always passes: the one legitimate right-click on a player in
		// combat mode is the revive, which only the server can judge (it owns the
		// downed state). Passing costs nothing here — the server refuses anything that
		// is not a rescue — and it keeps the rescue off this path entirely.
		UseEntityCallback.EVENT.register((player, level, hand, entity, hitResult) ->
				level.isClientSide()
						&& !(entity instanceof net.minecraft.world.entity.player.Player)
						&& !CombatHandPolicy.allowsEntityInteraction(stance())
						? refuseIfManaged(player, true)
						: InteractionResult.PASS);
	}

	/**
	 * Answers {@code PASS} for players the combat rules do not manage.
	 *
	 * <p>Creative and spectator must keep building; the server asks the same
	 * function, so the two halves cannot disagree about who is exempt.
	 */
	private static InteractionResult refuseIfManaged(Player player, boolean refuse) {
		if (!CombatHandPolicy.isManagedPlayer(player)) {
			return InteractionResult.PASS;
		}
		return refuse ? InteractionResult.FAIL : InteractionResult.PASS;
	}

	/**
	 * The client's view of the stance.
	 *
	 * <p>{@link ClientCombat} is written only by {@code CombatSyncPayload}, so this
	 * is the server's own answer mirrored, not a second rule.
	 */
	private static CombatHandPolicy.Stance stance() {
		return CombatHandPolicy.stance(ClientCombat.isActive(), ClientCombat.activeSlot());
	}

	/**
	 * The stance for display, where there is no {@code Player} argument to consult.
	 *
	 * <p>The HUD and the scroll guard have no game mode of their own, so they ask
	 * the local player. No player yet, or an exempt mode, reads as
	 * {@link CombatHandPolicy.Stance#NORMAL}, which shows the vanilla hotbar — the
	 * same "unknown means unmanaged" rule as {@code isManagedMode}, so nobody is
	 * left with a hidden hotbar and no way to bring it back.
	 */
	private static CombatHandPolicy.Stance managedStance() {
		var player = net.minecraft.client.Minecraft.getInstance().player;
		if (player == null || !CombatHandPolicy.isManagedPlayer(player)) {
			return CombatHandPolicy.Stance.NORMAL;
		}
		return stance();
	}
}
