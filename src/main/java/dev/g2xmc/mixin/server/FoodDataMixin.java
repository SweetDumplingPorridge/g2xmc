package dev.g2xmc.mixin.server;

import java.util.UUID;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.g2xmc.combat.CombatSession;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.FoodTimers;
import dev.g2xmc.equipment.GearBonus;
import dev.g2xmc.equipment.GearChannelMath;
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
 * Starvation damage keeps its own phase, and regeneration keeps its own counter, reset
 * whenever the state changes (combat, exit-window, vanilla). That is what stops progress
 * made at one interval from being cashed in at another: leaving combat with 99 ticks of
 * the 100-tick interval does not buy an immediate heal in the 80-tick window. While G2
 * owns the tick the vanilla {@code tickTimer} is parked at zero, and the starvation phase
 * is handed back only while the player is still starving - ending the window restores
 * fast-regeneration <em>eligibility</em>, it does not convert window progress into a fast
 * heal. Sharing one counter for all three intervals was the PR #39 block.
 *
 * <p>The per-player timers live in {@link FoodTimers} so {@code ServerState} can drop
 * them on shutdown without loading this class from ordinary code.
 */
@Mixin(FoodData.class)
public abstract class FoodDataMixin {
	private static final int MODE_COMBAT = 1;
	private static final int MODE_EXIT_WINDOW = 2;

	@Shadow private float exhaustionLevel;
	@Shadow private float saturationLevel;
	@Shadow private int foodLevel;
	@Shadow private int tickTimer;

	@Inject(method = "tick", at = @At("HEAD"), cancellable = true)
	private void g2$limitCombatRegeneration(ServerPlayer player, CallbackInfo ci) {
		// #44: dead/removed players must not keep food/starvation progress.
		// #46: a downed player is alive at floor health but must also pause food,
		// saturation and regeneration until revived or killed. Both gates cancel at
		// HEAD; neither may replace the other.
		if (!player.isAlive() || player.isDeadOrDying() || player.getHealth() <= 0.0F
				|| dev.g2xmc.combat.Downed.isDowned(player)) {
			FoodTimers.forget(player.getUUID());
			ci.cancel();
			return;
		}
		UUID id = player.getUUID();
		boolean combat = CombatState.isActive(id);
		boolean exitWindow = !combat && CombatSession.withinExitRegenWindow(player);
		int mode = combat ? MODE_COMBAT : exitWindow ? MODE_EXIT_WINDOW : FoodTimers.MODE_VANILLA;
		if (mode == FoodTimers.MODE_VANILLA) {
			// Return the vanilla timer with only the starvation phase it earned while
			// starving. Handing back regeneration or starvation progress here would let
			// the vanilla fast branch cash it in on the next tick (PR #39 review).
			if (FoodTimers.tracked(id)) {
				this.tickTimer = this.foodLevel <= 0 ? FoodTimers.starvation(id) : 0;
			}
			FoodTimers.forget(id);
			return;
		}
		int previous = FoodTimers.mode(id);
		if (previous != mode) {
			// Regeneration never survives a state change: progress from one interval is
			// not valid for the next one. Starvation does: taking over from vanilla seeds
			// it from the vanilla timer, but a G2 -> G2 switch (combat <-> exit window)
			// must keep the phase FoodTimers already holds. The vanilla field is parked
			// at zero while G2 owns the tick, so re-seeding from it there reset the phase
			// to zero (review of 8dbde9a).
			int starvation;
			if (previous == FoodTimers.MODE_VANILLA) {
				starvation = this.foodLevel <= 0 ? this.tickTimer : 0;
			} else {
				starvation = FoodTimers.starvation(id);
			}
			FoodTimers.start(id, mode, starvation);
			this.tickTimer = 0;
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
			// Eating back to 18+ abandons the starvation phase. Vanilla's shared timer
			// is reset by its own regen branch; with the split counters the phase would
			// otherwise survive and a later empty bar would start at 79, not 0
			// (review of 49b5d01).
			FoodTimers.setStarvation(id, 0);
			// Saturation fast regeneration is deliberately skipped in both states.
			int progress = FoodTimers.regen(id) + 1;
			if (progress >= interval) {
				player.heal((float) GearChannelMath.incomingHealing(1.0F,
						GearBonus.value(player, GearChannelMath.HEALING_RECEIVED)));
				((FoodData) (Object) this).addExhaustion(6.0F);
				progress = 0;
			}
			FoodTimers.setRegen(id, progress);
		} else if (this.foodLevel <= 0) {
			// Starvation interrupts an in-flight regeneration: progress earned before the
			// bar emptied must not resume once the player eats again (review of 8dbde9a).
			FoodTimers.setRegen(id, 0);
			// Vanilla phase: the starvation counter, seeded from the vanilla timer and
			// advanced with the same 80-tick interval.
			int starving = FoodTimers.starvation(id) + 1;
			if (starving >= 80) {
				Difficulty difficulty = player.level().getDifficulty();
				if (player.getHealth() > 10.0F || difficulty == Difficulty.HARD
						|| player.getHealth() > 1.0F && difficulty == Difficulty.NORMAL) {
					player.hurtServer(player.level(), player.damageSources().starve(), 1.0F);
				}
				starving = 0;
			}
			FoodTimers.setStarvation(id, starving);
		} else {
			FoodTimers.setRegen(id, 0);
			FoodTimers.setStarvation(id, 0);
		}
		if (combat) CombatSession.sampleFood(player, this.exhaustionLevel);
	}

	/** Ticks between food heals in combat: 1 HP per 100 ticks at 20 max health. */
	private static int foodInterval(ServerPlayer player) {
		return Math.max(10, (int) Math.ceil(2000.0 / Math.max(1.0, player.getMaxHealth())));
	}
}
