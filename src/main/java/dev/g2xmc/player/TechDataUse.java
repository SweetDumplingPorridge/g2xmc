package dev.g2xmc.player;

import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.Downed;
import dev.g2xmc.command.G2Permissions;
import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.TechDataRules;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class TechDataUse {
	private static final int MIN_REWARD = 250;
	private static final int MAX_REWARD = 3000;
	private static final double ANCHOR_RADIUS = 8.0D;
	private static final double ANCHOR_RADIUS_SQ = ANCHOR_RADIUS * ANCHOR_RADIUS;

	private TechDataUse() {
	}

	public static void init() {
		TechDataRules.points(1387); // Validate the resource during initialization.
		UseItemCallback.EVENT.register(TechDataUse::use);
	}

	static InteractionResult use(Player player, Level level, InteractionHand hand) {
		if (level.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResult.PASS;
		}
		ItemStack stack = serverPlayer.getItemInHand(hand);
		if (stack.isEmpty()) {
			return InteractionResult.PASS;
		}
		int globalId = G2Items.catalogueId(stack.getItem());
		if (globalId <= 0) {
			return InteractionResult.PASS;
		}
		int reward = TechDataRules.points(globalId);
		if (reward <= 0) {
			return InteractionResult.PASS;
		}
		if (reward < MIN_REWARD || reward > MAX_REWARD) {
			return refuse(serverPlayer, "技术资料奖励配置越界");
		}
		if (!G2Permissions.admin(serverPlayer.createCommandSourceStack())) {
			return refuse(serverPlayer, "仅管理员可试验使用技术资料");
		}
		if (!serverPlayer.isAlive() || serverPlayer.isSpectator() || Downed.isDowned(serverPlayer)
				|| CombatState.isActive(serverPlayer.getUUID())) {
			return refuse(serverPlayer, "战斗中不可使用技术资料");
		}
		if (!nearAnchor(serverPlayer)) {
			return refuse(serverPlayer, "请在已登记的营地终端 8 格内使用");
		}
		PlayerProfile profile = Profiles.get(serverPlayer);
		long balance = Economy.get(profile, EconomyRules.Currency.TECH);
		if (reward > Long.MAX_VALUE - balance) {
			return refuse(serverPlayer, "科研点已达上限");
		}
		stack.shrink(1);
		Economy.add(profile, EconomyRules.Currency.TECH, reward);
		serverPlayer.sendOverlayMessage(Component.literal("科研点 +" + reward));
		return InteractionResult.SUCCESS;
	}

	private static boolean nearAnchor(ServerPlayer player) {
		var server = player.level().getServer();
		if (server == null) {
			return false;
		}
		CampSavedData data = CampPurchases.data(server);
		for (CampSavedData.Camp camp : data.camps()) {
			if (!camp.active() || !camp.dimension().equals(player.level().dimension())) {
				continue;
			}
			if (player.distanceToSqr(camp.x() + 0.5D, camp.y() + 0.5D,
					camp.z() + 0.5D) <= ANCHOR_RADIUS_SQ) {
				BlockPos pos = new BlockPos(camp.x(), camp.y(), camp.z());
				if (player.level().getBlockState(pos).is(G2Blocks.CAMP_TERMINAL)) {
					return true;
				}
			}
		}
		return false;
	}

	private static InteractionResult refuse(ServerPlayer player, String message) {
		player.sendOverlayMessage(Component.literal(message));
		return InteractionResult.FAIL;
	}
}
