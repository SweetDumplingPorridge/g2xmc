package dev.g2xmc.mixin.client;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.g2xmc.client.ClientCombat;
import dev.g2xmc.combat.CombatHandPolicy;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

/**
 * Swallows the number-key hotbar presses in combat mode, before vanilla can use
 * them (issue #55).
 *
 * <h2>The bug this closes</h2>
 * {@code Minecraft#handleKeybinds} loops over {@code options.keyHotbarSlots} and,
 * on a click, calls {@code player.getInventory().setSelectedSlot(i)} directly
 * (26.2: {@code Minecraft.java:1969-1981}). That runs before any packet: the
 * client predicts a slot the server refuses, and the server's
 * {@code ServerGamePacketListenerMixin} has to send the held slot back to undo it.
 * The player sees the weapon strip and the hotbar disagree for a tick, and on a
 * laggy connection for longer.
 *
 * <h2>Why not {@code Inventory#setSelectedSlot}</h2>
 * That method is also how the server's own {@code ClientboundSetHeldSlotPacket}
 * correction is applied, and how {@code CombatSyncPayload} side effects land. A
 * blanket refusal there would block the correction itself and leave the client
 * stuck on the refused slot — the opposite of the fix. The refusal has to sit
 * above the prediction, on the key press.
 *
 * <h2>Why a Mixin (AGENTS §4)</h2>
 * Fabric exposes the scroll wheel ({@code ClientHotbarScrollEvents}, see
 * {@code CombatClientInteraction}) but nothing for the nine number keys, and
 * {@code handleKeybinds} is private with no callback hook. This is the smallest
 * injection that is above the prediction: drain the clicks at the top of the
 * method so the vanilla loop below sees nothing to consume.
 *
 * <h2>Logical side</h2>
 * This only ever touches the local player's own key state, and the decision comes
 * from the same {@link CombatHandPolicy} the server uses, so a hosted (LAN) world
 * cannot make one player's combat state suppress another's input: the mirror read
 * here is the host's own {@code ClientCombat}, written by that player's snapshots.
 *
 * <p>The vanilla path is untouched for everyone else: a creative or spectator
 * player, an unknown game mode, or a player out of combat is not managed and every
 * click reaches vanilla as before.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Inject(method = "handleKeybinds", at = @At("HEAD"))
	private void g2xmc$drainHotbarNumberKeys(CallbackInfo info) {
		Minecraft self = (Minecraft) (Object) this;
		LocalPlayer player = self.player;
		if (player == null) {
			return;
		}
		boolean managed = CombatHandPolicy.isManagedPlayer(player);
		CombatHandPolicy.Stance stance =
				CombatHandPolicy.stance(ClientCombat.isActive(), ClientCombat.activeSlot());
		if (!CombatHandPolicy.refusesHotbarSwitch(managed, stance)) {
			return;
		}
		// Draining rather than blocking the call: consumeClick() is the only way the
		// click leaves the queue, so a leftover would still reach the vanilla loop
		// this tick and move the slot anyway.
		for (KeyMapping mapping : self.options.keyHotbarSlots) {
			drain(mapping);
		}
	}

	private static void drain(KeyMapping mapping) {
		while (mapping.consumeClick()) {
			// The press exists only to be discarded; there is nothing to report.
		}
	}
}
