package dev.g2xmc.block;

import dev.g2xmc.world.camp.CampMenu;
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

public class TravelBeaconBlock extends StationBlock {
	public TravelBeaconBlock(Properties properties) {
		super(properties, Block.box(2, 0, 2, 14, 16, 14));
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
		if (!CampMenu.openBeacon(serverPlayer, pos)) {
			serverPlayer.sendOverlayMessage(Component.literal("投送信标需在激活的通讯台 8 格内使用"));
			return InteractionResult.FAIL;
		}
		return InteractionResult.SUCCESS_SERVER;
	}
}
