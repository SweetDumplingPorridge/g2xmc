package dev.g2xmc.gametest;

import java.util.List;
import java.util.Optional;

import dev.g2xmc.character.CharacterSwitch;
import dev.g2xmc.registry.G2Components;
import dev.g2xmc.registry.G2Items;
import dev.g2xmc.skill.SkillTimers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundClientCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.gamerules.GameRules;
import dev.g2xmc.combat.WeaponLoadout;
import dev.g2xmc.combat.ExclusiveSidearms;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.character.Characters;
import dev.g2xmc.combat.CombatBackpack;
import dev.g2xmc.combat.CombatEating;
import dev.g2xmc.combat.CombatBackpackMenu;
import dev.g2xmc.combat.CombatBackpackNetwork;
import dev.g2xmc.combat.CombatHandPolicy;
import dev.g2xmc.combat.CombatInteractionLock;
import dev.g2xmc.combat.CombatSession;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.EmergencyTreatment;
import dev.g2xmc.combat.WeaponSlots;
import dev.g2xmc.player.EmergencySlot;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.skill.SkillExecutor;
import dev.g2xmc.skill.SkillProgression;
import dev.g2xmc.skill.Skills;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

/**
 * 第五批双玩家回归：战斗/普通态隔离、技能门禁与冷却隔离、I 背包管理员门禁、
 * T 对真实药水的服务端独立补货。
 */
public final class TwoPlayerCombatRegressionGameTest {
	private static final List<String> ROSTER =
			List.of("aya", "mmj", "nue", "res", "ten", "yuk");

	private static void leave(GameTestHelper helper, ServerPlayer player) {
		if (player == null) {
			return;
		}
		var list = helper.getLevel().getServer().getPlayerList();
		try {
			list.deop(player.nameAndId());
		} finally {
			EmergencyTreatment.cancel(player);
			player.closeContainer();
			player.disconnect();
			list.remove(player);
		}
	}

	private static void placeApart(GameTestHelper helper, ServerPlayer first, ServerPlayer second) {
		BlockPos firstPos = helper.absolutePos(new BlockPos(2, 2, 2));
		BlockPos secondPos = helper.absolutePos(new BlockPos(18, 2, 2));
		first.setPos(firstPos.getX() + 0.5, firstPos.getY() + 1.0, firstPos.getZ() + 0.5);
		second.setPos(secondPos.getX() + 0.5, secondPos.getY() + 1.0, secondPos.getZ() + 0.5);
	}

	private static void op(GameTestHelper helper, ServerPlayer player) {
		helper.getLevel().getServer().getPlayerList().op(player.nameAndId(),
				Optional.of(LevelBasedPermissionSet.GAMEMASTER), Optional.empty());
		helper.assertTrue(player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
				"管理员夹具必须拿到 gamemaster 权限");
	}



	private static void lockCharacter(ServerPlayer player, String characterId) {
		PlayerProfile profile = Profiles.get(player);
		profile.active = characterId;
		profile.current().skills.clear();
		profile.current().paid.clear();
		profile.current().skillPoints = 10;
	}

	private static void unlock(GameTestHelper helper, ServerPlayer player, String characterId) {
		PlayerProfile profile = Profiles.get(player);
		helper.assertTrue(characterId.equals(profile.active),
				"解锁夹具必须先切换到 " + characterId);
		for (String skillId : List.of(characterId + "_active", characterId + "_ultimate")) {
			SkillProgression.Result result = SkillProgression.unlock(player, skillId);
			helper.assertTrue(result == SkillProgression.Result.UNLOCKED,
					"解锁 " + skillId + " 失败：" + result);
			helper.assertTrue(SkillProgression.isUnlocked(player, skillId),
					skillId + " 解锁后必须可读为已解锁");
		}
	}

	private static void assertRosterSkillIds(GameTestHelper helper) {
		for (String id : ROSTER) {
			helper.assertTrue(Characters.exists(id), "缺少角色：" + id);
			List<String> skills = Characters.of(id).skills();
			String active = id + "_active";
			String ultimate = id + "_ultimate";
			helper.assertTrue(skills.size() == 2 && skills.contains(active) && skills.contains(ultimate),
					id + " 必须只暴露 " + active + " 与 " + ultimate + "，实际为 " + skills);
			helper.assertTrue(Skills.of(active) != null && Skills.of(ultimate) != null,
					id + " 的主动与必杀必须注册为技能");
		}
	}

