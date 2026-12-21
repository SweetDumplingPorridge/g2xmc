package dev.g2xmc.skill;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import dev.g2xmc.talent.TalentModifiers;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;

/** WP6: active-skill damage and cooldown channels through the real SkillExecutor. */
public final class SkillChannelsGameTest {
	private static void unlock(GameTestHelper helper, ServerPlayer player, String skillId) {
		PlayerProfile profile = Profiles.get(player);
		profile.active = "aya";
		profile.current().skillPoints = 100;
		SkillProgression.Result result = SkillProgression.unlock(player, skillId);
		helper.assertTrue(result == SkillProgression.Result.UNLOCKED,
				"normal unlock of " + skillId + " must succeed, got " + result);
	}

	private static void resetPlayer(ServerPlayer player) {
		Profiles.set(player, new PlayerProfile());
		SkillExecutor.clearCooldowns();
	}

	private static float hitCowWithWindBlade(GameTestHelper helper, ServerPlayer player) {
		var cow = helper.spawn(EntityTypes.COW, 5, 2, 5);
		player.teleportTo(cow.getX(), cow.getY(), cow.getZ() - 2.0);
		player.setYRot(0.0F);
		player.setXRot(0.0F);
		// Leave enough health to distinguish one bonus from two even on a lethal base hit.
		cow.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(40.0);
		cow.setHealth(cow.getMaxHealth());
		float before = cow.getHealth();
		helper.assertTrue(SkillExecutor.cast(player, "wind_blade"),
				"wind_blade cast must run through the real executor");
		return before - cow.getHealth();
	}

