package dev.g2xmc.combat;

import java.util.Optional;
import java.util.UUID;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.entity.FieldCompanion;
import dev.g2xmc.equipment.WornGear;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import dev.g2xmc.talent.TalentModifiers;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/** A lease on a real vault UUID. Remaining includes the clip, including while reloading. */
public final class CompanionGun {
	private final WeaponLoadout rack;
	private final GunState gun;
	private final int capacity, reloadTicks;
	private final double rateBase, rateGear;
	private final double damage, spread, range, critChance, critDamage, noise;
	private int remaining, magazine, ready;
	private boolean reloading;

	public record Offer(UUID id, int one, int three) {}

	public static Offer preview(PlayerProfile profile, String id) {
		var gun = candidate(profile, id, 3);
		return gun == null ? null : new Offer(gun.id(), gun.magazine, gun.remaining);
	}

	public static CompanionGun issue(PlayerProfile profile, String id, int magazines) {
		var gun = candidate(profile, id, magazines);
		return gun != null && profile.loadout.issue(gun) ? gun : null;
	}

	private static CompanionGun candidate(PlayerProfile profile, String id, int magazines) {
		if (magazines != 1 && magazines != 3 || profile.active.equals(id)) return null;
		var state = profile.characters.get(id);
		if (state == null || state.storedInventory().isEmpty()) return null;
		var stored = state.storedInventory().get();
		var rack = profile.loadout;
		for (int slot = 0; slot < Math.min(stored.guns().size(), WeaponLoadout.MAIN_COUNT); slot++) {
			var ref = stored.guns().get(slot);
			if (ref.isEmpty() || rack.slotOf(ref.get()) >= 0) continue;
			var gun = rack.armory().find(ref.get());
			if (gun.isEmpty() || gun.definition() == null || WeaponReserve.unlimited(gun.definition(), slot)
					|| WeaponSlots.refusal(slot, gun, GameplayData.character(id).sidearm()) != null
					|| gun.reserve().count(AmmoKind.DEF) <= 0) continue;
			return new CompanionGun(rack, gun, state, magazines);
		}
		return null;
	}

	private CompanionGun(WeaponLoadout rack, GunState gun, CharacterState state, int magazines) {
		this.rack = rack;
		this.gun = gun;
		var gear = WornGear.reserve(state.storedInventory().orElseThrow().gear());
		var stats = EffectiveStats.reserve(state, gear);
		var mc = gun.definition().mc();
		var fx = AttachmentEffects.resolve(gun);
		capacity = Math.max(1, AttachmentEffects.gearCapacity(fx.magazineCapacity(mc.magazine()),
				gear.raw().getOrDefault(AttachmentEffects.GEAR_MAGAZINE_CHANNEL, 0d)
						+ TalentModifiers.effect(state, "S19_ammo_max_gain%")));
		remaining = Math.min(gun.reserve().count(AmmoKind.DEF), Math.multiplyExact(capacity, magazines));
		magazine = Math.min(remaining, capacity);
		rateBase = fx.fireRate();
		rateGear = gear.raw().getOrDefault(AttachmentEffects.GEAR_FIRE_RATE_CHANNEL, 0d)
				+ TalentModifiers.effect(state, "s11_shooting_delay_gain%");
		reloadTicks = Math.max(1, (int)Math.round(mc.reloadTicks() * fx.reloadScale()) + mc.emptyMagazineCooldownTicks());
		java.util.function.ToDoubleFunction<StatChannel> bonus =
				channel -> StatMath.channel(stats, channel) + TalentModifiers.value(state, channel);
		damage = StatMath.scale(mc.damage(), bonus.applyAsDouble(StatChannel.GUN_DAMAGE_PERCENT)) * fx.damageScale();
		spread = StatMath.scale(mc.spreadDegrees(), bonus.applyAsDouble(StatChannel.GUN_SPREAD_PERCENT)) * fx.spreadScale();
		range = StatMath.scale(mc.range(), bonus.applyAsDouble(StatChannel.GUN_RANGE_PERCENT))
				* fx.rangeScale() * AttachmentEffects.gearScale(gear.raw().getOrDefault(AttachmentEffects.GEAR_RANGE_CHANNEL, 0d));
		critChance = Math.clamp(bonus.applyAsDouble(StatChannel.GUN_CRIT_CHANCE_PERCENT) + fx.critChanceBonus(),
				0, GameplayData.statCaps().critChance());
		critDamage = Math.max(0, StatMath.channel(stats, StatChannel.CRIT_DAMAGE_PERCENT))
				+ fx.critDamage() + TalentModifiers.effect(state, "s12_shooting_Crit_DMG_gain%");
		noise = mc.noise() * fx.noiseScale();
	}

	public UUID id() { return gun.id(); }
	public String model() { return gun.model(); }
	public int remaining() { return remaining; }
	public int magazine() { return magazine; }
	public boolean reloading() { return reloading; }
	public void interruptReload() {
		if (reloading) {
			reloading = false;
			ready = 0;
		}
	}

	public double reach() { return Math.clamp(range, 4, 24); }
	double damage() { return damage; }
	double range() { return range; }
	private double closeSupport(FieldCompanion unit) {
		var p = unit.leader();
		return p != null && unit.distanceToSqr(p) <= 100 ? .03 * dev.g2xmc.talent.TalentActions.companionRank(p, 84) : 0;
	}

	double spread(FieldCompanion unit) { return spread * (1 - closeSupport(unit)); }
	double critChance() { return critChance; }
	double critDamage() { return critDamage; }
	double pierce() { return gun.definition().mc().armourPierce(); }

	public void release() { rack.release(this); }
	boolean consume() {
		if (remaining <= 0 || magazine <= 0 || !rack.onLoan(id())) return false;
		remaining--;
		magazine--;
		return true;
	}

	public boolean fire(ServerLevel level, FieldCompanion unit, LivingEntity target) {
		var leader = unit.leader();
		if (leader == null || unit.weapon() != this || unit.downed() || Downed.isDowned(leader)
				|| unit.tickCount < ready || remaining == 0 || !rack.onLoan(id()) || !unit.canCover(target)) return false;
		if (magazine == 0) {
			if (!reloading) {
				reloading = true;
				ready = unit.tickCount + reloadTicks;
				WeaponSounds.reload(unit, model());
				return false;
			}
			magazine = Math.min(remaining, capacity);
			reloading = false;
		}
		if (!Hitscan.cover(level, unit, target, this)) return false;
		double speed = rateGear + .02 * dev.g2xmc.talent.TalentActions.companionRank(leader, 16) + closeSupport(unit);
		double rate = AttachmentEffects.clampScale(rateBase * AttachmentEffects.gearScale(speed));
		ready = unit.tickCount + Math.max(1, (int)Math.round(gun.definition().mc().fireRateTicks() / rate));
		WeaponSounds.shot(unit, model());
		NoiseBus.emit(level, NoiseEvent.of(level, NoiseKind.FIRE, unit.getEyePosition(),
				Optional.of(leader.getUUID()), noise, gun.attachments().noiseMultiplier()));
		return true;
	}
}
