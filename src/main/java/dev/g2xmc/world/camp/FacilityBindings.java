package dev.g2xmc.world.camp;

import java.util.UUID;

import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.CampSavedData.Camp;
import dev.g2xmc.world.camp.CampSavedData.StationBinding;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * Server-side workstation binding operations.
 *
 * <p>Each camp owns one binding per facility channel, and each workstation position
 * can belong to only one channel. Bindings are persisted in {@link CampSavedData},
 * survive chunk unloads and are validated against active, authorized camps whose
 * terminal is still present within {@link #BIND_RADIUS} blocks.
 */
public final class FacilityBindings {
	/** Radius used when a workstation looks for a camp terminal to bind to. */
	public static final int BIND_RADIUS = 16;
	private static final long BIND_RADIUS_SQ = (long) BIND_RADIUS * BIND_RADIUS;

	private FacilityBindings() {
	}

	/**
	 * Verifies an existing binding on this workstation, or binds it to the nearest
	 * eligible active camp terminal in the same dimension.
	 */
	public static boolean bind(ServerLevel level, BlockPos pos, Facility facility) {
		if (level == null || pos == null || facility == null) {
			return false;
		}
		MinecraftServer server = level.getServer();
		if (server == null) {
			return false;
		}
		CampSavedData data = CampPurchases.data(server);
		StationBinding existing = data.bindingAt(level.dimension(),
				pos.getX(), pos.getY(), pos.getZ()).orElse(null);
		if (existing != null) {
			return existing.facility() == facility && isValid(level, data, existing);
		}

		Camp best = null;
		UUID bestId = null;
		long bestDistance = Long.MAX_VALUE;
		for (Camp camp : data.camps()) {
			if (!camp.active() || !camp.dimension().equals(level.dimension())) {
				continue;
			}
			if (!data.authorized(camp.campId()).contains(facility)) {
				continue;
			}
			if (data.binding(camp.campId(), facility).isPresent()) {
				continue;
			}
			long distance = distanceSquared(pos.getX(), pos.getY(), pos.getZ(),
					camp.x(), camp.y(), camp.z());
			if (distance > BIND_RADIUS_SQ) {
				continue;
			}
			BlockPos terminal = new BlockPos(camp.x(), camp.y(), camp.z());
			if (!level.getBlockState(terminal).is(G2Blocks.CAMP_TERMINAL)) {
				continue;
			}
			if (best == null || distance < bestDistance
					|| (distance == bestDistance && camp.campId().compareTo(bestId) < 0)) {
				best = camp;
				bestId = camp.campId();
				bestDistance = distance;
			}
		}
		return best != null && data.bindStation(best.campId(), facility,
				level.dimension(), pos.getX(), pos.getY(), pos.getZ());
	}

	/** Whether this position already holds a valid binding for this facility channel. */
	public static boolean valid(ServerLevel level, BlockPos pos, Facility facility) {
		if (level == null || pos == null || facility == null) {
			return false;
		}
		MinecraftServer server = level.getServer();
		if (server == null) {
			return false;
		}
		CampSavedData data = CampPurchases.data(server);
		StationBinding binding = data.bindingAt(level.dimension(),
				pos.getX(), pos.getY(), pos.getZ()).orElse(null);
		return binding != null && binding.facility() == facility && isValid(level, data, binding);
	}

	/** Releases the binding at this workstation position, freeing its channel/position. */
	public static void unbind(ServerLevel level, BlockPos pos) {
		if (level == null || pos == null) {
			return;
		}
		MinecraftServer server = level.getServer();
		if (server == null) {
			return;
		}
		CampPurchases.data(server).unbindStationAt(level.dimension(),
				pos.getX(), pos.getY(), pos.getZ());
	}

	/**
	 * Activates or revives the camp at this terminal position and returns its id.
	 * Calling it repeatedly for the same terminal returns the same camp id.
	 */
	public static UUID activate(ServerLevel level, BlockPos pos) {
		if (level == null || pos == null) {
			return null;
		}
		MinecraftServer server = level.getServer();
		if (server == null) {
			return null;
		}
		CampSavedData data = CampPurchases.data(server);
		Camp camp = data.registerCamp(level.dimension(), pos.getX(), pos.getY(), pos.getZ());
		if (camp.active() && pos.equals(StarterCamp.placedTerminal(level))) {
			// The starter's installed stations are already paid for. Claim their
			// global first-use price here without dropping duplicate workbenches.
			for (Facility facility : Facility.values()) {
				if (facility == Facility.WEAPON_VAULT || facility == Facility.AMMO_RECYCLING_STATION
						|| facility == Facility.EXPEDITION_MEMBER_STATION) continue;
				data.claim(facility);
				data.authorize(camp.campId(), facility);
			}
			// An expedition may have taken the world's first free claim elsewhere. The starter
			// site still gets its own set. Its permanent camp authorization is the receipt.
			for (Facility facility : data.claimed()) {
				if (data.authorized(camp.campId()).contains(facility)) continue;
				if (FacilityGift.isGiftDue(server, camp, facility)) {
					UUID gift = UUID.nameUUIDFromBytes((camp.campId() + "/starter/" + facility.name())
							.getBytes(java.nio.charset.StandardCharsets.UTF_8));
					FacilityGift.dropBeside(server, camp, FacilityGift.workstationFor(facility), gift);
				}
				data.authorize(camp.campId(), facility);
			}
		}
		return camp.active() ? camp.campId() : null;
	}

	/** Returns the registered camp id at this terminal position, or null. */
	public static UUID campAt(ServerLevel level, BlockPos pos) {
		if (level == null || pos == null) {
			return null;
		}
		MinecraftServer server = level.getServer();
		if (server == null) {
			return null;
		}
		CampSavedData data = CampPurchases.data(server);
		for (Camp camp : data.camps()) {
			if (camp.dimension().equals(level.dimension())
					&& camp.x() == pos.getX() && camp.y() == pos.getY()
					&& camp.z() == pos.getZ()) {
				return camp.campId();
			}
		}
		return null;
	}

	/**
	 * Returns the nearest camp terminal in this dimension whose active state matches
	 * {@code active}, or null if none exists. Ties break by camp id.
	 */
	public static BlockPos nearest(ServerLevel level, BlockPos pos, boolean active) {
		if (level == null || pos == null) {
			return null;
		}
		MinecraftServer server = level.getServer();
		if (server == null) {
			return null;
		}
		CampSavedData data = CampPurchases.data(server);
		Camp best = null;
		UUID bestId = null;
		long bestDistance = Long.MAX_VALUE;
		for (Camp camp : data.camps()) {
			if (!camp.dimension().equals(level.dimension()) || camp.active() != active) {
				continue;
			}
			long distance = distanceSquared(pos.getX(), pos.getY(), pos.getZ(),
					camp.x(), camp.y(), camp.z());
			if (best == null || distance < bestDistance
					|| (distance == bestDistance && camp.campId().compareTo(bestId) < 0)) {
				best = camp;
				bestId = camp.campId();
				bestDistance = distance;
			}
		}
		return best == null ? null : new BlockPos(best.x(), best.y(), best.z());
	}

	private static boolean isValid(ServerLevel level, CampSavedData data,
			StationBinding binding) {
		Camp camp = data.camp(binding.campId()).orElse(null);
		if (camp == null || !camp.active()) {
			return false;
		}
		if (!camp.dimension().equals(level.dimension())
				|| !binding.dimension().equals(level.dimension())) {
			return false;
		}
		if (!data.authorized(camp.campId()).contains(binding.facility())) {
			return false;
		}
		if (distanceSquared(binding.x(), binding.y(), binding.z(),
				camp.x(), camp.y(), camp.z()) > BIND_RADIUS_SQ) {
			return false;
		}
		BlockPos terminal = new BlockPos(camp.x(), camp.y(), camp.z());
		return level.getBlockState(terminal).is(G2Blocks.CAMP_TERMINAL);
	}

	private static long distanceSquared(int x1, int y1, int z1, int x2, int y2, int z2) {
		long dx = (long) x1 - x2;
		long dy = (long) y1 - y2;
		long dz = (long) z1 - z2;
		return dx * dx + dy * dy + dz * dz;
	}

	/** Standalone benches still work in the field. Inside an active camp the closest terminal licenses them. */
	public static boolean permits(ServerLevel level, BlockPos pos, Facility facility) {
		CampSavedData data = CampPurchases.data(level.getServer());
		Camp closest = null;
		long best = BIND_RADIUS_SQ;
		for (Camp camp : data.camps()) {
			if (!camp.active() || !camp.dimension().equals(level.dimension())) continue;
			long distance = distanceSquared(pos.getX(), pos.getY(), pos.getZ(), camp.x(), camp.y(), camp.z());
			if (distance > best || distance == best && closest != null
					&& camp.campId().compareTo(closest.campId()) >= 0) continue;
			BlockPos terminal = new BlockPos(camp.x(), camp.y(), camp.z());
			if (level.hasChunkAt(terminal) && !level.getBlockState(terminal).is(G2Blocks.CAMP_TERMINAL)) continue;
			closest = camp;
			best = distance;
		}
		return closest == null || data.authorized(closest.campId()).contains(facility);
	}
}
