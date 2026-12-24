package dev.g2xmc.gametest;

import dev.g2xmc.combat.CombatState;
import dev.g2xmc.combat.Downed;
import dev.g2xmc.combat.WeaponSlots;
import dev.g2xmc.net.GrowthActionPayload;
import dev.g2xmc.net.ProfileSync;
import dev.g2xmc.net.ProfileSyncPayload;
import dev.g2xmc.player.CharacterState;
import dev.g2xmc.player.GrowthActions;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.skill.KitRuntime;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.MemberStationMenu;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

public final class GrowthGameTest {
	private static ServerPlayer fresh(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		KitRuntime.clear(player);
		Profiles.set(player, new PlayerProfile());
		return player;
	}

	private static GrowthActionPayload request(ServerPlayer player, String action, String target) {
		return new GrowthActionPayload(action, target, Profiles.get(player).active,
				ProfileSync.version(player));
	}

	private static void cleanup(ServerPlayer player) {
		Downed.clear(player.getUUID());
		Downed.unrestrict(player);
		WeaponSlots.setCombat(player, false);
		KitRuntime.clear(player);
		Profiles.set(player, new PlayerProfile());
	}

	private static int countProfileSync(ServerPlayer player) {
		int count = 0;
		for (Object message : MockConnection.drainOutbound(player)) {
			if (message instanceof ClientboundCustomPayloadPacket packet
					&& packet.payload() instanceof ProfileSyncPayload) {
				count++;
			}
		}
		return count;
	}

