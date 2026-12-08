package dev.g2xmc.world.camp;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Server-side rules for quoting and planning the first camp authorizations.
 * This class does not perform any writes: the future settlement service has to
 * supply current state and commit the fee, authorization and ledger together.
 */
public final class FacilityAuthorization {
	private FacilityAuthorization() {
	}

	/** Facilities needed for the first playable camp loop. */
	public enum Facility {
		EXPEDITION_MEMBER_STATION,
		WEAPON_VAULT,
		AMMO_RECYCLING_STATION
	}

	public enum FeeKind {
		FIRST_FREE,
		STANDARD
	}

	/** Shared by all camps and dimensions belonging to one world. */
	public record WorldEntitlements(UUID worldId, Set<Facility> claimed) {
		public WorldEntitlements {
			Objects.requireNonNull(worldId, "worldId");
			claimed = Set.copyOf(claimed);
		}
	}

	/** Authorization is per camp even though first-free entitlement is not. */
	public record CampAuthorizations(UUID campId, Set<Facility> authorized) {
		public CampAuthorizations {
			Objects.requireNonNull(campId, "campId");
			authorized = Set.copyOf(authorized);
		}
	}

	/** An opaque server-generated quote for one world, camp and facility. */
	public static final class Quote {
		private final UUID worldId;
		private final UUID campId;
		private final Facility facility;
		private final FeeKind kind;
		private final long fee;

		private Quote(UUID worldId, UUID campId, Facility facility, FeeKind kind, long fee) {
			this.worldId = worldId;
			this.campId = campId;
			this.facility = facility;
			this.kind = kind;
			this.fee = fee;
		}

		public FeeKind kind() {
			return kind;
		}

		public long fee() {
			return fee;
		}
	}

	public sealed interface Result permits Plan, Refusal {
	}

	/** A proposed change, not a receipt and not a durable transaction. */
	public record Plan(long fee, WorldEntitlements nextEntitlements, CampAuthorizations nextAuthorizations)
			implements Result {
	}

	public enum Refusal implements Result {
		ALREADY_AUTHORIZED,
		STALE_QUOTE,
		INSUFFICIENT_BALANCE
	}

	/** The standard fee is supplied by authoritative rules, never by the client. */
	public static Quote quote(WorldEntitlements world, CampAuthorizations camp,
			Facility facility, long standardFee) {
		Objects.requireNonNull(facility, "facility");
		if (standardFee < 0) {
			throw new IllegalArgumentException("standardFee must be nonnegative");
		}
		boolean firstFree = !world.claimed().contains(facility);
		return new Quote(world.worldId(), camp.campId(), facility,
				firstFree ? FeeKind.FIRST_FREE : FeeKind.STANDARD, firstFree ? 0L : standardFee);
	}

	/**
	 * Revalidates a quote using the same world ledger for all camps. The caller
	 * must supply the latest authoritative snapshots, fee and balance within
	 * the same settlement boundary it will use to apply the plan.
	 */
	public static Result plan(WorldEntitlements world, CampAuthorizations camp,
			Quote quoted, long currentStandardFee, long balance) {
		if (!world.worldId().equals(quoted.worldId) || !camp.campId().equals(quoted.campId)) {
			return Refusal.STALE_QUOTE;
		}
		if (camp.authorized().contains(quoted.facility)) {
			return Refusal.ALREADY_AUTHORIZED;
		}
		Quote current = quote(world, camp, quoted.facility, currentStandardFee);
		if (current.kind != quoted.kind || current.fee != quoted.fee) {
			// In particular, a free quote never becomes a paid purchase implicitly.
			return Refusal.STALE_QUOTE;
		}
		if (balance < current.fee) {
			return Refusal.INSUFFICIENT_BALANCE;
		}
		Set<Facility> authorized = new HashSet<>(camp.authorized());
		authorized.add(quoted.facility);
		CampAuthorizations nextAuthorizations = new CampAuthorizations(camp.campId(), authorized);
		if (current.kind == FeeKind.STANDARD) {
			return new Plan(current.fee, world, nextAuthorizations);
		}
		Set<Facility> claimed = new HashSet<>(world.claimed());
		claimed.add(quoted.facility);
		return new Plan(current.fee, new WorldEntitlements(world.worldId(), claimed), nextAuthorizations);
	}
}
