package dev.g2xmc.world.camp;

import static dev.g2xmc.world.camp.FacilityAuthorization.Facility.AMMO_RECYCLING_STATION;
import static dev.g2xmc.world.camp.FacilityAuthorization.Facility.EXPEDITION_MEMBER_STATION;
import static dev.g2xmc.world.camp.FacilityAuthorization.Facility.WEAPON_VAULT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.g2xmc.world.camp.FacilityAuthorization.CampAuthorizations;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityAuthorization.FeeKind;
import dev.g2xmc.world.camp.FacilityAuthorization.Plan;
import dev.g2xmc.world.camp.FacilityAuthorization.Quote;
import dev.g2xmc.world.camp.FacilityAuthorization.Refusal;
import dev.g2xmc.world.camp.FacilityAuthorization.WorldEntitlements;

/**
 * The camp facility rules, from the design in PR #19 (unmerged) section 2.
 *
 * <p>Covers the original seven cases and the four gaps the first review of that
 * design left open: null arguments, a negative standard fee as a refusal instead of
 * an exception, a camp buying twice in sequence, and the payer being recorded.
 */
class FacilityAuthorizationTest {
	private static final long STANDARD_FEE = 20;
	private static final UUID ALICE = new UUID(0, 10);
	private static final UUID BOB = new UUID(0, 11);

	private final WorldEntitlements world = new WorldEntitlements(new UUID(0, 1), Set.of());
	private final CampAuthorizations north = new CampAuthorizations(new UUID(0, 2), Set.of());
	private final CampAuthorizations south = new CampAuthorizations(new UUID(0, 3), Set.of());

	@Test
	void twoCampsShareOneEntitlementAndCannotSilentlyTurnAFreeQuoteIntoAPaidPurchase() {
		Quote northQuote = FacilityAuthorization.quote(world, north, ALICE, WEAPON_VAULT, STANDARD_FEE);
		Quote southQuote = FacilityAuthorization.quote(world, south, BOB, WEAPON_VAULT, STANDARD_FEE);
		assertEquals(FeeKind.FIRST_FREE, northQuote.kind());
		assertEquals(FeeKind.FIRST_FREE, southQuote.kind());
		Plan first = assertInstanceOf(Plan.class,
				FacilityAuthorization.plan(world, north, northQuote, STANDARD_FEE, 0));
		assertEquals(0L, first.fee());
		WorldEntitlements updated = first.nextEntitlements();
		assertEquals(Set.of(WEAPON_VAULT), updated.claimed());
		assertEquals(new CampAuthorizations(north.campId(), Set.of(WEAPON_VAULT)), first.nextAuthorizations());
		assertTrue(north.authorized().isEmpty());

		assertEquals(Refusal.STALE_QUOTE,
				FacilityAuthorization.plan(updated, south, southQuote, STANDARD_FEE, 100));
		Quote reissued = FacilityAuthorization.quote(updated, south, BOB, WEAPON_VAULT, STANDARD_FEE);
		assertEquals(FeeKind.STANDARD, reissued.kind());
		assertEquals(STANDARD_FEE, reissued.fee());
		assertEquals(Refusal.INSUFFICIENT_BALANCE,
				FacilityAuthorization.plan(updated, south, reissued, STANDARD_FEE, STANDARD_FEE - 1));
		Plan second = assertInstanceOf(Plan.class,
				FacilityAuthorization.plan(updated, south, reissued, STANDARD_FEE, STANDARD_FEE));
		assertEquals(STANDARD_FEE, second.fee());
		assertEquals(updated, second.nextEntitlements());
		assertEquals(new CampAuthorizations(south.campId(), Set.of(WEAPON_VAULT)), second.nextAuthorizations());
		assertThrows(UnsupportedOperationException.class,
				() -> second.nextAuthorizations().authorized().add(AMMO_RECYCLING_STATION));
		assertTrue(world.claimed().isEmpty());
		assertTrue(south.authorized().isEmpty());
	}

	@Test
	void distinctFacilityDoesNotLoseItsFreeQuoteWhenAnotherTypeIsClaimed() {
		CampAuthorizations existing = new CampAuthorizations(south.campId(), Set.of(WEAPON_VAULT));
		Quote reserve = FacilityAuthorization.quote(world, existing, ALICE, AMMO_RECYCLING_STATION, STANDARD_FEE);
		Quote vault = FacilityAuthorization.quote(world, north, ALICE, WEAPON_VAULT, STANDARD_FEE);
		Plan first = assertInstanceOf(Plan.class,
				FacilityAuthorization.plan(world, north, vault, STANDARD_FEE, 0));
		Plan second = assertInstanceOf(Plan.class,
				FacilityAuthorization.plan(first.nextEntitlements(), existing, reserve, STANDARD_FEE, 0));
		assertEquals(0L, second.fee());
		assertEquals(Set.of(WEAPON_VAULT, AMMO_RECYCLING_STATION), second.nextEntitlements().claimed());
		assertEquals(new CampAuthorizations(south.campId(), Set.of(WEAPON_VAULT, AMMO_RECYCLING_STATION)),
				second.nextAuthorizations());
		assertEquals(Set.of(WEAPON_VAULT), existing.authorized());
	}

