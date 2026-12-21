package dev.g2xmc.combat;

import dev.g2xmc.block.AmmoPressBlock;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * A weapon item that owns no combat numbers: it only carries a weapon id and
 * reads every value from {@link GameplayData}. The definition table is the
 * single source of truth, so balancing no longer requires touching item code.
 *
 * <p>Magazine rounds still live in a data component on the stack (so they
 * survive inventory moves and world reloads); the capacity comes from the
 * definition.
 *
 * <p>This is the "held in a hand" entry point. In combat mode the same gun is
 * fired from {@link WeaponSlots} instead, so it does not need to be held; both
 * paths call {@link WeaponActions} so the numbers cannot drift.
 */
public final class GunItem extends Item {
	private final WeaponDefinition definition;

	public GunItem(Properties properties, String weaponId) {
		super(properties);
		WeaponDefinition def = GameplayData.weapon(weaponId);
		if (def == null) {
			throw new IllegalArgumentException("no weapon definition for '" + weaponId + "'");
		}
		this.definition = def;
	}

	public WeaponDefinition definition() {
		return this.definition;
	}

	public int magazine() {
		return this.definition.mc().magazine();
	}

	// Secondary use with a held item bypasses the block in ServerPlayerGameMode.
	@Override
	public InteractionResult useOn(UseOnContext context) {
		var level = context.getLevel();
		var pos = context.getClickedPos();
		if (!context.isSecondaryUseActive() || !level.getBlockState(pos).is(dev.g2xmc.registry.G2Blocks.AMMO_PRESS)) {
			return super.useOn(context);
		}
		if (level.isClientSide()) return InteractionResult.SUCCESS;
		return context.getPlayer() instanceof ServerPlayer player
				? AmmoPressBlock.unload(player, context.getItemInHand(), pos) : InteractionResult.FAIL;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) {
			return InteractionResult.PASS;
		}
		// In combat mode the weapon slot owns firing; the hotbar copy must not
		// become a second, unsynchronised trigger.
		if (CombatState.isActive(serverPlayer.getUUID())) {
			serverPlayer.sendOverlayMessage(Component.literal("战斗模式：用开火键射击（不占用主手）"));
			return InteractionResult.FAIL;
		}
		if (player.isShiftKeyDown()) {
			return WeaponActions.reload(serverLevel, serverPlayer, stack, this.definition)
					? InteractionResult.CONSUME
					: InteractionResult.FAIL;
		}
		return WeaponActions.shoot(serverLevel, serverPlayer, stack, this.definition, false)
				? InteractionResult.CONSUME
				: InteractionResult.FAIL;
	}
}
