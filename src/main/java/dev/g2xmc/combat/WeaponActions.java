package dev.g2xmc.combat;

import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Components;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;

/**
 * The single implementation of "fire one shot" and "reload".
 *
 * <p>Both entry points use it: {@link GunItem} when the gun is held in a hand
 * (legacy behaviour) and {@link WeaponSlots} when the gun lives in a combat-mode
 * weapon slot. Keeping one copy means a balancing change cannot make the two
 * paths drift apart, which is the same reason {@link Hitscan} is the only
 * damage path.
 */
public final class WeaponActions {
	private WeaponActions() {
	}

	/**
	 * Fires one round.
	 *
	 * @param rateLimited {@code true} when the caller already enforces
	 *                    {@code fire_rate_ticks} server-side (combat mode). The
	 *                    held-item path relies on vanilla item cooldowns instead.
	 * @return {@code true} when a round was actually consumed
	 */
	public static boolean shoot(ServerLevel level, ServerPlayer player, ItemStack stack, WeaponDefinition def,
			boolean rateLimited) {
		return shoot(level, player, stack, def, rateLimited, -1);
	}

	/**
	 * Fires one round from a specific weapon slot.
	 *
	 * @param slot the combat weapon slot, which carries the aim state; {@code -1}
	 *             for the held-item path (hip fire only)
	 */
	public static boolean shoot(ServerLevel level, ServerPlayer player, ItemStack stack, WeaponDefinition def,
			boolean rateLimited, int slot) {
		// A staggered player (full pain bar) cannot fire until it drains. Checked
		// here because this is the single fire implementation both paths use.
		if (CombatState.isActive(player.getUUID()) && CombatResources.isStunned(player)) {
			player.sendOverlayMessage(Component.literal("忍痛满条 — 硬直中"));
			return false;
		}
		WeaponDefinition.Mc mc = def.mc();
		int rounds = stack.getOrDefault(G2Components.MAGAZINE, 0);
		if (rounds <= 0) {
			level.playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS,
					0.4f, 1.8f);
			player.sendSystemMessage(Component.literal("弹匣已空（潜行 + 右键换弹）"));
			player.getCooldowns().addCooldown(stack, mc.emptyMagazineCooldownTicks());
			return false;
		}

		if (!rateLimited) {
			player.getCooldowns().addCooldown(stack, mc.fireRateTicks());
		}
		stack.set(G2Components.MAGAZINE, rounds - 1);
		player.sendOverlayMessage(Component.literal("弹匣 " + (rounds - 1) + "/" + mc.magazine()));

		PlayerProfile profile = Profiles.get(player);
		CharacterState state = profile.current();
		// Gun damage comes from the INT channel in stats.json (INT is the gun stat;
		// the earlier STR x4% slice formula contradicted that table).
		var stats = dev.g2xmc.player.EffectiveStats.of(player, state);
		float finalDamage = (float) dev.g2xmc.stats.StatMath.scale(mc.damage(),
				dev.g2xmc.stats.StatMath.channel(stats, dev.g2xmc.stats.StatChannel.GUN_DAMAGE_PERCENT));
		// Talent channels (decoded originals, see TalentModifiers).
		var talents = dev.g2xmc.talent.TalentModifiers.forCharacter(state);
		finalDamage = (float) dev.g2xmc.talent.TalentModifiers.scale(finalDamage,
				talents.getOrDefault(dev.g2xmc.talent.TalentModifiers.Channel.GUN_DAMAGE, 0.0));

		// Spread: hip fire uses the weapon's plain cone; a weapon fired from a slot
		// resolves through the aim state, which also removes it entirely once the
		// sights are fully up and the player is standing still.
		double spread = slot >= 0 && CombatState.isActive(player.getUUID())
				? AimState.spread(player, slot, mc)
				: mc.spreadDegrees();
		spread = dev.g2xmc.talent.TalentModifiers.scale(spread,
				talents.getOrDefault(dev.g2xmc.talent.TalentModifiers.Channel.GUN_SPREAD, 0.0));