	@GameTest(maxTicks = 60)
	public void unmodifiedSkillKeepsBaseDamageAndCooldown(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			unlock(helper, player, "wind_blade");
			SkillChannels.Modifiers channels = SkillChannels.of(player);
			helper.assertTrue(channels.damageBonus() == 0.0,
					"a fresh profile must not invent a damage bonus, was " + channels.damageBonus());
			helper.assertTrue(channels.cooldownBonus() == 0.0,
					"a fresh profile must not invent a cooldown bonus, was " + channels.cooldownBonus());
			helper.assertTrue(channels.damage(SkillChannels.BASE_WIND_BLADE_DAMAGE)
							== SkillChannels.BASE_WIND_BLADE_DAMAGE,
					"unmodified wind_blade damage must keep its base");
			helper.assertTrue(channels.cooldownTicks(Skills.of("wind_blade").cooldownTicks()) == 120,
					"unmodified wind_blade cooldown must stay 120");

			float dealt = hitCowWithWindBlade(helper, player);
			helper.assertTrue(Math.abs(dealt - 8.0F) < 0.001F,
					"unmodified wind_blade must deal 8.0, dealt " + dealt);
			helper.assertTrue(SkillExecutor.remaining(player, "wind_blade") == 120,
					"unmodified cast must record 120 ticks, was "
							+ SkillExecutor.remaining(player, "wind_blade"));
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void statChannelsApplyOnceToSkillDamageAndCooldown(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			unlock(helper, player, "wind_blade");
			CharacterState state = Profiles.get(player).current();
			state.stats.put("pow", 100);

			var stats = EffectiveStats.of(player, state);
			double damageBonus = StatMath.channel(stats, StatChannel.SKILL_DAMAGE_PERCENT);
			double cooldownBonus = StatMath.channel(stats, StatChannel.SKILL_COOLDOWN_PERCENT);
			helper.assertTrue(damageBonus > 0.1,
					"precondition: POW must feed skill damage, was " + damageBonus);
			helper.assertTrue(cooldownBonus < 0.0,
					"precondition: POW must feed skill cooldown, was " + cooldownBonus);

			SkillChannels.Modifiers channels = SkillChannels.of(player);
			helper.assertTrue(Math.abs(channels.damageBonus() - damageBonus) < 1e-9,
					"damage channel drifted from stat sum");
			helper.assertTrue(Math.abs(channels.cooldownBonus() - cooldownBonus) < 1e-9,
					"cooldown channel drifted from stat sum");

			float expectedDamage = (float) (SkillChannels.BASE_WIND_BLADE_DAMAGE * (1.0 + damageBonus));
			int expectedCooldown = (int) Math.round(120 * (1.0 + cooldownBonus));
			float dealt = hitCowWithWindBlade(helper, player);
			helper.assertTrue(Math.abs(dealt - expectedDamage) < 0.001F,
					"damage must apply the channel once: expected " + expectedDamage + ", dealt " + dealt);

			long remaining = SkillExecutor.remaining(player, "wind_blade");
			helper.assertTrue(remaining == expectedCooldown,
					"cooldown must apply the channel once: expected " + expectedCooldown
							+ ", was " + remaining);

			float doubledDamage = (float) (SkillChannels.BASE_WIND_BLADE_DAMAGE
					* (1.0 + 2.0 * damageBonus));
			int doubledCooldown = (int) Math.round(120 * (1.0 + 2.0 * cooldownBonus));
			helper.assertFalse(Math.abs(dealt - doubledDamage) < 0.001F,
					"damage channel was applied twice: " + dealt);
			helper.assertFalse(remaining == doubledCooldown,
					"cooldown channel was applied twice: " + remaining);
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void decodedActiveSkillDamageTalentFeedsTheChannel(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			unlock(helper, player, "wind_blade");
			CharacterState state = Profiles.get(player).current();
			state.talents.put("battle_042", 1);

			double talentDamage = TalentModifiers.value(state, StatChannel.SKILL_DAMAGE_PERCENT);
			helper.assertTrue(Math.abs(talentDamage - 0.04) < 1e-9,
					"battle_042 level 1 must contribute +4% skill damage, was " + talentDamage);
			helper.assertTrue(TalentModifiers.value(state, StatChannel.SKILL_COOLDOWN_PERCENT) == 0.0,
					"battle_042 must not feed the cooldown channel");

			SkillChannels.Modifiers channels = SkillChannels.of(player);
			helper.assertTrue(Math.abs(channels.damageBonus() - 0.04) < 1e-9,
					"active-skill damage channel missed the decoded talent");
			helper.assertTrue(channels.cooldownBonus() == 0.0,
					"decoded damage talent must leave cooldown unchanged");

			float dealt = hitCowWithWindBlade(helper, player);
			float expected = SkillChannels.BASE_WIND_BLADE_DAMAGE * 1.04F;
			helper.assertTrue(Math.abs(dealt - expected) < 0.001F,
					"battle_042 must increase wind_blade once to " + expected + ", dealt " + dealt);
			helper.assertTrue(SkillExecutor.remaining(player, "wind_blade") == 120,
					"battle_042 must leave wind_blade at 120 ticks");
		} finally {
			resetPlayer(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void channelBoundsKeepBaseBehaviourAndFloorTheCooldown(GameTestHelper helper) {
		SkillChannels.Modifiers none = new SkillChannels.Modifiers(0.0, 0.0);
		helper.assertTrue(none.damage(6.0F) == 6.0F,
				"zero bonus must preserve the shield_bash base");
		helper.assertTrue(none.cooldownTicks(200) == 200,
				"zero bonus must preserve the base cooldown");

		SkillChannels.Modifiers reduced = new SkillChannels.Modifiers(0.0, -10.0);
		helper.assertTrue(reduced.cooldownTicks(120) == 24,
				"cooldown reduction must clamp at the decoded 80% floor");
		helper.assertTrue(reduced.cooldownTicks(2) == 1,
				"channel-scaled cooldown must never round below one tick");

		SkillChannels.Modifiers longer = new SkillChannels.Modifiers(0.0, 10.0);
		helper.assertTrue(longer.cooldownTicks(120) == 120,
				"active skill cooldown must not exceed its base");

		double cap = Math.max(1.0,
				GameplayData.statRules().graduationTargets().skillDamageMultiplier());
		SkillChannels.Modifiers capped = new SkillChannels.Modifiers(10.0, 0.0);
		float expectedCap = (float) (8.0 * cap);
		helper.assertTrue(Math.abs(capped.damage(8.0F) - expectedCap) < 0.0001F,
				"damage must clamp at the configured graduation multiplier");

		SkillChannels.Modifiers floor = new SkillChannels.Modifiers(-10.0, 0.0);
		helper.assertTrue(floor.damage(8.0F) == 0.0F,
				"damage must clamp at zero instead of going negative");
		helper.succeed();
	}
}
