package dev.g2xmc.skill;

import dev.g2xmc.combat.Downed;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.equipment.GearBonus;
import dev.g2xmc.equipment.GearChannelMath;
import dev.g2xmc.equipment.GearFactory;
import dev.g2xmc.equipment.GearSlots;
import dev.g2xmc.player.Profiles;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.ServerLevelData;

/** D188 emergency treatment bonuses, cooldown, free use and talent 87 self-rescue. */
public final class EmergencyBonusesGameTest {
	private static final double EPS = 1e-9;

	private static void assertClose(GameTestHelper helper, double actual, double expected,
			String message) {
		helper.assertTrue(Math.abs(actual - expected) <= EPS,
				message + ": expected " + expected + ", got " + actual);
	}

	private static boolean equip(ServerPlayer player, int id, long seed) {
		ItemStack stack = GearFactory.create(id, seed);
		var definition = GameplayData.items().get(id);
		if (definition == null) {
			return false;
		}
		var vanilla = GearSlots.vanilla(definition);
		if (vanilla != null) {
			player.setItemSlot(vanilla, stack);
			return true;
		}
		int slot = GearSlots.custom(definition);
		return slot >= 0 && GearSlots.replace(player, slot, stack);
	}

	@GameTest(maxTicks = 40)
	public void delayUsesTalent22GearChannel24AndClamp(GameTestHelper helper) {
		ServerPlayer bare = helper.makeMockServerPlayerInLevel();
		helper.assertTrue(EmergencyBonuses.BASE_DELAY_TICKS == 160,
				"MC adaptation base delay must start at 160 ticks");
		helper.assertTrue(EmergencyBonuses.delay(bare) == 160,
				"a fresh player must use the 160 tick base delay");
		Profiles.get(bare).current().talents.put("support_022", 3);
		helper.assertTrue(EmergencyBonuses.delay(bare) == 100,
				"talent 22 level 3 must subtract 3 seconds (60 ticks)");

		helper.assertTrue(EmergencyBonuses.delayTicks(160, -4.0, -3.0) == 20,
				"channel 24 and talent 22 seconds must be added together");
		helper.assertTrue(EmergencyBonuses.delayTicks(160, -10.0, -3.0) == 0,
				"combined cooldown reductions must clamp at zero");

		ServerPlayer geared = helper.makeMockServerPlayerInLevel();
		helper.assertTrue(equip(geared, 40, 1L), "suit_008 glove must equip");
		helper.assertTrue(equip(geared, 256, 1L), "suit_008 head must equip");
		double raw = GearBonus.value(geared, GearChannelMath.BANDAGE_COOLDOWN);
		helper.assertTrue(raw <= -2.0,
				"two suit_008 pieces must expose channel 24 at -2 seconds, got " + raw);
		helper.assertTrue(EmergencyBonuses.delay(geared)
						== EmergencyBonuses.delayTicks(160, raw, 0.0),
				"gear channel 24 must be applied once");
		Profiles.get(geared).current().talents.put("support_022", 3);
		helper.assertTrue(EmergencyBonuses.delay(geared)
						== EmergencyBonuses.delayTicks(160, raw, -3.0),
				"talent 22 and gear channel 24 must both apply once");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void multiplierCountsHealTalent123OnceAndRefinesByTalent26(GameTestHelper helper) {
		ServerPlayer plain = helper.makeMockServerPlayerInLevel();
		assertClose(helper, EmergencyBonuses.multiplier(plain), 1.0,
				"no bonuses must leave the healing multiplier at 1");
		var state = Profiles.get(plain).current();
		state.talents.put("support_123", 1);
		assertClose(helper, EmergencyBonuses.multiplier(plain), 1.3,
				"talent 123 must add its bandage +30% once, not the food healing key");
		state.talents.put("special_026", 1);
		assertClose(helper, EmergencyBonuses.multiplier(plain), 1.3 * 1.25,
				"talent 26 must apply the relative 50/40 = 1.25 factor");

		ServerPlayer refinedOnly = helper.makeMockServerPlayerInLevel();
		Profiles.get(refinedOnly).current().talents.put("special_026", 1);
		assertClose(helper, EmergencyBonuses.multiplier(refinedOnly), 1.25,
				"talent 26 alone must be the relative 1.25 factor");

		ServerPlayer geared = helper.makeMockServerPlayerInLevel();
		helper.assertTrue(equip(geared, 50, 1L), "channel 25 fixture must equip");
		double raw = GearBonus.value(geared, GearChannelMath.HEALING_RECEIVED);
		helper.assertTrue(raw != 0.0, "fixture must expose channel 25");
		assertClose(helper, EmergencyBonuses.multiplier(geared),
				GearChannelMath.incomingHealing(1.0, raw),
				"gear channel 25 must enter once through incoming healing");
		var gearState = Profiles.get(geared).current();
		gearState.talents.put("support_123", 1);
		gearState.talents.put("special_026", 1);
		assertClose(helper, EmergencyBonuses.multiplier(geared),
				GearChannelMath.incomingHealing(1.3 * 1.25, raw),
				"gear channel 25 must compose once with both healing talents");
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void fourthUseIsFreeAndStateCodecRoundTrips(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerPlayer other = helper.makeMockServerPlayerInLevel();
		for (int i = 0; i < 4; i++) {
			helper.assertFalse(EmergencyBonuses.free(player),
					"without talent 15 no use may be free");
			EmergencyBonuses.complete(player, false);
		}
		Profiles.get(player).current().talents.put("special_015", 1);
		helper.assertFalse(EmergencyBonuses.free(player),
				"a streak earned before learning talent 15 must not grant a free use");
		for (int paid = 1; paid <= 3; paid++) {
			helper.assertFalse(EmergencyBonuses.free(player),
					"paid use " + paid + " must not be free before completion");
			EmergencyBonuses.complete(player, false);
		}
		helper.assertTrue(EmergencyBonuses.free(player),
				"the fourth use must be free after three paid uses");
		helper.assertFalse(EmergencyBonuses.free(other),
				"another player must not share the streak");
		EmergencyBonuses.complete(player, true);
		helper.assertFalse(EmergencyBonuses.free(player),
				"using the free charge must reset the streak");
		for (int i = 0; i < 3; i++) {
			EmergencyBonuses.complete(player, false);
		}
		helper.assertTrue(EmergencyBonuses.free(player),
				"the next cycle must grant a free use again");

		var state = EmergencyBonuses.state(player);
		Tag saved = EmergencyBonuses.State.CODEC
				.encodeStart(NbtOps.INSTANCE, state).getOrThrow();
		var reloaded = EmergencyBonuses.State.CODEC
				.parse(NbtOps.INSTANCE, saved).getOrThrow();
		helper.assertTrue(reloaded.equals(state) && reloaded.paidUses() == 3,
				"state codec must preserve readyAt and paid uses");
		helper.assertTrue(EmergencyBonuses.cooldown(other) == 0,
				"another player must keep an independent cooldown");
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void cooldownBlocksMayUseAndCountsDown(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerPlayer other = helper.makeMockServerPlayerInLevel();
		ServerLevelData data = (ServerLevelData) helper.getLevel().getLevelData();
		long original = data.getGameTime();
		try {
			helper.assertTrue(EmergencyBonuses.mayUse(player),
					"a fresh player may use treatment");
			helper.assertTrue(EmergencyBonuses.cooldown(player) == 0,
					"a fresh cooldown must be zero");
			EmergencyBonuses.complete(player, false);
			helper.assertTrue(EmergencyBonuses.cooldown(player) == EmergencyBonuses.delay(player),
					"a normal use must record the computed delay");
			helper.assertFalse(EmergencyBonuses.mayUse(player),
					"an active cooldown must block mayUse");
			helper.assertTrue(EmergencyBonuses.mayUse(other),
					"the cooldown must be player-scoped");
			data.setGameTime(original + EmergencyBonuses.delay(player) - 1);
			helper.assertTrue(EmergencyBonuses.cooldown(player) == 1,
					"the cooldown must count down with game time");
			helper.assertFalse(EmergencyBonuses.mayUse(player),
					"one remaining tick must still block");
			data.setGameTime(original + EmergencyBonuses.delay(player));
			helper.assertTrue(EmergencyBonuses.cooldown(player) == 0,
					"the cooldown must expire at readyAt");
			helper.assertTrue(EmergencyBonuses.mayUse(player),
					"an expired cooldown must allow another use");
		} finally {
			data.setGameTime(original);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void downedSelfRescueNeedsTalent87ConsumesAndSetsFiveMinutes(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		ServerPlayer untrained = helper.makeMockServerPlayerInLevel();
		ServerLevelData data = (ServerLevelData) helper.getLevel().getLevelData();
		long original = data.getGameTime();
		try {
			Downed.enter(untrained);
			helper.assertTrue(Downed.isDowned(untrained),
					"precondition: untrained player must be downed");
			helper.assertFalse(EmergencyBonuses.mayUse(untrained),
					"talent 87 is required for downed self-rescue");

			var state = Profiles.get(player).current();
			state.talents.put("special_015", 1);
			state.talents.put("special_087", 1);
			for (int i = 0; i < 3; i++) {
				EmergencyBonuses.complete(player, false);
			}
			data.setGameTime(original + EmergencyBonuses.delay(player));
			helper.assertTrue(EmergencyBonuses.free(player),
					"precondition: fourth use must be free");
			helper.assertTrue(EmergencyBonuses.cooldown(player) == 0,
					"advancing game time must clear the normal cooldown");
			Downed.enter(player);
			helper.assertTrue(Downed.isDowned(player), "precondition: player must be downed");
			helper.assertFalse(EmergencyBonuses.free(player),
					"downed self-rescue must consume a real item even when talent 15 is ready");
			helper.assertTrue(EmergencyBonuses.mayUse(player),
					"talent 87 with no cooldown must allow downed self-rescue");

			EmergencyBonuses.complete(player, false);
			helper.assertFalse(Downed.isDowned(player),
					"successful self-rescue must stand the player up");
			helper.assertTrue(player.getHealth() > Downed.FLOOR_HEALTH,
					"self-rescue must restore health above the downed floor, got "
							+ player.getHealth());
			helper.assertTrue(EmergencyBonuses.cooldown(player)
							== EmergencyBonuses.SELF_RESCUE_COOLDOWN_TICKS,
					"self-rescue must enter the fixed 5 minute cooldown");
			helper.assertFalse(EmergencyBonuses.mayUse(player),
					"the 5 minute self-rescue cooldown must block another use");

			data.setGameTime(original + EmergencyBonuses.delay(player)
					+ EmergencyBonuses.SELF_RESCUE_COOLDOWN_TICKS - 1);
			helper.assertTrue(EmergencyBonuses.cooldown(player) == 1,
					"the self-rescue cooldown must count down");
			data.setGameTime(original + EmergencyBonuses.delay(player)
					+ EmergencyBonuses.SELF_RESCUE_COOLDOWN_TICKS);
			helper.assertTrue(EmergencyBonuses.cooldown(player) == 0,
					"the self-rescue cooldown must expire at five minutes");
			helper.assertTrue(EmergencyBonuses.mayUse(player),
					"an expired self-rescue cooldown must allow use");
		} finally {
			Downed.clear(player.getUUID());
			Downed.clear(untrained.getUUID());
			Downed.unrestrict(player);
			Downed.unrestrict(untrained);
			data.setGameTime(original);
		}
		helper.succeed();
	}
}
