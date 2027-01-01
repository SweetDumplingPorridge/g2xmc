package dev.g2xmc.combat;

import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/**
 * The single implementation of "fire one shot" and "reload".
 *
 * <p>Both the combat weapon slots ({@link WeaponSlots}) and direct/debug callers
 * use it. A gun lives as a {@link GunState} in the player's armory and loadout,
 * never as a held item, so the main-hand path is gone. Keeping one copy means a
 * balancing change cannot make two paths drift apart, which is the same reason
 * {@link Hitscan} is the only damage path.
 */
public final class WeaponActions {
	private WeaponActions() {
	}

	/**
	 * Fires one round.
	 *
	 * @param rateLimited {@code true} when the caller already enforces the fire
	 *                    cadence server-side (combat mode); kept for callers that
	 *                    predate the slot parameter
	 * @return {@code true} when a round was actually consumed
	 */
	public static boolean shoot(ServerLevel level, ServerPlayer player, GunState gun, WeaponDefinition def,
			boolean rateLimited) {
		return shoot(level, player, gun, def, rateLimited, -1);
	}

	/**
	 * Fires one round from a specific weapon slot.
	 *
	 * @param slot the combat weapon slot, which carries the aim state; {@code -1}
	 *             for direct/debug calls
	 */
	public static boolean shoot(ServerLevel level, ServerPlayer player, GunState gun, WeaponDefinition def,
			boolean rateLimited, int slot) {
		return shoot(level, player, gun, def, rateLimited, slot, 0);
	}

	static boolean shoot(ServerLevel level, ServerPlayer player, GunState gun, WeaponDefinition def,
			boolean rateLimited, int slot, int shoulder) {
		if (gun == null || gun.isEmpty() || def == null || !gun.model().equals(def.id())) return false;
		if (!sameGunInSlot(player, gun, slot)) return false;
		if (EmergencyTreatment.busy(player) || CombatEating.isEating(player)) return false;
		if (CombatState.isActive(player.getUUID()) && ActionGate.actionsLocked(player)) return false;
		// A staggered player (full pain bar) cannot fire until it drains. Checked
		// here because this is the single fire implementation.
		if (CombatState.isActive(player.getUUID()) && CombatResources.isStunned(player)) {
			player.sendOverlayMessage(Component.literal("忍痛满条 — 硬直中"));
			return false;
		}
		WeaponDefinition.Mc mc = def.mc();
		if (ExclusiveSidearms.isExclusiveWeapon(def.id()) && (slot != WeaponLoadout.SIDEARM
				|| !ExclusiveSidearms.isOwner(Profiles.get(player).active, gun))) return false;
		WeaponAttachments attachments = WeaponAttachments.of(gun);
		var effects = AttachmentEffects.resolve(player, def.id(), attachments);
		if (!normalizeMagazine(player, gun, def)) return false;
		int rounds = gun.magazine();
		int capacity = effects.magazineCapacity(player, mc.magazine(), gun);
		boolean unlimited = ShootingPassives.tenUnlimited(player, def.id());
		if (rounds <= 0 && !unlimited) {
			if ("light_pistol".equals(def.id())) WeaponSounds.Skill.PISTOL_DRY.play(player);
			else level.playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS,
					0.4f, 1.8f);
			player.sendSystemMessage(Component.literal("弹匣已空"));
			return false;
		}

		boolean camera = ExclusiveSidearms.CAMERA.equals(def.id());
		int cost = unlimited ? 1 : GunTalents.rounds(player, rounds);
		var muzzle = slot >= 0 && !unlimited && CombatState.isActive(player.getUUID())
				? WeaponAimState.advanceOnce(player, gun, slot, shoulder) : null;
		if (camera && !dev.g2xmc.skill.AyaKit.camera(player, cost == 2, shoulder, muzzle)) return false;
		if (camera && muzzle != null) WeaponAimState.fired(player, Hitscan.preview(player, muzzle).point());
		if (unlimited) {
			player.sendOverlayMessage(Component.literal("弹匣 ∞/" + capacity));
		} else {
			gun.setMagazine(rounds - cost);
			player.sendOverlayMessage(Component.literal("弹匣 " + (rounds - cost) + "/" + capacity));
		}

