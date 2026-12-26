package dev.g2xmc.mixin.client;

import dev.g2xmc.client.CombatInput;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No Fabric event exposes the movement snapshot. Keep vanilla direction and axes. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends net.minecraft.client.player.ClientInput {
	@Inject(method = "tick()V", at = @At("RETURN"))
	private void g2xmc$combatMovement(CallbackInfo info) {
		keyPresses = CombatInput.movement(keyPresses);
		if (dev.g2xmc.client.MotionView.rooted()) {
			keyPresses = net.minecraft.world.entity.player.Input.EMPTY;
			moveVector = net.minecraft.world.phys.Vec2.ZERO;
		}
	}
}
