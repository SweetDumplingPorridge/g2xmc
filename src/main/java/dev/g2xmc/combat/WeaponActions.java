package dev.g2xmc.combat;

import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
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
		if (EmergencyTreatment.busy(player) || CombatEating.isEating(player)) return false;
		// A staggered player (full pain bar) cannot fire until it drains. Checked
		// here because this is the single fire implementation both paths use.
		if (CombatState.isActive(player.getUUID()) && CombatResources.isStunned(player)) {
			player.sendOverlayMessage(Component.literal("忍痛满条 — 硬直中"));
			return false;
		}
		WeaponDefinition.Mc mc = def.mc();
		if (ExclusiveSidearms.isExclusiveWeapon(def.id()) && (slot != WeaponLoadout.SIDEARM
				|| !ExclusiveSidearms.isOwner(Profiles.get(player).active, stack))) return false;
		WeaponAttachments attachments = WeaponAttachments.of(stack);
		var effects = AttachmentEffects.resolve(player, def.id(), attachments);
		if (!normalizeMagazine(player, stack, def)) return false;
		int rounds = stack.getOrDefault(G2Components.MAGAZINE, 0);
		int capacity = effects.magazineCapacity(player, mc.magazine());
		boolean unlimited = ShootingPassives.tenUnlimited(player, def.id());
		if (rounds <= 0 && !unlimited) {
			level.playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS,
					0.4f, 1.8f);
			player.sendSystemMessage(Component.literal("弹匣已空（潜行 + 右键换弹）"));
			player.getCooldowns().addCooldown(stack, mc.emptyMagazineCooldownTicks());
			return false;
		}

		boolean camera = ExclusiveSidearms.CAMERA.equals(def.id());
		if (camera && !dev.g2xmc.skill.AyaKit.camera(player)) return false;
		if (!rateLimited) {
			player.getCooldowns().addCooldown(stack, Math.max(1, (int)Math.round(mc.fireRateTicks() / effects.fireRateWithGear(player))));
		}
		if (unlimited) {
			player.sendOverlayMessage(Component.literal("弹匣 ∞/" + capacity));
		} else {
			stack.set(G2Components.MAGAZINE, rounds - 1);
			player.sendOverlayMessage(Component.literal("弹匣 " + (rounds - 1) + "/" + capacity));
		}

		if (camera) return true;
		PlayerProfile profile = Profiles.get(player);
		CharacterState state = profile.current();
		// Gun damage comes from the INT channel in stats.json (INT is the gun stat;
		// the earlier STR x4% slice formula contradicted that table).
		var stats = dev.g2xmc.player.EffectiveStats.of(player, state);
		float finalDamage = (float) dev.g2xmc.stats.StatMath.scale(mc.damage(),
				dev.g2xmc.stats.StatMath.channel(stats, dev.g2xmc.stats.StatChannel.GUN_DAMAGE_PERCENT)
						+ dev.g2xmc.talent.TalentModifiers.value(state,
								dev.g2xmc.stats.StatChannel.GUN_DAMAGE_PERCENT));

		// Spread: hip fire uses the weapon's plain cone; a weapon fired from a slot
		// resolves through the aim state, which also removes it entirely once the
		// sights are fully up and the player is standing still.
		double spread = spreadDegrees(player, stack, mc, slot);
		spread = dev.g2xmc.stats.StatMath.scale(spread,
				dev.g2xmc.stats.StatMath.channel(stats, dev.g2xmc.stats.StatChannel.GUN_SPREAD_PERCENT)
						+ dev.g2xmc.talent.TalentModifiers.value(state,
								dev.g2xmc.stats.StatChannel.GUN_SPREAD_PERCENT));
		double range = dev.g2xmc.stats.StatMath.scale(mc.range(),
				dev.g2xmc.stats.StatMath.channel(stats, dev.g2xmc.stats.StatChannel.GUN_RANGE_PERCENT)
						+ dev.g2xmc.talent.TalentModifiers.value(state,
								dev.g2xmc.stats.StatChannel.GUN_RANGE_PERCENT));

		// Resolve the cartridge and part modifiers after base stats. The separate
		// acoustic multiplier remains visible in the noise diagnostic.
		var ammo = WeaponReserve.active(stack);
		Hitscan.fire(player, finalDamage * ammoDamage(player, ammo) * (float) effects.damageScale(),
				range * effects.rangeScaleWithGear(player), mc.noise() * effects.noiseScale(), attachments.noiseMultiplier(), spread * effects.spreadScale(),
				ammo == AmmoKind.AP ? 1.0 : ammo == AmmoKind.HP ? 0.0 : mc.armourPierce(), ammo, effects.critChanceBonus(),
				effects.critDamage() + ShootingPassives.critDamageBonus(player, attachments));
		// The kick is applied after the shot so the round uses the aim the player
		// had when the trigger was pulled.
		if (CombatState.isActive(player.getUUID())) {
			Recoil.apply(player, effects.recoil(mc));
		}
		return true;
	}

	/**
	 * Cone half-angle in degrees for the next shot from {@code stack}, attachments
	 * included.
	 *
	 * <p>Kept as one named function so the shot, the tests and any future install
	 * UI read the same rule: hip fire is always {@code mc.spreadDegrees()} (an
	 * optic may not tighten it), and only the aimed cone is scaled — by the optic
	 * on this stack. {@code slot < 0} is the held-item path, which has no aim state
	 * at all and therefore always hip-fires.
	 */
	public static double spreadDegrees(ServerPlayer player, ItemStack stack, WeaponDefinition.Mc mc, int slot) {
		if (slot < 0 || !CombatState.isActive(player.getUUID())) {
			return mc.spreadDegrees();
		}
		return AimState.spread(player, slot, mc, WeaponAttachments.of(stack).adsSpreadMultiplier());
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
	 * <p>PLAN.md section 8.5: reserves are per weapon, the sidearm never runs out.
	 * A reload draws only the <em>missing</em> rounds, so a partial magazine is
	 * topped up rather than dumped. The lossy conversion is the unload
	 * ({@link WeaponReserve#unload}), which the owner defined as the only path that
	 * turns rounds back into material; charging the 1% here as well would tax the
	 * same rounds twice.
	 *
	 * <p>Finite reserves supply as many rounds as remain. No rounds are created
	 * when the reserve runs short.
	 *
	 * @param slot the combat weapon slot ({@code -1} for the held-item path)
	 */
	public static boolean reload(ServerLevel level, ServerPlayer player, ItemStack stack, WeaponDefinition def,
			int slot) {
		if (EmergencyTreatment.busy(player) || CombatEating.isEating(player)) return false;
		WeaponDefinition.Mc mc = def.mc();
		var effects = AttachmentEffects.resolve(player, def.id(), WeaponAttachments.of(stack));
		if (ExclusiveSidearms.REVOLVE.equals(def.id()) || (ExclusiveSidearms.CAMERA.equals(def.id())
				&& (slot != WeaponLoadout.SIDEARM || !ExclusiveSidearms.isOwner(Profiles.get(player).active, stack)))) {
			player.sendSystemMessage(Component.literal("双左轮自动回弹，无法主动换弹"));
			return false;
		}
		if (!normalizeMagazine(player, stack, def)) return false;
		int rounds = stack.getOrDefault(G2Components.MAGAZINE, 0);
		int capacity = effects.magazineCapacity(player, mc.magazine());
		if (rounds >= capacity) {
			player.sendSystemMessage(Component.literal("弹匣已满（" + rounds + "/" + capacity + "）"));
			return false;
		}
		if (!topUp(player, stack, def, slot)) {
			return false;
		}
		int ticks = reloadTicks(player, mc, effects);
		if (ticks > 0) {
			player.getCooldowns().addCooldown(stack, ticks);
		}
		level.playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.7f, 0.8f);
		// The same bus entry as a shot (S5, D94), with the factor left at exactly 1.0:
		// a muzzle suppressor quiets the report of a shot, not the magazine going in.
		// The reload is therefore *not* suppressed in this slice — recorded as DEFERRED
		// in D94 so a later stealth/audio pass has one place to change.
		NoiseBus.emit(level, NoiseEvent.ofPlayer(player, NoiseKind.RELOAD, 0.5));
		ShootingPassives.onReloadCompleted(player);
		return true;
	}

	/** Server-authoritative reload cooldown for tests and the reload path. */
	public static int reloadTicks(ServerPlayer player, WeaponDefinition.Mc mc, AttachmentEffects effects) {
		if (mc.reloadTicks() <= 0) {
			return 0;
		}
		var state = Profiles.get(player).current();
		double reloadBonus = dev.g2xmc.stats.StatMath.channel(
				dev.g2xmc.player.EffectiveStats.of(player, state),
				dev.g2xmc.stats.StatChannel.RELOAD_TIME_PERCENT)
				+ dev.g2xmc.talent.TalentModifiers.value(state,
						dev.g2xmc.stats.StatChannel.RELOAD_TIME_PERCENT);
		double timeScale = effects.reloadScale() * ShootingPassives.reloadTimeScale(player);
		return (int) Math.max(1,
				Math.round(dev.g2xmc.stats.StatMath.scale(mc.reloadTicks() * timeScale, reloadBonus)));
	}

	/**
	 * Moves displaced rounds to the reserve when all of them fit; otherwise keeps
	 * the existing magazine stock untouched so firing is not blocked and no round
	 * is swallowed. Reload still stops at the current capacity.
	 */
	static boolean normalizeMagazine(ServerPlayer player, ItemStack stack, WeaponDefinition def) {
		int rounds = stack.getOrDefault(G2Components.MAGAZINE, 0);
		int capacity = AttachmentEffects.resolve(player, def.id(), WeaponAttachments.of(stack))
				.magazineCapacity(player, def.mc().magazine());
		if (rounds <= capacity) return rounds >= 0;
		int surplus = rounds - capacity;
		if (surplus > WeaponReserve.capacity(player, def, stack) - WeaponReserve.of(stack)) return true;
		WeaponReserve.set(stack, WeaponReserve.of(stack) + surplus);
		stack.set(G2Components.MAGAZINE, capacity);
		return true;
	}

	/**
	 * Moves the missing rounds from the reserve into the magazine.
	 *
	 * <p>Checks the whole transaction before touching the stack, so a failed reload
	 * leaves the magazine and the reserve exactly as they were.
	 */
	private static boolean topUp(ServerPlayer player, ItemStack stack, WeaponDefinition def,
			int slot) {
		WeaponDefinition.Mc mc = def.mc();
		var effects = AttachmentEffects.resolve(player, def.id(), WeaponAttachments.of(stack));
		boolean creative = player.getAbilities().instabuild;
		int rounds = stack.getOrDefault(G2Components.MAGAZINE, 0);
		int capacity = effects.magazineCapacity(player, mc.magazine());
		int needed = capacity - rounds;
		if (rounds == 0 && WeaponReserve.unlimited(def, slot) && WeaponReserve.of(stack) == 0) {
			WeaponReserve.select(stack, AmmoKind.DEF);
		}
		boolean unlimited = WeaponReserve.unlimited(def, slot, stack);
		if (!creative && !unlimited && WeaponReserve.of(stack) > 0)
			needed = Math.min(needed, WeaponReserve.of(stack));

		// A creative player reloads for free, exactly like an unlimited reserve.
		if (creative || unlimited) {
			stack.set(G2Components.MAGAZINE, capacity);
			player.sendOverlayMessage(Component.literal(
					"已换弹 " + capacity + "/" + capacity + "  " + WeaponReserve.describe(player, def, stack, slot)));
			return true;
		}

		if (WeaponReserve.of(stack) < needed) {
			player.sendSystemMessage(Component.literal("备弹不足：需要 " + needed
					+ "，持有 " + WeaponReserve.of(stack)));
			return false;
		}
		WeaponReserve.set(stack, WeaponReserve.of(stack) - needed);
		stack.set(G2Components.MAGAZINE, rounds + needed);
		player.sendOverlayMessage(Component.literal("已换弹 " + (rounds + needed) + "/" + capacity
				+ "  " + WeaponReserve.describe(player, def, stack, slot)));
		return true;
	}

	static float ammoDamage(ServerPlayer player, AmmoKind ammo) {
		float factor = dev.g2xmc.data.AmmoPressRules.damage(ammo);
		if (factor <= 1) return factor;
		return (float) (factor + (factor - 1) * dev.g2xmc.talent.TalentModifiers.effect(player,
				"S_19_S_bullet_effect_gain%"));
	}
}
