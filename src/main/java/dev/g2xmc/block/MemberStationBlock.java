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

public class MemberStationBlock extends StationBlock {
	public MemberStationBlock(Properties properties) {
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
		FacilityBindings.bind(serverLevel, pos, Facility.EXPEDITION_MEMBER_STATION);
		if (!FacilityBindings.valid(serverLevel, pos, Facility.EXPEDITION_MEMBER_STATION)) {
			serverPlayer.sendOverlayMessage(Component.literal("队员站未绑定：需要附近已激活且授权的通讯台"));
			return InteractionResult.FAIL;
		}
		return open(serverPlayer, pos) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
	}

	public static boolean open(ServerPlayer player, BlockPos pos) {
		return dev.g2xmc.world.camp.MemberStationMenu.open(player, pos);
	}

	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos,
			boolean movedByPiston) {
		FacilityBindings.unbind(level, pos);
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
	}
}
