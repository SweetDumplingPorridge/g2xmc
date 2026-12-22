package dev.g2xmc.mixin.client;

import dev.g2xmc.client.CombatInput;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Fabric interaction callbacks run after key dispatch and local prediction.
 * Take over the whole gameplay pass before vanilla can open chat, drop a stack
 * or use the selected item. Esc and screen text input are handled separately.
 */
@Mixin(Minecraft.class)
public abstract class MinecraftMixin {
	@Shadow protected abstract void startUseItem();
	@Shadow protected abstract void continueAttack(boolean down);

	@Inject(method = "handleKeybinds()V", at = @At("HEAD"), cancellable = true)
	private void g2xmc$combatKeys(CallbackInfo info) {
		Minecraft client = (Minecraft) (Object) this;
		if (!CombatInput.managed(client)) return;
		continueAttack(false);
		if (CombatInput.handle(client)) startUseItem();
		info.cancel();
	}
}