	@Test
	void quoteCannotBeReplayedAtAnotherCampOrWorld() {
		WorldEntitlements alternateWorld = new WorldEntitlements(new UUID(0, 4), Set.of());
		Quote quote = FacilityAuthorization.quote(world, north, ALICE, WEAPON_VAULT, STANDARD_FEE);
		assertEquals(Refusal.STALE_QUOTE,
				FacilityAuthorization.plan(world, south, quote, STANDARD_FEE, 0));
		assertEquals(Refusal.STALE_QUOTE,
				FacilityAuthorization.plan(alternateWorld, north, quote, STANDARD_FEE, 0));
		Quote independent = FacilityAuthorization.quote(alternateWorld, north, ALICE, WEAPON_VAULT, STANDARD_FEE);
		assertEquals(FeeKind.FIRST_FREE, independent.kind());
		assertEquals(new UUID(0, 4), assertInstanceOf(Plan.class,
				FacilityAuthorization.plan(alternateWorld, north, independent, STANDARD_FEE, 0))
				.nextEntitlements().worldId());
	}

	@Test
	void zeroStandardFeeStillDoesNotAcceptAnExpiredFirstFreeQuote() {
		Quote firstFree = FacilityAuthorization.quote(world, south, ALICE, WEAPON_VAULT, 0);
		WorldEntitlements updated = new WorldEntitlements(world.worldId(), Set.of(WEAPON_VAULT));
		Quote standard = FacilityAuthorization.quote(updated, south, ALICE, WEAPON_VAULT, 0);
		assertEquals(0L, firstFree.fee());
		assertEquals(0L, standard.fee());
		assertEquals(FeeKind.FIRST_FREE, firstFree.kind());
		assertEquals(FeeKind.STANDARD, standard.kind());
		assertEquals(Refusal.STALE_QUOTE, FacilityAuthorization.plan(updated, south, firstFree, 0, 0));
		assertEquals(updated, assertInstanceOf(Plan.class,
				FacilityAuthorization.plan(updated, south, standard, 0, 0)).nextEntitlements(),
				"a zero-priced standard purchase must not add anything to the world ledger");
	}

	@Test
	void alreadyAuthorizedCampRefusesWithoutConsumingAnEntitlement() {
		Quote quote = FacilityAuthorization.quote(world, north, ALICE, WEAPON_VAULT, STANDARD_FEE);
		CampAuthorizations authorized = new CampAuthorizations(north.campId(), Set.of(WEAPON_VAULT));
		assertEquals(Refusal.ALREADY_AUTHORIZED,
				FacilityAuthorization.plan(world, authorized, quote, STANDARD_FEE, 100));
		assertTrue(world.claimed().isEmpty());
	}

	@Test
	void changedCurrentStandardFeeRequiresARequoteAndNegativeFeesAreRejected() {
		WorldEntitlements updated = new WorldEntitlements(world.worldId(), Set.of(WEAPON_VAULT));
		Quote quote = FacilityAuthorization.quote(updated, south, ALICE, WEAPON_VAULT, STANDARD_FEE);
		assertEquals(Refusal.STALE_QUOTE,
				FacilityAuthorization.plan(updated, south, quote, STANDARD_FEE - 1, 100));
		assertThrows(IllegalArgumentException.class,
				() -> FacilityAuthorization.quote(world, south, ALICE, WEAPON_VAULT, -1));
	}

	@Test
	void bothSnapshotsDefensivelyCopyAndExposeOnlyImmutableSets() {
		Set<Facility> input = new HashSet<>(Set.of(WEAPON_VAULT));
		WorldEntitlements ledger = new WorldEntitlements(world.worldId(), input);
		CampAuthorizations camp = new CampAuthorizations(north.campId(), input);
		input.clear();

		assertEquals(Set.of(WEAPON_VAULT), ledger.claimed());
		assertEquals(Set.of(WEAPON_VAULT), camp.authorized());
		assertThrows(UnsupportedOperationException.class, () -> ledger.claimed().clear());
		assertThrows(UnsupportedOperationException.class, () -> camp.authorized().add(AMMO_RECYCLING_STATION));
	}

	// --- gaps the first review of this kernel listed -------------------------

