package dev.g2xmc.combat;

import dev.g2xmc.player.EmergencySlot;
import dev.g2xmc.skill.EmergencyBonuses;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 手持与应急格共用的治疗结算入口。
 *
 * <p>只在一次真正的 Item.finishUsingItem 调用期间建立上下文：
 * 瞬疗通过 LivingEntity.heal 缩放本次治疗量；再生通过复制本次新增的
 * MobEffectInstance 后缩放每次再生量，不放大之后的所有回血事件。
 *
 * <p>免费使用在副本上执行原版 finish，丢弃返还瓶，返回原栈；
 * 非免费使用直接执行原版 finish，保留原版玻璃瓶与药水效果。
 */
public final class TreatmentFinish {
	private static final ThreadLocal<Use> ACTIVE = new ThreadLocal<>();

	private record Use(ServerPlayer player, double multiplier, boolean bandage) {
	}

	public interface TreatmentEffect {
		double g2$multiplier();
		void g2$multiplier(double value);
		TreatmentEffect g2$hidden();
	}

	private TreatmentFinish() {
	}

	/**
	 * 替代 ItemStack.finishUsingItem 中对 Item.finishUsingItem 的调用。
	 * 不满足治疗条件时原样委托，不改变其他物品行为。
	 */
	public static ItemStack finish(Item item, ItemStack stack, Level level, LivingEntity entity) {
		if (level.isClientSide() || !(entity instanceof ServerPlayer player) || ACTIVE.get() != null) {
			return item.finishUsingItem(stack, level, entity);
		}
		if (stack.isEmpty()) {
			return item.finishUsingItem(stack, level, entity);
		}

		if (!EmergencySlot.eligible(stack)) {
			boolean meal = stack.has(net.minecraft.core.component.DataComponents.FOOD)
					&& !(item instanceof dev.g2xmc.loot.S08FoodItem);
			int before = stack.getCount();
			ItemStack result = item.finishUsingItem(stack, level, entity);
			if (meal && (stack.getCount() < before || result != stack)) {
				dev.g2xmc.talent.TalentActions.ate(player);
			}
			return result;
		}
		if (!EmergencyTreatment.busy(player) && (!player.isUsingItem() || player.getUseItem() != stack)) return stack;
		if (!EmergencyBonuses.mayUse(player) || !player.isAlive() || player.isSpectator()
				|| EmergencyTreatment.busy(player) && (EmergencyTreatment.remaining(player) != 0
				|| player.isUsingItem() || !ItemStack.matches(EmergencySlot.get(player), stack))) return stack;
		boolean free = EmergencyBonuses.free(player);
		ACTIVE.set(new Use(player, EmergencyBonuses.multiplier(player), dev.g2xmc.loot.BandageItem.isBandage(stack)));
		try {
			ItemStack result = item.finishUsingItem(free ? stack.copyWithCount(1) : stack, level, player);
			EmergencyBonuses.complete(player, free);
			return free ? stack : result;
		} finally {
			ACTIVE.remove();
		}
	}

	/** 缩放本次 Item.finishUsingItem 内的瞬疗；再生 tick 不在该上下文内。 */
	public static float scaleHeal(ServerPlayer player, float amount) {
		Use use = ACTIVE.get();
		if (use == null || use.player != player || amount <= 0.0F) {
			return amount;
		}
		return (float) (amount * use.multiplier);
	}

	/** 只复制并缩放本次新增的再生实例，不修改原组件实例或已有药效。 */
	public static MobEffectInstance scaleEffect(ServerPlayer player, MobEffectInstance effect) {
		Use use = ACTIVE.get();
		if (use == null || use.player != player || effect == null) {
			return effect;
		}
		if (!effect.is(MobEffects.REGENERATION)) {
			return effect;
		}
		int duration = effect.getDuration();
		if (duration <= 0) {
			return effect;
		}
		int base = use.bandage ? dev.g2xmc.config.ServerConfig.current().combat().eating().bandageRegenTicks() : duration;
		MobEffectInstance copy = new MobEffectInstance(effect.getEffect(), base, effect.getAmplifier(),
				effect.isAmbient(), effect.isVisible(), effect.showIcon());
		((TreatmentEffect) (Object) copy).g2$multiplier(use.multiplier);
		return copy;
	}
}
