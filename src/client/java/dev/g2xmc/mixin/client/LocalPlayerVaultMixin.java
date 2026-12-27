package dev.g2xmc.mixin.client;

import dev.g2xmc.client.ClientCombat;
import dev.g2xmc.client.CombatInput;
import dev.g2xmc.combat.TacticalVault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Suppresses the vanilla jump impulse during a vault request while keeping the
 * jump bit in {@code keyPresses} for the server input packet.
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerVaultMixin {
	@Shadow
	public ClientInput input;

	// Both vanilla double-tap and the sprint binding consult this gate before applying local motion.
	@Inject(method = "isSprintingPossible(Z)Z", at = @At("HEAD"), cancellable = true)
	private void g2xmc$exhaustion(boolean shallowWater, CallbackInfoReturnable<Boolean> ci) {
		if (ClientCombat.sprintLocked()) ci.setReturnValue(false);
	}

	@Unique
	private Input g2xmc$savedInput;

	@Unique
	private int g2xmc$suppressTicks;

	@Unique
	private boolean g2xmc$lastJump;

	// aiStep refreshes the keyboard before LivingEntity.applyInput consumes it.
	@Inject(method = "aiStep()V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/player/ClientInput;tick()V", shift = At.Shift.AFTER))
	private void g2xmc$suppressVaultJump(CallbackInfo info) {
		LocalPlayer self = (LocalPlayer) (Object) this;
		this.g2xmc$savedInput = null;
		if (!(this.input instanceof KeyboardInput keyboard) || keyboard.keyPresses == null) {
			this.g2xmc$suppressTicks = 0;
			this.g2xmc$lastJump = false;
			return;
		}
		Minecraft client = Minecraft.getInstance();
		if (client.gui.screen() != null) {
			this.g2xmc$suppressTicks = 0;
			this.g2xmc$lastJump = false;
			return;
		}
		if (!ClientCombat.isActive() || !self.isAlive() || self.isSpectator()) {
			this.g2xmc$suppressTicks = 0;
			this.g2xmc$lastJump = false;
			return;
		}
		Input keys = keyboard.keyPresses;
		boolean jump = keys.jump();
		boolean freshJump = jump && !this.g2xmc$lastJump;
		this.g2xmc$lastJump = jump;
		boolean suppress = false;
		// Suppression consumes the original hold, never a new press after a rejected approach.
		if (freshJump && self.onGround()) this.g2xmc$suppressTicks = 0;
		if (this.g2xmc$suppressTicks > 0) {
			this.g2xmc$suppressTicks--;
			suppress = true;
		} else if (freshJump && keys.shift() && !self.isPassenger() && !self.isInWater()
				&& !self.onClimbable() && !self.isSleeping() && self.onGround()) {
			boolean near = TacticalVault.canVault(self);
			if (!near && !(keys.forward() && !keys.backward() && TacticalVault.approachingEdge(self))) return;
			// Only Space needs an edge. Ctrl and forward can have been held for any duration.
			CombatInput.requestVault();
			this.g2xmc$suppressTicks = TacticalVault.TOTAL_TICKS - 1 + (near ? 0 : TacticalVault.APPROACH_TICKS);
			suppress = true;
		}
		if (!suppress) {
			return;
		}
		this.g2xmc$savedInput = keys;
		keyboard.keyPresses = new Input(keys.forward(), keys.backward(), keys.left(), keys.right(),
				false, keys.shift(), keys.sprint());
	}

	@Inject(method = "aiStep()V", at = @At("RETURN"))
	private void g2xmc$restoreVaultInput(CallbackInfo info) {
		if (this.g2xmc$savedInput != null && this.input instanceof KeyboardInput keyboard) {
			keyboard.keyPresses = this.g2xmc$savedInput;
			this.g2xmc$savedInput = null;
		}
	}
}
