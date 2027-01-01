package dev.g2xmc.block;

import java.util.Optional;
import java.util.UUID;

import dev.g2xmc.world.camp.CampMenu;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import dev.g2xmc.world.camp.FacilityBindings;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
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
 * Communications terminal: the camp's public activation and purchase point.
 *
 * <p>Any player may right-click to activate (or revive) the camp and open the facility
 * menu. Activation is idempotent and goes through {@link FacilityBindings#activate}; no
 * operator permission is required. Purchases are still settled on the server through
 * {@link CampPurchases#buy}.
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
public class CampTerminalBlock extends StationBlock {
	@Override
	protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moved) {
		super.onPlace(state, level, pos, previous, moved);
		if (level instanceof ServerLevel server) {
			dev.g2xmc.world.camp.SignalCompassTargets.track(server, pos, true);
		}
	}

	public CampTerminalBlock(Properties properties) {
		super(properties, Block.column(16, 0, 16));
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
		dev.g2xmc.world.camp.SignalCompassTargets.track(level, pos, false);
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
		if (!(level instanceof ServerLevel serverLevel)) {
			return InteractionResult.PASS;
		}
		if (!dev.g2xmc.combat.ActionGate.canAct(serverPlayer)
				|| dev.g2xmc.combat.CombatState.isActive(serverPlayer.getUUID())
				|| !pos.closerToCenterThan(serverPlayer.position(), 8.0)
				|| !serverLevel.getBlockState(pos).is(this)) {
			return InteractionResult.FAIL;
		}
		UUID campId = FacilityBindings.activate(serverLevel, pos);
		if (campId == null) {
			serverPlayer.sendOverlayMessage(Component.literal("无法激活通讯台"));
			return InteractionResult.FAIL;
		}
		if (!CampMenu.openFor(serverPlayer, pos, campId)) {
			serverPlayer.sendOverlayMessage(Component.literal("无法打开营地购买界面"));
			return InteractionResult.FAIL;
		}
		return InteractionResult.SUCCESS_SERVER;
	}

	public static String facilityName(Facility facility) {
		return switch (facility) {
			case EXPEDITION_MEMBER_STATION -> "出征队员更换台";
			case WEAPON_VAULT -> "军械库";
			case AMMO_RECYCLING_STATION -> "弹药工坊";
			case MARKET -> "狸猫超市";
			case WAREHOUSE -> "营地仓库";
			case RESPEC -> "洗点台";
			case WEAPON -> "武器工作台";
			case ARMOR -> "护甲工作台";
			case BOARD -> "任务板";
			case BEACON -> "战术投送信标";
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
