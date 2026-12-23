package dev.g2xmc.mixin.client;

import dev.g2xmc.client.ClientCombat;
import dev.g2xmc.combat.TacticalVault;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.KeyboardInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Suppresses the vanilla jump impulse during a vault request while keeping the
 * jump bit in {@code keyPresses} for the server input packet.
 */
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerVaultMixin {
	@Shadow
	public ClientInput input;

	@Unique
	private Input g2xmc$savedInput;

	@Unique
	private int g2xmc$suppressTicks;

	// aiStep refreshes the keyboard before LivingEntity.applyInput consumes it.
	@Inject(method = "aiStep()V", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/client/player/ClientInput;tick()V", shift = At.Shift.AFTER))
	private void g2xmc$suppressVaultJump(CallbackInfo info) {
		LocalPlayer self = (LocalPlayer) (Object) this;
		this.g2xmc$savedInput = null;
		if (!(this.input instanceof KeyboardInput keyboard) || keyboard.keyPresses == null) {
			this.g2xmc$suppressTicks = 0;
			return;
		}
		Input keys = keyboard.keyPresses;
		boolean combo = keys.forward() && keys.shift() && keys.jump()
				&& ClientCombat.isActive() && !self.isPassenger() && !self.isInWater();
		if (!combo) {
			this.g2xmc$suppressTicks = 0;
			return;
		}
		if (this.g2xmc$suppressTicks <= 0) {
			if (!self.onGround() || !wallAhead(self)) {
				return;
			}
			this.g2xmc$suppressTicks = TacticalVault.TOTAL_TICKS;
		}
		this.g2xmc$suppressTicks--;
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

	@Unique
	private static boolean wallAhead(LocalPlayer player) {
		Vec3 look = player.getLookAngle();
		Vec3 horizontal = new Vec3(look.x, 0.0, look.z);
		if (horizontal.lengthSqr() < 1.0E-4) {
			Vec3 facing = Vec3.directionFromRotation(0.0f, player.getYRot());
			horizontal = new Vec3(facing.x, 0.0, facing.z);
		}
		if (horizontal.lengthSqr() < 1.0E-8) {
			return false;
		}
		horizontal = horizontal.normalize();
		Vec3 step = new Vec3(horizontal.x * 0.4, 0.0, horizontal.z * 0.4);
		AABB box = player.getBoundingBox();
		return !player.level().noCollision(player, box.move(step))
				&& player.level().noCollision(player, box.move(0, 1, 0))
				&& player.level().noCollision(player, box.move(step).move(0, 1, 0));
	}
}
