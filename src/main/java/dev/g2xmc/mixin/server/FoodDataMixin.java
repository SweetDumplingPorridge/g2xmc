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
 * <h2>Two timers, on purpose</h2>
 * Starvation damage keeps using the vanilla {@code tickTimer} field, incremented exactly
 * as vanilla does, so its 80-tick phase is never moved by a state switch. Regeneration
 * uses a separate counter that is <b>reset whenever the state changes</b> (combat,
 * exit-window, vanilla). That is what stops progress made at one interval from being
 * cashed in at another: leaving combat with 99 ticks of the 100-tick interval does not
 * buy an immediate heal in the 80-tick window, and the window ending only restores
 * vanilla regeneration eligibility - it does not convert window progress into a fast
 * heal. Sharing one counter for all three intervals was the PR #39 block.
 */
@Mixin(FoodData.class)
public abstract class FoodDataMixin {
	private static final int MODE_VANILLA = 0;
	private static final int MODE_COMBAT = 1;
	private static final int MODE_EXIT_WINDOW = 2;

	@Shadow private float exhaustionLevel;
	@Shadow private float saturationLevel;
	@Shadow private int foodLevel;
	@Shadow private int tickTimer;

	/** Regeneration progress while a G2 mode is active. Dropped on every mode change. */
	private static final Map<UUID, Integer> G2_REGEN = new HashMap<>();
	/** Starvation progress while a G2 mode is active, seeded from the vanilla timer. */
	private static final Map<UUID, Integer> G2_STARVE = new HashMap<>();
	private static final Map<UUID, Integer> G2_MODE = new HashMap<>();

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void g2$limitCombatRegeneration(ServerPlayer player, CallbackInfo ci) {
		UUID id = player.getUUID();
		boolean combat = CombatState.isActive(id);
		boolean exitWindow = !combat && CombatSession.withinExitRegenWindow(player);
		int mode = combat ? MODE_COMBAT : exitWindow ? MODE_EXIT_WINDOW : MODE_VANILLA;
		if (mode == MODE_VANILLA) {
			// Return the vanilla timer with only the starvation phase it earned while
			// starving. Handing back regeneration or starvation progress here would let
			// the vanilla fast branch cash it in on the next tick (PR #39 review).
			if (G2_MODE.containsKey(id)) {
				this.tickTimer = this.foodLevel <= 0 ? G2_STARVE.getOrDefault(id, 0) : 0;
			}
			G2_REGEN.remove(id);
			G2_STARVE.remove(id);
			G2_MODE.remove(id);
			return;
		}
		if (G2_MODE.getOrDefault(id, MODE_VANILLA) != mode) {
			// Any state change starts regeneration from zero: progress from the previous
			// interval is not valid for the next one. Starvation keeps its phase by being
			// seeded from the vanilla timer and advancing in G2_STARVE, while the vanilla
			// field is parked at zero so vanilla cannot read it while G2 owns the tick.
			G2_REGEN.put(id, 0);
			G2_STARVE.put(id, this.foodLevel <= 0 ? this.tickTimer : 0);
			this.tickTimer = 0;
			G2_MODE.put(id, mode);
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
		int interval = combat ? foodInterval(player) : 80;

		if (naturalRegen && this.foodLevel >= 18 && player.isHurt()) {
			// Saturation fast regeneration is deliberately skipped in both states.
			int progress = G2_REGEN.getOrDefault(id, 0) + 1;
			if (progress >= interval) {
				player.heal(1.0F);
				((FoodData) (Object) this).addExhaustion(6.0F);
				progress = 0;
			}
			G2_REGEN.put(id, progress);
		} else if (this.foodLevel <= 0) {
			// Vanilla phase: the starvation counter, seeded from the vanilla timer and
			// advanced with the same 80-tick interval.
			int starving = G2_STARVE.getOrDefault(id, 0) + 1;
			if (starving >= 80) {
				Difficulty difficulty = player.level().getDifficulty();
				if (player.getHealth() > 10.0F || difficulty == Difficulty.HARD
						|| player.getHealth() > 1.0F && difficulty == Difficulty.NORMAL) {
					player.hurtServer(player.level(), player.damageSources().starve(), 1.0F);
				}
				starving = 0;
			}
			G2_STARVE.put(id, starving);
		} else {
			G2_REGEN.put(id, 0);
			G2_STARVE.put(id, 0);
		}
	}

	/** Ticks between food heals in combat: 1 HP per 100 ticks at 20 max health. */
	private static int foodInterval(ServerPlayer player) {
		return Math.max(10, (int) Math.ceil(2000.0 / Math.max(1.0, player.getMaxHealth())));
	}
}
