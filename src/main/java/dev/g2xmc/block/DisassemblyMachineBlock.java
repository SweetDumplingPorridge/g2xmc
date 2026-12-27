package dev.g2xmc.block;


import dev.g2xmc.player.DisassemblyMenu;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Disassembly workstation block (D123).
 *
 * <p>The D130 menu reads the machine's built-in container and uses the item's
 * configured recycle amount; production pricing and the full decoded item
 * table are not enabled yet. The block interaction stays gated to the shared
 * gamemaster permission check and the block is only supplied by the admin
 * kit/creative path; no ordinary crafting or loot entry exists.
 */
public class DisassemblyMachineBlock extends StationBlock implements EntityBlock {
	public DisassemblyMachineBlock(Properties properties) {
		super(properties, Block.box(0, 0, 1, 16, 13, 15));
	}

	@Override
	public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new DisassemblyMachineBlockEntity(pos, state);
	}

	private static InteractionResult open(Level level, BlockPos pos, Player player) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}
		if (!(level.getBlockEntity(pos) instanceof DisassemblyMachineBlockEntity machine)) {
			return InteractionResult.FAIL;
		}
		if (!DisassemblyMenu.openFor(serverPlayer, machine)) {
			serverPlayer.sendOverlayMessage(Component.translatable("menu.g2xmc.disassembly.gated"));
			return InteractionResult.FAIL;
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	protected InteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state,
			Level level, BlockPos pos, Player player, net.minecraft.world.InteractionHand hand,
			BlockHitResult hitResult) {
		return open(level, pos, player);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
			BlockHitResult hitResult) {
		return open(level, pos, player);
	}
}
