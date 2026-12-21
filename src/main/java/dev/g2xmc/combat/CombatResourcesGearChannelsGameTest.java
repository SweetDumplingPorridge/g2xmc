package dev.g2xmc.combat;

import java.util.Map;

import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.equipment.GearBonus;
import dev.g2xmc.equipment.GearFactory;
import dev.g2xmc.equipment.GearSlots;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Decoded original channels 36/37/38, 40/41 and 52 feed the live combat pools. */
public final class CombatResourcesGearChannelsGameTest {
	@GameTest(maxTicks = 40)
	public void quickMeleeUsesFinalAttributesOnce(GameTestHelper helper) {
		var player = helper.makeMockServerPlayerInLevel();
		var state = dev.g2xmc.player.Profiles.get(player).current();
		state.stats.put("str", 40);
		state.stats.put("dex", 40);
		dev.g2xmc.character.Characters.applyStats(player);
		double damage = player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
		helper.assertTrue(Math.abs(QuickMelee.damage(player) - damage) < 1e-4, "STR applied twice");
		helper.assertTrue(QuickMelee.cooldownTicks(player)
				== Math.round(player.getCurrentItemAttackStrengthDelay()), "DEX applied twice");
		helper.succeed();
	}

	private static final long SEED = 0x5EED_0296L;
	private static final double EPS = 1e-6;
	private static final int[] CHANNELS = {36, 37, 38, 40, 41, 52};

	@GameTest(maxTicks = 80)
	public void noGearKeepsOriginalResourceResults(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerConfig.Combat.Resources cfg = ServerConfig.current().combat().resources();
		var state = Profiles.get(player).current();
		var stats = EffectiveStats.of(player, state);

		for (int channel : CHANNELS) {
			helper.assertTrue(GearBonus.value(player, channel) == 0.0,
					"empty gear must leave channel " + channel + " at zero");
		}

		double expectedStamina = Math.max(0.0,
				cfg.baseStamina() + StatMath.channel(stats, StatChannel.STAMINA_MAX_FLAT));
		double expectedPain = player.getMaxHealth() * cfg.painCapFraction()
				+ StatMath.channel(stats, StatChannel.PAIN_MAX_FLAT);
		double expectedDelaySeconds = Math.max(0.1,
				cfg.baseStaminaDelaySeconds()
						* (1.0 + StatMath.channel(stats, StatChannel.STAMINA_RESET_DELAY_PERCENT)));
		long expectedDelayTicks = Math.round(expectedDelaySeconds * 20.0);

		helper.assertTrue(
				Math.abs(CombatResources.baseStaminaCapacity(player) - expectedStamina) <= EPS,
				"no gear must preserve base stamina capacity");
		helper.assertTrue(Math.abs(CombatResources.painCapacity(player) - expectedPain) <= EPS,
				"no gear must preserve pain capacity");
		helper.assertTrue(CombatResources.staminaDelayTicks(player) == expectedDelayTicks,
				"no gear must preserve stamina delay");
		helper.assertTrue(
				Math.abs(CombatResources.staminaRegenPerSecond(player)
						- cfg.staminaRegenPerSecond()) <= EPS,
				"no gear must preserve stamina regen");
		helper.assertTrue(
				Math.abs(CombatResources.shieldRegenPerSecond(player)
						- cfg.shieldRegenPerSecond()) <= EPS,
				"no gear must preserve shield regen");
		helper.succeed();
	}

	@GameTest(maxTicks = 400)
	public void originalGearChannelsFeedStaminaPainAndShieldRegen(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.assertTrue(GearSlots.replace(player, GearSlots.GENERATOR,
						GearFactory.create(296, SEED)),
				"real item 296 must install in slot 7");
		helper.assertTrue(ensureChannels(player),
				"catalogue gear must expose all decoded resource channels");

		for (int channel : CHANNELS) {
			helper.assertTrue(GearBonus.value(player, channel) != 0.0,
					"equipped gear must produce channel " + channel);
		}

		ServerConfig.Combat.Resources cfg = ServerConfig.current().combat().resources();
		var state = Profiles.get(player).current();
		var stats = EffectiveStats.of(player, state);

		double expectedStamina = Math.max(0.0,
				cfg.baseStamina() + StatMath.channel(stats, StatChannel.STAMINA_MAX_FLAT))
				* Math.max(0.0, 1.0 + GearBonus.value(player, 36));
		double expectedPain = Math.max(0.0,
				(player.getMaxHealth() * cfg.painCapFraction()
						+ StatMath.channel(stats, StatChannel.PAIN_MAX_FLAT)
						+ GearBonus.value(player, 40))
						* Math.max(0.0, 1.0 + GearBonus.value(player, 41)));
		double expectedDelaySeconds = Math.max(0.1,
				cfg.baseStaminaDelaySeconds()
						* (1.0 + StatMath.channel(stats, StatChannel.STAMINA_RESET_DELAY_PERCENT))
						+ GearBonus.value(player, 37));
		long expectedDelayTicks = Math.round(expectedDelaySeconds * 20.0);
		double expectedStaminaRegen = Math.max(0.0,
				cfg.staminaRegenPerSecond() * (1.0 + GearBonus.value(player, 38)));
		double expectedShieldRegen = Math.max(0.0,
				cfg.shieldRegenPerSecond() * (1.0 + GearBonus.value(player, 52)));

		helper.assertTrue(
				Math.abs(CombatResources.baseStaminaCapacity(player) - expectedStamina) <= EPS,
				"raw 36 must scale stamina capacity as a decimal percentage");
		helper.assertTrue(Math.abs(CombatResources.painCapacity(player) - expectedPain) <= EPS,
				"raw 40/41 must add flat and scale pain capacity as decimal percentages");
		helper.assertTrue(CombatResources.staminaDelayTicks(player) == expectedDelayTicks,
				"raw 37 must add seconds to stamina delay");
		helper.assertTrue(
				Math.abs(CombatResources.staminaRegenPerSecond(player)
						- expectedStaminaRegen) <= EPS,
				"raw 38 must scale stamina regen as a decimal percentage");
		helper.assertTrue(
				Math.abs(CombatResources.shieldRegenPerSecond(player)
						- expectedShieldRegen) <= EPS,
				"raw 52 must scale shield regen as a decimal percentage");
		helper.succeed();
	}

	private static boolean ensureChannels(ServerPlayer player) {
		for (int id = 1; id <= 600; id++) {
			for (long seed = 1; seed <= 64; seed++) {
				ItemStack stack;
				try {
					stack = GearFactory.create(id, seed);
				} catch (IllegalArgumentException notEquipment) {
					break;
				}
				Map<Integer, Double> raw = GearFactory.raw(stack);
				boolean useful = false;
				for (int channel : CHANNELS) {
					if (GearBonus.value(player, channel) == 0.0
							&& raw.getOrDefault(channel, 0.0) != 0.0) {
						useful = true;
					}
				}
				if (!useful) {
					continue;
				}
				for (int slot = 0; slot < GearSlots.SIZE; slot++) {
					if (slot == GearSlots.GENERATOR
							|| !GearSlots.get(player).stack(slot).isEmpty()
							|| !GearSlots.accepts(slot, stack)) {
						continue;
					}
					if (GearSlots.replace(player, slot, stack)) {
						break;
					}
				}
				boolean complete = true;
				for (int channel : CHANNELS) {
					if (GearBonus.value(player, channel) == 0.0) {
						complete = false;
					}
				}
				if (complete) {
					return true;
				}
			}
		}
		return false;
	}
}
