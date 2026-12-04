package dev.g2xmc.block;

import dev.g2xmc.registry.G2Items;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Ammo press: turns scavenged 弹药原料 into usable rounds.
 *
 * <p>Deliberately GUI-less for the slice: right-click with scrap in hand. This
 * closes the "loot scrap -> craft ammo -> shoot" loop, which is the first piece
 * of the economy chain.
 */
public class AmmoPressBlock extends Block {
	public static final int SCRAP_COST = 3;
	public static final int AMMO_YIELD = 6;

	public AmmoPressBlock(Properties properties) {
		super(properties);
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
			Player player, InteractionHand hand, BlockHitResult hitResult) {
		if (!stack.is(G2Items.AMMO_SCRAP)) {
			return InteractionResult.TRY_WITH_EMPTY_HAND;
		}
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!press(player, stack)) {
			return InteractionResult.FAIL;
		}
		level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.8f, 1.3f);
		return InteractionResult.SUCCESS_SERVER;
	}

	/**
	 * Consumes {@link #SCRAP_COST} scrap from the given stack and hands the player
	 * {@link #AMMO_YIELD} rounds. Kept static and side-effect free apart from the
	 * inventory so it can be exercised from a GameTest.
	 *
	 * @return false when there is not enough scrap
	 */
	public static boolean press(Player player, ItemStack scrap) {
		if (scrap.isEmpty() || scrap.getCount() < SCRAP_COST) {
			return false;
		}
		scrap.shrink(SCRAP_COST);
		ItemStack ammo = new ItemStack(G2Items.AMMO_LIGHT, AMMO_YIELD);
		if (!player.getInventory().add(ammo)) {
			player.drop(ammo, false);
		}
		return true;
	}
}
