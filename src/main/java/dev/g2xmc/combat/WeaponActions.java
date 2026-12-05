package dev.g2xmc.combat;

import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Components;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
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
	 * Refills the magazine from the matching ammo item.
	 *
	 * @return {@code true} when the magazine was refilled
	 */
	public static boolean reload(ServerLevel level, ServerPlayer player, ItemStack stack, WeaponDefinition def) {
		WeaponDefinition.Mc mc = def.mc();
		if (mc.reloadTicks() <= 0) {
			// Zero reload time (e.g. the revolver row) is an instant top-up.
			return topUp(level, player, stack, def);
		}
		int rounds = stack.getOrDefault(G2Components.MAGAZINE, 0);
		if (rounds >= mc.magazine()) {
			player.sendSystemMessage(Component.literal("弹匣已满"));
			return false;
		}
		return topUp(level, player, stack, def);
	}

	private static boolean topUp(ServerLevel level, ServerPlayer player, ItemStack stack, WeaponDefinition def) {
		WeaponDefinition.Mc mc = def.mc();
		int rounds = stack.getOrDefault(G2Components.MAGAZINE, 0);
		int needed = mc.magazine() - rounds;
		Item ammo = ammoItem(mc.ammoType());
		int available = countAmmo(player, ammo);
		boolean creative = player.getAbilities().instabuild;
		if (!creative && available < needed) {
			player.sendSystemMessage(Component.literal("弹药不足：需要 " + needed + "，持有 " + available));
			return false;
		}
		if (!creative) {
			consumeAmmo(player, ammo, needed);
		}
		stack.set(G2Components.MAGAZINE, mc.magazine());
		player.sendOverlayMessage(Component.literal("已换弹 " + mc.magazine() + "/" + mc.magazine()));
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
	 * Resolves a weapon's {@code ammo_type} id to an item.
	 *
	 * <p>Returns {@code null} for an unknown id rather than guessing: a typo in
	 * the definition table must not silently fall back to "any ammo works".
	 */
	public static Item ammoItem(String ammoType) {
		Identifier id = Identifier.tryParse(ammoType);
		if (id == null) {
			return null;
		}
		return BuiltInRegistries.ITEM.getValue(id);
	}

	public static int countAmmo(ServerPlayer player, Item ammo) {
		if (ammo == null) {
			return 0;
		}
		int total = 0;
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (stack.is(ammo)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	public static void consumeAmmo(ServerPlayer player, Item ammo, int amount) {
		if (ammo == null) {
			return;
		}
		int left = amount;
		var inventory = player.getInventory();
		for (int i = 0; i < inventory.getContainerSize() && left > 0; i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.is(ammo)) {
				continue;
			}
			int take = Math.min(left, stack.getCount());
			stack.shrink(take);
			left -= take;
		}
	}
}
