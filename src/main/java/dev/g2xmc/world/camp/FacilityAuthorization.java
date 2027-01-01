package dev.g2xmc.world.camp;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Server-side rules for quoting and planning the first camp authorizations.
 *
 * <p>Pure logic on purpose: no Minecraft types, no I/O, no writes. Everything it
 * needs is handed in, and it returns either a {@link Plan} — a proposal, never a
 * receipt — or a {@link Refusal}. Committing a plan is
 * {@link FacilitySettlement}'s job, because that is where the two independently
 * persisted halves (player balance, world ledger) have to be made restart-safe.
 *
 * <p>The rules come from the camp design (PR #19, {@code GAMEPLAY-DESIGN-v0.2.md}
 * §2, not yet merged into main) and are restated here so this file is readable on
 * its own:
 * <ul>
 *   <li>the first purchase of each facility type is free <b>once per world</b>,
 *       not per player, camp or dimension;</li>
 *   <li>authorization is held per camp, and the binding right is public — any
 *       player may buy it, and it is not charged again for another user;</li>
 *   <li>only a free first purchase considers the gift; a paid purchase never
 *       grants one.</li>
 * </ul>
 *
 * <p>A free quote never silently becomes a paid purchase: if the world entitlement
 * was consumed (or the price changed) between quoting and planning, the answer is
 * {@link Refusal#STALE_QUOTE} and the player has to be re-quoted.
 */
public final class FacilityAuthorization {
	private FacilityAuthorization() {
	}

	/** Append only. Ordinals also identify rows in the terminal purchase protocol. */
	public enum Facility {
		EXPEDITION_MEMBER_STATION,
		WEAPON_VAULT,
		AMMO_RECYCLING_STATION,
		MARKET, WAREHOUSE, RESPEC, WEAPON, ARMOR, BOARD, BEACON
	}

	public enum FeeKind {
		FIRST_FREE,
		STANDARD
	}

	/** Shared by all camps and dimensions belonging to one world. */
	public record WorldEntitlements(UUID worldId, Set<Facility> claimed) {
		public WorldEntitlements {
			Objects.requireNonNull(worldId, "worldId");
			Objects.requireNonNull(claimed, "claimed");
			claimed = Set.copyOf(claimed);
		}
	}

	/** Authorization is per camp even though first-free entitlement is not. */
	public record CampAuthorizations(UUID campId, Set<Facility> authorized) {
		public CampAuthorizations {
			Objects.requireNonNull(campId, "campId");
			Objects.requireNonNull(authorized, "authorized");
			authorized = Set.copyOf(authorized);
		}
	}

	/**
	 * An opaque server-generated quote for one world, camp and facility.
	 *
	 * <p>Carries the payer as well as the price. The review of the first version of
	 * this class pointed out that a balance with no account behind it makes the
	 * purchase unauditable: the money leaves one player and the right lands on a
	 * camp, so "who paid" has to be part of the record even though no refund or
	 * transfer rule exists yet.
	 */
	public static final class Quote {
		private final UUID worldId;
		private final UUID campId;
		private final UUID payer;
		private final Facility facility;
		private final FeeKind kind;
		private final long fee;

		private Quote(UUID worldId, UUID campId, UUID payer, Facility facility, FeeKind kind, long fee) {
			this.worldId = worldId;
			this.campId = campId;
			this.payer = payer;
			this.facility = facility;
			this.kind = kind;
			this.fee = fee;
		}

		public UUID worldId() {
			return worldId;
		}

		public UUID campId() {
			return campId;
		}

		/** The player whose balance this quote was priced against. */
		public UUID payer() {
			return payer;
		}

		public Facility facility() {
			return facility;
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
		INSUFFICIENT_BALANCE,
		/** The caller's standard fee is negative, which no price table should produce. */
		INVALID_STANDARD_FEE
	}

	/**
	 * Prices one facility for one camp and one payer.
	 *
	 * <p>The payer is passed in and recorded rather than looked up later: the quote
	 * may sit in front of the player for a while, and the balance has to be debited
	 * from the player the price was quoted for, not whoever confirms it.
	 */
	public static Quote quote(WorldEntitlements world, CampAuthorizations camp,
			UUID payer, Facility facility, long standardFee) {
		Objects.requireNonNull(world, "world");
		Objects.requireNonNull(camp, "camp");
		Objects.requireNonNull(payer, "payer");
		Objects.requireNonNull(facility, "facility");
		if (standardFee < 0) {
			throw new IllegalArgumentException("standardFee must be nonnegative");
		}
		boolean firstFree = !world.claimed().contains(facility);
		return new Quote(world.worldId(), camp.campId(), payer, facility,
				firstFree ? FeeKind.FIRST_FREE : FeeKind.STANDARD, firstFree ? 0L : standardFee);
	}

	/**
	 * Revalidates a quote using the same world ledger for all camps.
	 *
	 * <p>Package-private on purpose (PR #32 review): {@link FacilitySettlement#settle}
	 * is the only entry allowed to act on a plan, and it is the one that reads the
	 * ledger and the payer's balance together. Leaving this public let a caller pair a
	 * quote with a different account's balance and skip the check that makes those two
	 * agree — the very hole the payer field exists to close. Tests share this package,
	 * so they still reach it.
	 *
	 * <p>A negative {@code currentStandardFee} is a caller bug, so it is refused rather
	 * than thrown: every other way this method can decline looks the same to the
	 * settlement code, and an exception here would be the one path that needs a
	 * different handler.
	 */
	static Result plan(WorldEntitlements world, CampAuthorizations camp,
			Quote quoted, long currentStandardFee, long balance) {
		Objects.requireNonNull(world, "world");
		Objects.requireNonNull(camp, "camp");
		Objects.requireNonNull(quoted, "quoted");
		if (currentStandardFee < 0) {
			return Refusal.INVALID_STANDARD_FEE;
		}
		if (!world.worldId().equals(quoted.worldId) || !camp.campId().equals(quoted.campId)) {
			return Refusal.STALE_QUOTE;
		}
		if (camp.authorized().contains(quoted.facility)) {
			return Refusal.ALREADY_AUTHORIZED;
		}
		Quote current = quote(world, camp, quoted.payer(), quoted.facility(), currentStandardFee);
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
