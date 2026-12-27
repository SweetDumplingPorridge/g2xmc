package dev.g2xmc.combat;

import dev.g2xmc.talent.TalentActions;
import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.data.ArmorRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.equipment.EquipmentSetBonuses;
import dev.g2xmc.equipment.ShieldRules;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.skill.AyaKit;
import dev.g2xmc.skill.KitTools;
import dev.g2xmc.skill.ResKit;
import dev.g2xmc.skill.SkillChannels;
import dev.g2xmc.skill.TenKit;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import dev.g2xmc.talent.TalentModifiers;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.Vec3;

/**
 * The authoritative damage order for a player in combat mode.
 *
 * <p>Vanilla applies armour as a single percentage. G2 instead layers the hit
 * (plan v5 §3.2, owner receipt):
 *
 * <pre>
 * shield (own efficiency, never feeds dodge or pain)
 *   -> dodge (frontal arc; a full shield hit never rolls)
 *   -> coverage split (armour plate vs body)
 *   -> armour plate spends capacity; whatever it cannot take becomes body damage
 *   -> body damage divided by the flesh efficiency
 *   -> body damage reduces HP immediately and also contributes to stagger
 * </pre>
 *
 * <p>{@link #apply} is pure arithmetic over a {@link Input} snapshot and is unit
 * tested; {@link #resolve} reads the live pools, applies the side effects (shield
 * and plate consumption, pain accrual) and returns the HP damage for the caller
 * to hand to {@code hurtServer}. Splitting it this way keeps "which layer paid
 * how much" testable without a running world.
 *
 * Pain can cause stagger, but is independent of health loss (D203).
 */
public final class DamagePipeline {
	/** Minimum share of a hit that reaches HP; keeps the arithmetic stable. */
	private static final double EPSILON = 1e-9;
	/** Fraction of body damage that builds stagger. */
	public static final double PAIN_FRACTION = 0.30;

	/** Decoded equipment affix channels wired into the defence layers. */
	public static final int CHANNEL_SHIELD_EFFICIENCY = 26;
	public static final int CHANNEL_ARMOR_EFFICIENCY = 27;
	public static final int CHANNEL_FLESH_EFFICIENCY = 28;
	public static final int CHANNEL_ENVIRONMENT_TAKEN = 29;
	public static final int CHANNEL_BACKSTAB_TAKEN = 30;
	public static final int CHANNEL_MELEE_DEFENSE = 53;
	public static final int CHANNEL_GUN_DEFENSE = 54;
	public static final int CHANNEL_MAGIC_DEFENSE = 55;

	private DamagePipeline() {
	}

	/**
	 * Snapshot of every number the order needs. Passing the dodge roll in (instead
	 * of drawing it inside) is what makes the ordering assertions deterministic.
	 */
	public record Input(
			double shield,
			double shieldEfficiency,
			boolean inShieldArc,
			double dodgeChance,
			double dodgeRoll,
			boolean inDodgeArc,
			double coverage,
			double armourCapacity,
			double armourEfficiency,
			double fleshEfficiency,
			double pain,
			double painCapacity,
			boolean shieldBreakProtection) {
		public Input(double shield, double shieldEfficiency, boolean inShieldArc,
				double dodgeChance, double dodgeRoll, boolean inDodgeArc,
				double coverage, double armourCapacity, double armourEfficiency,
				double fleshEfficiency, double pain, double painCapacity) {
			this(shield, shieldEfficiency, inShieldArc, dodgeChance, dodgeRoll, inDodgeArc,
					coverage, armourCapacity, armourEfficiency, fleshEfficiency, pain,
					painCapacity, false);
		}
	}

	/**
	 * What each layer paid.
	 *
	 * @param absorbedByShield  raw damage the shield ate (reported, not HP)
	 * @param shieldCost        shield pool units spent ({@code absorbed / efficiency})
	 * @param dodged            true when the dodge cancelled the rest of the hit
	 * @param armourConsumed    plate units spent
	 * @param armourOverflow    raw damage the plate could not take, moved to the body
	 * @param fleshDamage       body damage after all defensive layers
	 * @param painAdded         independent stagger buildup
	 * @param healthDamage      the damage that should reach HP
	 */
	public record Result(
			double absorbedByShield,
			double shieldCost,
			boolean dodged,
			double armourConsumed,
			double armourOverflow,
			double fleshDamage,
			double painAdded,
			double healthDamage) {
	}

