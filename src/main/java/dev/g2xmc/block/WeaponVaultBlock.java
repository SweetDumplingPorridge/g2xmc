package dev.g2xmc.block;

import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityBindings;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Armory workstation: opening it requires a valid binding to an active camp terminal.
 *
 * <p>The first interaction tries to bind to a nearby camp that is authorized for
 * {@link Facility#WEAPON_VAULT}. Once bound, the armory only opens while that binding is
 * still valid; removing the block releases the channel.
 */
public class WeaponVaultBlock extends StationBlock {
	public WeaponVaultBlock(Properties properties) {
		super(properties, Block.box(0, 0, 1, 16, 15, 15));
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult) {
		return useItemOn(ItemStack.EMPTY, state, level, pos, player, InteractionHand.MAIN_HAND, hitResult);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
			Player player, InteractionHand hand, BlockHitResult hitResult) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) {
			return InteractionResult.PASS;
		}
		if (!dev.g2xmc.combat.ActionGate.canAct(serverPlayer)
				|| dev.g2xmc.combat.CombatState.isActive(serverPlayer.getUUID())
				|| !pos.closerToCenterThan(serverPlayer.position(), 8.0)
				|| !serverLevel.getBlockState(pos).is(this)) return InteractionResult.FAIL;
		FacilityBindings.bind(serverLevel, pos, Facility.WEAPON_VAULT);
		if (!FacilityBindings.valid(serverLevel, pos, Facility.WEAPON_VAULT)) {
			serverPlayer.sendOverlayMessage(Component.literal("军械库未绑定：需要附近已激活且授权军械库的通讯台"));
			return InteractionResult.FAIL;
		}
		return open(serverPlayer, pos) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
	}

	public static boolean open(ServerPlayer player, BlockPos pos) {
		return dev.g2xmc.world.camp.ArmoryMenu.open(player, pos);
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos,
			boolean movedByPiston) {
		FacilityBindings.unbind(level, pos);
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
	}
}
