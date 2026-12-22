package dev.g2xmc.mixin.server;

import java.util.ArrayList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.mojang.serialization.Codec;
import dev.g2xmc.combat.TreatmentFinish.TreatmentEffect;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Vanilla saves a chain of hidden effects but exposes no Fabric serialization
 * event for individual instances. Keep only this player's regeneration factors
 * alongside the chain, without changing the vanilla effect or packet codecs.
 */
@Mixin(Player.class)
public abstract class TreatmentSaveMixin {
	@Inject(method = "addAdditionalSaveData(Lnet/minecraft/world/level/storage/ValueOutput;)V", at = @At("TAIL"))
	private void g2$saveTreatment(ValueOutput out, CallbackInfo ci) {
		if (!((Object) this instanceof ServerPlayer player)) return;
		var effect = (TreatmentEffect) (Object) player.getEffect(MobEffects.REGENERATION);
		if (effect == null) return;
		var factors = new ArrayList<Double>();
		boolean modified = false;
		for (; effect != null; effect = effect.g2$hidden()) {
			factors.add(effect.g2$multiplier());
			modified |= effect.g2$multiplier() != 1.0;
		}
		if (modified) out.store("g2xmc:regeneration_factors", Codec.DOUBLE.listOf(), factors);
	}

	@Inject(method = "readAdditionalSaveData(Lnet/minecraft/world/level/storage/ValueInput;)V", at = @At("TAIL"))
	private void g2$loadTreatment(ValueInput in, CallbackInfo ci) {
		if (!((Object) this instanceof ServerPlayer player)) return;
		var effect = (TreatmentEffect) (Object) player.getEffect(MobEffects.REGENERATION);
		if (effect == null) return;
		var factors = in.read("g2xmc:regeneration_factors", Codec.DOUBLE.listOf()).orElse(null);
		if (factors == null) return;
		int count = 0;
		for (var cursor = effect; cursor != null; cursor = cursor.g2$hidden()) count++;
		if (count != factors.size()) return;
		for (double factor : factors) {
			if (Double.isFinite(factor) && factor >= 0) effect.g2$multiplier(factor);
			effect = effect.g2$hidden();
		}
	}
}