	public static Result apply(Input input, double amount) {
		return apply(input, amount, 0.0, false,
				ServerConfig.current().combat().damage().painFraction());
	}

	public static Result apply(Input input, double amount, double flatReduction,
			boolean dodgeAsReduction, double painFraction) {
		return apply(input, amount, flatReduction, dodgeAsReduction, painFraction, false);
	}

	public static Result apply(Input input, double amount, double flatReduction,
			boolean dodgeAsReduction, double painFraction, boolean protectedAction) {
		double remaining = Double.isFinite(amount) ? Math.max(0.0, amount) : 0.0;

		// 1. shield — only a hit arriving inside the frontal cone is caught.
		double absorbedByShield = 0.0;
		double shieldCost = 0.0;
		if (input.shield() > 0 && input.inShieldArc() && remaining > 0) {
			double shieldCapacityInDamage = input.shield() * input.shieldEfficiency();
			absorbedByShield = Math.min(shieldCapacityInDamage, remaining);
			boolean depleted = absorbedByShield >= shieldCapacityInDamage;
			shieldCost = depleted ? input.shield() : absorbedByShield / input.shieldEfficiency();
			if (depleted && input.shieldBreakProtection()) {
				return new Result(absorbedByShield, shieldCost, false, 0, 0, 0, 0, 0);
			}
			remaining -= absorbedByShield;
		}

		if (protectedAction && remaining > 0) {
			return new Result(absorbedByShield, shieldCost, false, 0, 0, 0, 0, 0);
		}

		// 2. dodge / Momiji conversion. Only what got past the shield reaches here.
		double reduction = clamp(finite(flatReduction)
				+ (dodgeAsReduction ? finite(input.dodgeChance()) : 0.0));
		if (remaining > EPSILON && reduction > 0.0) {
			remaining *= 1.0 - reduction;
		}
		boolean dodged = !dodgeAsReduction && remaining > EPSILON
				&& input.inDodgeArc()
				&& input.dodgeRoll() < input.dodgeChance();
		if (dodged) {
			return new Result(absorbedByShield, shieldCost, true, 0.0, 0.0, 0.0, 0.0, 0.0);
		}

		// 3. coverage split.
		double coverage = Math.max(0.0, Math.min(1.0, input.coverage()));
		double armourPart = remaining * coverage;
		double bodyPart = remaining - armourPart;

		// 4. armour plate: efficiency reduces the pool cost; the rest overflows.
		double armourConsumed = 0.0;
		double armourOverflow = 0.0;
		if (armourPart > 0) {
			double needed = armourPart / Math.max(0.1, input.armourEfficiency());
			armourConsumed = Math.min(Math.max(0.0, input.armourCapacity()), needed);
			armourOverflow = (needed - armourConsumed) * Math.max(0.1, input.armourEfficiency());
		}

		// 5. body: the uncovered share plus the plate's overflow.
		double fleshDamage = (bodyPart + armourOverflow) / Math.max(0.1, input.fleshEfficiency());

		// 6. pain: stagger buildup capped by the free room in the bar.
		double painRoom = Math.max(0.0, input.painCapacity() - input.pain());
		double painAdded = Math.min(painRoom, fleshDamage * clamp(finite(painFraction)));
		double healthDamage = fleshDamage;

		return new Result(absorbedByShield, shieldCost, false, armourConsumed, armourOverflow,
				fleshDamage, painAdded, healthDamage);
	}

	/**
	 * Applies decimal percentage bonuses to a layer efficiency. Layer (26/27/28)
	 * and damage-category (53/54/55) bonuses add before the multiplier; values are
	 * already fractions, so {@code 0.20} means +20%.
	 */
	public static double efficiencyWithBonuses(double base, double layerBonus, double kindBonus) {
		double multiplier = Math.max(0.0, 1.0 + finite(layerBonus) + finite(kindBonus));
		return Math.max(0.1, base * multiplier);
	}

	/**
	 * Multiplier for damage-taken bonuses (29 environmental, 30 backstab). A
	 * negative decoded window reduces the incoming amount and floors at zero.
	 */
	public static double damageTakenMultiplier(double bonus) {
		return Math.max(0.0, 1.0 + finite(bonus));
	}

	/** 众生平等 uses the same 5/10/15 percent for the cost as for the benefit. */
	public static double incomingDamageMultiplier(ServerPlayer player) {
		int rank = dev.g2xmc.player.Profiles.get(player).current().talentLevel("battle_114");
		return 1.0 + 0.05 * Math.clamp(rank, 0, 3);
	}

