package dev.g2xmc.skill;

import dev.g2xmc.combat.DamageKind;
import dev.g2xmc.combat.DamagePipeline;
import dev.g2xmc.combat.WeaponSlots;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

/** WP6: ultimate damage/cooldown buckets and scripted 48/103 talents. */
public final class UltimateChannelsGameTest {
	private static void resetPlayer(ServerPlayer player) {
		SkillChannels.clear(player);
		SkillTimers.begin(player, SkillChannels.AFTERMATH_COOLDOWN_ID, 0);
		Profiles.set(player, new PlayerProfile());
	}

	@GameTest(maxTicks = 20)
	public void battle114FeedsActiveAndUltimateDamageBucketsOnce(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			CharacterState state = Profiles.get(player).current();
			state.talents.put("battle_114", 1);

			SkillChannels.Modifiers channels = SkillChannels.of(player);
			helper.assertTrue(Math.abs(channels.damageBonus() - 0.05) < 1e-9,
					"battle_114 must add +5% to the active-skill bucket, was "
							+ channels.damageBonus());
			helper.assertTrue(Math.abs(channels.cooldownBonus()) < 1e-9,
					"battle_114 must not touch the active cooldown, was "
							+ channels.cooldownBonus());
			helper.assertTrue(Math.abs(channels.ultimateDamageBonus() - 0.05) < 1e-9,
					"battle_114 must add +5% to the ultimate bucket, was "
							+ channels.ultimateDamageBonus());
			helper.assertTrue(Math.abs(channels.damage(100.0F) - 105.0F) < 1e-4F,
					"active damage must apply the talent once, was "
							+ channels.damage(100.0F));
			helper.assertTrue(Math.abs(channels.ultimateDamage(100.0F) - 105.0F) < 1e-4F,
					"ultimate damage must apply the talent once, was "
							+ channels.ultimateDamage(100.0F));
			helper.assertFalse(Math.abs(channels.ultimateDamage(100.0F) - 110.0F) < 1e-4F,
					"ultimate damage must not apply the talent twice");
			helper.assertTrue(channels.ultimateCooldownBonus() == 0.0,
					"battle_114 must not touch the ultimate cooldown");
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void powAndTalent123FeedOnlyTheUltimateCooldownBucket(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			CharacterState state = Profiles.get(player).current();
			state.stats.put("pow", 282);
			state.talents.put("support_123", 1);

			double active = StatMath.channel(EffectiveStats.of(player, state),
					StatChannel.SKILL_COOLDOWN_PERCENT);
			SkillChannels.Modifiers channels = SkillChannels.of(player);
			double expectedUltimate = 1.5 * active - 0.1;

			helper.assertTrue(Math.abs(channels.cooldownBonus() - active) < 1e-9,
					"support_123 must not change the active-skill cooldown");
			helper.assertTrue(Math.abs(channels.ultimateCooldownBonus() - expectedUltimate) < 1e-9,
					"POW at 0.6%/point plus support_123 -10% must sum once, was "
							+ channels.ultimateCooldownBonus());
			helper.assertTrue(channels.ultimateDamageBonus() == 0.0,
					"POW must not feed the ultimate damage bucket");
			helper.assertTrue(channels.ultimateCooldownTicks(18000)
							== (int) Math.round(18000 * (1.0 + expectedUltimate)),
					"ultimate cooldown must apply the bucket once");
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void scriptedUltimateTalentsExposeTheDecodedNumbers(GameTestHelper helper) {
		helper.assertTrue(SkillChannels.foodCooldownReductionTicks(18000) == 180,
				"special_003 must cut 1% of an 18000 tick ultimate cooldown");
		helper.assertTrue(SkillChannels.painCooldownDamageThreshold(1) == 500.0,
				"support_048 level 1 threshold must be 500");
		helper.assertTrue(SkillChannels.painCooldownDamageThreshold(2) == 400.0,
				"support_048 level 2 threshold must be 400");
		helper.assertTrue(SkillChannels.painCooldownDamageThreshold(3) == 300.0,
				"support_048 level 3 threshold must be 300");
		helper.assertTrue(SkillChannels.painCooldownDamageThreshold(0) == 0.0,
				"an unlearned support_048 must expose no threshold");
		helper.assertTrue(SkillChannels.painCooldownReductionTicks(10000) == 100,
				"support_048 must cut 1% of the current cooldown");
		helper.assertTrue(SkillChannels.painShortenedRemaining(1000) == 990,
				"support_048 must subtract the cut once");
		helper.assertTrue(SkillChannels.aftermathDurationTicks(1) == 200,
				"survival_103 must expose a 10 second buff");
		helper.assertTrue(SkillChannels.aftermathDurationTicks(0) == 0,
				"an unlearned survival_103 must expose no buff");
		helper.assertTrue(Math.abs(SkillChannels.aftermathRecoveryFractionPerSecond(3) - 0.009) < 1e-9,
				"survival_103 level 3 must restore 0.9% per second");
		helper.assertTrue(Math.abs(SkillChannels.aftermathMovementSpeedBonus(3) - 0.15) < 1e-9,
				"survival_103 level 3 must give +15% movement speed");
		helper.assertTrue(Math.abs(SkillChannels.aftermathShieldEfficiencyBonus(2) - 0.10) < 1e-9,
				"survival_103 level 2 must give +10% shield efficiency");
		helper.assertTrue(SkillChannels.aftermathMinimumCooldownTicks(1) == 2400,
				"survival_103 must not retrigger within 2 minutes");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void support048ReducesUltimateCooldownOncePerThreshold(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			PlayerProfile profile = Profiles.get(player);
			profile.active = "aya";
			profile.current().talents.put("support_048", 1);
			SkillTimers.begin(player, "aya_ultimate", 10000);

			SkillChannels.onDamage(player, 4.99);
			helper.assertTrue(SkillTimers.remaining(player, "aya_ultimate") == 10000L,
					"below the threshold must not touch the cooldown, was "
							+ SkillTimers.remaining(player, "aya_ultimate"));
			SkillChannels.onDamage(player, 0.01);
			helper.assertTrue(SkillTimers.remaining(player, "aya_ultimate") == 9900L,
					"one threshold must cut 1% of 10000, was "
							+ SkillTimers.remaining(player, "aya_ultimate"));

			SkillTimers.begin(player, "aya_ultimate", 10000);
			SkillChannels.onDamage(player, 10.0);
			helper.assertTrue(SkillTimers.remaining(player, "aya_ultimate") == 9801L,
					"one large hit must cross two thresholds (10000 -> 9900 -> 9801), was "
							+ SkillTimers.remaining(player, "aya_ultimate"));

			SkillTimers.begin(player, "aya_ultimate", 0);
			SkillChannels.onDamage(player, 50.0);
			SkillTimers.begin(player, "aya_ultimate", 1000);
			SkillChannels.onDamage(player, 0.01);
			helper.assertTrue(SkillTimers.remaining(player, "aya_ultimate") == 1000L,
					"damage accumulated while not cooling must not be banked, was "
							+ SkillTimers.remaining(player, "aya_ultimate"));
			SkillTimers.begin(player, "aya_ultimate", 0);
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 300)
	public void survival103BuffTicksHealsAndBlocksRetrigger(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		profile.active = "aya";
		profile.current().talents.put("survival_103", 2);
		player.setHealth(player.getMaxHealth() - 4.0F);

		SkillChannels.onUltimate(player);
		helper.assertTrue(SkillChannels.aftermathActive(player),
				"survival_103 must start its buff on a successful ultimate");
		helper.assertTrue(Math.abs(SkillChannels.shieldBonus(player) - 0.10) < 1e-9,
				"survival_103 level 2 must expose +10% shield efficiency, was "
						+ SkillChannels.shieldBonus(player));
		helper.assertTrue(Math.abs(SkillChannels.movementSpeedBonus(player) - 0.10) < 1e-9,
				"survival_103 level 2 must expose +10% movement speed, was "
						+ SkillChannels.movementSpeedBonus(player));
		helper.assertTrue(SkillTimers.remaining(player, SkillChannels.AFTERMATH_COOLDOWN_ID) == 2400L,
				"survival_103 trigger cooldown must be 2400 ticks, was "
						+ SkillTimers.remaining(player, SkillChannels.AFTERMATH_COOLDOWN_ID));

		SkillChannels.clear(player);
		helper.assertTrue(SkillChannels.shieldBonus(player) == 0.0,
				"clear must drop the active buff");
		SkillChannels.onUltimate(player);
		helper.assertFalse(SkillChannels.aftermathActive(player),
				"the trigger cooldown must block a second activation");

		SkillTimers.begin(player, SkillChannels.AFTERMATH_COOLDOWN_ID, 0);
		SkillChannels.onUltimate(player);
		helper.assertTrue(SkillChannels.aftermathActive(player),
				"a fresh trigger cooldown must allow activation again");
		float before = player.getHealth();

		helper.runAfterDelay(25, () -> {
			SkillChannels.tick(player);
			double expected = SkillChannels.aftermathRecoveryFractionPerSecond(2)
					* player.getMaxHealth();
			double healed = player.getHealth() - before;
			helper.assertTrue(healed >= expected - 1e-4,
					"survival_103 must heal " + expected + " in the first second, healed "
							+ healed);
			helper.assertTrue(SkillChannels.aftermathActive(player),
					"the 10 second buff must still be active after 25 ticks");
			helper.runAfterDelay(200, () -> {
				SkillChannels.tick(player);
				helper.assertFalse(SkillChannels.aftermathActive(player),
						"the buff must expire after 200 ticks");
				helper.assertTrue(SkillChannels.shieldBonus(player) == 0.0,
						"shield efficiency bonus must be gone after expiry");
				resetPlayer(player);
				helper.succeed();
			});
		});
	}

	@GameTest(maxTicks = 20)
	public void support048DoesNotCarryPartialDamageAcrossCooldownCycles(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			PlayerProfile profile = Profiles.get(player);
			profile.active = "aya";
			profile.current().talents.put("support_048", 1);

			SkillTimers.begin(player, "aya_ultimate", 1000);
			SkillChannels.onDamage(player, 4.99);

			SkillTimers.begin(player, "aya_ultimate", 0);     // 到期，期间没有再受伤
			SkillTimers.begin(player, "aya_ultimate", 1000);  // 下一次必杀
			SkillChannels.onUltimate(player);                 // 成功施放必杀的入口
			SkillChannels.onDamage(player, 0.01);

			helper.assertTrue(SkillExecutor.remaining(player, "aya_ultimate") == 1000L,
					"旧冷却残留的 499 点伤害不得计入新的冷却窗口");
		} finally {
			SkillChannels.clear(player);
			SkillTimers.begin(player, "aya_ultimate", 0);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void support103StartsOnlyAfterARealSuccessfulUltimateCast(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			PlayerProfile profile = Profiles.get(player);
			profile.active = "nue";
			profile.current().talents.put("survival_103", 1);
			profile.current().skillPoints = SkillProgression.levelCost("nue_ultimate");
			WeaponSlots.setCombat(player, true);

			helper.assertFalse(SkillExecutor.cast(player, "nue_ultimate"), "未解锁必须拒绝");
			helper.assertFalse(SkillChannels.aftermathActive(player), "失败施放不得启动增益");

			helper.assertTrue(SkillProgression.unlock(player, "nue_ultimate")
					== SkillProgression.Result.UNLOCKED, "正常解锁");
			helper.assertTrue(SkillExecutor.cast(player, "nue_ultimate"), "真实施放必杀");
			helper.assertTrue(SkillChannels.aftermathActive(player), "成功后必须启动 10 秒增益");
		} finally {
			KitRuntime.clear(player);
			SkillTimers.begin(player, SkillChannels.AFTERMATH_COOLDOWN_ID, 0);
			WeaponSlots.setCombat(player, false);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void battle114AddsIncomingDamageOnceThroughTheDamagePipeline(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		profile.active = "nue";
		WeaponSlots.setCombat(player, true);
		try {
			CharacterState state = profile.current();

			double base = DamagePipeline.resolve(
					player, DamageKind.MELEE, 100.0, 2.0, null, true).fleshDamage();
			state.talents.put("battle_114", 1);
			double boosted = DamagePipeline.resolve(
					player, DamageKind.MELEE, 100.0, 2.0, null, true).fleshDamage();

			helper.assertTrue(Math.abs(boosted - base * 1.05) < 1e-4,
					"battle_114 I 必须让实际承受伤害增加 5%，实际 " + base + " -> " + boosted);
		} finally {
			WeaponSlots.setCombat(player, false);
		}
		helper.succeed();
	}
}
