package dev.g2xmc.combat;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.talent.TalentModifiers;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.data.AttachmentRules;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.equipment.GearBonus;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * Server-resolved numeric effect of the decoded attachment rules on one shot.
 *
 * <p>Owner-authorized Minecraft adaptation where the original runtime rule is
 * not decoded:
 * <ul>
 *   <li>ratio gains are summed across all eight slots, then applied once as
 *       {@code 1 + sum}; no compounding;</li>
 *   <li>scales are clamped to {@code [0.05, 4.0]}, critical chance to
 *       {@code [0, 1]}, and magazine capacity to at least one round;</li>
 *   <li>{@code shooting_sound_fall_range_gain%} scales the existing noise
 *       strength because this mod has no separate audible-distance field;</li>
 *   <li>{@code shooting_range_fall_weapon_gain%} scales maximum hitscan range
 *       because this mod has no damage-falloff curve;</li>
 *   <li>{@code shooting_Crit_gain%} is added to critical-hit chance.</li>
 * </ul>
 *
 * <p>Melee, movement, stamina and weapon-switch gains are retained in the
 * table but are not shooting effects and are not consumed here.
 */
public record AttachmentEffects(
		double damageScale,
		double spreadScale,
		double recoilScale,
		double reloadScale,
		double noiseScale,
		double rangeScale,
		double critChanceBonus,
		int magazineBonus, double critDamage, double fireRate) {

	public static final double MIN_SCALE = 0.05;
	public static final double MAX_SCALE = 4.0;
	public static final int MAX_MAGAZINE_BONUS = 1000;
	/**
	 * Original worn-gear channels wired to shooting. Owner-authorized MC
	 * adaptation: decoded fractions are applied directly as 1 + raw, scales clamp
	 * to [0.05, 4.0], and capacities round half-up (magazine at least 1, reserve
	 * at least 0).
	 */
	public static final int GEAR_FIRE_RATE_CHANNEL = 2;
	public static final int GEAR_RANGE_CHANNEL = 3;
	public static final int GEAR_MAGAZINE_CHANNEL = 8;
	public static final int GEAR_RESERVE_CHANNEL = 9;

	public static final Set<String> SHOT_KEYS = Set.of(
			"shooting_DMG_weapon_gain%",
			"shooting_spread_gain%",
			"shooting_recoil_gain%",
			"reloading_timer_weapon_gain%",
			"shooting_sound_fall_range_gain%",
			"shooting_range_fall_weapon_gain%",
			"shooting_Crit_gain%",
			"shooting_Crit_Damage_gain%", "shooting_speed_gain%", "mag_max_gain");

	public static final Set<String> NON_SHOT_KEYS = Set.of(
			"melee_damage_gain%",
			"move_speed_all_weapon_gain%",
			"stamina_cost_gain%",
			"switch_weapon_gain%",
			"switch_weapon_last_gain%");

	public static final AttachmentEffects NONE = new AttachmentEffects(
			1.0, 1.0, 1.0, 1.0, 1.0, 1.0, 0.0, 0, 0, 1);

	public AttachmentEffects {
		checkScale(fireRate, "fireRate");
		checkScale(damageScale, "damageScale");
		checkScale(spreadScale, "spreadScale");
		checkScale(recoilScale, "recoilScale");
		checkScale(reloadScale, "reloadScale");
		checkScale(noiseScale, "noiseScale");
		checkScale(rangeScale, "rangeScale");
		if (!Double.isFinite(critChanceBonus) || critChanceBonus < 0.0 || critChanceBonus > 1.0) {
			throw new IllegalArgumentException("critChanceBonus must be in [0, 1]");
		}
		if (magazineBonus < -MAX_MAGAZINE_BONUS || magazineBonus > MAX_MAGAZINE_BONUS) {
			throw new IllegalArgumentException("magazineBonus out of range");
		}
	}

	public static boolean isShotKey(String key) {
		return SHOT_KEYS.contains(key);
	}

	public static double clampScale(double value) {
		return Math.max(MIN_SCALE, Math.min(MAX_SCALE, value));
	}

	/** Resolves the numeric effects for one weapon stack on the server. */
	public static AttachmentEffects resolve(String weaponId, WeaponAttachments attachments) {
		return resolve(weaponId, attachments, false);
	}

	/** Resolves effects with the active character's passive context. */
	public static AttachmentEffects resolve(ServerPlayer player, String weaponId, WeaponAttachments attachments) {
		Objects.requireNonNull(attachments, "attachments");
		boolean ignoreSuppressorPenalties = player != null
				&& ShootingPassives.ignoresSuppressorPenalties(player);
		return resolve(weaponId, attachments, ignoreSuppressorPenalties);
	}

	private static AttachmentEffects resolve(String weaponId, WeaponAttachments attachments,
			boolean ignoreSuppressorPenalties) {
		Objects.requireNonNull(attachments, "attachments");
		if (weaponId == null || weaponId.isBlank() || attachments.isEmpty()) {
			return NONE;
		}

		double damage = 1.0;
		double spread = 1.0;
		double recoil = 1.0;
		double reload = 1.0;
		double noise = 1.0;
		double range = 1.0;
		double crit = 0.0;
		double critical = 0, rate = 1;
		double magazine = 0.0;

		for (AttachmentSlot slot : AttachmentSlot.values()) {
			Optional<Identifier> mounted = attachments.get(slot);
			if (mounted.isEmpty()) {
				continue;
			}
			OptionalInt number = Attachments.originalNumber(mounted.get());
			if (number.isEmpty()) {
				continue;
			}
			boolean suppressor = ignoreSuppressorPenalties && isSuppressor(weaponId, slot, mounted.get());
			for (AttachmentRules.Gain gain : AttachmentRules.gainsFor(weaponId, slot, mounted.get())) {
				switch (gain.key()) {
					case "shooting_DMG_weapon_gain%" -> {
						if (!(suppressor && gain.value() < 0.0)) damage += gain.value();
					}
					case "shooting_spread_gain%" -> spread += gain.value();
					case "shooting_recoil_gain%" -> recoil += gain.value();
					case "reloading_timer_weapon_gain%" -> reload += gain.value();
					case "shooting_sound_fall_range_gain%" -> noise += gain.value();
					case "shooting_range_fall_weapon_gain%" -> {
						if (!(suppressor && gain.value() < 0.0)) range += gain.value();
					}
					case "shooting_Crit_gain%" -> crit += gain.value();
					case "shooting_Crit_Damage_gain%" -> critical += gain.value();
					case "shooting_speed_gain%" -> rate += gain.value();
					case "mag_max_gain" -> magazine += gain.value();
					default -> {
					}
				}
			}
		}

		return new AttachmentEffects(
				clampScale(damage),
				clampScale(spread),
				clampScale(recoil),
				clampScale(reload),
				clampScale(noise),
				clampScale(range),
				Math.max(0.0, Math.min(1.0, crit)),
				(int) Math.max(-MAX_MAGAZINE_BONUS, Math.min(MAX_MAGAZINE_BONUS, Math.rint(magazine))), critical, clampScale(rate));
	}

	/** Final magazine size after the additive count bonus. */
	public int magazineCapacity(int baseCapacity) {
		return Math.max(1, baseCapacity + magazineBonus);
	}

	public int magazineCapacity(ServerPlayer player, int baseCapacity) {
		return magazineCapacity(player, baseCapacity, null);
	}

	public int magazineCapacity(ServerPlayer player, int baseCapacity, GunState gun) {
		int capacity = gearCapacity(magazineCapacity(baseCapacity),
				GearBonus.value(player, GEAR_MAGAZINE_CHANNEL) + TalentModifiers.effect(player, "S19_ammo_max_gain%")
						+ GunTalents.magazine(player, gun));
		return Math.max(1, ShootingPassives.magazineCapacity(player, capacity));
	}

	public static int reserveCapacity(ServerPlayer player, int baseCapacity) {
		return reserveCapacity(player, baseCapacity, null);
	}

	static int reserveCapacity(ServerPlayer player, int baseCapacity, String model) {
		return gearCapacity(baseCapacity, GearBonus.value(player, GEAR_RESERVE_CHANNEL) + TalentModifiers.effect(player, "S19_ammo_pack_gain%")
				+ GunTalents.shared(player, model) + dev.g2xmc.skill.YukKit.ammoReserveBonus(player));
	}

	public double fireRateWithGear(ServerPlayer player) {
		double scale = fireRate * gearScale(GearBonus.value(player, GEAR_FIRE_RATE_CHANNEL)
				+ GunTalents.rate(player) + TalentModifiers.effect(player, "s11_shooting_delay_gain%"));
		return clampScale(scale * ShootingPassives.fireRateScale(player));
	}

	public double rangeScaleWithGear(ServerPlayer player) {
		return clampScale(rangeScale * gearScale(player, GEAR_RANGE_CHANNEL)
				* ShootingPassives.rangeScale(player));
	}

	public static double gearScale(ServerPlayer player, int channel) {
		return gearScale(GearBonus.value(player, channel));
	}

	public static double gearScale(double bonus) {
		if (!Double.isFinite(bonus)) {
			throw new IllegalArgumentException("gear bonus must be finite, was " + bonus);
		}
		return clampScale(1.0 + bonus);
	}

	public static int gearCapacity(int baseCapacity, double bonus) {
		return (int) Math.clamp(Math.round(baseCapacity * gearScale(bonus)), 0, Integer.MAX_VALUE);
	}

	/** Copy of the weapon values with attachment recoil scaling applied. */
	public WeaponDefinition.Mc recoil(WeaponDefinition.Mc mc) {
		return recoil(null, mc);
	}

	public WeaponDefinition.Mc recoil(ServerPlayer player, WeaponDefinition.Mc mc) {
		double recoilScale = player == null ? this.recoilScale : Math.max(0, this.recoilScale - Math.max(0, 1 - this.recoilScale)
				* .4 * dev.g2xmc.talent.TalentActions.rank(player, 53));
		if (recoilScale == 1.0) {
			return mc;
		}
		return new WeaponDefinition.Mc(
				mc.damage(), mc.range(), mc.magazine(), mc.reloadTicks(),
				mc.fireRateTicks(), mc.emptyMagazineCooldownTicks(),
				mc.spreadDegrees(), mc.spreadAdsDegrees(), mc.noise(), mc.ammoType(),
				mc.armourPierce(), mc.automatic(),
				mc.recoilVertical() * recoilScale,
				mc.recoilHorizontal() * recoilScale,
				mc.recoilRecoveryTicks(), mc.ergonomics());
	}

	static boolean isSuppressor(String weaponId, AttachmentSlot slot, Identifier id) {
		if (slot != AttachmentSlot.MUZZLE) {
			return false;
		}
		var definition = Attachments.byId(id);
		if (definition != null && definition.slot() == AttachmentSlot.MUZZLE
				&& definition.noiseMultiplier() < 1.0) {
			return true;
		}
		for (AttachmentRules.Gain gain : AttachmentRules.gainsFor(weaponId, slot, id)) {
			if ("shooting_sound_fall_range_gain%".equals(gain.key()) && gain.value() < 0.0) {
				return true;
			}
		}
		return false;
	}

	private static void checkScale(double value, String name) {
		if (!Double.isFinite(value) || value < MIN_SCALE || value > MAX_SCALE) {
			throw new IllegalArgumentException(name + " out of range");
		}
	}

	/** Resolves the numeric effects for one gun. */
	public static AttachmentEffects resolve(GunState gun) {
		if (gun == null || gun.isEmpty()) {
			return NONE;
		}
		return resolve(gun.definition().id(), gun.attachments());
	}

	/** Resolves effects for one gun with the active character's passive context. */
	public static AttachmentEffects resolve(ServerPlayer player, GunState gun) {
		if (gun == null || gun.isEmpty()) {
			return NONE;
		}
		return resolve(player, gun.definition().id(), gun.attachments());
	}
}
