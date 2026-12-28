package dev.g2xmc.loot;

import dev.g2xmc.talent.TalentActions;
import dev.g2xmc.combat.CombatEating;
import dev.g2xmc.combat.Downed;
import dev.g2xmc.equipment.GearBonus;
import dev.g2xmc.equipment.GearChannelMath;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.skill.SkillExecutor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Shared use behavior of all 103 healing foods. The S08 reward table remains restricted to 11.
 *
 * <p>By default nutrition and saturation are zero with {@code alwaysEdible}
 * set: the original table has no decoded nutrition or consume effect, so this
 * item only carries the verified food-use chain. The vanilla eat animation and
 * consume duration come from the default {@code Consumable} that
 * {@link Item.Properties#food} installs.
 *
 * <p>HP restore uses the decoded {@code use_food_self} formula through
 * {@link S08FoodHeal}: {@code HP_max * (0.05 + S3_on * 0.02) * (1 + foodGain)} with the original
 * clamp. {@code special_003} is the verified talent used as the {@code S3_on}
 * proxy. The item is server-authoritative; the client only starts the vanilla
 * use animation.
 */
public final class S08FoodItem extends Item {
	public static final String SPECIAL_FOOD_TALENT = "special_003";

	public S08FoodItem(Properties properties) {
		super(properties.food(foodProperties()));
	}

	private static FoodProperties foodProperties() {
		var policy = dev.g2xmc.data.GameplayData.foodPolicy();
		return new FoodProperties(policy.nutrition(), policy.saturation(), policy.alwaysEdible());
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (player instanceof ServerPlayer serverPlayer
				&& (!canStart(serverPlayer) || player.isUsingItem())) {
			return InteractionResult.FAIL;
		}
		return super.use(level, player, hand);
	}

	@Override
	public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
		if (!(entity instanceof ServerPlayer player) || level.isClientSide()) {
			return super.finishUsingItem(stack, level, entity);
		}
		if (!canFinish(player, stack)) {
			return stack;
		}
		ItemStack result = super.finishUsingItem(stack, level, entity);
		applyHeal(player);
		if (hasSpecialFoodTalent(player)) {
			SkillExecutor.onSpecialFoodConsumed(player);
		}
		return result;
	}

	public static boolean hasSpecialFoodTalent(Player player) {
		return Profiles.get(player).current().talentLevel(SPECIAL_FOOD_TALENT) > 0;
	}

	private static boolean canStart(ServerPlayer player) {
		// No separate ragdoll/resistance animation states in this port.
		return !player.isSpectator() && FoodUsePreview.canUseFood(new FoodUsePreview.UseGate(
				false, !player.isAlive(), Downed.isDowned(player), false, CombatEating.isEating(player)));
	}

	private static boolean canFinish(ServerPlayer player, ItemStack stack) {
		if (stack.isEmpty() || !player.isAlive() || player.isSpectator() || Downed.isDowned(player)) {
			return false;
		}
		if (player.isUsingItem()) {
			return !CombatEating.isEating(player) && player.getUseItem() == stack
					&& player.getItemInHand(player.getUsedItemHand()) == stack;
		}
		return CombatEating.completing(player, stack);
	}

	private static void applyHeal(ServerPlayer player) {
		TalentActions.ate(player);
		double hpMax = player.getMaxHealth();
		double amount = GearChannelMath.incomingHealing(S08FoodHeal.amount(
				hpMax, dev.g2xmc.talent.TalentModifiers.effect(player, S08FoodHeal.FOOD_HEALING_TALENT_KEY),
				0.0, 0.0, hasSpecialFoodTalent(player)),
				GearBonus.value(player, GearChannelMath.HEALING_RECEIVED));
		S08FoodHeal.ResetResult result = S08FoodHeal.applyFoodHeal(
				player.getHealth(), hpMax, amount, true, false, false, false);
		if (result.applied()) {
			player.setHealth((float) result.hp());
		}
	}
}
