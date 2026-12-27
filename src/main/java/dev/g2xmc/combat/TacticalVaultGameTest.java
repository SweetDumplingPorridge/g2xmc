package dev.g2xmc.combat;

import java.util.Optional;

import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseKind;
import dev.g2xmc.noise.NoiseSnapshot;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class TacticalVaultGameTest {
	private static ServerPlayer arenaPlayer(GameTestHelper helper, boolean obstacle) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		player.setGameMode(GameType.SURVIVAL);
		player.getInventory().clearContent();
		for (int x = 1; x <= 4; x++) {
			for (int z = 1; z <= 5; z++) {
				helper.setBlock(x, 1, z, Blocks.STONE);
				for (int y = 2; y <= 5; y++) {
					helper.setBlock(x, y, z, Blocks.AIR);
				}
			}
		}
		if (obstacle) {
			helper.setBlock(2, 2, 3, Blocks.STONE);
		}
		BlockPos corner = helper.absolutePos(new BlockPos(2, 2, 2));
		player.setPos(corner.getX() + 0.5, corner.getY(), corner.getZ() + 0.5);
		player.setYRot(0.0f);
		player.setYHeadRot(0.0f);
		player.setXRot(0.0f);
		player.setOnGround(true);
		player.setDeltaMovement(Vec3.ZERO);
		CombatState.set(player.getUUID(), true);
		return player;
	}

	private static void input(ServerPlayer player, boolean forward, boolean crouch, boolean jump) {
		player.setLastClientInput(new Input(forward, false, false, false, jump, crouch, false));
	}

	private static void cleanup(ServerPlayer player) {
		if (player == null) {
			return;
		}
		TacticalVault.clear(player.getUUID());
		CombatState.set(player.getUUID(), false);
		NoiseBus.clear();
		player.discard();
	}

	@GameTest(maxTicks = 40)
	public void climbFirstStepEvenIfTerrainRisesAgain(GameTestHelper helper) {
		var player = arenaPlayer(helper, true);
		try {
			for (int z = 4; z <= 5; z++) {
				helper.setBlock(2, 2, z, Blocks.STONE);
				helper.setBlock(2, 3, z, Blocks.STONE);
			}
			var start = player.position();
			input(player, true, true, true);
			TacticalVault.request(player);
			TacticalVault.tick(player);
			helper.assertTrue(TacticalVault.busy(player), "the second step must not hide the free first tread");
			input(player, true, true, false);
			for (int i = 1; i < TacticalVault.TOTAL_TICKS; i++) TacticalVault.tick(player);
			helper.assertTrue(player.getY() == start.y + 1 && player.getZ() < start.z + 1.5,
					"must settle on the first block, not tunnel through the second");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void approachingTapSurvivesJumpReleaseButNotReleasedMovement(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, true);
		try {
			Vec3 near = player.position();
			Vec3 approach = near.add(0, 0, -.8);
			player.setPos(approach);
			helper.assertFalse(TacticalVault.canVault(player), "too early to lift");
			helper.assertTrue(TacticalVault.approachingEdge(player), "the one-block obstacle is approaching");
			for (int attempt = 0; attempt < 3; attempt++) {
				player.setPos(approach);
				input(player, true, true, true);
				TacticalVault.request(player);
				TacticalVault.tick(player);
				helper.assertFalse(TacticalVault.busy(player), "buffer must not extend the lift distance");
				input(player, attempt != 0, attempt != 1, false);
				TacticalVault.tick(player);
				player.setPos(near);
				input(player, true, true, false);
				TacticalVault.tick(player);
				helper.assertTrue(TacticalVault.busy(player) == (attempt == 2),
						"hold both movement keys, not Space, attempt " + attempt);
			}
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void vaultLiftsForwardSettlesAndStaysSilent(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, true);
		NoiseBus.clear();
		try {
			Vec3 start = player.position();
			input(player, true, true, true);
			TacticalVault.tick(player);
			helper.assertTrue(TacticalVault.busy(player), "vault must start");
			helper.assertFalse(ActionGate.canAct(player), "vault must lock other actions");
			helper.assertFalse(ActionGate.canFire(player), "vault must lock firing");
			helper.assertFalse(ActionGate.canReload(player), "vault must lock reloading");
			helper.assertTrue(player.getY() > start.y + 0.1, "first lift tick must raise the player");
			helper.assertTrue(NoiseBus.history().isEmpty(), "vault takeoff must be silent");

			for (int i = 0; i < TacticalVault.LIFT_TICKS - 1; i++) {
				TacticalVault.tick(player);
			}
			helper.assertTrue(TacticalVault.busy(player), "vault must remain busy at the end of the lift");

			for (int i = 0; i < TacticalVault.SETTLE_TICKS - 1; i++) {
				TacticalVault.tick(player);
				helper.assertTrue(TacticalVault.busy(player), "settle ticks must remain busy");
			}
			TacticalVault.tick(player);
			helper.assertFalse(TacticalVault.busy(player), "vault must release after 10 ticks");
			helper.assertTrue(Math.abs(player.getY() - (start.y + 1.0)) < 1.0E-6,
					"vault must land one block higher");
			helper.assertTrue(Math.abs(player.getZ() - (start.z + 0.75)) < 1.0E-6,
					"vault must move onto the obstacle");
			helper.assertTrue(NoiseBus.history().isEmpty(), "vault landing must be silent");

			Vec3 settled = player.position();
			input(player, true, true, true);
			TacticalVault.tick(player);
			helper.assertFalse(TacticalVault.busy(player), "held jump must not repeat the vault");
			helper.assertTrue(player.position().distanceToSqr(settled) < 1.0E-9,
					"held jump must not move again");
			helper.assertTrue(ActionGate.canAct(player), "actions must unlock after the vault");
			helper.assertTrue(NoiseBus.history().isEmpty(), "held vault must stay silent");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void pressedAndReleasedBeforeTheServerTickStartsOneVault(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, true);
		try {
			Vec3 start = player.position();
			for (boolean jump : new boolean[]{true, false}) {
				player.connection.handlePlayerInput(new ServerboundPlayerInputPacket(
						new Input(true, false, false, false, jump, true, false)));
			}
			helper.assertFalse(player.getLastClientInput().jump(), "last snapshot must contain the release");
			TacticalVault.tick(player);
			helper.assertTrue(TacticalVault.busy(player), "a tap between server ticks must still start the vault");
			for (int tick = 0; tick < TacticalVault.TOTAL_TICKS; tick++) TacticalVault.tick(player);
			helper.assertFalse(TacticalVault.busy(player), "one tap must finish without retriggering");
			helper.assertTrue(Math.abs(player.getY() - start.y - 1) < 1.0E-6, "must settle on the block");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void occupiedTargetIsRefused(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, true);
		Entity blocker = null;
		NoiseBus.clear();
		try {
			blocker = helper.spawn(EntityTypes.ZOMBIE, 2, 3, 3);
			blocker.setPos(player.getX(), player.getY() + 1.0, player.getZ() + 0.75);
			Vec3 start = player.position();
			input(player, true, true, true);
			TacticalVault.tick(player);
			helper.assertFalse(TacticalVault.busy(player), "an occupied target must be refused");
			helper.assertTrue(player.position().distanceToSqr(start) < 1.0E-9,
					"refused vault must not move the player");
			helper.assertTrue(NoiseBus.history().isEmpty(), "refusal must not emit movement noise");
		} finally {
			if (blocker != null) {
				blocker.discard();
			}
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void overheightHeadroomAndInputMismatchAreRefused(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, true);
		NoiseBus.clear();
		try {
			Vec3 start = player.position();

			helper.setBlock(2, 3, 3, Blocks.STONE);
			input(player, true, true, true);
			TacticalVault.tick(player);
			helper.assertFalse(TacticalVault.busy(player), "a two-block wall must be refused");

			helper.setBlock(2, 3, 3, Blocks.AIR);
			input(player, false, false, false);
			TacticalVault.tick(player);
			helper.setBlock(2, 4, 3, Blocks.STONE);
			input(player, true, true, true);
			TacticalVault.tick(player);
			helper.assertFalse(TacticalVault.busy(player), "blocked headroom must be refused");

			helper.setBlock(2, 4, 3, Blocks.AIR);
			input(player, false, false, false);
			TacticalVault.tick(player);
			input(player, true, false, true);
			TacticalVault.tick(player);
			helper.assertFalse(TacticalVault.busy(player), "missing crouch must be refused");

			input(player, false, false, false);
			TacticalVault.tick(player);
			helper.assertTrue(player.position().distanceToSqr(start) < 1.0E-9,
					"refused vaults must not move the player");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void nonCombatDownedAndMountedAreRefused(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, true);
		Entity horse = null;
		NoiseBus.clear();
		try {
			Vec3 start = player.position();

			CombatState.set(player.getUUID(), false);
			input(player, true, true, true);
			TacticalVault.tick(player);
			helper.assertFalse(TacticalVault.busy(player), "non-combat must be refused");

			CombatState.set(player.getUUID(), true);
			input(player, false, false, false);
			TacticalVault.tick(player);
			helper.assertTrue(Downed.enter(player), "downed fixture");
			input(player, true, true, true);
			TacticalVault.tick(player);
			helper.assertFalse(TacticalVault.busy(player), "downed player must be refused");
			Downed.clear(player.getUUID());
			Downed.unrestrict(player);

			input(player, false, false, false);
			TacticalVault.tick(player);
			helper.assertTrue(player.position().distanceToSqr(start) < 1.0E-9,
					"refused vaults before mounting must not displace the player");
			CombatState.set(player.getUUID(), false);
			horse = helper.spawn(EntityTypes.HORSE, 4, 2, 4);
			horse.setPos(player.getX(), player.getY(), player.getZ());
			helper.assertTrue(player.startRiding(horse, true, true), "mount fixture");
			helper.assertTrue(player.isPassenger(), "precondition: mounted");
			// Vanilla moves the rider onto the horse. Measure from the actual seat.
			start = player.position();
			CombatState.set(player.getUUID(), true);
			input(player, true, true, true);
			TacticalVault.tick(player);
			helper.assertFalse(TacticalVault.busy(player), "mounted player must be refused");
			helper.assertTrue(player.position().distanceToSqr(start) < 1.0E-9,
					"refused vaults must not move the player");
		} finally {
			if (player != null) {
				player.stopRiding();
				Downed.clear(player.getUUID());
				Downed.unrestrict(player);
			}
			if (horse != null) {
				horse.discard();
			}
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void blockedDuringExecutionStopsAtSafePosition(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, true);
		NoiseBus.clear();
		try {
			input(player, true, true, true);
			TacticalVault.tick(player);
			helper.assertTrue(TacticalVault.busy(player), "vault must start");
			TacticalVault.tick(player);
			TacticalVault.tick(player);
			helper.assertTrue(TacticalVault.busy(player), "vault must still be lifting");
			Vec3 safe = player.position();
			helper.setBlock(2, 4, 3, Blocks.STONE);
			TacticalVault.tick(player);
			helper.assertFalse(TacticalVault.busy(player), "mid-vault obstruction must stop the action");
			helper.assertTrue(player.position().distanceToSqr(safe) < 1.0E-9,
					"blocked vault must stop at the last safe position");
			helper.assertTrue(NoiseBus.history().isEmpty(), "stopped vault must stay silent");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void ordinaryJumpLandingEmitsOneMoveNoise(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, false);
		NoiseBus.clear();
		try {
			Vec3 start = player.position();
			input(player, false, false, true);
			TacticalVault.tick(player);
			helper.assertTrue(NoiseBus.history().isEmpty(), "takeoff is not a landing");

			player.setOnGround(false);
			player.setPos(start.x, start.y + 0.5, start.z);
			player.setDeltaMovement(0.0, 0.42, 0.0);
			TacticalVault.tick(player);
			helper.assertTrue(NoiseBus.history().isEmpty(), "airborne jump is not a landing");

			player.setOnGround(true);
			player.setPos(start);
			player.setDeltaMovement(Vec3.ZERO);
			TacticalVault.tick(player);
			helper.assertTrue(NoiseBus.history().size() == 1,
					"one ordinary jump landing must emit exactly one noise");
			NoiseSnapshot landing = NoiseBus.last().orElseThrow();
			helper.assertTrue(landing.kind() == NoiseKind.MOVE,
					"ordinary jump landing must emit MOVE, was " + landing.kind());
			helper.assertTrue(landing.event().source().equals(Optional.of(player.getUUID())),
					"landing noise must carry the player as source");

			TacticalVault.tick(player);
			helper.assertTrue(NoiseBus.history().size() == 1,
					"grounded ticks must not repeat the landing noise");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void cliffFenceUsesTheSupportedTopWhenFarLandingIsMissing(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, false);
		try {
			helper.setBlock(2, 2, 3, Blocks.OAK_FENCE);
			helper.setBlock(2, 1, 4, Blocks.AIR);
			helper.setBlock(2, 1, 5, Blocks.AIR);
			var start = player.position();
			player.setPos(start.x, start.y, start.z + .56);
			input(player, true, true, true);
			for (int i = 0; i < TacticalVault.TOTAL_TICKS; i++) TacticalVault.tick(player);
			helper.assertTrue(Math.abs(player.getY() - start.y - 1.5) < .01
					&& player.level().noCollision(player, player.getBoundingBox())
					&& !player.level().noBlockCollision(player, player.getBoundingBox().move(0, -.02, 0)),
					"fence at the cliff edge must leave the player on a supported surface: " + player.position().subtract(start));
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void fenceVaultCrossesThinObstacleToFarSide(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, false);
		NoiseBus.clear();
		try {
			helper.setBlock(2, 2, 3, Blocks.OAK_FENCE);
			Vec3 start = player.position();
			input(player, false, true, true);
			TacticalVault.tick(player);
			helper.assertTrue(TacticalVault.busy(player), "fence vault must start without forward input");
			helper.assertTrue(NoiseBus.history().isEmpty(), "fence takeoff must be silent");
			for (int i = 0; i < TacticalVault.LIFT_TICKS - 1; i++) {
				TacticalVault.tick(player);
				helper.assertTrue(player.level().noCollision(player, player.getBoundingBox()),
						"fence lift must not clip the obstacle");
			}
			helper.assertTrue(TacticalVault.busy(player), "fence vault must stay busy through the lift");
			for (int i = 0; i < TacticalVault.SETTLE_TICKS - 1; i++) {
				TacticalVault.tick(player);
				helper.assertTrue(TacticalVault.busy(player), "fence settle recovery must remain busy");
				helper.assertTrue(player.level().noCollision(player, player.getBoundingBox()),
						"fence settle must not clip the obstacle");
			}
			TacticalVault.tick(player);
			helper.assertFalse(TacticalVault.busy(player), "fence vault must release after recovery");
			helper.assertTrue(Math.abs(player.getY() - start.y) < 1.0E-6,
					"thin fence vault must land at ground level");
			helper.assertTrue(player.getZ() > start.z + 1.0,
					"thin fence vault must land beyond the obstacle");
			helper.assertTrue(player.level().noCollision(player, player.getBoundingBox()),
					"fence landing must not overlap the obstacle");
			helper.assertTrue(NoiseBus.history().isEmpty(), "fence vault must stay silent");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}

	@GameTest(maxTicks = 60)
	public void newDirectionInputStopsOverTopPhaseOnObstacleTop(GameTestHelper helper) {
		ServerPlayer player = arenaPlayer(helper, false);
		NoiseBus.clear();
		try {
			helper.setBlock(2, 2, 3, Blocks.OAK_FENCE);
			Vec3 start = player.position();
			input(player, false, true, true);
			TacticalVault.tick(player);
			TacticalVault.tick(player);
			TacticalVault.tick(player);
			helper.assertTrue(TacticalVault.busy(player), "vault must reach the over-top phase");
			player.setLastClientInput(new Input(false, true, false, false, false, true, false));
			TacticalVault.tick(player);
			helper.assertTrue(TacticalVault.busy(player), "interrupted vault must enter settle recovery");
			helper.assertTrue(Math.abs(player.getY() - (start.y + 1.5)) < 1.0E-6,
					"interrupted vault must stop on top of the fence");
			helper.assertTrue(Math.abs(player.getZ() - (start.z + 0.75)) < 1.0E-6,
					"interrupted vault must hold the top landing point");
			helper.assertTrue(player.level().noCollision(player, player.getBoundingBox()),
					"top landing must not clip the fence");
			helper.assertTrue(!player.level().noCollision(player, player.getBoundingBox().move(0.0, -0.05, 0.0)),
					"top landing must be supported by the fence");
			for (int i = 0; i < TacticalVault.SETTLE_TICKS - 1; i++) {
				TacticalVault.tick(player);
				helper.assertTrue(TacticalVault.busy(player), "interrupted settle recovery must remain busy");
			}
			TacticalVault.tick(player);
			helper.assertFalse(TacticalVault.busy(player), "interrupted vault must release after recovery");
			helper.assertTrue(ActionGate.canAct(player), "actions must unlock after recovery");
			helper.assertTrue(NoiseBus.history().isEmpty(), "interrupted vault must stay silent");
		} finally {
			cleanup(player);
		}
		helper.succeed();
	}
}