	private static double finite(double value) {
		return Double.isFinite(value) ? value : 0.0;
	}

	private static double clamp(double value) {
		return Math.max(0.0, Math.min(1.0, value));
	}

	/** Current dodge before any smoke override or Momiji conversion. */
	public static double dodgeChance(ServerPlayer player) {
		var state = Profiles.get(player).current();
		var stats = EffectiveStats.of(player, state);
		double chance = StatMath.channel(stats, StatChannel.DODGE_CHANCE_PERCENT)
				+ TalentModifiers.value(state, StatChannel.DODGE_CHANCE_PERCENT)
				+ EquipmentSetBonuses.dodgeChance(player);
		chance = AyaKit.dodge(player, chance);
		return Math.max(0.0, Math.min(GameplayData.statCaps().dodgeChance(), chance));
	}

	/**
	 * Runs the order against a player's live state and applies the pool side
	 * effects. The returned {@link Result#healthDamage()} still has to be applied
	 * by the caller: this class never calls {@code hurtServer}, so the event hook
	 * owns the recursion guard.
	 */
	public static Result resolve(ServerPlayer player, DamageKind kind, double amount, double dodgeRoll) {
		return resolve(player, kind, amount, dodgeRoll, null, false);
	}

	/**
	 * As {@link #resolve(ServerPlayer, DamageKind, double, double)} but with the
	 * attacker position, which the frontal-arc test needs.
	 */
	public static Result resolve(ServerPlayer player, DamageKind kind, double amount, double dodgeRoll,
			Vec3 sourcePosition) {
		return resolve(player, kind, amount, dodgeRoll, sourcePosition, false);
	}

	/**
	 * Full entry point.
	 *
	 * @param bypassArmour {@code true} for armour-piercing hits: the coverage split
	 *                     is skipped entirely, so an AP round keeps the property
	 *                     that made it AP after the takeover
	 */
	public static Result resolve(ServerPlayer player, DamageKind kind, double amount, double dodgeRoll,
			Vec3 sourcePosition, boolean bypassArmour) {
		return resolve(player, kind, amount, dodgeRoll, sourcePosition, bypassArmour,
				ShieldRules.ruleFor(player).breakProtection());
	}

