package dev.g2xmc.block;

import java.util.Optional;
import java.util.UUID;

import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampMenu;
import dev.g2xmc.world.camp.CampSavedData;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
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
 * Communications terminal: the camp's activation and purchase point.
 *
 * Right-click registers a camp and opens an operator-only test menu.
 * Both the command and the menu settle through {@link CampPurchases#buy}.
 *
 * <h2>Lifecycle: demolishing the terminal disables the camp</h2>
 * Design §2: removing the terminal stops the camp; re-placing one at the same spot turns
 * it on again (the ledger keeps the id and its authorizations, so this is a switch, not a
 * new camp). This is the one place the block touches camp state on removal.
 *
 * <h2>Why the block itself is obsidian-grade</h2>
 * The terminal must not drop even with silk touch, and must resist blasts. Registration
 * sets {@code noLootTable()} plus those strengths.
 */
public class CampTerminalBlock extends Block {
	public CampTerminalBlock(Properties properties) {
		super(properties);
	}

	/**
	 * Demolition disables the camp registered here.
	 *
	 * <p>26.2 spells this {@code affectNeighborsAfterRemoval}; the old {@code onRemove} no
	 * longer exists. It only runs on the server level, so there is no side split to make.
	 */
	@Override
	protected void affectNeighborsAfterRemoval(BlockState state, net.minecraft.server.level.ServerLevel level,
			BlockPos pos, boolean movedByPiston) {
		// A piston move is not a demolition; the player taking the block away is.
		if (!movedByPiston) {
			CampPurchases.data(level.getServer()).deactivateCampAt(
					level.dimension(), pos.getX(), pos.getY(), pos.getZ());
		}
		super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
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
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}
		if (!dev.g2xmc.command.G2Permissions.admin(serverPlayer.createCommandSourceStack())) {
			return InteractionResult.FAIL;
		}
		MinecraftServer server = level.getServer();
		if (server == null) {
			return InteractionResult.PASS;
		}
		CampSavedData data = CampPurchases.data(server);
		CampSavedData.Camp camp = data.registerCamp(level.dimension(), pos.getX(), pos.getY(), pos.getZ());
		if (!camp.active()) {
			serverPlayer.sendOverlayMessage(Component.literal("通讯台已停用"));
			return InteractionResult.FAIL;
		}
		if (!CampMenu.openFor(serverPlayer, pos, camp.campId())) {
			serverPlayer.sendOverlayMessage(Component.literal("无法打开营地购买界面"));
			return InteractionResult.FAIL;
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	public static String facilityName(Facility facility) {
		return switch (facility) {
			case EXPEDITION_MEMBER_STATION -> "出征队员更换台";
			case WEAPON_VAULT -> "武器库";
			case AMMO_RECYCLING_STATION -> "废料回收台";
		};
	}

	public static String shortId(UUID id) {
		return id.toString().substring(0, 8);
	}

	/** Looks up the camp registered at this block position, if any. */
	public static Optional<CampSavedData.Camp> campAt(MinecraftServer server, Level level, BlockPos pos) {
		CampSavedData data = CampPurchases.data(server);
		for (CampSavedData.Camp camp : data.camps()) {
			if (camp.dimension().equals(level.dimension())
					&& camp.x() == pos.getX() && camp.y() == pos.getY() && camp.z() == pos.getZ()) {
				return Optional.of(camp);
			}
		}
		return Optional.empty();
	}
}