		if (camera) {
			if (CombatState.isActive(player.getUUID())) Recoil.apply(player, effects.recoil(player, mc));
			return true;
		}
		PlayerProfile profile = Profiles.get(player);
		CharacterState state = profile.current();
		// Gun damage comes from the INT channel in stats.json (INT is the gun stat;
		// the earlier STR x4% slice formula contradicted that table).
		var stats = dev.g2xmc.player.EffectiveStats.of(player, state);
		float finalDamage = (float) dev.g2xmc.stats.StatMath.scale(mc.damage(),
				dev.g2xmc.stats.StatMath.channel(stats, dev.g2xmc.stats.StatChannel.GUN_DAMAGE_PERCENT)
						+ dev.g2xmc.talent.TalentModifiers.value(state,
								dev.g2xmc.stats.StatChannel.GUN_DAMAGE_PERCENT));

		Ballistics cone = ballistics(player, gun, slot, state, stats, effects);

		// Resolve the cartridge and part modifiers after base stats. The separate
		// acoustic multiplier remains visible in the noise diagnostic.
		var ammo = WeaponReserve.active(gun);
		finalDamage *= (float) GunTalents.shot(player, gun, rounds, capacity, cost);
		Hitscan.fireWithFalloff(player, finalDamage * ammoDamage(player, ammo) * (float) effects.damageScale(),
				cone.maxRange(), mc.noise() * effects.noiseScale(), attachments.noiseMultiplier(), cone.halfAngle(),
				ammo == AmmoKind.AP ? 1.0 : ammo == AmmoKind.HP ? 0.0 : mc.armourPierce(), ammo, effects.critChanceBonus(),
				effects.critDamage() + ShootingPassives.critDamageBonus(player, attachments), shoulder, muzzle);
		WeaponSounds.shot(player, gun);
		// The kick is applied after the shot so the round uses the aim the player
		// had when the trigger was pulled.
		if (CombatState.isActive(player.getUUID())) {
			Recoil.apply(player, effects.recoil(player, mc));
		}
		return true;
	}

	/** Shared by the actual shot and the server's range / dispersion display. */
	public record Ballistics(double halfAngle, double maxRange) {
		public double effectiveRange() {
			return dev.g2xmc.data.GameplayData.rangeModel().effectiveRange(maxRange);
		}
	}

	public static Ballistics ballistics(ServerPlayer player, GunState gun, int slot) {
		var state = Profiles.get(player).current();
		return ballistics(player, gun, slot, state, dev.g2xmc.player.EffectiveStats.of(player, state),
				AttachmentEffects.resolve(player, gun.model(), gun.attachments()));
	}

	private static Ballistics ballistics(ServerPlayer player, GunState gun, int slot,
			CharacterState state, java.util.Map<String, Integer> stats, AttachmentEffects effects) {
		var mc = gun.definition().mc();
		// Spread: hip fire uses the weapon's plain cone; a weapon fired from a slot
		// resolves through the aim state, which also removes it entirely once the
		// sights are fully up and the player is standing still.
		double spread = spreadDegrees(player, gun, mc, slot);
		spread = dev.g2xmc.stats.StatMath.scale(spread,
				dev.g2xmc.stats.StatMath.channel(stats, dev.g2xmc.stats.StatChannel.GUN_SPREAD_PERCENT)
						+ dev.g2xmc.talent.TalentModifiers.value(state,
								dev.g2xmc.stats.StatChannel.GUN_SPREAD_PERCENT));
		double range = dev.g2xmc.stats.StatMath.scale(mc.range(),
				dev.g2xmc.stats.StatMath.channel(stats, dev.g2xmc.stats.StatChannel.GUN_RANGE_PERCENT)
						+ dev.g2xmc.talent.TalentModifiers.value(state,
								dev.g2xmc.stats.StatChannel.GUN_RANGE_PERCENT));
		double baseRange = range * effects.rangeScaleWithGear(player);
		return new Ballistics(spread * effects.spreadScale() * (1 - GunTalents.teamSupport(player)), baseRange);
	}

	/**
	 * Cone half-angle in degrees for the next shot from {@code gun}, attachments
	 * included.
	 *
	 * <p>Hip fire is always {@code mc.spreadDegrees()} (an optic may not tighten
	 * it), and only the aimed cone is scaled — by the optic on this gun.
	 * {@code slot < 0} has no aim state at all and therefore always hip-fires.
	 */
	public static double spreadDegrees(ServerPlayer player, GunState gun, WeaponDefinition.Mc mc, int slot) {
		if (slot < 0 || !CombatState.isActive(player.getUUID())) {
			return mc.spreadDegrees();
		}
		return AimState.spread(player, slot, mc, WeaponAttachments.of(gun).adsSpreadMultiplier());
	}

	/**
	 * Refills the magazine from the gun's own reserve.
	 *
	 * @return {@code true} when the magazine was refilled
	 */
	public static boolean reload(ServerLevel level, ServerPlayer player, GunState gun, WeaponDefinition def) {
		return reload(level, player, gun, def, -1);
	}

	/**
	 * Refills the magazine from the gun's own reserve.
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
	 * @param slot the combat weapon slot ({@code -1} for direct/debug calls)
	 */
	public static boolean reload(ServerLevel level, ServerPlayer player, GunState gun, WeaponDefinition def,
			int slot) {
		return reload(level, player, gun, def, slot, false);
	}

	static boolean reload(ServerLevel level, ServerPlayer player, GunState gun, WeaponDefinition def,
			int slot, boolean singleShell) {
		if (gun == null || gun.isEmpty() || def == null || !gun.model().equals(def.id())) return false;
		if (!sameGunInSlot(player, gun, slot)) return false;
		if (EmergencyTreatment.busy(player) || CombatEating.isEating(player)) return false;
		if (CombatState.isActive(player.getUUID()) && ActionGate.actionsLocked(player)) return false;
		WeaponDefinition.Mc mc = def.mc();
		var effects = AttachmentEffects.resolve(player, def.id(), WeaponAttachments.of(gun));
		if (ExclusiveSidearms.REVOLVE.equals(def.id()) || (ExclusiveSidearms.CAMERA.equals(def.id())
				&& (slot != WeaponLoadout.SIDEARM || !ExclusiveSidearms.isOwner(Profiles.get(player).active, gun)))) {
			player.sendSystemMessage(Component.literal("双左轮自动回弹，无法主动换弹"));
			return false;
		}
		int before = gun.magazine();
		if (!normalizeMagazine(player, gun, def)) return false;
		int rounds = gun.magazine();
		int capacity = reloadCapacity(player, gun, effects);
		if (before != rounds || rounds >= capacity) {
			player.sendSystemMessage(Component.literal("弹匣已满（" + rounds + "/" + capacity + "）"));
			return false;
		}
		// Completing a reload re-checks the owner, slot and gun instance before
		// moving any rounds, so a stale action can never replenish a gun that left.
		if (!sameGunInSlot(player, gun, slot)) return false;
		if (ExclusiveSidearms.isExclusiveWeapon(def.id())
				&& (slot != WeaponLoadout.SIDEARM
						|| !ExclusiveSidearms.isOwner(Profiles.get(player).active, gun))) return false;
		if (!topUp(player, gun, def, slot, singleShell)) {
			return false;
		}
		// The same bus entry as a shot (S5, D94), with the factor left at exactly 1.0:
		// a muzzle suppressor quiets the report of a shot, not the magazine going in.
		// The reload is therefore *not* suppressed in this slice — recorded as DEFERRED
		// in D94 so a later stealth/audio pass has one place to change.
		NoiseBus.emit(level, NoiseEvent.ofPlayer(player, NoiseKind.RELOAD, 0.5));
		// Repeated insertions belong to one reload. Only the last shell earns the passive.
		if (!singleShell || !canInsertShell(player, gun, slot)) ShootingPassives.onReloadCompleted(player);
		return true;
	}

	static boolean canInsertShell(ServerPlayer player, GunState gun, int slot) {
		if (!"shotgun".equals(gun.model())) return false;
		var effects = AttachmentEffects.resolve(player, gun.model(), gun.attachments());
		return gun.magazine() < reloadCapacity(player, gun, effects)
				&& (player.getAbilities().instabuild || WeaponReserve.unlimited(gun.definition(), slot, gun)
						|| WeaponReserve.of(gun) > 0);
	}

	// The stored count includes the chamber. Empty reloads load only a magazine.
	static int reloadCapacity(ServerPlayer player, GunState gun, AttachmentEffects effects) {
		int base = effects.magazineCapacity(player, gun.definition().mc().magazine(), gun);
		return base + (gun.magazine() > 0 && hasChamber(gun) ? 1 : 0);
	}

	private static boolean hasChamber(GunState gun) {
		return !"shotgun".equals(gun.model()) && !ExclusiveSidearms.isExclusiveWeapon(gun.model());
	}

	/** Base time for a tactical reload, before the empty-weapon action. */
	public static int reloadTicks(ServerPlayer player, WeaponDefinition.Mc mc, AttachmentEffects effects) {
		if (mc.reloadTicks() <= 0) {
			return 0;
		}
		var state = Profiles.get(player).current();
		double reloadBonus = dev.g2xmc.stats.StatMath.channel(
				dev.g2xmc.player.EffectiveStats.of(player, state),
				dev.g2xmc.stats.StatChannel.RELOAD_TIME_PERCENT)
				- dev.g2xmc.talent.TalentModifiers.value(state,
						dev.g2xmc.stats.StatChannel.RELOAD_TIME_PERCENT);
		var gun = GunTalents.active(player);
		if (!gun.isEmpty() && gun.definition() != null && gun.definition().mc().equals(mc))
			reloadBonus -= GunTalents.reload(player, gun, effects.magazineCapacity(player, mc.magazine(), gun));
		double timeScale = effects.reloadScale() * ShootingPassives.reloadTimeScale(player);
		return (int) Math.max(1,
				Math.round(dev.g2xmc.stats.StatMath.scale(mc.reloadTicks() * timeScale, Math.max(-.90, reloadBonus))));
	}

	/**
	 * Moves displaced rounds to the reserve when all of them fit; otherwise keeps
	 * the existing magazine stock untouched so firing is not blocked and no round
	 * is swallowed. Reload still stops at the current capacity.
	 */
	static boolean normalizeMagazine(ServerPlayer player, GunState gun, WeaponDefinition def) {
		int rounds = gun.magazine();
		int capacity = AttachmentEffects.resolve(player, def.id(), WeaponAttachments.of(gun))
				.magazineCapacity(player, def.mc().magazine(), gun);
		if (rounds <= capacity || (hasChamber(gun) && rounds == capacity + 1)) return rounds >= 0;
		if (WeaponReserve.unlimited(def, gun.equippedSlot(), gun)) {
			gun.setMagazine(capacity);
			return true;
		}
		int surplus = rounds - capacity;
		if (surplus > WeaponReserve.capacity(player, def, gun) - WeaponReserve.of(gun)) return true;
		WeaponReserve.set(gun, WeaponReserve.of(gun) + surplus);
		gun.setMagazine(capacity);
		return true;
	}

	/**
	 * Moves the missing rounds from the reserve into the magazine.
	 *
	 * <p>Checks the whole transaction before touching the gun, so a failed reload
	 * leaves the magazine and the reserve exactly as they were.
	 */
	private static boolean topUp(ServerPlayer player, GunState gun, WeaponDefinition def,
			int slot, boolean singleShell) {
		var effects = AttachmentEffects.resolve(player, def.id(), WeaponAttachments.of(gun));
		boolean creative = player.getAbilities().instabuild;
		int rounds = gun.magazine();
		int capacity = reloadCapacity(player, gun, effects);
		int needed = singleShell ? 1 : capacity - rounds;
		if (rounds == 0 && WeaponReserve.unlimited(def, slot) && WeaponReserve.of(gun) == 0) {
			WeaponReserve.select(gun, AmmoKind.DEF);
		}
		boolean unlimited = WeaponReserve.unlimited(def, slot, gun);
		if (!creative && !unlimited && WeaponReserve.of(gun) > 0)
			needed = Math.min(needed, WeaponReserve.of(gun));

		// A creative player reloads for free, exactly like an unlimited reserve.
		if (!creative && !unlimited && WeaponReserve.of(gun) < needed) {
			player.sendSystemMessage(Component.literal("备弹不足：需要 " + needed
					+ "，持有 " + WeaponReserve.of(gun)));
			return false;
		}
		if (!creative && !unlimited) WeaponReserve.set(gun, WeaponReserve.of(gun) - needed);
		gun.setMagazine(rounds + needed);
		player.sendOverlayMessage(Component.literal("已换弹 " + (rounds + needed) + "/" + capacity
				+ "  " + WeaponReserve.describe(player, def, gun, slot)));
		return true;
	}

	/**
	 * True when {@code slot} is a direct call (negative) or the loadout slot still
	 * references this exact gun instance. A stale action must not fire or refill a
	 * gun that has already moved away.
	 */
	private static boolean sameGunInSlot(ServerPlayer player, GunState gun, int slot) {
		if (slot < 0) {
			return true;
		}
		if (slot >= WeaponLoadout.SIZE) {
			return false;
		}
		GunState current = Profiles.get(player).loadout.get(slot);
		if (current == gun) {
			return true;
		}
		return !current.isEmpty() && gun.id() != null && gun.id().equals(current.id());
	}

	static float ammoDamage(ServerPlayer player, AmmoKind ammo) {
		return ammoDamage(ammo, dev.g2xmc.talent.TalentModifiers.effect(player, "S_19_S_bullet_effect_gain%"));
	}

	static float ammoDamage(AmmoKind ammo, double bonus) {
		float factor = dev.g2xmc.data.AmmoPressRules.damage(ammo);
		return factor <= 1 ? factor : (float)(factor + (factor - 1) * bonus);
	}
}
