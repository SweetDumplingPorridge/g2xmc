package dev.g2xmc.mixin.client;

import dev.g2xmc.client.CombatInput;
import net.minecraft.client.player.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** No Fabric event exposes the movement snapshot. Keep vanilla direction and axes. */
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin {
	@Inject(method = "tick()V", at = @At("RETURN"))
	private void g2xmc$combatMovement(CallbackInfo info) {
		KeyboardInput input = (KeyboardInput) (Object) this;
		input.keyPresses = CombatInput.movement(input.keyPresses);
	}
}
