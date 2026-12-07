package dev.g2xmc.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.g2xmc.combat.CombatSession;
import net.minecraft.server.level.ServerPlayer;

/**
 * Skips the peaceful-difficulty regeneration tick for combat players.
 *
 * <p>This is a second regeneration source, separate from {@link FoodDataMixin}:
 * {@code tickRegeneration} heals 1 HP every 20 ticks on peaceful without even
 * asking whether the player is hurt, so cancelling the food tick alone would
 * leave a peaceful combat player slowly healing. Both run inside
 * {@code ServerPlayer#doTick} before the health packet is sent, so cancelling
 * here keeps the client from ever seeing a value that gets rolled back.
 *
 * <p>Only natural regeneration is suppressed. Potions, beacon regeneration and
 * other {@code LivingEntity#heal} callers are deliberately untouched (DECISIONS
 * D67): PLAN §8.1 says "no natural regen", not "no healing".
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {
	@Inject(method = "tickRegeneration", at = @At("HEAD"), cancellable = true)
	private void g2xmc$skipPeacefulRegenInCombat(CallbackInfo info) {
		// Sentinels are not needed: the target method takes no parameters.
		if (CombatSession.blocksNaturalRegen((ServerPlayer) (Object) this)) {
			info.cancel();
		}
	}
}
