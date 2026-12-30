package dev.g2xmc.skill;

import java.util.Map;

import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

public final class SkillTimersGameTest {
	@GameTest(maxTicks = 40)
	public void cooldownsIsolatePlayersAndCharactersAndReduceClamps(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerPlayer other = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).active = "aya";
		Profiles.get(other).active = "aya";

		SkillTimers.begin(player, "aya_active", 120);
		SkillTimers.begin(player, "aya_ultimate", 900);
		helper.assertTrue(SkillTimers.remaining(player, "aya_active") == 120L,
				"begun active cooldown must report its full duration");
		helper.assertTrue(SkillTimers.remaining(player, "aya_ultimate") == 900L,
				"begun ultimate cooldown must report its full duration");
		helper.assertTrue(SkillTimers.remaining(other, "aya_active") == 0L,
				"another player must not see the first player's cooldown");

		Profiles.get(player).active = "mmj";
		helper.assertTrue(SkillTimers.remaining(player, "aya_active") == 0L,
				"another character must not see aya's cooldown");
		helper.assertTrue(SkillTimers.remainingCooldowns(player).isEmpty(),
				"the isolated character must start with no cooldowns");
		SkillTimers.begin(player, "aya", "aya_ultimate", 900);
		SkillTimers.reduce(player, "aya", "aya_ultimate", 10);
		helper.assertTrue(SkillTimers.remaining(player, "aya", "aya_ultimate") == 890
				&& SkillTimers.remaining(player, "aya_ultimate") == 0L
				&& SkillTimers.remaining(other, "aya", "aya_ultimate") == 0L, "explicit deployment owner");
		SkillTimers.begin(player, "aya", "aya_ultimate", 900);
		SkillTimers.begin(player, "mmj_active", 80);
		helper.assertTrue(SkillTimers.remainingCooldowns(player).equals(Map.of("mmj_active", 80)),
				"remainingCooldowns must carry only the active character's live cooldown");

		Profiles.get(player).active = "aya";
		Map<String, Integer> aya = SkillTimers.remainingCooldowns(player);
		helper.assertTrue(aya.size() == 2 && aya.get("aya_active") == 120
						&& aya.get("aya_ultimate") == 900,
				"switching back must restore aya's isolated cooldowns, got " + aya);
		helper.assertTrue(SkillTimers.remaining(player, "mmj_active") == 0L,
				"mmj's cooldown must stay isolated from aya");

