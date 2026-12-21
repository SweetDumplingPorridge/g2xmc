package dev.g2xmc.equipment;

import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

public final class GearAwarenessGameTest {
	@GameTest(maxTicks = 20)
	public void noGearKeepsBaselineAndAttachment(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		helper.assertTrue(GearAwareness.noiseFactor(player) == 1.0,
				"no worn noise gear must keep the baseline factor");
		helper.assertTrue(GearAwareness.visionFactor(player) == 1.0,
				"no worn concealment gear must keep the baseline vision factor");

		NoiseEvent shot = NoiseEvent.ofPlayer(player, NoiseKind.FIRE, 1.0, 0.5);
		helper.assertTrue(shot.multiplier() == 0.5,
				"the existing attachment multiplier must be preserved without worn gear");
		var state = dev.g2xmc.player.Profiles.get(player).current();
		state.stats.put("agi", 10);
		state.stats.put("int", 20);
		double expected = 0.5 * (1.0 - 10 * 0.0007092 - 20 * 0.0002837);
		helper.assertTrue(Math.abs(NoiseEvent.ofPlayer(player, NoiseKind.FIRE, 1.0, 0.5).multiplier()
				- expected) < 1e-8, "count AGI and INT noise reduction before the suppressor");
		helper.succeed();
	}

	@GameTest(maxTicks = 20)
	public void hurtKeepsOriginalAttachmentMultiplier(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		NoiseEvent hurt = NoiseEvent.ofPlayer(player, NoiseKind.HURT, 0.7, 0.4);
		helper.assertTrue(hurt.multiplier() == 0.4,
				"HURT must keep its original multiplier and closed rule");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void noiseGearCombinesOnceWithSuppressor(GameTestHelper helper) {
		ServerPlayer player = equip(helper, 41, 33);
		double noise = GearBonus.value(player, 33);
		helper.assertTrue(noise < 0, "expected a negative action noise roll");
		double actual = NoiseEvent.ofPlayer(player, NoiseKind.FIRE, 1.0, 0.5).multiplier();
		helper.assertTrue(Math.abs(actual - 0.5 * (1 + noise)) < 1e-8, "expected suppressor times worn factor");
		helper.assertTrue(NoiseEvent.ofPlayer(player, NoiseKind.HURT, 1.0, 0.5).multiplier() == 0.5,
				"worn gear must leave HURT untouched");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void concealmentShortensWeakVisionRange(GameTestHelper helper) {
		ServerPlayer player = equip(helper, 99, 34);
		double concealment = GearBonus.value(player, 34);
		helper.assertTrue(concealment > 0, "expected positive concealment");
		helper.assertTrue(Math.abs(GearAwareness.visionFactor(player) - (1 - concealment)) < 1e-8,
				"positive concealment must shrink sight range once");
		helper.succeed();
	}

	private static ServerPlayer equip(GameTestHelper helper, int id, int channel) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		var stack = GearFactory.create(id, 1L);
		var hand = net.minecraft.world.entity.EquipmentSlot.MAINHAND;
		player.setItemSlot(hand, stack);
		helper.assertTrue(GearBonus.value(player, channel) == 0, "holding gear cannot activate its bonus");
		player.setItemSlot(hand, net.minecraft.world.item.ItemStack.EMPTY);
		var definition = dev.g2xmc.data.GameplayData.items().get(id);
		var vanilla = GearSlots.vanilla(definition);
		if (vanilla != null) {
			player.setItemSlot(vanilla, stack);
		} else {
			helper.assertTrue(GearSlots.replace(player, GearSlots.custom(definition), stack), "equip gear");
		}
		return player;
	}
}
