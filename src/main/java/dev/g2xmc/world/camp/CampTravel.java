package dev.g2xmc.world.camp;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import dev.g2xmc.combat.ActionGate;
import dev.g2xmc.combat.CombatState;
import dev.g2xmc.registry.G2Blocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class CampTravel {
	public static final int MAX_CANDIDATES = 8;

	private static final int[][] HORIZONTAL = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };
	private static final int[] STAND_Y = { 0, 1, -1 };

	private CampTravel() {
	}

	public record Candidate(UUID campId, int distance, int bearing) {
		public Candidate {
			if (campId == null) {
				throw new IllegalArgumentException("campId");
			}
			distance = Math.max(0, distance);
		}
	}

	public enum Result {
		SUCCESS,
		UNAVAILABLE,
		REFUSED,
		BLOCKED
	}

	public static List<Candidate> candidates(ServerLevel level, UUID sourceCampId, BlockPos origin) {
		if (level == null || sourceCampId == null || origin == null) {
			return List.of();
		}
		MinecraftServer server = level.getServer();
		if (server == null) {
			return List.of();
		}
		List<CampSavedData.Camp> camps = new ArrayList<>();
		for (CampSavedData.Camp camp : CampPurchases.data(server).camps()) {
			if (camp.active() && camp.dimension().equals(level.dimension())
					&& !camp.campId().equals(sourceCampId)) {
				camps.add(camp);
			}
		}
		camps.sort(Comparator.comparingLong((CampSavedData.Camp camp) -> distanceSq(camp, origin))
				.thenComparing((CampSavedData.Camp camp) -> camp.campId().toString()));
		List<Candidate> out = new ArrayList<>(Math.min(camps.size(), MAX_CANDIDATES));
		for (int i = 0; i < camps.size() && out.size() < MAX_CANDIDATES; i++) {
			CampSavedData.Camp camp = camps.get(i);
			long distance = Math.round(Math.sqrt((double) distanceSq(camp, origin)));
			out.add(new Candidate(camp.campId(), (int) Math.min(Integer.MAX_VALUE, distance),
					(int) Math.round(Math.toDegrees(Math.atan2(camp.z() - origin.getZ(), camp.x() - origin.getX())))));
		}
		return List.copyOf(out);
	}

	public static Result travel(ServerPlayer player, UUID sourceCampId, UUID targetCampId) {
		if (player == null || sourceCampId == null || targetCampId == null
				|| sourceCampId.equals(targetCampId)) {
			return Result.REFUSED;
		}
		if (!ActionGate.canAct(player) || CombatState.isActive(player.getUUID())
				|| player.isPassenger()) {
			return Result.REFUSED;
		}
		if (!(player.level() instanceof ServerLevel level)) {
			return Result.REFUSED;
		}
		MinecraftServer server = level.getServer();
		if (server == null) {
			return Result.REFUSED;
		}
		CampSavedData data = CampPurchases.data(server);
		CampSavedData.Camp source = data.camp(sourceCampId).orElse(null);
		if (source == null || !source.active() || !source.dimension().equals(level.dimension())) {
			return Result.REFUSED;
		}
		BlockPos sourceTerminal = new BlockPos(source.x(), source.y(), source.z());
		if (!sourceTerminal.closerToCenterThan(player.position(), CampMenu.MAX_DISTANCE)
				|| !level.getBlockState(sourceTerminal).is(G2Blocks.CAMP_TERMINAL)) {
			return Result.REFUSED;
		}
		CampSavedData.Camp target = data.camp(targetCampId).orElse(null);
		if (target == null || !target.active() || !target.dimension().equals(level.dimension())) {
			return Result.UNAVAILABLE;
		}
		BlockPos terminal = new BlockPos(target.x(), target.y(), target.z());
		if (!level.getWorldBorder().isWithinBounds(terminal)
				|| !level.getBlockState(terminal).is(G2Blocks.CAMP_TERMINAL)) {
			return Result.UNAVAILABLE;
		}
		BlockPos landing = findLanding(level, terminal);
		if (landing == null || !safeStand(level, landing)) {
			return Result.BLOCKED;
		}
		player.teleportTo(landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5);
		player.setDeltaMovement(Vec3.ZERO);
		player.resetFallDistance();
		return Result.SUCCESS;
	}

	private static BlockPos findLanding(ServerLevel level, BlockPos terminal) {
		List<BlockPos> options = new ArrayList<>(HORIZONTAL.length * STAND_Y.length);
		for (int dy : STAND_Y) {
			for (int[] direction : HORIZONTAL) {
				BlockPos pos = terminal.offset(direction[0], dy, direction[1]).immutable();
				if (safeStand(level, pos)) {
					options.add(pos);
				}
			}
		}
		options.sort(Comparator.comparingInt((BlockPos pos) -> Math.abs(pos.getY() - terminal.getY()))
				.thenComparingInt(pos -> Math.abs(pos.getX() - terminal.getX())
						+ Math.abs(pos.getZ() - terminal.getZ()))
				.thenComparingInt(BlockPos::getX)
				.thenComparingInt(BlockPos::getY)
				.thenComparingInt(BlockPos::getZ));
		return options.isEmpty() ? null : options.get(0);
	}

	private static boolean safeStand(ServerLevel level, BlockPos pos) {
		if (!level.getWorldBorder().isWithinBounds(pos)) {
			return false;
		}
		BlockPos floorPos = pos.below();
		BlockState floor = level.getBlockState(floorPos);
		if (hazard(floor) || !floor.getFluidState().isEmpty()
				|| !floor.isFaceSturdy(level, floorPos, net.minecraft.core.Direction.UP)) {
			return false;
		}
		return passable(level, pos) && passable(level, pos.above())
				&& level.noCollision(new net.minecraft.world.phys.AABB(pos.getX() + .19, pos.getY(), pos.getZ() + .19,
						pos.getX() + .81, pos.getY() + 1.82, pos.getZ() + .81));
	}

	private static boolean passable(ServerLevel level, BlockPos pos) {
		BlockState state = level.getBlockState(pos);
		return state.getFluidState().isEmpty()
				&& state.getCollisionShape(level, pos).isEmpty()
				&& !hazard(state);
	}

	private static boolean hazard(BlockState state) {
		return state.is(Blocks.FIRE)
				|| state.is(Blocks.SOUL_FIRE)
				|| state.is(Blocks.LAVA)
				|| state.is(Blocks.MAGMA_BLOCK)
				|| state.is(Blocks.CACTUS)
				|| state.is(Blocks.POWDER_SNOW)
				|| state.is(Blocks.SWEET_BERRY_BUSH)
				|| state.is(Blocks.WITHER_ROSE)
				|| state.is(Blocks.CAMPFIRE)
				|| state.is(Blocks.SOUL_CAMPFIRE);
	}

	private static long distanceSq(CampSavedData.Camp camp, BlockPos origin) {
		long dx = (long) camp.x() - origin.getX();
		long dy = (long) camp.y() - origin.getY();
		long dz = (long) camp.z() - origin.getZ();
		return dx * dx + dy * dy + dz * dz;
	}
}
