package dev.g2xmc.equipment;

import dev.g2xmc.combat.CombatResources;
import dev.g2xmc.combat.WeaponSlots;
import dev.g2xmc.config.ServerConfig;
import dev.g2xmc.player.EffectiveStats;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.stats.StatChannel;
import dev.g2xmc.stats.StatMath;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/** WP4 shield-generator real slot-7 wiring and decoded channels 15..18. */
public final class ShieldGeneratorGameTest {
	private static final long SEED = 0x5EED_0296L;
	private static final double EPS = 1e-6;

	@GameTest(maxTicks = 80)
	public void shieldRequiresGeneratorInSlotSevenAndRemovalIsImmediate(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		WeaponSlots.setCombat(player, true);
		var state = Profiles.get(player).current();
		state.stats.put("int", 300);
		player.setItemSlot(EquipmentSlot.MAINHAND, GearFactory.create(296, SEED + 1));
		player.setItemSlot(EquipmentSlot.OFFHAND, GearFactory.create(296, SEED + 2));
		player.getInventory().add(GearFactory.create(296, SEED + 3));

		CombatResources.refill(player, true);
		helper.assertTrue(CombatResources.shieldMax(player) == 0.0
						&& CombatResources.shield(player) == 0.0,
				"hand and backpack generators must not enable the shield");
		helper.assertFalse(CombatResources.shieldEnabled(player),
				"without slot 7 there is no enabled shield");

		ItemStack real = GearFactory.create(296, SEED);
		helper.assertTrue(GearSlots.accepts(GearSlots.GENERATOR, real),
				"real item 296 must be a slot-7 generator");
		helper.assertTrue(GearSlots.replace(player, GearSlots.GENERATOR, real),
				"real item 296 must install in slot 7");

		CombatResources.refill(player, true);
		double cap = CombatResources.shieldMax(player);
		double before = CombatResources.shield(player);
		helper.assertTrue(cap > 0.0 && before > 0.0,
				"slot-7 generator plus INT must create and fill a shield");
		helper.assertTrue(CombatResources.shieldEnabled(player),
				"combat plus slot-7 generator must enable the shield");
		CombatResources.spendShield(player, before * 0.5);
		helper.assertTrue(CombatResources.shield(player) < before,
				"a real active shield must be spendable");

		helper.assertTrue(GearSlots.replace(player, GearSlots.GENERATOR, ItemStack.EMPTY),
				"generator slot must clear");
		helper.assertTrue(CombatResources.shield(player) == 0.0
						&& CombatResources.shieldMax(player) == 0.0,
				"removing slot-7 generator must invalidate shield immediately");
		CombatResources.spendShield(player, 1.0);
		helper.assertTrue(CombatResources.shield(player) == 0.0,
				"inactive shield must not be resurrected by spendShield");
		helper.assertTrue(GearSlots.replace(player, GearSlots.GENERATOR, GearFactory.create(296, SEED)),
				"re-equipping the generator must install again");
		helper.assertTrue(CombatResources.shieldEnabled(player),
				"slot-7 generator plus combat must enable the shield again");
		WeaponSlots.setCombat(player, false);
		helper.assertFalse(CombatResources.shieldEnabled(player),
				"leaving combat must stop the shield even with the generator installed");
		helper.assertTrue(CombatResources.shield(player) == 0.0
						&& CombatResources.shieldMax(player) == 0.0,
				"leaving combat must disable the pool immediately");
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void decodedShieldChannelsFeedLiveCapacityDelayAndArc(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		WeaponSlots.setCombat(player, true);
		var state = Profiles.get(player).current();
		state.stats.put("int", 300);
		helper.assertTrue(GearSlots.replace(player, GearSlots.GENERATOR,
						GearFactory.create(296, SEED)),
				"real item 296 must install in slot 7");

		var stats = EffectiveStats.of(player, state);
		ServerConfig.Combat.Resources cfg = ServerConfig.current().combat().resources();
		double flat = StatMath.channel(stats, StatChannel.SHIELD_FLAT);
		double pct = StatMath.channel(stats, StatChannel.SHIELD_CAPACITY_PERCENT);
		double expectedCap = Math.max(0.0, flat * Math.max(0.0, 1.0 + pct));
		double expectedDelaySeconds = Math.max(0.5,
				cfg.baseShieldDelaySeconds()
						* (1.0 + StatMath.channel(stats, StatChannel.SHIELD_RESET_DELAY_PERCENT))
						+ StatMath.channel(stats, StatChannel.SHIELD_RESET_DELAY_SECONDS));
		long expectedDelayTicks = Math.round(expectedDelaySeconds * 20.0);
		double expectedArc = Math.max(0.0, Math.min(360.0,
				cfg.shieldArcDegrees()
						+ StatMath.channel(stats, StatChannel.SHIELD_ANGLE_DEGREES)));

		helper.assertTrue(WornGear.raw(player).containsKey(15),
				"real 296 must expose decoded shield channel 15");
		helper.assertTrue(Math.abs(CombatResources.shieldCapacity(player) - expectedCap) <= EPS,
				"raw 15/16 must feed shield capacity");
		helper.assertTrue(Math.abs(CombatResources.shieldDelayTicks(player) - expectedDelayTicks) <= 0.5,
				"raw 17 must add seconds to shield delay");
		helper.assertTrue(Math.abs(CombatResources.shieldArcDegrees(player) - expectedArc) <= EPS,
				"raw 18 degrees must add to shield arc");

		CombatResources.refill(player, true);
		helper.assertTrue(CombatResources.shieldEnabled(player),
				"combat plus the real generator must enable the shield");
		helper.assertTrue(Math.abs(CombatResources.shieldMax(player) - expectedCap) <= EPS,
				"live shield max must match decoded capacity");
		helper.assertTrue(Math.abs(CombatResources.shield(player) - expectedCap) <= EPS,
				"fresh refill must fill the gated shield");
		WeaponSlots.setCombat(player, false);
		helper.succeed();
	}
}
