package dev.g2xmc.character;

import dev.g2xmc.data.EconomyRules;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.equipment.GearAwareness;
import dev.g2xmc.loot.NecromorphLoot;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.player.RewardBonuses;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;

/** Real-player checks for the runtime-only racial passives. */
public final class CharacterPassivesGameTest {
	private static final double EPS = 1.0E-9;

	@GameTest(maxTicks = 40)
	public void nuePassivesReachGearAwarenessOnlyWhileActive(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			PlayerProfile profile = Profiles.get(player);
			profile.active = "aya";
			clearStats(profile);
			double baseNoise = GearAwareness.noiseFactor(player);
			double baseVision = GearAwareness.visionFactor(player);
			helper.assertTrue(CharacterPassives.lightExposureMultiplier(player) == 1.0,
					"non-Nue must keep full light exposure");

			profile.active = "nue";
			clearStats(profile);
			helper.assertTrue(Math.abs(CharacterPassives.actionNoiseReduction(player) - 0.10) < EPS,
					"Nue action noise reduction must be 10%");
			helper.assertTrue(Math.abs(GearAwareness.noiseFactor(player) - baseNoise * 0.90) < EPS,
					"Nue must reduce action noise by 10%");
			helper.assertTrue(Math.abs(CharacterPassives.concealmentGain(player) - 0.40) < EPS,
					"Nue concealment must be 40%");
			helper.assertTrue(Math.abs(GearAwareness.visionFactor(player) - baseVision * 0.60) < EPS,
					"Nue must reduce vision factor by 40%");
			helper.assertTrue(CharacterPassives.lightExposureMultiplier(player) == 0.0,
					"Nue must not be directly exposed by light");

			profile.active = "aya";
			helper.assertTrue(CharacterPassives.lightExposureMultiplier(player) == 1.0,
					"switching away must clear light exposure immunity");
			helper.assertTrue(Math.abs(GearAwareness.noiseFactor(player) - baseNoise) < EPS,
					"switching away must clear noise reduction");
			helper.assertTrue(Math.abs(GearAwareness.visionFactor(player) - baseVision) < EPS,
					"switching away must clear concealment");
		} finally {
			Profiles.set(player, new PlayerProfile());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void tenshiDropBonusReachesRewardChannelAndNecromorphLoot(GameTestHelper helper) {
		ServerPlayer probe = helper.makeMockServerPlayerInLevel();
		ServerPlayer ten = helper.makeMockServerPlayerInLevel();
		ServerLevel level = helper.getLevel();
		try {
			Profiles.get(probe).active = "aya";
			Profiles.get(ten).active = "ten";
			helper.assertTrue(RewardBonuses.multiplier(probe, 46) == 1.0,
					"non-Tenshi must keep the baseline item drop multiplier");
			helper.assertTrue(Math.abs(CharacterPassives.itemDropGain(ten) - 0.25) < EPS,
					"Tenshi must expose the configured 25% item drop bonus");
			helper.assertTrue(Math.abs(RewardBonuses.multiplier(ten, 46) - 1.25) < EPS,
					"Tenshi channel 46 must be 1.25 without admin");
			helper.assertTrue(RewardBonuses.multiplier(ten, 47) == 1.0,
					"item drop passive must not alter other reward channels");

			EconomyRules.Loot loot = GameplayData.economyRules().loot();
			double baseChance = loot.forTier(EconomyRules.Tier.SMALL).chance();
			double boosted = Math.min(1.0, baseChance * 1.25);
			long seed = -1L;
			for (long candidate = 0L; candidate < 10000L; candidate++) {
				level.getRandom().setSeed(candidate);
				double roll = level.getRandom().nextDouble();
				if (roll >= baseChance && roll < boosted) {
					seed = candidate;
					break;
				}
			}
			helper.assertTrue(seed >= 0L, "fixture needs a roll inside the Tenshi bonus band");
			Zombie first = helper.spawn(EntityTypes.ZOMBIE, 2, 2, 2);
			Zombie second = helper.spawn(EntityTypes.ZOMBIE, 4, 2, 4);

			level.getRandom().setSeed(seed);
			int missed = NecromorphLoot.onDeath(level, first, probe);
			level.getRandom().setSeed(seed);
			int dropped = NecromorphLoot.onDeath(level, second, ten);
			helper.assertTrue(missed == 0,
					"baseline chance must miss the chosen seed, dropped " + missed);
			helper.assertTrue(dropped >= 1,
					"Tenshi bonus must turn that roll into a drop, dropped " + dropped);
		} finally {
			Profiles.set(probe, new PlayerProfile());
			Profiles.set(ten, new PlayerProfile());
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void darknessAndLowHealthImmunitiesClearThroughTick(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		try {
			PlayerProfile profile = Profiles.get(player);
			profile.active = "mmj";
			player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0));
			helper.assertTrue(player.hasEffect(MobEffects.DARKNESS),
					"precondition: darkness must be present");
			CharacterPassives.tick(player);
			helper.assertTrue(!player.hasEffect(MobEffects.DARKNESS),
					"Momiji tick must remove Darkness");
			helper.assertTrue(!CharacterPassives.immuneToLowHealthDebuff(player),
					"Momiji must not receive Reisen's low-health immunity");

			profile.active = "res";
			helper.assertTrue(CharacterPassives.immuneToLowHealthDebuff(player),
					"Reisen must expose low-health immunity");
			helper.assertTrue(!CharacterPassives.immuneToDarkness(player),
					"Reisen must not remove Darkness");
			player.setHealth(player.getMaxHealth() * 0.4F);
			player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
			player.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 0));
			player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0));
			player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0));
			CharacterPassives.tick(player);
			helper.assertTrue(!player.hasEffect(MobEffects.WEAKNESS),
					"low-health Reisen must ignore Weakness");
			helper.assertTrue(!player.hasEffect(MobEffects.SLOWNESS),
					"low-health Reisen must ignore Slowness");
			helper.assertTrue(!player.hasEffect(MobEffects.BLINDNESS),
					"low-health Reisen must ignore Blindness");
			helper.assertTrue(player.hasEffect(MobEffects.DARKNESS),
					"Reisen's low-health immunity must not clear Darkness");

			player.setHealth(player.getMaxHealth() * 0.6F);
			player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0));
			CharacterPassives.tick(player);
			helper.assertTrue(player.hasEffect(MobEffects.WEAKNESS),
					"Reisen must keep injury debuffs above half health");

			profile.active = "aya";
			player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0));
			CharacterPassives.tick(player);
			helper.assertTrue(player.hasEffect(MobEffects.DARKNESS),
					"other characters must keep Darkness");
			helper.assertTrue(!CharacterPassives.immuneToDarkness(player),
					"other characters must not receive Momiji's darkness immunity");
		} finally {
			Profiles.set(player, new PlayerProfile());
		}
		helper.succeed();
	}

	private static void clearStats(PlayerProfile profile) {
		profile.current().stats.clear();
		profile.current().talents.clear();
	}
}
