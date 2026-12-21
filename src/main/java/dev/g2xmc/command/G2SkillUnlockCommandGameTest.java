package dev.g2xmc.command;

import java.util.Optional;

import com.mojang.brigadier.CommandDispatcher;

import dev.g2xmc.character.CharacterSwitch;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.skill.SkillExecutor;
import dev.g2xmc.skill.SkillProgression;
import dev.g2xmc.skill.Skills;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.Permissions;

/**
 * 技能解锁权限：走真实 {@code /g2 skill …} 命令路径验收管理员解锁、连续升级、
 * 满级与点数不足拒绝、跨角色拒绝、切角清空退款，以及「解锁只认管理员、施放对普通玩家开放」的边界。
 *
 * <p>权限夹具沿用 {@code DisassemblyMachineGameTest}：GameTestServer 的 mock 玩家默认不带
 * gamemaster，测试里显式 {@code PlayerList#op} 提权，{@code finally} 里 deop 还原，绝不改
 * {@code G2Permissions} 的门禁条件。
 */
public final class G2SkillUnlockCommandGameTest {
	private static final String NUE_ACTIVE = "nue_active";
	private static final String NUE_ULTIMATE = "nue_ultimate";
	private static final String AYA_ACTIVE = "aya_active";
	private static final String AYA_ULTIMATE = "aya_ultimate";
	private static final String MMJ_ACTIVE = "mmj_active";
	private static final String MMJ_ULTIMATE = "mmj_ultimate";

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