	@GameTest(maxTicks = 60)
	public void statActionSpendsOnePointAndRejectsInvalidRequests(GameTestHelper helper) {
		ServerPlayer player = fresh(helper);
		try {
			PlayerProfile profile = Profiles.get(player);
			CharacterState state = profile.current();
			helper.assertTrue(state.statePoints == 2,
					"precondition: fresh character starts with 2 stat points");

			GrowthActions.Result first = GrowthActions.handle(player, request(player, "stat", "vit"));
			helper.assertTrue(first == GrowthActions.Result.APPLIED,
					"first stat point must apply, got " + first);
			helper.assertTrue(state.statePoints == 1 && state.stat("vit") == 1,
					"VIT must gain one point and cost one state point");

			GrowthActions.Result second = GrowthActions.handle(player, request(player, "stat", "str"));
			helper.assertTrue(second == GrowthActions.Result.APPLIED, "second stat point must apply");
			helper.assertTrue(state.statePoints == 0 && state.stat("str") == 1,
					"STR must gain one point with the last state point");

			GrowthActions.Result noPoints = GrowthActions.handle(player, request(player, "stat", "agi"));
			helper.assertTrue(noPoints == GrowthActions.Result.NO_POINTS,
					"stat action without points must be refused, got " + noPoints);
			helper.assertTrue(state.statePoints == 0 && state.stat("agi") == 0,
					"refused stat action must not change points or stats");

			state.statePoints = 2;
			GrowthActions.Result unknown = GrowthActions.handle(player, request(player, "stat", "luck"));
			helper.assertTrue(unknown == GrowthActions.Result.INVALID_TARGET,
					"a non-whitelisted stat key must be refused, got " + unknown);
			helper.assertTrue(state.statePoints == 2 && !state.stats.containsKey("luck"),
					"a non-whitelisted stat must not be written");

			GrowthActions.Result wrongActive = GrowthActions.handle(player,
					new GrowthActionPayload("stat", "dex", "mmj", ProfileSync.version(player)));
			helper.assertTrue(wrongActive == GrowthActions.Result.STALE_VERSION,
					"an action for another active character must be refused, got " + wrongActive);
			helper.assertTrue(state.statePoints == 2 && state.stat("dex") == 0,
					"a mismatched active character must not spend or allocate");

			int cap = dev.g2xmc.data.GameplayData.statCaps().perStat();
			state.stats.put("vit", cap);
			GrowthActions.Result capped = GrowthActions.handle(player, request(player, "stat", "vit"));
			helper.assertTrue(capped == GrowthActions.Result.LIMIT_REACHED,
					"allocating past the per-stat cap must be refused, got " + capped);
			helper.assertTrue(state.statePoints == 2 && state.stat("vit") == cap,
					"a capped stat action must not spend points");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void skillActionUsesExistingUnlockBillingTiersAndOwnership(GameTestHelper helper) {
		ServerPlayer player = fresh(helper);
		try {
			PlayerProfile profile = Profiles.get(player);
			CharacterState state = profile.current();
			helper.assertTrue(state.skillPoints == 2,
					"precondition: fresh character starts with 2 skill points");

			GrowthActions.Result active = GrowthActions.handle(player, request(player, "skill", "aya_active"));
			helper.assertTrue(active == GrowthActions.Result.APPLIED,
					"active skill unlock must succeed, got " + active);
			helper.assertTrue(state.skillPoints == 1 && state.skillLevel("aya_active") == 1
					&& Integer.valueOf(1).equals(state.paid.get("aya_active")),
					"active unlock must spend one point and record its paid cost");

			GrowthActions.Result duplicate = GrowthActions.handle(player, request(player, "skill", "aya_active"));
			helper.assertTrue(duplicate == GrowthActions.Result.LIMIT_REACHED,
					"a second active unlock must be refused, got " + duplicate);
			helper.assertTrue(state.skillPoints == 1 && state.skillLevel("aya_active") == 1,
					"duplicate active unlock must not spend points");

			GrowthActions.Result ult1 = GrowthActions.handle(player, request(player, "skill", "aya_ultimate"));
			helper.assertTrue(ult1 == GrowthActions.Result.APPLIED && state.skillLevel("aya_ultimate") == 1,
					"ultimate tier 1 must unlock");
			helper.assertTrue(state.skillPoints == 0, "ultimate tier 1 must cost the last point");

			GrowthActions.Result noPoints = GrowthActions.handle(player, request(player, "skill", "aya_ultimate"));
			helper.assertTrue(noPoints == GrowthActions.Result.NO_POINTS,
					"ultimate tier 2 without points must be refused, got " + noPoints);
			helper.assertTrue(state.skillLevel("aya_ultimate") == 1, "refused tier must not change skill level");

			state.skillPoints = 5;
			GrowthActions.Result ult2 = GrowthActions.handle(player, request(player, "skill", "aya_ultimate"));
			GrowthActions.Result ult3 = GrowthActions.handle(player, request(player, "skill", "aya_ultimate"));
			helper.assertTrue(ult2 == GrowthActions.Result.APPLIED && ult3 == GrowthActions.Result.APPLIED
					&& state.skillLevel("aya_ultimate") == 3,
					"ultimate must reach tier 3 through two more unlocks");
			helper.assertTrue(state.skillPoints == 3, "tiers 2 and 3 must each cost one point");

			GrowthActions.Result capped = GrowthActions.handle(player, request(player, "skill", "aya_ultimate"));
			helper.assertTrue(capped == GrowthActions.Result.LIMIT_REACHED,
					"a fourth ultimate tier must be refused, got " + capped);
			helper.assertTrue(state.skillPoints == 3 && state.skillLevel("aya_ultimate") == 3,
					"a maxed skill must not spend points");

			GrowthActions.Result foreign = GrowthActions.handle(player, request(player, "skill", "mmj_active"));
			helper.assertTrue(foreign == GrowthActions.Result.NOT_OWNER,
					"another character's skill must be refused, got " + foreign);
			helper.assertTrue(state.skillPoints == 3 && state.skillLevel("mmj_active") == 0,
					"a foreign skill must not change the active character");

			GrowthActions.Result unknown = GrowthActions.handle(player, request(player, "skill", "not_a_skill"));
			helper.assertTrue(unknown == GrowthActions.Result.INVALID_TARGET,
					"an unknown skill must be refused, got " + unknown);
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void characterActionSwitchesOnlyThroughAnAuthorizedMemberStationMenu(GameTestHelper helper) {
		ServerPlayer player = fresh(helper);
		BlockPos terminalRelative = new BlockPos(2, 1, 2);
		BlockPos stationRelative = new BlockPos(3, 1, 2);
		BlockPos station = helper.absolutePos(stationRelative);
		player.setPos(station.getX() + 0.5, station.getY() + 1, station.getZ() + 0.5);
		try (CampFacilityFixture fixture = CampFacilityFixture.bind(helper, terminalRelative,
				stationRelative, G2Blocks.MEMBER_STATION, Facility.EXPEDITION_MEMBER_STATION)) {
			PlayerProfile profile = Profiles.get(player);
			helper.assertTrue("aya".equals(profile.active), "fresh player starts as aya");

			GrowthActions.Result withoutMenu = GrowthActions.handle(player,
					request(player, "character", "mmj"));
			helper.assertTrue(withoutMenu != GrowthActions.Result.APPLIED
							&& "aya".equals(profile.active),
					"a character switch without the member station menu must be refused, got " + withoutMenu);

			helper.assertTrue(MemberStationMenu.open(player, station),
					"the authorized member station opens its real menu");
			helper.assertTrue(player.containerMenu instanceof MemberStationMenu,
					"the player owns the member station menu");

			GrowthActions.Result switched = GrowthActions.handle(player, request(player, "character", "mmj"));
			helper.assertTrue(switched == GrowthActions.Result.APPLIED,
					"out-of-combat character switch through the member station must apply, got " + switched);
			helper.assertTrue("mmj".equals(profile.active), "active character must become mmj");

			GrowthActions.Result stale = GrowthActions.handle(player,
					new GrowthActionPayload("character", "aya", "aya", ProfileSync.version(player)));
			helper.assertTrue(stale == GrowthActions.Result.STALE_VERSION,
					"a switch from a stale character view must be refused, got " + stale);
			helper.assertTrue("mmj".equals(profile.active),
					"a stale switch must not change the active character");

			GrowthActions.Result same = GrowthActions.handle(player, request(player, "character", "mmj"));
			helper.assertTrue(same == GrowthActions.Result.ALREADY_ACTIVE,
					"selecting the active character must be refused, got " + same);

			GrowthActions.Result unknown = GrowthActions.handle(player, request(player, "character", "missing"));
			helper.assertTrue(unknown == GrowthActions.Result.INVALID_TARGET,
					"an unknown character must be refused, got " + unknown);
			helper.assertTrue("mmj".equals(profile.active), "an unknown character must not change active");

			GrowthActions.Result back = GrowthActions.handle(player, request(player, "character", "aya"));
			helper.assertTrue(back == GrowthActions.Result.APPLIED && "aya".equals(profile.active),
					"switching back must apply, got " + back);
		} finally {
			player.closeContainer();
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void combatDownedDeadAndSpectatorAreRefusedWithoutMutation(GameTestHelper helper) {
		ServerPlayer player = fresh(helper);
		try {
			PlayerProfile profile = Profiles.get(player);
			CharacterState state = profile.current();
			long version = ProfileSync.version(player);
			WeaponSlots.setCombat(player, true);
			helper.assertTrue(CombatState.isActive(player.getUUID()), "precondition: combat is active");

			GrowthActions.Result statCombat = GrowthActions.handle(player,
					new GrowthActionPayload("stat", "vit", "aya", version));
			GrowthActions.Result skillCombat = GrowthActions.handle(player,
					new GrowthActionPayload("skill", "aya_active", "aya", version));
			GrowthActions.Result characterCombat = GrowthActions.handle(player,
					new GrowthActionPayload("character", "mmj", "aya", version));
			helper.assertTrue(statCombat == GrowthActions.Result.IN_COMBAT
					&& skillCombat == GrowthActions.Result.IN_COMBAT
					&& characterCombat == GrowthActions.Result.IN_COMBAT,
					"all growth actions must be refused in combat, got "
							+ statCombat + "/" + skillCombat + "/" + characterCombat);
			helper.assertTrue(state.statePoints == 2 && state.skillPoints == 2
					&& state.stat("vit") == 0 && state.skillLevel("aya_active") == 0
					&& "aya".equals(profile.active),
					"combat refusals must not spend, unlock or switch");

			helper.assertTrue(Downed.enter(player), "precondition: player must enter downed state");
			GrowthActions.Result downed = GrowthActions.handle(player,
					new GrowthActionPayload("stat", "vit", "aya", ProfileSync.version(player)));
			helper.assertTrue(downed == GrowthActions.Result.UNAVAILABLE,
					"a downed player must be refused, got " + downed);
			helper.assertTrue(state.statePoints == 2 && state.stat("vit") == 0,
					"downed refusal must not spend");
		} finally {
			Downed.clear(player.getUUID());
			Downed.unrestrict(player);
			WeaponSlots.setCombat(player, false);
			cleanup(player);
		}

		ServerPlayer dead = helper.makeMockServerPlayerInLevel();
		Profiles.set(dead, new PlayerProfile());
		dead.setHealth(0.0F);
		GrowthActions.Result deadResult = GrowthActions.handle(dead,
				new GrowthActionPayload("stat", "vit", "aya", 0L));
		helper.assertTrue(deadResult == GrowthActions.Result.UNAVAILABLE,
				"a dead player must be refused, got " + deadResult);
		helper.assertTrue(Profiles.get(dead).current().statePoints == 2
				&& Profiles.get(dead).current().stat("vit") == 0,
				"a dead player must not spend");

		ServerPlayer spectator = (ServerPlayer) helper.makeMockServerPlayer(GameType.SPECTATOR);
		Profiles.set(spectator, new PlayerProfile());
		GrowthActions.Result spectatorResult = GrowthActions.handle(spectator,
				new GrowthActionPayload("stat", "vit", "aya", 0L));
		helper.assertTrue(spectatorResult == GrowthActions.Result.UNAVAILABLE,
				"a spectator must be refused, got " + spectatorResult);
		helper.assertTrue(Profiles.get(spectator).current().statePoints == 2
				&& Profiles.get(spectator).current().stat("vit") == 0,
				"a spectator must not spend");

		helper.succeed();
	}

	@GameTest(maxTicks = 80)
	public void staleVersionIsRejectedResendsSnapshotAndSuccessPublishesOnce(GameTestHelper helper) {
		ServerPlayer player = fresh(helper);
		try {
			PlayerProfile profile = Profiles.get(player);
			CharacterState state = profile.current();
			long stale = ProfileSync.version(player) ^ 1L;
			MockConnection.drainOutbound(player);

			GrowthActions.Result result = GrowthActions.handle(player,
					new GrowthActionPayload("stat", "vit", "aya", stale));
			helper.assertTrue(result == GrowthActions.Result.STALE_VERSION,
					"a stale version must be refused, got " + result);
			helper.assertTrue(state.statePoints == 2 && state.stat("vit") == 0,
					"a stale request must not mutate the profile");
			helper.assertTrue(countProfileSync(player) == 1,
					"a stale version must resend exactly one profile snapshot");

			MockConnection.drainOutbound(player);
			GrowthActions.Result stat = GrowthActions.handle(player,
					new GrowthActionPayload("stat", "vit", "aya", ProfileSync.version(player)));
			helper.assertTrue(stat == GrowthActions.Result.APPLIED, "fresh stat action must apply");
			helper.assertTrue(countProfileSync(player) == 1,
					"a successful stat action must publish one profile snapshot via Progression.publish");

			MockConnection.drainOutbound(player);
			GrowthActions.Result skill = GrowthActions.handle(player,
					new GrowthActionPayload("skill", "aya_active", "aya", ProfileSync.version(player)));
			helper.assertTrue(skill == GrowthActions.Result.APPLIED, "fresh skill action must apply");
			helper.assertTrue(countProfileSync(player) == 1,
					"a successful skill unlock must publish once through SkillProgression.unlock");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}
}
