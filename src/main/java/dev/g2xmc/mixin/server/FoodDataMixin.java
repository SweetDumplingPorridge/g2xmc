package dev.g2xmc.mixin.server;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.g2xmc.combat.CombatSession;
import dev.g2xmc.combat.CombatState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.gamerules.GameRules;

/**
 * Limits food-driven healing in combat (issue #38 §3).
 *
 * <p>In combat the vanilla saturation fast-regeneration branch is skipped, and the
 * ordinary food branch heals every {@code max(10, ceil(2000 / maxHealth))} ticks - 100
 * ticks for a 20 HP player - while still costing the vanilla 6 exhaustion. For the first
 * 200 ticks after a manual exit the saturation branch stays off and the food branch keeps
 * the vanilla 80 ticks. Outside both states this injection returns without cancelling, so
 * vanilla behaviour is untouched.
 *
 * <p>The timer is private to this mixin and is dropped when neither state applies, so
 * progress made at one interval can never be cashed in at another: switching states
 * cannot accelerate a heal, and the vanilla {@code tickTimer} (shared by regeneration and
 * starvation) is never advanced or reset from here.
 */
@Mixin(FoodData.class)
public abstract class FoodDataMixin {
	@Shadow private float exhaustionLevel;
	@Shadow private float saturationLevel;
	@Shadow private int foodLevel;

	/** Per-player regen timer used only while the G2 limit is active. */
	private static final Map<UUID, Integer> G2_TIMER = new HashMap<>();

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void g2$limitCombatRegeneration(ServerPlayer player, CallbackInfo ci) {
		UUID id = player.getUUID();
		boolean combat = CombatState.isActive(id);
		boolean exitWindow = !combat && CombatSession.withinExitRegenWindow(player);
		if (!combat && !exitWindow) {
			G2_TIMER.remove(id);
			return;
		}
		ci.cancel();

		// Same exhaustion settlement as vanilla: first saturation, then hunger.
		if (this.exhaustionLevel > 4.0F) {
			this.exhaustionLevel -= 4.0F;
			if (this.saturationLevel > 0.0F) {
				this.saturationLevel = Math.max(this.saturationLevel - 1.0F, 0.0F);
			} else if (player.level().getDifficulty() != Difficulty.PEACEFUL) {
				this.foodLevel = Math.max(this.foodLevel - 1, 0);
			}
		}

		boolean naturalRegen = player.level().getGameRules()
				.get(GameRules.NATURAL_HEALTH_REGENERATION);
		int timer = G2_TIMER.merge(id, 1, Integer::sum);
		int interval = combat ? foodInterval(player) : 80;

		if (naturalRegen && this.foodLevel >= 18 && player.isHurt()) {
			// Saturation fast regeneration is deliberately skipped in both states.
			if (timer >= interval) {
				player.heal(1.0F);
				((FoodData) (Object) this).addExhaustion(6.0F);
				timer = 0;
			}
		} else if (this.foodLevel <= 0) {
			if (timer >= 80) {
				Difficulty difficulty = player.level().getDifficulty();
				if (player.getHealth() > 10.0F || difficulty == Difficulty.HARD
						|| player.getHealth() > 1.0F && difficulty == Difficulty.NORMAL) {
					player.hurtServer(player.level(), player.damageSources().starve(), 1.0F);
				}
				timer = 0;
			}
		} else {
			timer = 0;
		}
		G2_TIMER.put(id, timer);
	}

	/** Ticks between food heals in combat: 1 HP per 100 ticks at 20 max health. */
	private static int foodInterval(ServerPlayer player) {
		return Math.max(10, (int) Math.ceil(2000.0 / Math.max(1.0, player.getMaxHealth())));
	}
}
