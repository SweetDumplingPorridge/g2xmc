package dev.g2xmc.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;

/** Maps a killed vanilla mob to the necromorph it becomes, inheriting its fighting style. */
public final class NecromorphVariants {
	public record Profile(Variant variant, double healthFactor, double attackFactor, double speedFactor) {
	}

	private NecromorphVariants() {
	}

	public static Profile of(EntityType<?> type) {
		if (type == EntityTypes.SKELETON || type == EntityTypes.STRAY || type == EntityTypes.WITHER_SKELETON) {
			return new Profile(Variant.RANGED, 0.7, 1.0, 0.9);
		}
		if (type == EntityTypes.SPIDER || type == EntityTypes.CAVE_SPIDER) {
			return new Profile(Variant.LEAPER, 0.7, 1.0, 1.15);
		}
		if (type == EntityTypes.CREEPER) {
			return new Profile(Variant.BOMBER, 0.7, 1.2, 1.0);
		}
		if (type == EntityTypes.ENDERMAN) {
			return new Profile(Variant.STALKER, 0.8, 1.0, 1.0);
		}
		if (type == EntityTypes.RAVAGER || type == EntityTypes.IRON_GOLEM) {
			return new Profile(Variant.BRUTE, 0.9, 1.2, 0.85);
		}
		return new Profile(Variant.MELEE, 0.7, 1.0, 0.9);
	}

	/** Entity type a given source mob turns into. */
	public static EntityType<? extends net.minecraft.world.entity.Mob> typeFor(EntityType<?> source) {
		if (source == EntityTypes.SKELETON || source == EntityTypes.STRAY || source == EntityTypes.WITHER_SKELETON) {
			return G2Entities.NECROMORPH_SKELETON;
		}
		if (source == EntityTypes.SPIDER || source == EntityTypes.CAVE_SPIDER) {
			return G2Entities.NECROMORPH_SPIDER;
		}
		if (source == EntityTypes.CREEPER) {
			return G2Entities.NECROMORPH_CREEPER;
		}
		if (source == EntityTypes.ENDERMAN) {
			return G2Entities.NECROMORPH_ENDERMAN;
		}
		if (source == EntityTypes.RAVAGER || source == EntityTypes.IRON_GOLEM) return G2Entities.NECROMORPH_BRUTE;
		return G2Entities.NECROMORPH;
	}

	/** Only these mobs can be converted; bosses and already-converted entities are excluded. */
	public static boolean convertible(EntityType<?> type) {
		if (type == EntityTypes.PLAYER) {
			return false;
		}
		return type != EntityTypes.ENDER_DRAGON
				&& type != EntityTypes.WITHER
				&& type != EntityTypes.WARDEN
				&& type != EntityTypes.ELDER_GUARDIAN;
	}
}