	@Test
	void nullArgumentsAreRejectedInsteadOfSilentlyAccepted() {
		Quote quote = FacilityAuthorization.quote(world, north, ALICE, WEAPON_VAULT, STANDARD_FEE);
		assertThrows(NullPointerException.class,
				() -> FacilityAuthorization.quote(null, north, ALICE, WEAPON_VAULT, STANDARD_FEE));
		assertThrows(NullPointerException.class,
				() -> FacilityAuthorization.quote(world, null, ALICE, WEAPON_VAULT, STANDARD_FEE));
		assertThrows(NullPointerException.class,
				() -> FacilityAuthorization.quote(world, north, null, WEAPON_VAULT, STANDARD_FEE));
		assertThrows(NullPointerException.class,
				() -> FacilityAuthorization.quote(world, north, ALICE, null, STANDARD_FEE));
		assertThrows(NullPointerException.class,
				() -> FacilityAuthorization.plan(null, north, quote, STANDARD_FEE, 0));
		assertThrows(NullPointerException.class,
				() -> FacilityAuthorization.plan(world, null, quote, STANDARD_FEE, 0));
		assertThrows(NullPointerException.class,
				() -> FacilityAuthorization.plan(world, north, null, STANDARD_FEE, 0));
	}

	@Test
	void negativeStandardFeeOnPlanIsARefusalNotAnException() {
		Quote quote = FacilityAuthorization.quote(world, north, ALICE, WEAPON_VAULT, STANDARD_FEE);
		assertEquals(Refusal.INVALID_STANDARD_FEE,
				FacilityAuthorization.plan(world, north, quote, -1, 100),
				"every other decline is a Refusal; an exception here would be the one path "
						+ "the settlement code has to handle differently");
	}

	@Test
	void aCampBuyingTwiceInSequenceIsRefusedTheSecondTime() {
		Quote first = FacilityAuthorization.quote(world, north, ALICE, WEAPON_VAULT, STANDARD_FEE);
		Plan afterFirst = assertInstanceOf(Plan.class,
				FacilityAuthorization.plan(world, north, first, STANDARD_FEE, 0));

		WorldEntitlements updatedWorld = afterFirst.nextEntitlements();
		CampAuthorizations updatedCamp = afterFirst.nextAuthorizations();
		Quote second = FacilityAuthorization.quote(updatedWorld, updatedCamp, ALICE, WEAPON_VAULT, STANDARD_FEE);
		assertEquals(Refusal.ALREADY_AUTHORIZED,
				FacilityAuthorization.plan(updatedWorld, updatedCamp, second, STANDARD_FEE, 100),
				"the camp already holds this facility; a second purchase must not consume money "
						+ "or a world entitlement");
	}

	@Test
	void theQuoteRemembersWhoItWasPricedFor() {
		Quote quote = FacilityAuthorization.quote(world, north, ALICE, WEAPON_VAULT, STANDARD_FEE);
		assertEquals(ALICE, quote.payer(),
				"the balance belongs to a player, so the quote has to carry which player");

		Quote other = FacilityAuthorization.quote(world, north, BOB, WEAPON_VAULT, STANDARD_FEE);
		assertEquals(BOB, other.payer());
		assertEquals(quote.fee(), other.fee(),
				"the price does not depend on the payer; only the account being debited does");
	}

	@Test
	void memberStationIsSoldFirstFreeAndBecomesPaidAfterTheWorldClaim() {
		Quote first = FacilityAuthorization.quote(world, north, ALICE, EXPEDITION_MEMBER_STATION,
				STANDARD_FEE);
		assertEquals(FeeKind.FIRST_FREE, first.kind());
		Plan plan = assertInstanceOf(Plan.class,
				FacilityAuthorization.plan(world, north, first, STANDARD_FEE, 0));
		assertEquals(0L, plan.fee());
		assertEquals(Set.of(EXPEDITION_MEMBER_STATION), plan.nextEntitlements().claimed());
		assertEquals(Set.of(EXPEDITION_MEMBER_STATION), plan.nextAuthorizations().authorized());
		Quote paid = FacilityAuthorization.quote(plan.nextEntitlements(), south, BOB,
				EXPEDITION_MEMBER_STATION, STANDARD_FEE);
		assertEquals(FeeKind.STANDARD, paid.kind());
		assertEquals(STANDARD_FEE, paid.fee());
	}

	@Test
	void channelsCoverTheWholeCampAndUseOneAmmoWorkshop() {
		assertEquals(Set.of("EXPEDITION_MEMBER_STATION", "WEAPON_VAULT", "AMMO_RECYCLING_STATION",
				"MARKET", "WAREHOUSE", "RESPEC", "WEAPON", "ARMOR", "BOARD", "BEACON"),
				java.util.Arrays.stream(Facility.values()).map(Enum::name).collect(java.util.stream.Collectors.toSet()));
	}
}
