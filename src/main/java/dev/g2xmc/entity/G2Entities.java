package dev.g2xmc.entity;

import dev.g2xmc.G2xmc;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;

/**
 * Body IDs are shared by conversion, goals, rendering and commission matching.
 * The two zombie hosts deliberately have different hit boxes but equal base stats.
 */
public final class G2Entities {
	public static final EntityType<FieldCompanion> FIELD_COMPANION = register("field_companion",
			EntityType.Builder.of(FieldCompanion::new, MobCategory.MISC).sized(.6f, 1.8f).noSave().noSummon());

	public static final EntityType<NecromorphEntity> NECROMORPH = register("necromorph",
			EntityType.Builder.of(NecromorphEntity::new, MobCategory.MONSTER).sized(0.6f, 1.95f));

	public static final EntityType<NecromorphEntity> NECROMORPH_BRUTE = register("necromorph_brute",
			EntityType.Builder.of(NecromorphEntity::new, MobCategory.MONSTER).sized(1.12f, 2.2f));
	public static final EntityType<NecromorphSkeleton> NECROMORPH_SKELETON = register("necromorph_skeleton",
			EntityType.Builder.of(NecromorphSkeleton::new, MobCategory.MONSTER).sized(0.6f, 1.99f));

	public static final EntityType<NecromorphSpider> NECROMORPH_SPIDER = register("necromorph_spider",
			EntityType.Builder.of(NecromorphSpider::new, MobCategory.MONSTER).sized(1.4f, 0.9f));

	public static final EntityType<NecromorphCreeper> NECROMORPH_CREEPER = register("necromorph_creeper",
			EntityType.Builder.of(NecromorphCreeper::new, MobCategory.MONSTER).sized(0.6f, 1.7f));

	public static final EntityType<NecromorphEnderman> NECROMORPH_ENDERMAN = register("necromorph_enderman",
			EntityType.Builder.of(NecromorphEnderman::new, MobCategory.MONSTER).sized(0.6f, 2.9f));

	private G2Entities() {
	}

	public static void init() {
		FieldCompanion.init();
		FabricDefaultAttributeRegistry.register(FIELD_COMPANION, net.minecraft.world.entity.Mob.createMobAttributes()
				.add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, .29).add(Attributes.FOLLOW_RANGE, 28));
		FabricDefaultAttributeRegistry.register(NECROMORPH, Zombie.createAttributes()
				.add(Attributes.MAX_HEALTH, 40.0)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.FOLLOW_RANGE, 36.0));
		FabricDefaultAttributeRegistry.register(NECROMORPH_BRUTE, Zombie.createAttributes()
				.add(Attributes.MAX_HEALTH, 40.0)
				.add(Attributes.ATTACK_DAMAGE, 5.0)
				.add(Attributes.FOLLOW_RANGE, 36.0));
		FabricDefaultAttributeRegistry.register(NECROMORPH_SKELETON, AbstractSkeleton.createAttributes()
				.add(Attributes.MAX_HEALTH, 36.0)
				.add(Attributes.FOLLOW_RANGE, 40.0));
		FabricDefaultAttributeRegistry.register(NECROMORPH_SPIDER, Spider.createAttributes()
				.add(Attributes.MAX_HEALTH, 32.0)
				.add(Attributes.ATTACK_DAMAGE, 4.0));
		FabricDefaultAttributeRegistry.register(NECROMORPH_CREEPER, Creeper.createAttributes()
				.add(Attributes.MAX_HEALTH, 34.0));
		FabricDefaultAttributeRegistry.register(NECROMORPH_ENDERMAN, EnderMan.createAttributes()
				.add(Attributes.MAX_HEALTH, 60.0)
				.add(Attributes.ATTACK_DAMAGE, 9.0));
	}

	private static <T extends net.minecraft.world.entity.Entity> EntityType<T> register(String name,
			EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, G2xmc.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.clientTrackingRange(8).build(key));
	}
}