	/** Same path with an explicit policy; production resolves it from the generator model. */
	public static Result resolve(ServerPlayer player, DamageKind kind, double amount, double dodgeRoll,
			Vec3 sourcePosition, boolean bypassArmour, boolean breakProtection) {
		ArmorRules rules = GameplayData.armorRules();
		boolean combat = CombatState.isActive(player.getUUID());
		if (combat) amount *= incomingDamageMultiplier(player);
		boolean mmj = combat && KitTools.is(player, "mmj");
		if (sourcePosition != null) {
			double angle = CriticalHit.angleFromForward(player, sourcePosition);
			double arc = ServerConfig.current().combat().damage().backstabArcDegrees();
			if (CriticalHit.isBehind(angle, arc)) {
				amount = Math.max(0.0, amount) * G2Armor.backstabMultiplier(player)
						* (1 - .10 * TalentActions.rank(player, 13));
			}
		}
		double dodge = dodgeChance(player);
		boolean inDodgeArc = withinArc(player, sourcePosition, rules.dodgeArcDegrees());
		double frontalReduction = mmj && inDodgeArc ? 0.10 : 0.0;
		if (combat && ResKit.inSmoke(player)) {
			dodge = 1.0;
			inDodgeArc = true;
		}
		if (combat && TalentActions.rank(player, 117) > 0) inDodgeArc = true;
		double painFraction = ServerConfig.current().combat().damage().painFraction();
		if (combat && KitTools.is(player, "ten") && TenKit.ignoresPain(player)) {
			painFraction = 0.0;
		}
		double shieldBonus = combat
				? Math.max(0.0, finite(SkillChannels.shieldBonus(player))) : 0.0;
		double shieldEfficiency = G2Armor.shieldEfficiency(player, kind) * (1.0 + shieldBonus);

		int coil = TalentActions.rank(player, 79);
		if (coil > 0 && CombatResources.shieldFraction(player) >= 1 - .1 * coil) shieldEfficiency /= .60;
		if (sourcePosition != null && player.position().distanceToSqr(sourcePosition) <= 25)
			shieldEfficiency /= 1 - .03 * TalentActions.rank(player, 116);
		Input input = new Input(
				CombatResources.shield(player),
				shieldEfficiency,
				withinArc(player, sourcePosition, CombatResources.shieldArcDegrees(player)),
				dodge,
				dodgeRoll,
				inDodgeArc,
				bypassArmour ? 0.0 : G2Armor.coverage(player),
				bypassArmour ? 0.0 : G2Armor.capacity(player),
				G2Armor.efficiency(player, kind),
				G2Armor.fleshEfficiency(player, kind),
				CombatResources.pain(player),
				CombatResources.painMax(player), breakProtection);

		// 基础创伤训练 protects an uncovered hit. A depleted or out-of-arc shield cannot intercept it.
		if (input.shield() <= 0 || !input.inShieldArc()) {
			amount *= 1.0 - .025 * TalentActions.rank(player, 7) - .05 * TalentActions.rank(player, 67);
		}
		Result result = apply(input, amount, frontalReduction, mmj, painFraction,
				combat && CombatRoll.isProtected(player));

		if (result.shieldCost() > 0) {
			CombatResources.spendShield(player, result.shieldCost());
		}
		if (result.armourConsumed() > 0) {
			G2Armor.consume(player, result.armourConsumed());
		}
		if (result.painAdded() > 0) {
			CombatResources.addPain(player, result.painAdded());
		}
		boolean shieldBroke = result.shieldCost() > 0.0 && input.shield() > 0.0
				&& CombatResources.shield(player) <= EPSILON;
		boolean armourBroke = result.armourConsumed() > 0.0 && input.armourCapacity() > 0.0
				&& G2Armor.capacity(player) <= EPSILON;
		if (combat && KitTools.is(player, "aya") && (shieldBroke || armourBroke)) {
			AyaKit.onBreak(player);
		}
		if (combat) {
			double armourAbsorbed = result.armourConsumed()
					* Math.max(0.1, input.armourEfficiency());
			double taken = result.absorbedByShield() + Math.max(0.0, armourAbsorbed)
					+ result.fleshDamage();
			if (taken > 0.0) {
				SkillChannels.onDamage(player, taken);
			}
		}
		return result;
	}

	/** Entry point for the event hook: classifies the source and finds its position. */
	public static Result resolveFrom(ServerPlayer player, DamageSource source, double amount, double dodgeRoll,
			boolean bypassArmour) {
		Vec3 position = source.getSourcePosition();
		if (position == null && source.getEntity() != null) {
			position = source.getEntity().position();
		}
		var kind = DamageKind.of(source);
		if (source.getEntity() instanceof net.minecraft.world.entity.Mob mob && QuickMelee.hostile(mob))
			amount *= 1 - .03 * TalentActions.rank(player, 81);
		double cap = CombatResources.shieldMax(player);
		var result = resolve(player, kind, amount, dodgeRoll, position, bypassArmour);
		if (result.shieldCost() > 0) TalentActions.retaliate(player,
				source.getEntity() instanceof net.minecraft.world.entity.LivingEntity e ? e : null,
				CombatResources.shield(player) <= EPSILON, kind == DamageKind.MELEE, cap);
		return result;
	}

	/**
	 * True when the attacker is inside a frontal cone of {@code arcDegrees} total
	 * width (half to each side), measured horizontally against the player's look.
	 *
	 * <p>No attacker position counts as "outside": a hazard has no direction to
	 * block, and granting an arc effect against fire would be worse than denying it.
	 */
	private static boolean withinArc(ServerPlayer player, Vec3 attackerPosition, double arcDegrees) {
		if (attackerPosition == null) {
			return false;
		}
		Vec3 direction = attackerPosition.subtract(player.position());
		Vec3 look = player.getLookAngle();
		Vec3 toAttacker = new Vec3(direction.x, 0.0, direction.z);
		Vec3 forward = new Vec3(look.x, 0.0, look.z);
		if (toAttacker.lengthSqr() < EPSILON || forward.lengthSqr() < EPSILON) {
			return false;
		}
		double cosine = Math.max(-1.0, Math.min(1.0,
				toAttacker.normalize().dot(forward.normalize())));
		double angle = Math.toDegrees(Math.acos(cosine));
		return angle <= Math.max(0.0, Math.min(360.0, arcDegrees)) / 2.0;
	}
}