		SkillTimers.reduce(player, "aya_ultimate", 100);
		helper.assertTrue(SkillTimers.remaining(player, "aya_ultimate") == 800L,
				"reduce must subtract ticks from the remaining cooldown");
		SkillTimers.reduce(player, "aya_ultimate", 5000);
		helper.assertTrue(SkillTimers.remaining(player, "aya_ultimate") == 0L,
				"reduce must clamp an expired cooldown to zero");
		helper.assertTrue(!SkillTimers.remainingCooldowns(player).containsKey("aya_ultimate"),
				"an expired cooldown must disappear from remainingCooldowns");
		SkillTimers.reduce(player, "aya_active", 20);
		helper.assertTrue(SkillTimers.remaining(player, "aya_active") == 100L,
				"reduce must leave the other cooldown untouched");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void durationAppliesActiveAndUltimateChannels(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		PlayerProfile profile = Profiles.get(player);
		profile.active = "aya";
		CharacterState state = profile.current();

		helper.assertTrue(SkillTimers.duration(player, "aya_active", 0) == 0,
				"zero base cooldown must remain zero for active skills");
		helper.assertTrue(SkillTimers.duration(player, "aya_ultimate", 0) == 0,
				"zero base cooldown must remain zero for ultimates");

		int base = 1200;
		helper.assertTrue(SkillTimers.duration(player, "aya_active", base)
						== SkillChannels.of(player).cooldownTicks(base),
				"active cooldown must come from SkillChannels");
		helper.assertTrue(SkillTimers.duration(player, "aya_ultimate", base) == base,
				"unmodified ultimate cooldown must keep its base");

		state.stats.put("pow", 100);
		int expectedActive = SkillChannels.of(player).cooldownTicks(base);
		helper.assertTrue(expectedActive < base, "precondition: POW must shorten active cooldown");
		helper.assertTrue(SkillTimers.duration(player, "aya_active", base) == expectedActive,
				"POW must feed the active SkillChannels path");
		helper.assertTrue(SkillTimers.duration(player, "aya_ultimate", base) == 1015,
				"POW must reduce ultimate cooldown by the configured -0.15426% per point, got "
						+ SkillTimers.duration(player, "aya_ultimate", base));

		state.stats.clear();
		state.talents.put("support_123", 1);
		helper.assertTrue(SkillTimers.duration(player, "aya_ultimate", 1000) == 900,
				"talent 123 must reduce ultimate cooldown by 10%, got "
						+ SkillTimers.duration(player, "aya_ultimate", 1000));

		state.talents.clear();
		state.stats.put("pow", 282);
		helper.assertTrue(SkillTimers.duration(player, "aya_ultimate", base) == 678
				&& new SkillChannels.Modifiers(0, 0, 0, -1).ultimateCooldownTicks(base) == 240,
				"ultimate reduction must clamp at the 20% floor, got "
						+ SkillTimers.duration(player, "aya_ultimate", base));
		helper.assertTrue(SkillTimers.ultimateTicks(base, -0.1) == 1080,
				"gear channel 45 reduction must shorten the ultimate cooldown");
		helper.assertTrue(SkillTimers.ultimateTicks(base, 5.0) == base,
				"positive reduction must not extend the ultimate cooldown");

		state.stats.clear();
		profile.active = "res";
		CharacterState res = profile.current();
		res.stats.clear();
		res.talents.clear();
		res.stats.put("int", 100);
		res.stats.put("dex", 100);
		helper.assertTrue(SkillTimers.duration(player, "res_active", base) == 800,
				"Reisen active cooldown must shorten by 0.1 seconds per INT+DEX point, got "
						+ SkillTimers.duration(player, "res_active", base));
		helper.assertTrue(SkillTimers.duration(player, "res_ultimate", base) == base,
				"Reisen's INT+DEX reduction is for the active skill, not the ultimate");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void cooldownPersistsAcrossReloadAndCountsGameTicks(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		Profiles.get(player).active = "aya";
		SkillTimers.begin(player, "aya_ultimate", 100);
		long before = SkillTimers.remaining(player, "aya_ultimate");
		helper.assertTrue(before == 100L, "begun cooldown must have full remaining time");

		SkillTimers.State saved = player.getAttached(SkillTimers.ATTACHMENT);
		helper.assertTrue(saved != null, "cooldown state must live in the player attachment");
		Tag encoded = SkillTimers.State.CODEC.encodeStart(NbtOps.INSTANCE, saved).getOrThrow();
		SkillTimers.State reloaded = SkillTimers.State.CODEC
				.parse(NbtOps.INSTANCE, encoded).getOrThrow();
		player.setAttached(SkillTimers.ATTACHMENT, reloaded);
		helper.assertTrue(SkillTimers.remaining(player, "aya_ultimate") == before,
				"relog or server restart must keep the absolute deadline, not refresh it");

		helper.runAfterDelay(5, () -> {
			long left = SkillTimers.remaining(player, "aya_ultimate");
			long elapsed = before - left;
			helper.assertTrue(elapsed > 0L && elapsed <= 10L,
					"cooldown must count down with game ticks, elapsed was " + elapsed);
			Map<String, Integer> live = SkillTimers.remainingCooldowns(player);
			helper.assertTrue(live.get("aya_ultimate") == (int) left,
					"remainingCooldowns must match the game-tick deadline");
			helper.succeed();
		});
	}
}
