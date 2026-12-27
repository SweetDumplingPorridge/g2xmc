package dev.g2xmc.command;

import java.util.ArrayList;
import java.util.List;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.g2xmc.equipment.EquipmentQuality;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.skill.SkillTimers;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.world.entity.item.ItemEntity;

/** Run through Brigadier with real permissions and the same profiles as online players. */
public final class G2DebugCommandsGameTest {
	private static final class Output implements CommandSource {
		final List<Component> lines = new ArrayList<>();

		@Override public void sendSystemMessage(Component message) { lines.add(message); }
		@Override public boolean acceptsSuccess() { return true; }
		@Override public boolean acceptsFailure() { return true; }
		@Override public boolean shouldInformAdmins() { return false; }

		boolean contains(String token) {
			return lines.stream().anyMatch(line -> line.getString().contains(token));
		}
	}

	private static void run(GameTestHelper helper, CommandSourceStack source, String args) {
		try {
			int result = source.getServer().getCommands().getDispatcher().execute("g2 " + args, source);
			helper.assertTrue(result == 1, "expected success for /g2 " + args);
		} catch (CommandSyntaxException ex) {
			helper.fail("unexpected rejection for /g2 " + args + " - " + ex.getMessage());
		}
	}

	private static void refused(GameTestHelper helper, CommandSourceStack source, String args) {
		try {
			source.getServer().getCommands().getDispatcher().execute("g2 " + args, source);
			helper.fail("unexpected permission or range for /g2 " + args);
		} catch (CommandSyntaxException expected) {
			// Brigadier rejects this branch before its handler can run.
		}
	}

	@GameTest
	public void helpAndDispatcherRespectTheSamePermissions(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		try {
			var out = new Output();
			var user = player.createCommandSourceStack().withSource(out);
			var op = user.withPermission(LevelBasedPermissionSet.GAMEMASTER);
			run(helper, user, "help");
			for (var page : List.of("level", "loot", "skill", "combat")) run(helper, user, "help " + page);
			helper.assertTrue(out.contains("/g2 info") && out.contains("/g2 skill list"), "public help");
			for (var args : List.of("level set", "loot roll", "combat assign", "cooldown clear", "help debug", "horde start", "storm warn")) {
				helper.assertFalse(out.contains(args), "private help leaked " + args);
			}
			for (var args : List.of("level set 90", "loot roll big 2", "combat assign 0 smg",
					"cooldown clear", "help gear", "help camp", "help debug", "noise ecology", "horde start",
					"horde stock 80", "horde move 22.5", "horde split", "horde reset", "horde noise 5",
					"horde patrol", "storm start", "storm warn", "storm strike", "storm siren")) refused(helper, user, args);
			out.lines.clear();
			for (var page : List.of("level", "loot", "skill", "combat", "camp", "gear", "debug")) {
				run(helper, op, "help " + page);
			}
			for (var args : List.of("level set", "loot roll", "combat assign", "cooldown clear", "horde start", "storm warn")) {
				helper.assertTrue(out.contains(args), "missing OP help " + args);
			}
			int suggestions = 0;
			for (Component line : out.lines) {
				for (Component part : line.getSiblings()) {
					var click = part.getStyle().getClickEvent();
					if (click instanceof ClickEvent.RunCommand link) {
						helper.assertTrue(link.command().startsWith("g2 help "), "only navigation may execute");
					} else if (click instanceof ClickEvent.SuggestCommand example) {
						helper.assertTrue(example.command().startsWith("/g2 "), "editable command with slash");
						suggestions++;
					}
				}
			}
			helper.assertTrue(suggestions > 0, "help must offer editable commands");
			for (var args : List.of("level set 0", "level set 101", "loot roll big 101", "loot roll normal 0",
					"loot roll unknown", "cooldown clear all", "horde stock -1", "horde stock 257",
					"horde move 360", "horde move -1", "horde noise 33")) refused(helper, op, args);
		} finally {
			player.discard();
		}
		helper.succeed();
	}

