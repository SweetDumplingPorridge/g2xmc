package dev.g2xmc.mixin.server;

import dev.g2xmc.combat.TreatmentFinish;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fabric has no pulse hook. Extend just this heal, preserving fractional HP and vanilla timing. */
@Mixin(targets = "net.minecraft.world.effect.RegenerationMobEffect")
public abstract class RegenerationTreatmentMixin {
	@org.spongepowered.asm.mixin.injection.Redirect(
			method = "applyEffectTick(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;I)Z",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;heal(F)V"))
	private void g2$scalePulse(LivingEntity target, float base) {
		var effect = target.getEffect(MobEffects.REGENERATION);
		double multiplier = effect == null ? 1.0 : ((TreatmentFinish.TreatmentEffect) (Object) effect).g2$multiplier();
		target.heal((float) (base * multiplier));
	}
}
