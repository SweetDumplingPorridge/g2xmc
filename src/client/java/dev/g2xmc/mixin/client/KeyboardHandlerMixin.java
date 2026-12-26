package dev.g2xmc.mixin.client;

import dev.g2xmc.client.CombatInput;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerMixin {
	// KeyMapping.click loses the distinction between press and OS autorepeat.
	// Fabric's screen key callbacks cannot intercept the gameplay path.
	@Inject(method = "keyPress(JILnet/minecraft/client/input/KeyEvent;)V", at = @At("HEAD"), cancellable = true)
	private void g2xmc$ignoreRepeat(long handle, int action, KeyEvent event, CallbackInfo info) {
		if (Minecraft.getInstance().gui.screen() != null) return;
		if (action == 1) CombatInput.noteJump(event);
		if (CombatInput.ignoreRepeat(event.key(), action)) info.cancel();
	}
}