	private static int countInInventory(ServerPlayer player, Item item) {
		int total = 0;
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack stack = player.getInventory().getItem(i);
			if (stack.is(item)) {
				total += stack.getCount();
			}
		}
		return total;
	}

	private static void loadPotionIntoEmergency(GameTestHelper helper, ServerPlayer player,
			int inventoryIndex, ItemStack potion) {
		helper.assertTrue(EmergencySlot.get(player).isEmpty(),
				"前置条件：应急格必须为空");
		player.getInventory().setItem(inventoryIndex, potion.copy());
		long before = EmergencySlot.version(player);
		helper.assertTrue(EmergencySlot.swap(player, inventoryIndex),
				"应急格必须可直接与背包槽 " + inventoryIndex + " 交换");
		helper.assertTrue(EmergencySlot.version(player) != before,
				"交换后应急格版本必须递增");
		ItemStack loaded = EmergencySlot.get(player);
		helper.assertTrue(ItemStack.isSameItemSameComponents(loaded, potion) && loaded.getCount() == 1,
				"交换必须把原药水栈完整放入应急格");
	}

	private static void finishTreatment(GameTestHelper helper, ServerPlayer player, String label) {
		int guard = 0;
		while (EmergencyTreatment.busy(player) && guard++ < 200) {
			CombatEating.tick(player);
		}
		helper.assertFalse(EmergencyTreatment.busy(player),
				label + " 的 T 使用必须在 200 次 tick 内结束");
		helper.assertTrue(EmergencyTreatment.remaining(player) == 0,
				label + " 结束后剩余使用 tick 必须为 0");
	}

	@GameTest(maxTicks = 120)
	public void twoPlayersIsolateCombatModeAndSkillCooldowns(GameTestHelper helper) {
		ServerPlayer combat = MockConnection.named(helper, "wp6-combat");
		ServerPlayer normal = MockConnection.named(helper, "wp6-normal");
		try {
			placeApart(helper, combat, normal);
			assertRosterSkillIds(helper);
			lockCharacter(combat, "nue");
			lockCharacter(normal, "mmj");

			helper.assertTrue(WeaponSlots.setCombat(combat, true),
					"第一名玩家必须能进入战斗态");
			helper.assertTrue(CombatState.isActive(combat.getUUID()),
					"第一名玩家战斗态必须生效");
			helper.assertTrue(CombatSession.inSession(combat),
					"第一名玩家必须建立战斗会话");
			helper.assertFalse(CombatState.isActive(normal.getUUID()),
					"第二名玩家必须保持普通态");
			helper.assertFalse(CombatSession.inSession(normal),
					"第二名玩家不得继承战斗会话");
			helper.assertTrue(CombatInteractionLock.stanceOf(normal) == CombatHandPolicy.Stance.NORMAL,
					"普通玩家的姿态必须保持 NORMAL");
			helper.assertFalse(CombatInteractionLock.stanceOf(combat) == CombatHandPolicy.Stance.NORMAL,
					"战斗玩家不得落在普通姿态");
			helper.assertFalse(CombatHandPolicy.allowsItemUse(CombatInteractionLock.stanceOf(combat)),
					"战斗玩家不能使用手持物品");
			helper.assertTrue(CombatHandPolicy.allowsItemUse(CombatInteractionLock.stanceOf(normal)),
					"普通玩家必须保留原版物品使用");

			helper.assertFalse(SkillExecutor.cast(combat, "nue_active"),
					"战斗态下未解锁主动仍必须被拒绝");
			helper.assertFalse(SkillExecutor.cast(combat, "nue_ultimate"),
					"战斗态下未解锁必杀仍必须被拒绝");
			helper.assertTrue(SkillExecutor.remaining(combat, "nue_active") == 0
							&& SkillExecutor.remaining(combat, "nue_ultimate") == 0,
					"未解锁施放失败不得开始冷却");

			unlock(helper, combat, "nue");
			unlock(helper, normal, "mmj");

			helper.assertFalse(SkillExecutor.cast(normal, "mmj_active"),
					"普通态已解锁主动也不能施放");
			helper.assertFalse(SkillExecutor.cast(normal, "mmj_ultimate"),
					"普通态已解锁必杀也不能施放");
			helper.assertTrue(SkillExecutor.remaining(normal, "mmj_active") == 0
							&& SkillExecutor.remaining(normal, "mmj_ultimate") == 0,
					"普通态拒绝不得开始冷却");

			helper.assertTrue(SkillExecutor.cast(combat, "nue_active"),
					"战斗态已解锁主动必须能施放");
			long combatActive = SkillExecutor.remaining(combat, "nue_active");
			helper.assertTrue(combatActive > 0, "主动施放后必须有冷却");
			helper.assertTrue(SkillExecutor.remaining(combat, "nue_ultimate") == 0,
					"主动冷却不得串到必杀");
			helper.assertTrue(SkillExecutor.remaining(normal, "nue_active") == 0,
					"一名玩家的冷却不得出现在另一名玩家身上");
			helper.assertFalse(SkillExecutor.cast(combat, "nue_active"),
					"冷却中的主动必须拒绝再次施放");
			helper.assertTrue(SkillExecutor.remaining(combat, "nue_active") == combatActive,
					"被拒绝的重放不得重写冷却");

			helper.assertTrue(WeaponSlots.setCombat(normal, true),
					"第二名玩家必须能独立进入战斗态");
			helper.assertTrue(SkillExecutor.cast(normal, "mmj_active"),
					"第二名玩家战斗态已解锁主动必须能施放");
			long normalActive = SkillExecutor.remaining(normal, "mmj_active");
			helper.assertTrue(normalActive > 0, "第二名玩家主动施放后必须有冷却");
			helper.assertTrue(SkillExecutor.remaining(combat, "nue_active") == combatActive,
					"第二名玩家施放不得修改第一名玩家冷却");
			helper.assertTrue(SkillExecutor.remaining(combat, "mmj_active") == 0,
					"第二名玩家的冷却不得出现于第一名玩家身上");

			helper.assertTrue(SkillExecutor.cast(combat, "nue_ultimate"),
					"战斗态已解锁必杀必须能施放");
			long combatUltimate = SkillExecutor.remaining(combat, "nue_ultimate");
			helper.assertTrue(combatUltimate > 0, "必杀施放后必须有独立冷却");
			helper.assertTrue(SkillExecutor.remaining(combat, "nue_active") == combatActive,
					"必杀冷却不得串到主动");
			helper.assertTrue(SkillExecutor.remaining(normal, "mmj_active") == normalActive,
					"第一名玩家必杀不得修改第二名玩家冷却");

			helper.assertTrue(SkillExecutor.cast(normal, "mmj_active"), "收盾后才可蓄力");
			helper.assertTrue(SkillExecutor.cast(normal, "mmj_ultimate"),
					"第二名玩家战斗态已解锁必杀必须能施放");
			long normalUltimate = SkillExecutor.remaining(normal, "mmj_ultimate");
			helper.assertTrue(normalUltimate > 0, "第二名玩家必杀施放后必须有冷却");
			helper.assertTrue(SkillExecutor.remaining(normal, "mmj_active") == normalActive,
					"第二名玩家必杀冷却不得串到主动");
			helper.assertTrue(SkillExecutor.remaining(combat, "nue_active") == combatActive
							&& SkillExecutor.remaining(combat, "nue_ultimate") == combatUltimate,
					"第二名玩家必杀不得修改第一名玩家冷却");
		} finally {
			leave(helper, combat);
			leave(helper, normal);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 120)
	public void combatBackpackIEntryIsAvailableToEveryCombatPlayer(GameTestHelper helper) {
		ServerPlayer admin = MockConnection.named(helper, "wp6-admin");
		ServerPlayer normal = MockConnection.named(helper, "wp6-player");
		try {
			placeApart(helper, admin, normal);
			helper.assertTrue(WeaponSlots.setCombat(admin, true),
					"管理员必须先进入战斗态");
			helper.assertTrue(WeaponSlots.setCombat(normal, true),
					"普通玩家必须先进入战斗态");
			op(helper, admin);
			helper.assertFalse(normal.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER),
					"普通玩家夹具不得拥有管理员权限");

			helper.assertTrue(CombatBackpack.clientEntryAllowed(admin),
					"管理员必须通过 I 页门禁");
			helper.assertTrue(CombatBackpack.clientEntryAllowed(normal),
					"普通战斗玩家必须默认通过 I 页门禁");
			helper.assertTrue(CombatBackpackNetwork.requestOpen(normal),
					"普通玩家的 I 页请求必须成功");
			helper.assertTrue(normal.containerMenu instanceof CombatBackpackMenu,
					"普通玩家必须拿到战斗背包菜单");
			normal.closeContainer();
			helper.assertTrue(normal.containerMenu == normal.inventoryMenu,
					"关闭 I 页后必须恢复原版容器");

			loadPotionIntoEmergency(helper, admin, 16, PotionContents.createItemStack(Items.POTION, Potions.HEALING));
			helper.assertTrue(EmergencyTreatment.start(admin), "管理员进入 I 页之前先按 T");
			int duration = EmergencyTreatment.remaining(admin);
			CombatEating.tick(admin);
			helper.assertTrue(CombatBackpackNetwork.requestOpen(admin),
					"管理员的 I 页请求必须成功");
			helper.assertTrue(admin.containerMenu instanceof CombatBackpackMenu,
					"管理员必须打开真实战斗背包菜单");
			var menu = (CombatBackpackMenu) admin.containerMenu;
			menu.broadcastChanges();
			helper.assertTrue(menu.emergencyBusy() && menu.emergencyTotalTicks() == duration
							&& menu.emergencyRemainingTicks() == duration - 1,
					"I 页必须显示正在进行的 T 治疗及原倒计时");
			admin.closeContainer();
			helper.assertTrue(EmergencyTreatment.remaining(admin) == duration - 1,
					"关 I 页不能中断独立于菜单的 T 治疗");
			finishTreatment(helper, admin, "T 期间开关 I 页");
			helper.assertTrue(EmergencySlot.get(admin).isEmpty() && countInInventory(admin, Items.GLASS_BOTTLE) == 1,
					"开关 I 页后药水只能完成一次");

			admin.getFoodData().setFoodLevel(10);
			admin.getInventory().setItem(9, new ItemStack(Items.BREAD, 2));
			helper.assertTrue(CombatBackpack.open(admin), "预先存在调试背包会话");
			helper.assertTrue(CombatEating.startFood(admin) == CombatEating.Start.STARTED, "先按 Y 再开背包");
			int foodTicks = CombatEating.remainingTicks(admin);
			helper.assertTrue(CombatBackpackNetwork.requestOpen(admin), "Y 进食时允许查看 I 页");
			admin.closeContainer();
			CombatEating.tick(admin);
			helper.assertTrue(CombatEating.remainingTicks(admin) == foodTicks - 1 && CombatEating.isEating(admin),
					"I 页不应清除 Y 的进度或来源格版本");
			for (int i = 1; i < foodTicks; i++) CombatEating.tick(admin);
			helper.assertTrue(admin.getInventory().getItem(9).getCount() == 1, "开关 I 页后 Y 仍只吃一份");
			helper.assertFalse(CombatBackpack.isOpen(admin), "打开 I 页后旧调试背包会话必须结束");
			helper.assertTrue(CombatBackpack.open(admin)
							&& CombatEating.start(admin, 9, "bread") == CombatEating.Start.STARTED,
					"调试背包进食可单独开始");
			helper.assertTrue(CombatBackpackNetwork.requestOpen(admin) && !CombatEating.isEating(admin),
					"打开 I 页时必须中止来自旧调试背包的进食");
			admin.closeContainer();
			helper.assertTrue(admin.getInventory().getItem(9).getCount() == 1, "已中止的进食不得扣物");

			normal.closeContainer();
			helper.assertTrue(CombatBackpackNetwork.requestOpen(normal),
					"普通玩家在管理员关闭 I 页后仍可再次打开自己的 I 页");
			normal.closeContainer();
		} finally {
			leave(helper, admin);
			leave(helper, normal);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 200)
	public void emergencyTreatmentUsesRealPotionsAndRestocksEachPlayerSeparately(GameTestHelper helper) {
		ServerPlayer first = MockConnection.named(helper, "wp6-med-a");
		ServerPlayer second = MockConnection.named(helper, "wp6-med-b");
		try {
			placeApart(helper, first, second);
			lockCharacter(first, "mmj");
			lockCharacter(second, "res");
			unlock(helper, first, "mmj");
			op(helper, second);
			ItemStack healing = PotionContents.createItemStack(Items.POTION, Potions.HEALING);
			ItemStack regeneration =
					PotionContents.createItemStack(Items.POTION, Potions.REGENERATION);
			helper.assertTrue(EmergencySlot.eligible(healing),
					"真实治疗药水必须被应急格接受");
			helper.assertTrue(EmergencySlot.eligible(regeneration),
					"真实再生药水必须被应急格接受");

			loadPotionIntoEmergency(helper, first, 0, healing);
			loadPotionIntoEmergency(helper, second, 35, regeneration);
			first.getInventory().setItem(9, healing.copy());
			second.getInventory().setItem(27, regeneration.copy());
			long firstVersion = EmergencySlot.version(first);
			long secondVersion = EmergencySlot.version(second);

			helper.assertFalse(EmergencyTreatment.start(first),
					"普通态不得开始 T 使用");
			helper.assertFalse(EmergencyTreatment.busy(first),
					"普通态拒绝不得建立 T 会话");
			helper.assertTrue(EmergencyTreatment.cooldown(first) == 0,
					"普通态拒绝不得进入冷却");

			helper.assertTrue(WeaponSlots.setCombat(first, true),
					"第一名玩家必须进入战斗态");
			helper.assertFalse(EmergencyTreatment.start(second),
					"普通态的第二名玩家不得开始 T 使用");
			helper.assertTrue(EmergencyTreatment.cooldown(second) == 0,
					"普通态拒绝不得影响第二名玩家冷却");

			first.setHealth(10.0F);
			dev.g2xmc.combat.CombatNetwork.handle(first, new dev.g2xmc.net.CombatActionPayload(
					dev.g2xmc.net.CombatActionPayload.MEDICINE, 0));
			helper.assertTrue(EmergencyTreatment.busy(first),
					"战斗态第一名玩家必须能开始 T 使用真实药水");
			helper.assertFalse(SkillExecutor.cast(first, "mmj_active"), "用药期间不能进入守卫");
			int firstRemaining = EmergencyTreatment.remaining(first);
			helper.assertTrue(firstRemaining > 1,
					"真实药水必须具有多 tick 使用时间，实际剩余 " + firstRemaining);
			helper.assertFalse(EmergencyTreatment.start(first),
					"使用中再次开始 T 必须被拒绝");

			helper.assertTrue(WeaponSlots.setCombat(second, true),
					"第二名玩家必须能独立进入战斗态");
			second.setHealth(10.0F);
			dev.g2xmc.combat.CombatNetwork.handle(second, new dev.g2xmc.net.CombatActionPayload(
					dev.g2xmc.net.CombatActionPayload.MEDICINE, 0));
			helper.assertTrue(EmergencyTreatment.busy(second),
					"第二名玩家必须能在第一名玩家使用中独立开始 T");
			helper.assertTrue(EmergencyTreatment.busy(second),
					"第二名玩家开始后必须处于使用中");
			int secondRemaining = EmergencyTreatment.remaining(second);
			helper.assertTrue(secondRemaining > 0, "第二名玩家的使用时间必须有效");

			dev.g2xmc.combat.CombatEating.tick(first);
			helper.assertTrue(EmergencyTreatment.remaining(first) == firstRemaining - 1,
					"tick 只能推进第一名玩家的使用计时");
			helper.assertTrue(EmergencyTreatment.busy(second)
							&& EmergencyTreatment.remaining(second) == secondRemaining,
					"第一名玩家的 tick 不得推进第二名玩家的计时");

			finishTreatment(helper, first, "第一名玩家");
			helper.assertTrue(EmergencyTreatment.cooldown(first) > 0,
					"完成 T 后第一名玩家必须进入冷却");
			helper.assertTrue(EmergencyTreatment.cooldown(second) == 0,
					"第一名玩家的冷却不得出现在第二名玩家身上");
			helper.assertTrue(EmergencyTreatment.busy(second)
							&& EmergencyTreatment.remaining(second) == secondRemaining,
					"第一名玩家完成不得结束或推进第二名玩家的使用");
			helper.assertTrue(ItemStack.isSameItemSameComponents(EmergencySlot.get(first), healing)
							&& EmergencySlot.get(first).getCount() == 1,
					"第一名玩家的应急格必须从自己的背包补入真实治疗药水");
			helper.assertTrue(first.getHealth() > 10.0F,
					"真实治疗药水必须完成原版即时治疗");
			helper.assertTrue(countInInventory(first, Items.POTION) == 0,
					"第一名玩家的来源药水必须被补货使用");
			helper.assertTrue(countInInventory(first, Items.GLASS_BOTTLE) == 1,
					"喝完的真实药水必须返还一个玻璃瓶");
			helper.assertTrue(ItemStack.isSameItemSameComponents(EmergencySlot.get(second), regeneration)
							&& EmergencySlot.get(second).getCount() == 1,
					"第一名玩家的 T 不得改动第二名玩家的应急格");
			helper.assertTrue(countInInventory(second, Items.POTION) == 1,
					"第一名玩家的补货不得拿取第二名玩家的来源药水");
			helper.assertTrue(countInInventory(second, Items.GLASS_BOTTLE) == 0,
					"第一名玩家的空瓶不得出现在第二名玩家背包");
			helper.assertTrue(EmergencySlot.version(first) != firstVersion,
					"第一名玩家补货后应急格版本必须递增");
			helper.assertTrue(EmergencySlot.version(second) == secondVersion,
					"第一名玩家补货不得改变第二名玩家应急格版本");
			long firstCooldown = EmergencyTreatment.cooldown(first);
			long firstVersionAfter = EmergencySlot.version(first);

			finishTreatment(helper, second, "第二名玩家");
			helper.assertTrue(EmergencyTreatment.cooldown(second) > 0,
					"第二名玩家完成 T 后必须进入自己的冷却");
			helper.assertTrue(EmergencyTreatment.cooldown(first) == firstCooldown,
					"第二名玩家的使用不得重写第一名玩家冷却");
			helper.assertTrue(ItemStack.isSameItemSameComponents(EmergencySlot.get(second), regeneration)
							&& EmergencySlot.get(second).getCount() == 1,
					"第二名玩家的应急格必须从自己的背包补入真实再生药水");
			helper.assertTrue(second.getEffect(MobEffects.REGENERATION) != null,
					"真实再生药水必须完成原版药效施加");
			helper.assertTrue(countInInventory(second, Items.POTION) == 0,
					"第二名玩家的来源药水必须被补货使用");
			helper.assertTrue(countInInventory(second, Items.GLASS_BOTTLE) == 1,
					"第二名喝完的真实药水必须返还一个玻璃瓶");
			helper.assertTrue(ItemStack.isSameItemSameComponents(EmergencySlot.get(first), healing)
							&& EmergencySlot.get(first).getCount() == 1,
					"第二名玩家的 T 不得改动第一名玩家的应急格");
			helper.assertTrue(EmergencySlot.version(second) != secondVersion,
					"第二名玩家补货后应急格版本必须递增");
			helper.assertTrue(EmergencySlot.version(first) == firstVersionAfter,
					"第二名玩家补货不得改变第一名玩家应急格版本");
		} finally {
			leave(helper, first);
			leave(helper, second);
		}
		helper.succeed();
	}

	private static ItemStack bandage(int count, String name) {
		ItemStack stack = new ItemStack(G2Items.catalogueItem(EmergencySlot.BANDAGE_GLOBAL_ID), count);
		stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
		return stack;
	}

	private static int drops(GameTestHelper helper, ServerPlayer near, ItemStack expected) {
		return helper.getLevel().getEntitiesOfClass(ItemEntity.class, near.getBoundingBox().inflate(8.0),
				entity -> ItemStack.matches(entity.getItem(), expected)).size();
	}

	@GameTest(maxTicks = 60)
	public void trueDeathKeepsEmergencySlotParkedSidearmAndCharacterCooldown(GameTestHelper helper) {
		ServerPlayer active = MockConnection.named(helper, "EmergencyRespawn");
		var level = helper.getLevel();
		var rules = level.getGameRules();
		boolean previousKeep = rules.get(GameRules.KEEP_INVENTORY);
		try {
			rules.set(GameRules.KEEP_INVENTORY, true, level.getServer());

			PlayerProfile profile = Profiles.get(active);
			profile.active = "aya";
			profile.loadout = WeaponLoadout.empty();
			profile.loadout = WeaponLoadout.empty();
			helper.assertTrue(CharacterSwitch.normalizeSidearm(active) == CharacterSwitch.NormalizeResult.GRANTED,
					"fixture: aya must receive the locked camera");
			GunState camera = profile.loadout.get(WeaponLoadout.SIDEARM);
			helper.assertTrue(!camera.isEmpty()
							&& ExclusiveSidearms.CAMERA.equals(camera.model()),
					"fixture: aya's sidearm must be the locked camera");
			camera.setMagazine(2);
			profile.loadout = profile.loadout.with(WeaponLoadout.SIDEARM, camera);
			helper.assertTrue(CharacterSwitch.switchTo(active, "ten", false) == CharacterSwitch.Result.SWITCHED,
					"fixture: switching to ten must park aya's camera");
			GunState parked = Profiles.get(active).loadout.armory().find(camera.id());
			helper.assertTrue(!parked.isEmpty()
							&& ExclusiveSidearms.CAMERA.equals(parked.model())
							&& parked.magazine() == 0,
					"precondition: aya's camera must be parked empty without minting reserve");

			ItemStack kept = bandage(2, "real-respawn-bandage");
			active.getInventory().setItem(0, kept);
			helper.assertTrue(EmergencySlot.swap(active, 0), "precondition: bandage must enter the emergency slot");
			long emergencyVersion = EmergencySlot.version(active);

			SkillTimers.begin(active, "ten_active", 120);
			long cooldownBefore = SkillExecutor.remaining(active, "ten_active");
			helper.assertTrue(cooldownBefore > 0L, "precondition: ten active cooldown must start");

			ServerPlayer old = active;
			new ServerboundPlayerLoadedPacket().handle(old.connection);
			old.kill(level);
			helper.assertFalse(old.isAlive(), "precondition: the connected player died");

			new ServerboundClientCommandPacket(ServerboundClientCommandPacket.Action.PERFORM_RESPAWN)
					.handle(old.connection);
			ServerPlayer reborn = old.connection.player;
			active = reborn;
			helper.assertTrue(reborn != null && reborn != old && reborn.isAlive(),
					"a real death respawn must produce a live replacement player");

			helper.assertTrue(ItemStack.matches(EmergencySlot.get(reborn), kept),
					"keepInventory=true must hand the exact emergency stack to the respawned player");
			helper.assertTrue(EmergencySlot.get(old).isEmpty(), "the dying player must be cleared");
			helper.assertTrue(EmergencySlot.version(reborn) == emergencyVersion + 1L,
					"the respawn handover must bump the emergency version");
			helper.assertTrue(drops(helper, old, kept) == 0,
					"keepInventory=true must not drop the emergency stack");

			GunState parkedAfter = Profiles.get(reborn).loadout.armory().find(camera.id());
			helper.assertTrue(!parkedAfter.isEmpty()
							&& parkedAfter.id().equals(parked.id())
							&& ExclusiveSidearms.CAMERA.equals(parkedAfter.model())
							&& parkedAfter.magazine() == 0,
					"the parked exclusive sidearm must survive real respawn with its components");
			GunState tenSidearm = Profiles.get(reborn).loadout.get(WeaponLoadout.SIDEARM);
			helper.assertTrue(Profiles.get(reborn).active.equals("ten")
							&& !tenSidearm.isEmpty()
							&& ExclusiveSidearms.REVOLVE.equals(tenSidearm.model()),
					"the active character and ten's locked sidearm must survive real respawn");

			long cooldownAfter = SkillExecutor.remaining(reborn, "ten_active");
			helper.assertTrue(cooldownAfter > 0L && cooldownAfter <= cooldownBefore,
					"a character cooldown must survive respawn and keep counting, before=" + cooldownBefore
							+ " after=" + cooldownAfter);
			helper.assertTrue(CharacterSwitch.switchTo(reborn, "aya", false) == CharacterSwitch.Result.SWITCHED,
					"switching back after respawn must restore the parked camera");
			GunState restored = Profiles.get(reborn).loadout.get(WeaponLoadout.SIDEARM);
			helper.assertTrue(!restored.isEmpty()
							&& restored.id().equals(parked.id())
							&& ExclusiveSidearms.CAMERA.equals(restored.model())
							&& restored.magazine() == 0,
					"the restored exclusive sidearm must equal the parked camera with an empty magazine");
		} finally {
			rules.set(GameRules.KEEP_INVENTORY, previousKeep, level.getServer());
			leave(helper, active);
		}
		helper.succeed();
	}

	private static java.util.List<Integer> hitReceipts(ServerPlayer player) {
		var out = new java.util.ArrayList<Integer>();
		for (Object message : MockConnection.drainOutbound(player)) {
			if (message instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket packet
					&& packet.payload() instanceof dev.g2xmc.net.ShotHitPayload hit) out.add(hit.flags());
		}
		return out;
	}

	@GameTest
	public void bodyLocalWeakPointsOnAllSixModels(GameTestHelper h) {
		var p = MockConnection.named(h, "FieldTargets");
		try {
			dev.g2xmc.player.Profiles.get(p).active = "mmj";
			p.setYRot(0);
			p.setXRot(0);
			p.setYHeadRot(0);
			var types = java.util.List.of(dev.g2xmc.entity.G2Entities.NECROMORPH,
					dev.g2xmc.entity.G2Entities.NECROMORPH_SKELETON, dev.g2xmc.entity.G2Entities.NECROMORPH_ENDERMAN,
					dev.g2xmc.entity.G2Entities.NECROMORPH_BRUTE, dev.g2xmc.entity.G2Entities.NECROMORPH_SPIDER,
					dev.g2xmc.entity.G2Entities.NECROMORPH_CREEPER);
			double[] height = {.83, .85, .88, .74, .46, .46};
			for (int i = 0; i < types.size(); i++) {
				var mob = h.spawn(types.get(i), 2, 3, 6);
				mob.setNoAi(true);
				hitReceipts(p);
				for (boolean weak : new boolean[]{true, false}) {
					mob.yBodyRot = 180;
					p.setPos(mob.getX(), mob.getY() + (weak ? height[i] : .22) * mob.getBbHeight() - p.getEyeHeight(),
							mob.getZ()-4);
					dev.g2xmc.combat.Hitscan.fire(p, 2, 20, 0, 1, 0, 0, dev.g2xmc.combat.AmmoKind.DEF, -1, 0);
					var flags = hitReceipts(p);
					h.assertTrue(flags.equals(java.util.List.of(weak ? 7 : 1)),
							"real " + types.get(i) + " weak=" + weak + " received=" + flags);
				}
				mob.discard();
			}
		} finally {
			leave(h, p);
		}
		h.succeed();
	}

	@GameTest
	public void acceptedApShotsHaveOnePrivateReceiptEach(GameTestHelper h) {
		var p = MockConnection.named(h, "FieldShooter");
		var other = MockConnection.named(h, "FieldWatcher");
		try {
			placeApart(h, p, other);
			dev.g2xmc.player.Profiles.get(p).active = "mmj";
			var mob = h.spawn(net.minecraft.world.entity.EntityTypes.ZOMBIE, 2, 2, 6);
			mob.setNoAi(true);
			mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ARMOR).setBaseValue(0);
			mob.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
			mob.setHealth(500);
			p.setPos(mob.getX(), mob.getY(), mob.getZ()-4);
			p.setYRot(0);
			p.setXRot(0);
			p.setYHeadRot(0);
			hitReceipts(p);
			for (int i = 0; i < 20; i++) {
				mob.yBodyRot = 0;
				dev.g2xmc.combat.Hitscan.fire(p, 4, 20, 0, 1, 0, .5, dev.g2xmc.combat.AmmoKind.DEF, -1, 0);
			}
			var shots = hitReceipts(p);
			h.assertTrue(shots.size() == 20 && shots.stream().allMatch(i -> i == 15),
					"twenty weak rear shots / one combined AP receipt each: " + shots);
			h.assertTrue(Math.abs(mob.getHealth() - 320) < .01, "20 x 9 actual loss, got " + mob.getHealth());
			h.assertTrue(hitReceipts(other).isEmpty(), "the observer gets no hit packets");
			mob.setInvulnerable(true);
			dev.g2xmc.combat.Hitscan.fire(p, 4, 20, 0, 1, 0, .5);
			h.setBlock(new BlockPos(2, 3, 4), net.minecraft.world.level.block.Blocks.STONE);
			mob.setInvulnerable(false);
			dev.g2xmc.combat.Hitscan.fire(p, 4, 20, 0, 1, 0, .5);
			h.assertTrue(hitReceipts(p).isEmpty(), "denied and blocked shots have no receipt");
		} finally {
			leave(h, other);
			leave(h, p);
		}
		h.succeed();
	}
}
