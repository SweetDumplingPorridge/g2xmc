package dev.g2xmc.mixin.server;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import dev.g2xmc.combat.TreatmentFinish;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;

// Fabric has no hook around a single completed consumption and its effects.
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {
	@ModifyVariable(method = "heal(F)V", at = @At("HEAD"), argsOnly = true)
	private float g2$scaleTreatmentHeal(float amount) {
		if ((Object) this instanceof ServerPlayer player) {
			return TreatmentFinish.scaleHeal(player, amount);
		}
		return amount;
	}

	@ModifyVariable(
		method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
		at = @At("HEAD"),
		argsOnly = true
	)
	private MobEffectInstance g2$scaleTreatmentRegeneration(MobEffectInstance effect) {
		if ((Object) this instanceof ServerPlayer player) {
			return TreatmentFinish.scaleEffect(player, effect);
		}
		return effect;
	}
}
