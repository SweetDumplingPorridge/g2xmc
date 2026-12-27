package dev.g2xmc.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Marker block: obsidian-grade hardness and blast resistance, drops nothing.
 * Breaking it removes the marker from the active registry via the block entity.
 */
public class MarkerBlock extends Block implements EntityBlock {
	public static final net.minecraft.world.level.block.state.properties.BooleanProperty LIT =
			net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;

	@Override
	protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(LIT);
	}

	public MarkerBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(LIT, true));
	}

	@Override
	public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
		return new MarkerBlockEntity(pos, state);
	}

	@Override
	public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
			BlockEntityType<T> type) {
		if (level.isClientSide()) {
			return null;
		}
		return (tickLevel, pos, tickState, blockEntity) -> {
			if (blockEntity instanceof MarkerBlockEntity marker) {
				marker.tick();
			}
		};
	}
}
