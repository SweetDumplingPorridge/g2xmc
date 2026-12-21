package dev.g2xmc.command;

import java.util.Optional;

import com.mojang.brigadier.CommandDispatcher;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.skill.SkillExecutor;
import dev.g2xmc.skill.Skills;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.Permissions;

/**
 * 技能解锁权限：走真实 {@code /g2 skill …} 命令路径验收管理员解锁、扣点、重复与跨角色拒绝、
 * 以及「解锁只认管理员、施放对普通玩家开放」的边界。
 *
 * <p>权限夹具沿用 {@code DisassemblyMachineGameTest}：GameTestServer 的 mock 玩家默认不带
 * gamemaster，测试里显式 {@code PlayerList#op} 提权，{@code finally} 里 deop 还原，绝不改
 * {@code G2Permissions} 的门禁条件。
 */
public final class G2SkillUnlockCommandGameTest {

	/** Grants the gamemaster level the admin gate checks, and proves the fixture took. */
	private static void op(GameTestHelper helper, ServerPlayer player) {
		helper.getLevel().getServer().getPlayerList().op(player.nameAndId(),
				Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
		helper.assertTrue(player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
				"提权夹具必须拿到 gamemaster 权限");
	}

	/** Deop: the entry is removed once per test even if an assertion failed. */
	private static void deop(ServerPlayer player) {
		player.level().getServer().getPlayerList().deop(player.nameAndId());
	}

	/** Runs a command that must be dispatchable for this source. */
	private static int run(GameTestHelper helper,
			CommandDispatcher<CommandSourceStack> dispatcher, CommandSourceStack source, String command) {
		try {
			return dispatcher.execute(command, source);
		} catch (Exception e) {
			helper.fail("`" + command + "` 必须可执行，实际抛出: " + e);
			return -1;
		}
	}

	/** Asserts the command is refused by brigadier's requires() gate at dispatch time. */
	private static void runRefused(GameTestHelper helper,
			CommandDispatcher<CommandSourceStack> dispatcher, CommandSourceStack source, String command) {
		boolean refused = false;
		try {
			dispatcher.execute(command, source);
		} catch (Exception e) {
			refused = true;
		}
		helper.assertTrue(refused, "`" + command + "` 必须对普通玩家被拒绝");
	}

	private static PlayerProfile freshAya(ServerPlayer player, int points) {
		PlayerProfile profile = Profiles.get(player);
		profile.active = "aya";
		profile.current().skills.clear();
		profile.current().paid.clear();
		profile.current().skillPoints = points;
		return profile;
	}

	@GameTest(maxTicks = 60)
	public void adminUnlockThroughTheRealCommandChargesTheTableCostAndUnlocks(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		try {
			PlayerProfile profile = freshAya(player, 5);
			SkillExecutor.clearCooldowns();
			op(helper, player);

			CommandSourceStack source = player.createCommandSourceStack();
			helper.assertTrue(G2Permissions.admin(source), "提升到 gamemaster 的来源必须通过 admin 门禁");
			CommandDispatcher<CommandSourceStack> dispatcher = source.getServer().getCommands().getDispatcher();

			int cost = Math.max(1, GameplayData.skill("wind_dash").skillPointCost());
			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock wind_dash") == 1,
					"`g2 skill unlock wind_dash` 必须报告成功");
			helper.assertTrue(profile.current().skillLevel("wind_dash") == 1,
					"命令必须给当前角色解锁 wind_dash");
			helper.assertTrue(profile.current().skillPoints == 5 - cost,
					"命令必须按表扣 " + cost + " 点，实际剩余 " + profile.current().skillPoints);
			helper.assertTrue(profile.current().paid.getOrDefault("wind_dash", -1) == cost,
					"账本必须记录实扣点数 " + cost);
			helper.assertTrue(SkillExecutor.remaining(player, "wind_dash") == 0,
					"解锁本身不得开始冷却");
		} finally {
			SkillExecutor.clearCooldowns();
			Profiles.set(player, new PlayerProfile());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void repeatedUnknownAndUnfundedUnlocksAreRefusedWithoutCharging(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		try {
			PlayerProfile profile = freshAya(player, 5);
			SkillExecutor.clearCooldowns();
			op(helper, player);
			CommandSourceStack source = player.createCommandSourceStack();
			CommandDispatcher<CommandSourceStack> dispatcher = source.getServer().getCommands().getDispatcher();

			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock wind_dash") == 1,
					"首次解锁必须成功");
			int afterFirst = profile.current().skillPoints;

			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock wind_dash") == 0,
					"重复解锁必须返回失败（ALREADY_UNLOCKED）");
			helper.assertTrue(profile.current().skillPoints == afterFirst,
					"重复解锁不得扣点，剩余应为 " + afterFirst + " 实际 " + profile.current().skillPoints);
			helper.assertTrue(profile.current().skillLevel("wind_dash") == 1,
					"重复解锁不得改动已解锁状态");

			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock not_a_skill") == 0,
					"未知技能必须返回失败");
			helper.assertTrue(profile.current().skillPoints == afterFirst,
					"未知技能不得扣点");

			profile.current().skillPoints = 0;
			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock wind_blade") == 0,
					"点数不足必须返回失败（NO_POINTS）");
			helper.assertTrue(profile.current().skillLevel("wind_blade") == 0,
					"点数不足不得解锁 wind_blade");
			helper.assertTrue(profile.current().skillPoints == 0,
					"点数不足不得变成负分");
		} finally {
			SkillExecutor.clearCooldowns();
			Profiles.set(player, new PlayerProfile());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void unlockingAnotherCharactersSkillIsRefusedUntilThatCharacterIsActive(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		try {
			PlayerProfile profile = freshAya(player, 3);
			SkillExecutor.clearCooldowns();
			op(helper, player);
			CommandSourceStack source = player.createCommandSourceStack();
			CommandDispatcher<CommandSourceStack> dispatcher = source.getServer().getCommands().getDispatcher();

			// iron_wall 的 owner 是 mmj（CharacterActionsGameTest 已固定该归属）。
			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock iron_wall") == 0,
					"当前角色 aya 解锁 mmj 的 iron_wall 必须被拒绝（NOT_OWNER）");
			helper.assertTrue(profile.current().skillLevel("iron_wall") == 0,
					"跨角色请求不得写入技能表");
			helper.assertTrue(profile.current().skillPoints == 3,
					"跨角色请求不得扣点，剩余应为 3 实际 " + profile.current().skillPoints);

			profile.active = "mmj";
			profile.current().skillPoints = 3;
			int cost = Math.max(1, GameplayData.skill("iron_wall").skillPointCost());
			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock iron_wall") == 1,
					"切换到 mmj 后同一条命令必须成功");
			helper.assertTrue(profile.current().skillLevel("iron_wall") == 1,
					"mmj 必须拿到 iron_wall");
			helper.assertTrue(profile.current().skillPoints == 3 - cost,
					"mmj 的解锁必须按表扣 " + cost + " 点，实际剩余 " + profile.current().skillPoints);
		} finally {
			SkillExecutor.clearCooldowns();
			Profiles.set(player, new PlayerProfile());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void cooldownIsEnforcedOnCastWhileUnlockStaysAdminOnly(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		try {
			PlayerProfile profile = freshAya(player, 3);
			SkillExecutor.clearCooldowns();
			op(helper, player);
			CommandSourceStack adminSource = player.createCommandSourceStack();
			CommandDispatcher<CommandSourceStack> dispatcher =
					adminSource.getServer().getCommands().getDispatcher();

			helper.assertTrue(run(helper, dispatcher, adminSource, "g2 skill unlock wind_dash") == 1,
					"管理员必须先解锁 wind_dash");
			helper.assertTrue(run(helper, dispatcher, adminSource, "g2 skill unlock wind_blade") == 1,
					"管理员必须先解锁 wind_blade");
			int pointsBefore = profile.current().skillPoints;

			deop(player);
			CommandSourceStack normalSource = player.createCommandSourceStack();
			helper.assertFalse(G2Permissions.admin(normalSource),
					"deop 之后不得再通过 admin 门禁");
			helper.assertFalse(G2Permissions.debug(normalSource),
					"deop 之后不得通过 debug 门禁");

			int cooldown = Skills.of("wind_dash").cooldownTicks();
			helper.assertTrue(run(helper, dispatcher, normalSource, "g2 skill wind_dash") == 1,
					"普通玩家必须能施放已解锁技能（自服务分支不设门禁）");
			helper.assertTrue(SkillExecutor.remaining(player, "wind_dash") == cooldown,
					"施放后冷却必须等于技能表值 " + cooldown + "，实际 "
							+ SkillExecutor.remaining(player, "wind_dash"));
			helper.assertTrue(run(helper, dispatcher, normalSource, "g2 skill wind_dash") == 0,
					"冷却中再次施放必须被拒绝");
			helper.assertTrue(SkillExecutor.remaining(player, "wind_dash") == cooldown,
					"被拒绝的施放不得刷新或缩短冷却");

			runRefused(helper, dispatcher, normalSource, "g2 skill unlock aya_hammer");
			helper.assertTrue(profile.current().skillLevel("aya_hammer") == 0,
					"普通玩家的解锁请求不得生效");
			helper.assertTrue(profile.current().skillPoints == pointsBefore,
					"被拒绝的解锁请求不得扣点，剩余应为 " + pointsBefore
							+ " 实际 " + profile.current().skillPoints);
			helper.assertTrue(profile.current().skillLevel("wind_dash") == 1,
					"管理员此前的解锁必须保持有效");
		} finally {
			deop(player);
			SkillExecutor.clearCooldowns();
			Profiles.set(player, new PlayerProfile());
		}
		helper.succeed();
	}
}
