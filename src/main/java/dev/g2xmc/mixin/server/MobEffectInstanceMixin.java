package dev.g2xmc.mixin.server;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.g2xmc.combat.TreatmentFinish;
import net.minecraft.world.effect.MobEffectInstance;

/** Fabric has no per-effect metadata hook. Follow vanilla copy, replacement and hidden-effect restoration. */
@Mixin(MobEffectInstance.class)
public abstract class MobEffectInstanceMixin implements TreatmentFinish.TreatmentEffect {
	@Shadow private int duration;
	@Shadow private int amplifier;
	@Shadow private MobEffectInstance hiddenEffect;
	@Override public TreatmentFinish.TreatmentEffect g2$hidden() {
		return (TreatmentFinish.TreatmentEffect) (Object) hiddenEffect;
	}
	@Unique private double g2$treatmentMultiplier = 1.0;

	@Override public double g2$multiplier() { return g2$treatmentMultiplier; }
	@Override public void g2$multiplier(double value) { g2$treatmentMultiplier = value; }

	@Inject(method = "setDetailsFrom(Lnet/minecraft/world/effect/MobEffectInstance;)V", at = @At("RETURN"))
	private void g2$copyTreatment(MobEffectInstance other, CallbackInfo ci) {
		g2$treatmentMultiplier = ((TreatmentFinish.TreatmentEffect) (Object) other).g2$multiplier();
	}

	@Inject(method = "update(Lnet/minecraft/world/effect/MobEffectInstance;)Z", at = @At("RETURN"))
	private void g2$updateTreatment(MobEffectInstance other, CallbackInfoReturnable<Boolean> cir) {
		if (cir.getReturnValue() && duration == other.getDuration() && amplifier == other.getAmplifier()) {
			g2$treatmentMultiplier = ((TreatmentFinish.TreatmentEffect) (Object) other).g2$multiplier();
		}
	}
}
