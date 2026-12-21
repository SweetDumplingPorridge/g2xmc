package dev.g2xmc.mixin.server;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.g2xmc.combat.CombatContainerPolicy;
import dev.g2xmc.combat.CombatBackpackMenu;
import dev.g2xmc.combat.CombatHandPolicy;
import dev.g2xmc.combat.CombatInteractionLock;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/**
 * Refuses vanilla container packets while combat owns the player, wherever the
 * logical server runs.
 *
 * <h2>Why common, not server-only</h2>
 * A singleplayer world or LAN host runs the logical server inside the physical
 * client, where a server-only mixin config is skipped. The target class and the
 * handler methods are common code and only execute on the logical server, so
 * this hook loads on both physical sides without reading client state.
 *
 * <h2>Why a Mixin (AGENTS §4)</h2>
 * Fabric has no cancellable event for vanilla container clicks. Inject after
 * thread dispatch and before vanilla mutates the menu. The combat backpack is
 * the only server menu click allowed while combat is active.
 *
 * <p>The server-only {@code ServerGamePacketListenerMixin} no longer contains
 * this block, so a dedicated server injects this gate once, not twice.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ContainerClickGuardMixin {
	@Shadow
	public ServerPlayer player;

	@Inject(method = {"handleContainerClick", "handlePlaceRecipe", "handleContainerButtonClick"}, at = @At(value = "INVOKE",
			target = "Lnet/minecraft/server/level/ServerPlayer;resetLastActionTime()V"), cancellable = true)
	private void g2xmc$refuseContainerClickInCombat(CallbackInfo info) {
		boolean managed = CombatHandPolicy.isManagedPlayer(this.player);
		CombatHandPolicy.Stance stance = CombatInteractionLock.stanceOf(this.player);
		if (CombatContainerPolicy.allowsServerMenu(managed, stance,
				this.player.containerMenu instanceof CombatBackpackMenu)) {
			return;
		}
		var menu = this.player.containerMenu;
		menu.sendAllDataToRemote();
		if (menu != this.player.inventoryMenu) {
			this.player.closeContainer();
		}
		info.cancel();
	}
}
