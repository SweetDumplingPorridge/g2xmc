package dev.g2xmc.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.g2xmc.combat.CombatSession;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.food.FoodData;

/**
 * Skips vanilla's food tick for combat players, so natural regeneration never
 * happens instead of being undone afterwards.
 *
 * <h2>Why a Mixin (AGENTS §4)</h2>
 * No Fabric API exposes a per-player switch for {@code FoodData#tick}, and the
 * regeneration cadence is hard-coded here (10 and 80 ticks). The only existing
 * knob is the global {@code NATURAL_HEALTH_REGENERATION} game rule, which would
 * affect every player in the world and outside combat too.
 *
 * <h2>Why cancelling the whole method is correct</h2>
 * The method does three things: drain exhaustion, regenerate, and starve. All
 * three are vanilla "food moves on by itself" behaviour, and combat mode freezes
 * hunger (PLAN §8.1), so none of them should run. Cancelling at HEAD also means
 * nothing is written and nothing reaches the health packet that {@code doTick}
 * sends later in the same tick — which is exactly what removes the heart
 * flicker: the old {@code CombatSession.enforce} wrote the health back at
 * {@code END_SERVER_TICK}, after the packet had already gone out.
 */
@Mixin(FoodData.class)
public abstract class FoodDataMixin {
	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void g2xmc$freezeFoodWhileInCombat(ServerPlayer player, CallbackInfo info) {
		if (CombatSession.blocksNaturalRegen(player)) {
			info.cancel();
		}
	}
}