	@GameTest
	public void settingLevelRespectsCampAndRecalculatesWithoutMintingPoints(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		try {
			var op = player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER);
			var profile = Profiles.get(player);
			profile.active = "aya";
			var state = profile.current();
			state.exp = 5;
			profile.tech = 777;
			profile.of("nue").stats.put("agi", 1);
			profile.of("nue").statePoints = 1;
			run(helper, op, "level set 90");
			helper.assertTrue(state.level == 90 && state.exp == 0 && state.skillLevel("aya_ultimate") == 0,
					"must not simulate the first camp visit");
			helper.assertTrue(profile.of("nue").level == 90 && profile.of("nue").stat("agi") == 1
							&& profile.of("nue").statePoints == 37,
					"raising shared level preserves other characters' separate investments");
			state.stats.put("vit", 2);
			state.talents.put("battle_004", 1);
			state.skillPoints = 90;
			state.statePoints = 36;
			profile.campVisited = true;
			for (var pair : new int[][]{{90, 0}, {29, 0}, {30, 0}, {60, 0}, {100, 0}}) {
				run(helper, op, "level set " + pair[0]);
				if (pair[0] == 29) {
					helper.assertTrue(state.stats.isEmpty() && state.talents.isEmpty() && profile.tech == 777,
							"downgrade includes free respec: " + state.stats + ", " + state.talents + ", " + profile.tech);
				}
				helper.assertTrue(state.level == pair[0] && state.skillPoints == pair[0] + 1 - (pair[0] == 90 ? 1 : 0)
						&& state.statePoints == 2 + pair[0] / 5 * 2 - (pair[0] == 90 ? 2 : 0)
						&& state.skillLevel("aya_active") == 1 && state.skillLevel("aya_ultimate") == pair[1],
						"wrong progression at level " + pair[0]);
			}
			run(helper, op, "level add 1");
			helper.assertTrue(state.level == 100 && state.skillPoints == 101 && state.statePoints == 42,
					"no points above cap");
			helper.assertTrue(profile.of("nue").stat("agi") == 0 && profile.of("nue").statePoints == 42
							&& profile.of("nue").level == 100 && profile.of("nue").skillPoints == 101,
					"shared downgrade includes every character's free respec");
		} finally {
			player.discard();
		}
		helper.succeed();
	}

	@GameTest
	public void fullLevelEarnsAscensionAtIncreasingIntervals(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		try {
			var profile = Profiles.get(player);
			var state = profile.current();
			state.level = 99;
			state.skillPoints = 100;
			state.statePoints = 40;
			profile.campVisited = true;
			dev.g2xmc.player.Progression.awardExp(player, dev.g2xmc.progression.LevelCurve.expToNext(99));
			helper.assertTrue(state.level == 100 && profile.ascension == 0, "100 starts the first ascension bar");
			double first = Math.floor(400.0 * Math.pow(1.1, 99));
			dev.g2xmc.player.Progression.awardExp(player, first - 1);
			helper.assertTrue(profile.ascension == 0, "no early ascension");
			dev.g2xmc.player.Progression.awardExp(player, 1);
			helper.assertTrue(profile.ascension == 1 && state.exp == 0, "one full bar earns one rank");
			dev.g2xmc.player.Progression.awardExp(player, first);
			helper.assertTrue(profile.ascension == 1 && state.exp == first, "next bar must be more expensive");
			for (var member : profile.characters.values()) {
				helper.assertTrue(member.level == 100 && member.exp == first,
						"all six characters must share the same ascension bar");
			}
			helper.assertTrue(state.level == 100 && state.skillPoints == 101 && state.statePoints == 42,
					"ascension is not another point source");
		} finally {
			player.discard();
		}
		helper.succeed();
	}

	@GameTest
	public void cooldownClearOnlyTouchesSelectedSkillsOfActiveCharacter(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		try {
			var op = player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER);
			var profile = Profiles.get(player);
			profile.active = "mmj";
			SkillTimers.begin(player, "mmj_active", 120);
			profile.active = "aya";
			SkillTimers.begin(player, "passive", 120);
			for (String key : List.of("q", "g", "")) {
				SkillTimers.begin(player, "aya_active", 120);
				SkillTimers.begin(player, "aya_ultimate", 120);
				run(helper, op, key.isEmpty() ? "cooldown clear" : "cooldown clear " + key);
				helper.assertTrue((SkillTimers.remaining(player, "aya_active") > 0) == key.equals("g")
						&& (SkillTimers.remaining(player, "aya_ultimate") > 0) == key.equals("q"), "wrong reset " + key);
			}
			helper.assertTrue(SkillTimers.remaining(player, "passive") > 0, "passive cooldown must remain");
			profile.active = "mmj";
			helper.assertTrue(SkillTimers.remaining(player, "mmj_active") > 0, "other character cooldown must remain");
		} finally {
			player.discard();
		}
		helper.succeed();
	}

	@GameTest
	public void batchRollSpawnsFormalEquipmentAtTheCaller(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		try {
			var pos = helper.absolutePos(new BlockPos(2, 2, 2));
			player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
			var op = player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.GAMEMASTER);
			var profile = Profiles.get(player);
			double exp = profile.current().exp;
			long scrap = profile.scrap;
			run(helper, op, "loot roll big 3");
			var drops = player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(1));
			// Every big row is 100% and awards at least one piece. Other tables can roll empty.
			helper.assertTrue(drops.size() >= 3 && drops.size() <= 54, "expected three big rolls at the caller");
			for (var drop : drops) helper.assertTrue(EquipmentQuality.of(drop.getItem()).isPresent(), "missing quality");
			for (String cohort : List.of("small", "normal", "chest")) run(helper, op, "loot roll " + cohort);
			helper.assertTrue(profile.current().exp == exp && profile.scrap == scrap, "gear only");
		} finally {
			player.discard();
		}
		helper.succeed();
	}
}
