package dev.g2xmc.equipment;

import net.minecraft.world.level.GameType;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.mojang.authlib.GameProfile;

import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** WP5: shared weapon/armour bench actions over the real GearFactory path. */
public final class GearWorkbenchActionsGameTest {
	private static ServerPlayer joinAdmin(GameTestHelper helper, String name) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(
				new GameProfile(UUID.randomUUID(), name), false);
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(),
				helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		helper.getLevel().getServer().getPlayerList()
				.placeNewPlayer(connection, player, cookie);
		helper.getLevel().getServer().getPlayerList().op(player.nameAndId(),
				Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
		helper.assertTrue(player.permissions()
						.hasPermission(Permissions.COMMANDS_GAMEMASTER),
				"the bench fixture must hold the gamemaster permission");
		return player;
	}

	private static void leave(GameTestHelper helper, ServerPlayer player) {
		var playerList = helper.getLevel().getServer().getPlayerList();
		try {
			playerList.deop(player.nameAndId());
		} finally {
			player.closeContainer();
			player.getInventory().clearContent();
			player.disconnect();
			playerList.remove(player);
		}
	}

	@GameTest(maxTicks = 80)
	public void ordinaryPlayerUsesBenchAndInvalidInputIsRefusedWithoutConsuming(GameTestHelper helper) {
		ServerPlayer player = joinPlayer(helper, "gear-bench-ordinary");
		try {
			Item part = G2Items.catalogueItem(GearRolls.MIN_PART_ID);
			helper.assertTrue(part != null, "the minimum upgrade part must be registered");
			player.setItemInHand(InteractionHand.MAIN_HAND, GearFactory.create(1, 11L));
			player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(part, 2));
			GearRolls.State before = player.getMainHandItem()
					.get(G2Components.GEAR_ROLL);

			helper.assertTrue(GearWorkbenchActions.apply(player,
							GearWorkbenchActions.Bench.WEAPON,
							GearWorkbenchActions.ROW_UPGRADE),
					"an ordinary player must use the bench");
			helper.assertTrue(player.getOffhandItem().getCount() == 1,
					"the ordinary upgrade must consume exactly one part");
			GearRolls.State upgraded = player.getMainHandItem()
					.get(G2Components.GEAR_ROLL);
			helper.assertTrue(before != null && upgraded != null
							&& upgraded.upgradeParts().contains(GearRolls.MIN_PART_ID)
							&& upgraded.points().equals(before.points())
							&& upgraded.rerolls() == before.rerolls(),
					"the ordinary upgrade must be recorded without touching affixes");

			player.setItemInHand(InteractionHand.MAIN_HAND,
					new ItemStack(G2Items.JUNK_VALUABLE, 1));
			player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(part, 2));
			helper.assertFalse(GearWorkbenchActions.apply(player,
							GearWorkbenchActions.Bench.ARMOR,
							GearWorkbenchActions.ROW_UPGRADE),
					"a non-equipment main hand must still be refused");
			helper.assertTrue(player.getOffhandItem().getCount() == 2,
					"a rejected non-equipment action must not consume a material");
		} finally {
			leave(helper, player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 120)
	public void adminUpgradeClearRerollAndBenchParity(GameTestHelper helper) {
		ServerPlayer player = joinAdmin(helper, "gear-bench-admin");
		try {
			Item part = G2Items.catalogueItem(GearRolls.MIN_PART_ID);
			helper.assertTrue(part != null,
					"the minimum upgrade part must be registered");

			player.setItemInHand(InteractionHand.MAIN_HAND, GearFactory.create(1, 21L));
			player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(part, 2));
			GearRolls.State beforeUpgrade = player.getMainHandItem()
					.get(G2Components.GEAR_ROLL);
			helper.assertTrue(beforeUpgrade != null,
					"a created equipment stack must carry a roll");
			helper.assertFalse(GearWorkbenchActions.label(player,
							GearWorkbenchActions.Bench.WEAPON,
							GearWorkbenchActions.ROW_UPGRADE)
							.getString().isBlank(),
					"the upgrade row must render a non-blank label");

			helper.assertTrue(GearWorkbenchActions.apply(player,
							GearWorkbenchActions.Bench.WEAPON,
							GearWorkbenchActions.ROW_UPGRADE),
					"an administrator upgrade must succeed");
			helper.assertTrue(player.getOffhandItem().getCount() == 1,
					"the upgrade must consume exactly one part");
			GearRolls.State upgraded = player.getMainHandItem()
					.get(G2Components.GEAR_ROLL);
			helper.assertTrue(upgraded != null
							&& upgraded.upgradeParts().contains(GearRolls.MIN_PART_ID),
					"the upgrade must be recorded on the gear");
			helper.assertTrue(upgraded.points().equals(beforeUpgrade.points())
							&& upgraded.rerolls() == beforeUpgrade.rerolls(),
					"the upgrade must not touch affixes or the reroll count");

			Item clear = GearWorkbenchActions.operationMaterial(
					GearWorkbenchActions.Operation.CLEAR);
			helper.assertTrue(clear != null,
					"the clear operation must have a configured material");
			player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(clear, 2));
			helper.assertTrue(GearWorkbenchActions.apply(player,
							GearWorkbenchActions.Bench.ARMOR,
							GearWorkbenchActions.ROW_CLEAR),
					"the armour bench must run the shared clear row");
			helper.assertTrue(player.getOffhandItem().getCount() == 1,
					"clear must consume exactly one material");
			GearRolls.State cleared = player.getMainHandItem()
					.get(G2Components.GEAR_ROLL);
			helper.assertTrue(cleared != null && cleared.upgradeParts().isEmpty(),
					"clear must remove every recorded upgrade");
			helper.assertTrue(cleared.points().equals(upgraded.points())
							&& cleared.rerolls() == upgraded.rerolls(),
					"clear must keep affixes and the reroll count");

			for (GearWorkbenchActions.Operation operation :
					new GearWorkbenchActions.Operation[] {
							GearWorkbenchActions.Operation.REROLL_VALUES,
							GearWorkbenchActions.Operation.REROLL_TYPES,
							GearWorkbenchActions.Operation.REROLL_FULL}) {
				int row = switch (operation) {
					case CLEAR -> GearWorkbenchActions.ROW_CLEAR;
					case REROLL_VALUES -> GearWorkbenchActions.ROW_REROLL_VALUES;
					case REROLL_TYPES -> GearWorkbenchActions.ROW_REROLL_TYPES;
					case REROLL_FULL -> GearWorkbenchActions.ROW_REROLL_FULL;
				};
				Item material = GearWorkbenchActions.operationMaterial(operation);
				helper.assertTrue(material != null,
						operation + " must have a configured material");
				player.setItemInHand(InteractionHand.OFF_HAND,
						new ItemStack(material, 2));
				GearRolls.State before = player.getMainHandItem()
						.get(G2Components.GEAR_ROLL);
				helper.assertTrue(GearWorkbenchActions.apply(player,
								GearWorkbenchActions.Bench.WEAPON, row),
						operation + " must complete on the server");
				helper.assertTrue(player.getOffhandItem().getCount() == 1,
						operation + " must consume exactly one material");
				GearRolls.State after = player.getMainHandItem()
						.get(G2Components.GEAR_ROLL);
				helper.assertTrue(after != null
								&& before != null
								&& after.rerolls() == before.rerolls() + 1,
						operation + " must increment the reroll count");
			}

			GearRolls.State beforeWrong = player.getMainHandItem()
					.get(G2Components.GEAR_ROLL);
			player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(clear, 1));
			helper.assertFalse(GearWorkbenchActions.apply(player,
							GearWorkbenchActions.Bench.WEAPON,
							GearWorkbenchActions.ROW_REROLL_VALUES),
					"a material for another row must be refused");
			helper.assertTrue(player.getOffhandItem().getCount() == 1,
					"a wrong material must not be consumed");
			helper.assertTrue(Objects.equals(beforeWrong,
							player.getMainHandItem().get(G2Components.GEAR_ROLL)),
					"a wrong material must not change the gear");

			player.setItemInHand(InteractionHand.MAIN_HAND,
					new ItemStack(G2Items.JUNK_VALUABLE, 1));
			player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(part, 2));
			helper.assertFalse(GearWorkbenchActions.apply(player,
							GearWorkbenchActions.Bench.ARMOR,
							GearWorkbenchActions.ROW_UPGRADE),
					"a non-equipment main hand must be refused");
			helper.assertTrue(player.getOffhandItem().getCount() == 2,
					"a rejected non-equipment action must not consume a material");

			player.setItemInHand(InteractionHand.MAIN_HAND,
					GearFactory.create(1, 31L));
			player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(part, 1));
			helper.assertTrue(GearWorkbenchActions.apply(player,
							GearWorkbenchActions.Bench.ARMOR,
							GearWorkbenchActions.ROW_UPGRADE),
					"the armour bench must run the shared upgrade row");
			helper.assertTrue(player.getOffhandItem().isEmpty(),
					"the last part must be consumed exactly");
			GearRolls.State armourState = player.getMainHandItem()
					.get(G2Components.GEAR_ROLL);
			helper.assertTrue(armourState != null
							&& armourState.upgradeParts().contains(GearRolls.MIN_PART_ID),
					"the armour bench upgrade must be recorded on the gear");

			helper.assertFalse(GearWorkbenchActions.label(player,
							GearWorkbenchActions.Bench.WEAPON,
							GearWorkbenchActions.ROW_CLEAR)
							.getString().isBlank(),
					"the clear row must render a non-blank label");
			helper.assertFalse(GearWorkbenchActions.label(player,
							GearWorkbenchActions.Bench.ARMOR,
							GearWorkbenchActions.ROW_UPGRADE)
							.getString().isBlank(),
					"the armour upgrade row must render a non-blank label");
			helper.assertFalse(GearWorkbenchActions.label(player,
							GearWorkbenchActions.Bench.WEAPON, 99)
							.getString().isBlank(),
					"an unknown row must still render a label");
		} finally {
			leave(helper, player);
		}
		helper.succeed();
	}

	private static ServerPlayer joinPlayer(GameTestHelper helper, String name) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(
				new GameProfile(UUID.randomUUID(), name), false);
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(),
				helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		helper.getLevel().getServer().getPlayerList()
				.placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		player.getInventory().clearContent();
		helper.assertFalse(player.permissions()
						.hasPermission(Permissions.COMMANDS_GAMEMASTER),
				"the ordinary bench fixture must not hold commands/gamemaster");
		return player;
	}
}