	private static PlayerProfile fresh(ServerPlayer player, String character, int points) {
		PlayerProfile profile = Profiles.get(player);
		profile.active = character;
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
			int cost = SkillProgression.levelCost(AYA_ACTIVE);
			PlayerProfile profile = fresh(player, "aya", cost + 2);
			SkillExecutor.clearCooldowns();
			op(helper, player);

			CommandSourceStack source = player.createCommandSourceStack();
			helper.assertTrue(G2Permissions.admin(source), "提升到 gamemaster 的来源必须通过 admin 门禁");
			CommandDispatcher<CommandSourceStack> dispatcher = source.getServer().getCommands().getDispatcher();

			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock " + AYA_ACTIVE) == 1,
					"`g2 skill unlock " + AYA_ACTIVE + "` 必须报告成功");
			helper.assertTrue(profile.current().skillLevel(AYA_ACTIVE) == 1,
					"命令必须给当前角色解锁 " + AYA_ACTIVE);
			helper.assertTrue(profile.current().skillPoints == 2,
					"命令必须按表扣 " + cost + " 点，实际剩余 " + profile.current().skillPoints);
			helper.assertTrue(profile.current().paid.getOrDefault(AYA_ACTIVE, -1) == cost,
					"账本必须记录实扣点数 " + cost);
			helper.assertTrue(SkillExecutor.remaining(player, AYA_ACTIVE) == 0,
					"解锁本身不得开始冷却");
			helper.assertTrue(SkillProgression.maxLevel(AYA_ACTIVE) == 1,
					"主动技能最多 1 级");

			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock " + AYA_ACTIVE) == 0,
					"主动技能达到 1 级后再次解锁必须失败");
			helper.assertTrue(profile.current().skillLevel(AYA_ACTIVE) == 1,
					"满级拒绝不得改动主动技能等级");
			helper.assertTrue(profile.current().skillPoints == 2,
					"满级拒绝不得继续扣点，实际剩余 " + profile.current().skillPoints);
		} finally {
			SkillExecutor.clearCooldowns();
			Profiles.set(player, new PlayerProfile());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void ultimateUpgradesThreeTiersThenRefusesAtMaxLevel(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		try {
			int cost = SkillProgression.levelCost(AYA_ULTIMATE);
			PlayerProfile profile = fresh(player, "aya", cost * 3);
			SkillExecutor.clearCooldowns();
			op(helper, player);
			CommandSourceStack source = player.createCommandSourceStack();
			CommandDispatcher<CommandSourceStack> dispatcher = source.getServer().getCommands().getDispatcher();

			for (int level = 1; level <= SkillProgression.ULTIMATE_MAX_LEVEL; level++) {
				helper.assertTrue(run(helper, dispatcher, source,
						"g2 skill unlock " + AYA_ULTIMATE) == 1,
						"必杀第 " + level + " 档解锁必须成功");
				helper.assertTrue(profile.current().skillLevel(AYA_ULTIMATE) == level,
						"必杀必须升到 " + level + " 级，实际 "
								+ profile.current().skillLevel(AYA_ULTIMATE));
				helper.assertTrue(profile.current().skillPoints == cost * (3 - level),
						"第 " + level + " 档后剩余点数应为 " + cost * (3 - level)
								+ "，实际 " + profile.current().skillPoints);
				helper.assertTrue(profile.current().paid.getOrDefault(AYA_ULTIMATE, -1) == cost * level,
						"paid 必须累计到 " + cost * level + "，实际 "
								+ profile.current().paid.get(AYA_ULTIMATE));
			}

			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock " + AYA_ULTIMATE) == 0,
					"必杀 III 级后再次解锁必须被拒绝（满级）");
			helper.assertTrue(profile.current().skillLevel(AYA_ULTIMATE) == 3,
					"满级拒绝不得改动必杀等级");
			helper.assertTrue(profile.current().skillPoints == 0,
					"满级拒绝不得扣点，实际剩余 " + profile.current().skillPoints);
			helper.assertTrue(profile.current().paid.getOrDefault(AYA_ULTIMATE, -1) == cost * 3,
					"满级拒绝不得改动累计账本");
		} finally {
			SkillExecutor.clearCooldowns();
			Profiles.set(player, new PlayerProfile());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void upgradeWithoutPointsLeavesLevelAndLedgerUnchanged(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		try {
			int cost = SkillProgression.levelCost(AYA_ULTIMATE);
			PlayerProfile profile = fresh(player, "aya", cost);
			SkillExecutor.clearCooldowns();
			op(helper, player);
			CommandSourceStack source = player.createCommandSourceStack();
			CommandDispatcher<CommandSourceStack> dispatcher = source.getServer().getCommands().getDispatcher();

			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock " + AYA_ULTIMATE) == 1,
					"第一档必杀必须成功");
			helper.assertTrue(profile.current().skillLevel(AYA_ULTIMATE) == 1
							&& profile.current().skillPoints == 0
							&& profile.current().paid.getOrDefault(AYA_ULTIMATE, -1) == cost,
					"第一档必杀必须扣完点数并记账");

			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock " + AYA_ULTIMATE) == 0,
					"点数不足时升级第二档必须失败");
			helper.assertTrue(profile.current().skillLevel(AYA_ULTIMATE) == 1,
					"点数不足不得提升等级");
			helper.assertTrue(profile.current().skillPoints == 0,
					"点数不足不得变成负分");
			helper.assertTrue(profile.current().paid.getOrDefault(AYA_ULTIMATE, -1) == cost,
					"点数不足不得改动账本");

			profile.current().skillPoints = cost;
			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock " + AYA_ULTIMATE) == 1,
					"补足点数后第二档必杀必须成功");
			helper.assertTrue(profile.current().skillLevel(AYA_ULTIMATE) == 2
							&& profile.current().skillPoints == 0
							&& profile.current().paid.getOrDefault(AYA_ULTIMATE, -1) == cost * 2,
					"第二档必杀必须扣点并累计账本");

			profile.current().skillPoints = 0;
			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock " + AYA_ULTIMATE) == 0,
					"第三档点数不足必须失败");
			helper.assertTrue(profile.current().skillLevel(AYA_ULTIMATE) == 2
							&& profile.current().skillPoints == 0
							&& profile.current().paid.getOrDefault(AYA_ULTIMATE, -1) == cost * 2,
					"第三档点数不足不得改动等级、点数或账本");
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
			int cost = SkillProgression.levelCost(AYA_ACTIVE);
			PlayerProfile profile = fresh(player, "aya", 0);
			SkillExecutor.clearCooldowns();
			op(helper, player);
			CommandSourceStack source = player.createCommandSourceStack();
			CommandDispatcher<CommandSourceStack> dispatcher = source.getServer().getCommands().getDispatcher();

			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock not_a_skill") == 0,
					"未知技能必须返回失败");
			helper.assertTrue(profile.current().skillPoints == 0,
					"未知技能不得扣点");

			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock " + AYA_ACTIVE) == 0,
					"点数不足必须返回失败（NO_POINTS）");
			helper.assertTrue(profile.current().skillLevel(AYA_ACTIVE) == 0,
					"点数不足不得解锁 " + AYA_ACTIVE);
			helper.assertTrue(profile.current().skillPoints == 0,
					"点数不足不得变成负分");
			helper.assertTrue(!profile.current().paid.containsKey(AYA_ACTIVE),
					"点数不足不得写入账本");

			profile.current().skillPoints = cost;
			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock " + AYA_ACTIVE) == 1,
					"补足点数后首次解锁必须成功");
			int afterFirst = profile.current().skillPoints;
			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock " + AYA_ACTIVE) == 0,
					"重复解锁必须返回失败（ALREADY_UNLOCKED）");
			helper.assertTrue(profile.current().skillPoints == afterFirst,
					"重复解锁不得扣点，剩余应为 " + afterFirst + " 实际 " + profile.current().skillPoints);
			helper.assertTrue(profile.current().skillLevel(AYA_ACTIVE) == 1,
					"重复解锁不得改动已解锁状态");

			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock not_a_skill") == 0,
					"未知技能必须返回失败");
			helper.assertTrue(profile.current().skillPoints == afterFirst,
					"未知技能不得扣点");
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
			int cost = SkillProgression.levelCost(MMJ_ULTIMATE);
			PlayerProfile profile = fresh(player, "aya", cost + 1);
			SkillExecutor.clearCooldowns();
			op(helper, player);
			CommandSourceStack source = player.createCommandSourceStack();
			CommandDispatcher<CommandSourceStack> dispatcher = source.getServer().getCommands().getDispatcher();

			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock " + MMJ_ACTIVE) == 0,
					"当前角色 aya 解锁 mmj 的主动必须被拒绝（NOT_OWNER）");
			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock " + MMJ_ULTIMATE) == 0,
					"当前角色 aya 解锁 mmj 的必杀必须被拒绝（NOT_OWNER）");
			helper.assertTrue(profile.current().skillLevel(MMJ_ACTIVE) == 0
							&& profile.current().skillLevel(MMJ_ULTIMATE) == 0,
					"跨角色请求不得写入技能表");
			helper.assertTrue(profile.current().skillPoints == cost + 1,
					"跨角色请求不得扣点，剩余应为 " + (cost + 1) + " 实际 " + profile.current().skillPoints);
			helper.assertTrue(profile.of("mmj").skillLevel(MMJ_ULTIMATE) == 0
							&& profile.of("mmj").paid.isEmpty(),
					"跨角色请求不得改动目标角色账本");

			profile.active = "mmj";
			profile.current().skillPoints = cost + 1;
			helper.assertTrue(run(helper, dispatcher, source, "g2 skill unlock " + MMJ_ULTIMATE) == 1,
					"切换到 mmj 后同一条命令必须成功");
			helper.assertTrue(profile.current().skillLevel(MMJ_ULTIMATE) == 1,
					"mmj 必须拿到 " + MMJ_ULTIMATE);
			helper.assertTrue(profile.current().skillPoints == 1,
					"mmj 的解锁必须按表扣 " + cost + " 点，实际剩余 " + profile.current().skillPoints);
			helper.assertTrue(profile.current().paid.getOrDefault(MMJ_ULTIMATE, -1) == cost,
					"mmj 的账本必须记录实扣点数 " + cost);
		} finally {
			SkillExecutor.clearCooldowns();
			Profiles.set(player, new PlayerProfile());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void characterSwitchRefundsCumulativeUltimatePaidAndClearsToAvoidDoubleRefund(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.getInventory().clearContent();
		try {
			int cost = SkillProgression.levelCost(AYA_ULTIMATE);
			int startPoints = cost * 3 + 2;
			PlayerProfile profile = fresh(player, "aya", startPoints);
			SkillExecutor.clearCooldowns();
			op(helper, player);
			CommandSourceStack source = player.createCommandSourceStack();
			CommandDispatcher<CommandSourceStack> dispatcher = source.getServer().getCommands().getDispatcher();

			for (int level = 1; level <= 3; level++) {
				helper.assertTrue(run(helper, dispatcher, source,
						"g2 skill unlock " + AYA_ULTIMATE) == 1,
						"必杀第 " + level + " 档必须解锁成功");
			}
			CharacterState aya = profile.of("aya");
			helper.assertTrue(aya.skillLevel(AYA_ULTIMATE) == 3
							&& aya.skillPoints == 2
							&& aya.paid.getOrDefault(AYA_ULTIMATE, -1) == cost * 3,
					"升级完成后应为 3 级、剩余 2 点、累计支付 " + cost * 3);

			helper.assertTrue(CharacterSwitch.switchTo(player, "mmj", true)
					== CharacterSwitch.Result.SWITCHED, "切走 aya 必须成功");
			helper.assertTrue(aya.skillLevel(AYA_ULTIMATE) == 3
							&& aya.skillPoints == 2
							&& aya.paid.getOrDefault(AYA_ULTIMATE, -1) == cost * 3,
					"切走不得改动当前角色的等级、点数或账本");

			helper.assertTrue(CharacterSwitch.switchTo(player, "aya", true)
					== CharacterSwitch.Result.SWITCHED, "切回 aya 必须成功");
			helper.assertTrue(aya.skillPoints == startPoints,
					"切回必须按累计 paid 退还 " + cost * 3 + " 点，实际剩余 " + aya.skillPoints);
			helper.assertTrue(aya.skills.isEmpty() && aya.paid.isEmpty(),
					"切角退款必须同时清空等级与累计账本");

			helper.assertTrue(CharacterSwitch.switchTo(player, "mmj", true)
					== CharacterSwitch.Result.SWITCHED, "再次切走必须成功");
			helper.assertTrue(CharacterSwitch.switchTo(player, "aya", true)
					== CharacterSwitch.Result.SWITCHED, "再次切回必须成功");
			helper.assertTrue(aya.skillPoints == startPoints
							&& aya.skills.isEmpty() && aya.paid.isEmpty(),
					"已清空的账本不得重复退款，剩余应为 " + startPoints + " 实际 " + aya.skillPoints);

			helper.assertTrue(SkillProgression.unlock(player, AYA_ULTIMATE)
					== SkillProgression.Result.UNLOCKED, "退款后重新解锁必须成功");
			helper.assertTrue(aya.skillLevel(AYA_ULTIMATE) == 1
							&& aya.skillPoints == startPoints - cost
							&& aya.paid.getOrDefault(AYA_ULTIMATE, -1) == cost,
					"重新解锁只能从 1 级开始，并按当前单价重新记账");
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
			int startPoints = SkillProgression.levelCost(NUE_ACTIVE)
					+ SkillProgression.levelCost(NUE_ULTIMATE) + 1;
			PlayerProfile profile = fresh(player, "nue", startPoints);
			SkillExecutor.clearCooldowns();
			op(helper, player);
			CommandSourceStack adminSource = player.createCommandSourceStack();
			CommandDispatcher<CommandSourceStack> dispatcher =
					adminSource.getServer().getCommands().getDispatcher();

			helper.assertTrue(run(helper, dispatcher, adminSource, "g2 skill unlock " + NUE_ACTIVE) == 1,
					"管理员必须先解锁 " + NUE_ACTIVE);
			helper.assertTrue(run(helper, dispatcher, adminSource, "g2 skill unlock " + NUE_ULTIMATE) == 1,
					"管理员必须先解锁 " + NUE_ULTIMATE);
			int pointsBefore = profile.current().skillPoints;

			deop(player);
			CommandSourceStack normalSource = player.createCommandSourceStack();
			helper.assertFalse(G2Permissions.admin(normalSource),
					"deop 之后不得再通过 admin 门禁");
			helper.assertFalse(G2Permissions.debug(normalSource),
					"deop 之后不得通过 debug 门禁");

			dev.g2xmc.combat.WeaponSlots.setCombat(player, true);
			int cooldown = Skills.of(NUE_ACTIVE).cooldownTicks();
			helper.assertTrue(run(helper, dispatcher, normalSource, "g2 skill " + NUE_ACTIVE) == 1,
					"普通玩家必须能施放已解锁技能（自服务分支不设门禁）");
			helper.assertTrue(SkillExecutor.remaining(player, NUE_ACTIVE) == cooldown,
					"施放后冷却必须等于技能表值 " + cooldown + "，实际 "
							+ SkillExecutor.remaining(player, NUE_ACTIVE));
			helper.assertTrue(run(helper, dispatcher, normalSource, "g2 skill " + NUE_ACTIVE) == 0,
					"冷却中再次施放必须被拒绝");
			helper.assertTrue(SkillExecutor.remaining(player, NUE_ACTIVE) == cooldown,
					"被拒绝的施放不得刷新或缩短冷却");

			runRefused(helper, dispatcher, normalSource, "g2 skill unlock " + NUE_ULTIMATE);
			helper.assertTrue(profile.current().skillLevel(NUE_ULTIMATE) == 1,
					"普通玩家的解锁请求不得升级必杀");
			helper.assertTrue(profile.current().skillPoints == pointsBefore,
					"被拒绝的解锁请求不得扣点，剩余应为 " + pointsBefore
							+ " 实际 " + profile.current().skillPoints);
			helper.assertTrue(profile.current().skillLevel(NUE_ACTIVE) == 1,
					"管理员此前的解锁必须保持有效");
		} finally {
			dev.g2xmc.combat.WeaponSlots.setCombat(player, false);
			deop(player);
			SkillExecutor.clearCooldowns();
			Profiles.set(player, new PlayerProfile());
		}
		helper.succeed();
	}
}