		Hitscan.fire(player, finalDamage, mc.range(), mc.noise(), spread, mc.armourPierce());
		// The kick is applied after the shot so the round uses the aim the player
		// had when the trigger was pulled.
		if (CombatState.isActive(player.getUUID())) {
			Recoil.apply(player, mc);
		}
		return true;
	}

	/**
	 * Refills the magazine from the weapon's own reserve.
	 *
	 * <p>The held-item path; combat mode passes its slot so the sidearm slot and
	 * the unlimited-reserve guns behave correctly (see {@link WeaponReserve}).
	 *
	 * @return {@code true} when the magazine was refilled
	 */
	public static boolean reload(ServerLevel level, ServerPlayer player, ItemStack stack, WeaponDefinition def) {
		return reload(level, player, stack, def, -1);
	}

	/**
	 * Refills the magazine from the weapon's own reserve.
	 *
	 * <p>PLAN.md section 8.5: reserves are per weapon, the sidearm never runs out,
	 * and a swap refunds "1% (rounded up) less". The refund happens here because
	 * this is the only place a partial magazine physically returns to the reserve:
	 * the rounds left in the magazine are dumped back (minus the rounding rule)
	 * and a full magazine is drawn, so topping up after every shot costs 1% of
	 * what was in the magazine.
	 *
	 * <p>Failure is a no-op: nothing is refunded or withdrawn unless the whole
	 * reload can be paid for, so a refused reload cannot be used to launder rounds.
	 *
	 * @param slot the combat weapon slot ({@code -1} for the held-item path)
	 */
	public static boolean reload(ServerLevel level, ServerPlayer player, ItemStack stack, WeaponDefinition def,
			int slot) {
		WeaponDefinition.Mc mc = def.mc();
		int rounds = stack.getOrDefault(G2Components.MAGAZINE, 0);
		if (rounds >= mc.magazine()) {
			player.sendSystemMessage(Component.literal("弹匣已满（" + rounds + "/" + mc.magazine() + "）"));
			return false;
		}
		if (!topUp(player, stack, def, slot)) {
			return false;
		}
		if (mc.reloadTicks() > 0) {
			// Reload-time talents scale the cooldown, not the magazine count.
			double reloadBonus = dev.g2xmc.talent.TalentModifiers.value(
					Profiles.get(player).current(), dev.g2xmc.talent.TalentModifiers.Channel.RELOAD_TIME);
			int ticks = (int) Math.max(1,
					Math.round(dev.g2xmc.talent.TalentModifiers.scale(mc.reloadTicks(), reloadBonus)));
			player.getCooldowns().addCooldown(stack, ticks);
		}
		level.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.7f, 0.8f);
		NoiseBus.emit(level, player.position(), NoiseKind.RELOAD, 0.5);
		return true;
	}

	/**
	 * Moves rounds from the reserve into the magazine.
	 *
	 * <p>Computes the whole transaction before touching the stack: refund the
	 * partial magazine (with the 1% loss), then check the reserve can cover a full
	 * magazine. Only then is anything written, so a failed reload leaves the
	 * magazine and the reserve exactly as they were.
	 */
	private static boolean topUp(ServerPlayer player, ItemStack stack, WeaponDefinition def,
			int slot) {
		WeaponDefinition.Mc mc = def.mc();
		boolean creative = player.getAbilities().instabuild;
		int rounds = stack.getOrDefault(G2Components.MAGAZINE, 0);
		boolean unlimited = WeaponReserve.unlimited(def, slot);

		// A creative player reloads for free, exactly like an unlimited reserve.
		if (creative || unlimited) {
			stack.set(G2Components.MAGAZINE, mc.magazine());
			player.sendOverlayMessage(Component.literal(
					"已换弹 " + mc.magazine() + "/" + mc.magazine() + "  " + WeaponReserve.describe(def, stack, slot)));
			return true;
		}

		int refunded = WeaponReserve.refund(rounds);
		int cap = WeaponReserve.capacity(def);
		int reserveAfterRefund = Math.min(cap, WeaponReserve.of(stack) + refunded);
		if (reserveAfterRefund < mc.magazine()) {
			player.sendSystemMessage(Component.literal("备弹不足：需要 " + mc.magazine()
					+ "，换回 " + refunded + " 后持有 " + reserveAfterRefund));
			return false;
		}
		WeaponReserve.set(stack, reserveAfterRefund - mc.magazine());
		stack.set(G2Components.MAGAZINE, mc.magazine());
		player.sendOverlayMessage(Component.literal("已换弹 " + mc.magazine() + "/" + mc.magazine()
				+ "  " + WeaponReserve.describe(def, stack, slot)));
		return true;
	}
}
