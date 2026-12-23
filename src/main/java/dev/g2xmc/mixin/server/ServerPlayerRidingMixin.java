package dev.g2xmc.mixin.server;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.g2xmc.combat.CombatInteractionLock;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Refuses mounting while combat mode owns the player.
 *
 * <p>Fabric has no event for {@code ServerPlayer#startRiding}, and the
 * right-click path covered by {@code CombatInteractionLock#onUseEntity} is not
 * the only route into a vehicle. Only mounting is guarded; dismounting is left
 * untouched so an anomalous mounted + combat state can always get off.
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerRidingMixin {
	@Inject(method = "startRiding(Lnet/minecraft/world/entity/Entity;ZZ)Z",
			at = @At("HEAD"), cancellable = true)
	private void g2xmc$refuseMountInCombat(Entity vehicle, boolean force,
			boolean teleportToVehicle, CallbackInfoReturnable<Boolean> info) {
		ServerPlayer player = (ServerPlayer) (Object) this;
		if (CombatInteractionLock.refusesRiding(player)) {
			player.sendOverlayMessage(Component.literal("战斗中无法上坐骑（先退出战斗模式）"));
			info.setReturnValue(false);
		}
	}
}
