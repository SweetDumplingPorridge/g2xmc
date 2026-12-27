package dev.g2xmc.workstation;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** One of the six independent workstation blocks. */
public final class WorkstationBlock extends dev.g2xmc.block.StationBlock {
	private final WorkstationKind kind;

	public WorkstationBlock(BlockBehaviour.Properties properties, WorkstationKind kind) {
		super(properties, switch (kind) {
			case WAREHOUSE -> Block.box(0, 0, 2, 16, 10, 14);
			case RESPEC -> Block.column(11, 0, 16);
			case WEAPON -> Block.box(0, 0, 1, 16, 14, 15);
			case BOARD -> Block.box(1, 0, 4, 15, 16, 13);
			case ARMOR, MARKET -> Block.box(0, 0, 1, 16, 16, 15);
		});
		this.kind = kind;
	}

	public WorkstationKind kind() {
		return kind;
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
			Player player, BlockHitResult hitResult) {
		return WorkstationMenu.use(level, pos, player);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
			BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
		return WorkstationMenu.use(level, pos, player);
	}
}
