package dev.g2xmc.combat;

import dev.g2xmc.G2xmc;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;

/**
 * The three damage types G2 layers its defence against.
 *
 * <p>Each type is resisted best by one layer: ranged by the shield, melee by the
 * armour plate, magic by the body itself ({@code 详细设计-属性与装备-v0.1.md}
 * §3.1, plan v5 §3.1). {@link ArmorMath} turns that into a per-layer efficiency.
 *
 * <p>Classification, in priority order:
 * <ol>
 *   <li><b>magic</b> — {@code magic}, {@code indirect_magic}, {@code wither},
 *       {@code dragon_breath}, plus our own {@code g2_magic};</li>
 *   <li><b>ranged</b> — anything in {@code #minecraft:is_projectile},
 *       {@code #minecraft:is_explosion}, or our own bullet types;</li>
 *   <li><b>melee</b> — everything else that still has an attacker.</li>
 * </ol>
 *
 * <p>Magic wins over projectile on purpose: a wither skull is both, and treating
 * it as a bullet would let a shield eat a boss attack it should not.
 */
public enum DamageKind {
	RANGED("ranged"),
	MELEE("melee"),
	MAGIC("magic");

	/** Damage type applied after the pipeline ran; {@code bypasses_armor} in data. */
	public static final ResourceKey<DamageType> BALLISTIC = key("g2_ballistic");
	public static final ResourceKey<DamageType> IMPACT = key("g2_impact");
	public static final ResourceKey<DamageType> ARCANE = key("g2_arcane");

	private final String id;

	DamageKind(String id) {
		this.id = id;
	}

	/** Lower-case id used by {@code armor.json} for the per-type efficiency table. */
	public String id() {
		return id;
	}

	private static ResourceKey<DamageType> key(String path) {
		return ResourceKey.create(Registries.DAMAGE_TYPE, G2xmc.id(path));
	}

	/** True for a damage source this mod already produced, so it is not re-layered. */
	public static boolean isOwnDamage(DamageSource source) {
		return source.is(BALLISTIC) || source.is(IMPACT) || source.is(ARCANE);
	}

	/** The layer's own damage type, used when the pipeline re-applies the damage. */
	public ResourceKey<DamageType> damageType() {
		return switch (this) {
			case RANGED -> BALLISTIC;
			case MELEE -> IMPACT;
			case MAGIC -> ARCANE;
		};
	}

	public static DamageKind of(DamageSource source) {
		if (source.is(DamageTypes.MAGIC) || source.is(DamageTypes.INDIRECT_MAGIC)
				|| source.is(DamageTypes.WITHER) || source.is(DamageTypes.DRAGON_BREATH)
				|| source.is(ARCANE)) {
			return MAGIC;
		}
		if (source.is(DamageTypeTags.IS_PROJECTILE) || source.is(DamageTypeTags.IS_EXPLOSION)
				|| source.is(Hitscan.AP_DAMAGE_TYPE) || source.is(BALLISTIC)) {
			return RANGED;
		}
		return MELEE;
	}
}
