package dev.g2xmc.loot;

import java.util.List;

import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.component.Consumable;

public final class BandageItem extends Item {
	public static final String ITEM_ID = "use_0667";
	public static final int USE_DURATION_TICKS = 32;
	public static final int REGENERATION_DURATION_TICKS = 100;

	public BandageItem(Properties properties) {
		super(properties.component(DataComponents.CONSUMABLE, consumable()));
	}

	@Override
	public int getUseDuration(ItemStack stack, net.minecraft.world.entity.LivingEntity user) {
		return dev.g2xmc.config.ServerConfig.current().combat().eating().bandageUseTicks();
	}

	public static Consumable consumable() {
		return Consumable.builder()
				.consumeSeconds(USE_DURATION_TICKS / 20.0F)
				.animation(ItemUseAnimation.DRINK)
				.sound(SoundEvents.GENERIC_DRINK)
				.onConsume(new ApplyStatusEffectsConsumeEffect(
						List.of(new MobEffectInstance(MobEffects.REGENERATION, REGENERATION_DURATION_TICKS)),
						1.0F))
				.build();
	}

	public static boolean isBandage(ItemStack stack) {
		return stack != null && !stack.isEmpty() && stack.getItem() instanceof BandageItem;
	}
}
