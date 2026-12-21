package dev.g2xmc.combat;

import dev.g2xmc.character.Characters;
import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.equipment.GearBonus;
import dev.g2xmc.equipment.GearChannelMath;
import dev.g2xmc.equipment.GearFactory;
import dev.g2xmc.equipment.GearSlots;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import dev.g2xmc.talent.TalentModifiers;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Actual-worn-gear regression for decoded raw channels 23 (max health),
 * 25 (healing received) and 32 (roll invulnerability seconds).
 */
public final class EquippedBonusesGameTest {
	private static final long SEED = 1L;
	private static final double EPS = 1e-5;

	private static boolean wearChannel(ServerPlayer player, int channel) {
		// Each fixture has its tested channel in the required pool. 355 is
		// footwear, so use the same vanilla slot mapping as the server menu.
		int id = switch (channel) {
			case GearChannelMath.HEALTH -> 21;
			case GearChannelMath.HEALING_RECEIVED -> 50;
			case GearChannelMath.ROLL_INVULNERABILITY -> 355;
			default -> throw new IllegalArgumentException("channel " + channel);
		};
		ItemStack stack = GearFactory.create(id, SEED);
		var definition = dev.g2xmc.data.GameplayData.items().get(id);
		var vanilla = GearSlots.vanilla(definition);
		if (vanilla != null) {
			player.setItemSlot(vanilla, stack);
		} else if (!GearSlots.replace(player, GearSlots.custom(definition), stack)) {
			return false;
		}
		return GearBonus.value(player, channel) != 0.0;
	}

	@GameTest(maxTicks = 80)
	public void wornChannel23ScalesMaxHealthOnce(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.assertTrue(wearChannel(player, GearChannelMath.HEALTH),
				"no worn gear exposes channel 23 at fixed seed");
		double raw = GearBonus.value(player, GearChannelMath.HEALTH);
		double baseHealth = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).getBaseValue();
		var state = Profiles.get(player).current();
		var stats = EffectiveStats.of(player, state);
		Characters.applyStats(player);

		double flat = StatMath.channel(stats, StatChannel.MAX_HEALTH_FLAT)
				+ TalentModifiers.value(state, StatChannel.MAX_HEALTH_FLAT);
		double talentPercent = TalentModifiers.value(state, StatChannel.MAX_HEALTH_PERCENT);
		double gearPercent = GearChannelMath.healthMultiplier(raw) - 1.0;
		double expected = (baseHealth + flat)
				* Math.max(0.0, (1.0 + talentPercent) * (1.0 + gearPercent));

		helper.assertTrue(Math.abs(player.getMaxHealth() - expected) <= EPS,
				"channel 23 or talent health applied more than once");
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void wornChannel25ScalesIncomingHealingOnce(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.assertTrue(wearChannel(player, GearChannelMath.HEALING_RECEIVED),
				"no worn gear exposes channel 25 at fixed seed");
		double raw = GearBonus.value(player, GearChannelMath.HEALING_RECEIVED);
		double base = 10.0;
		double expected = Math.max(0.0, base) * Math.max(0.0, 1.0 + raw);

		helper.assertTrue(
				Math.abs(GearChannelMath.incomingHealing(base, raw) - expected) <= EPS,
				"channel 25 must scale healing once");
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void wornChannel32AddsRollInvulnerabilityOnce(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.assertTrue(wearChannel(player, GearChannelMath.ROLL_INVULNERABILITY),
				"no worn gear exposes channel 32 at fixed seed");
		double raw = GearBonus.value(player, GearChannelMath.ROLL_INVULNERABILITY);
		int base = ServerConfig.current().combat().roll().invulnerableTicks();
		int expected = Math.max(0, base + (int) Math.round(raw * 20.0));

		helper.assertTrue(
				GearChannelMath.rollInvulnerableTicks(base, raw) == expected,
				"channel 32 must add roll invulnerability seconds once");
		helper.succeed();
	}
}
