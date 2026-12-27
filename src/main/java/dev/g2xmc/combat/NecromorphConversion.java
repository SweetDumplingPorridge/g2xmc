package dev.g2xmc.combat;

import dev.g2xmc.block.MarkerBlockEntity;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.entity.NecromorphVariants;
import dev.g2xmc.entity.Necromorphs;
import dev.g2xmc.world.MarkerRegistry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/**
 * Death-to-necromorph conversion.
 *
 * <p>Each family gets a distinct body and attack. Keep the original equipment
 * components and use the host's attributes as the basis for converted stats.
 */
public final class NecromorphConversion {
	private static final int NEARBY_CAP = 40;

	private NecromorphConversion() {
	}

	public static boolean tryConvert(ServerLevel level, LivingEntity dead, boolean killedByNecromorph) {
		if (dead instanceof Player || dead instanceof NecromorphMob) {
			return false;
		}
		if (!NecromorphVariants.convertible(dead.getType())) {
			return false;
		}

		boolean insideMarker = MarkerRegistry.isWithinActive(level, dead.blockPosition(), MarkerBlockEntity.RADIUS);
		if (!insideMarker && !killedByNecromorph) {
			return false;
		}

		AABB area = AABB.ofSize(dead.position(), 128, 64, 128);
		if (level.getEntitiesOfClass(Mob.class, area, mob -> mob instanceof NecromorphMob).size() >= NEARBY_CAP) {
			return false;
		}

		NecromorphVariants.Profile profile = NecromorphVariants.of(dead.getType());
		EntityType<? extends Mob> type = NecromorphVariants.typeFor(dead.getType());
		Mob necromorph = type.create(level, EntitySpawnReason.MOB_SUMMONED);
		if (necromorph == null) {
			return false;
		}

		necromorph.setPos(dead.getX(), dead.getY(), dead.getZ());
		necromorph.setYRot(dead.getYRot());
		Necromorphs.init(necromorph, profile.variant());
		Necromorphs.setSourceMob(necromorph, String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType())));

		AttributeInstance health = necromorph.getAttribute(Attributes.MAX_HEALTH);
		if (health != null) {
			health.setBaseValue(Math.max(10.0, dead.getMaxHealth() * profile.healthFactor()));
		}
		AttributeInstance attack = necromorph.getAttribute(Attributes.ATTACK_DAMAGE);
		if (attack != null) {
			// Passive mobs (cow, sheep...) have no attack_damage attribute at all.
			AttributeInstance sourceAttack = dead.getAttribute(Attributes.ATTACK_DAMAGE);
			double source = sourceAttack != null ? sourceAttack.getValue() : 3.0;
			attack.setBaseValue(Math.max(3.0, source * profile.attackFactor()));
		}
		AttributeInstance speed = necromorph.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null) {
			AttributeInstance sourceSpeed = dead.getAttribute(Attributes.MOVEMENT_SPEED);
			double base = sourceSpeed != null ? sourceSpeed.getValue() : 0.23;
			speed.setBaseValue(base * profile.speedFactor());
		}

		for (EquipmentSlot slot : EquipmentSlot.values()) {
			ItemStack stack = dead.getItemBySlot(slot);
			if (!stack.isEmpty()) {
				necromorph.setItemSlot(slot, stack.copy());
			}
		}
		// A wither skeleton can arrive with a sword. Keep it and give the
		// other hand a non-dropping bow so its ranged body really shoots.
		if (necromorph instanceof dev.g2xmc.entity.NecromorphSkeleton
				&& !necromorph.isHolding(net.minecraft.world.item.Items.BOW)) {
			var hand = necromorph.getMainHandItem().isEmpty() ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
			if (necromorph.getItemBySlot(hand).isEmpty()) {
				necromorph.setItemSlot(hand, new ItemStack(net.minecraft.world.item.Items.BOW));
				necromorph.setDropChance(hand, 0);
			}
		}
		necromorph.setCustomName(Component.literal("尸变·" + dead.getName().getString()));
		necromorph.setHealth(necromorph.getMaxHealth());

		level.addFreshEntity(necromorph);
		level.sendParticles(ParticleTypes.SMOKE, dead.getX(), dead.getY() + 0.5, dead.getZ(),
				20, 0.4, 0.6, 0.4, 0.02);
		level.playSound(null, dead.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 0.8f, 0.6f);
		return true;
	}
}
