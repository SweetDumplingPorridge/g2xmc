package dev.g2xmc.world.camp;

import static dev.g2xmc.world.camp.FacilityAuthorization.Facility.AMMO_RECYCLING_STATION;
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

class FacilityAuthorizationTest {
	private static final long STANDARD_FEE = 20;

	private final WorldEntitlements world = new WorldEntitlements(new UUID(0, 1), Set.of());
	private final CampAuthorizations north = new CampAuthorizations(new UUID(0, 2), Set.of());
	private final CampAuthorizations south = new CampAuthorizations(new UUID(0, 3), Set.of());

	@Test
	void twoCampsShareOneEntitlementAndCannotSilentlyTurnAFreeQuoteIntoAPaidPurchase() {
		Quote northQuote = FacilityAuthorization.quote(world, north, WEAPON_VAULT, STANDARD_FEE);
		Quote southQuote = FacilityAuthorization.quote(world, south, WEAPON_VAULT, STANDARD_FEE);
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
		Quote reissued = FacilityAuthorization.quote(updated, south, WEAPON_VAULT, STANDARD_FEE);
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
		Quote reserve = FacilityAuthorization.quote(world, existing, AMMO_RECYCLING_STATION, STANDARD_FEE);
		Quote vault = FacilityAuthorization.quote(world, north, WEAPON_VAULT, STANDARD_FEE);
		Plan first = assertInstanceOf(Plan.class, FacilityAuthorization.plan(world, north, vault, STANDARD_FEE, 0));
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
		Quote quote = FacilityAuthorization.quote(world, north, WEAPON_VAULT, STANDARD_FEE);
		assertEquals(Refusal.STALE_QUOTE,
				FacilityAuthorization.plan(world, south, quote, STANDARD_FEE, 0));
		assertEquals(Refusal.STALE_QUOTE,
				FacilityAuthorization.plan(alternateWorld, north, quote, STANDARD_FEE, 0));
		Quote independent = FacilityAuthorization.quote(alternateWorld, north, WEAPON_VAULT, STANDARD_FEE);
		assertEquals(FeeKind.FIRST_FREE, independent.kind());
		assertEquals(new UUID(0, 4), assertInstanceOf(Plan.class,
				FacilityAuthorization.plan(alternateWorld, north, independent, STANDARD_FEE, 0))
				.nextEntitlements().worldId());
	}

	@Test
	void zeroStandardFeeStillDoesNotAcceptAnExpiredFirstFreeQuote() {
		Quote firstFree = FacilityAuthorization.quote(world, south, WEAPON_VAULT, 0);
		WorldEntitlements updated = new WorldEntitlements(world.worldId(), Set.of(WEAPON_VAULT));
		Quote standard = FacilityAuthorization.quote(updated, south, WEAPON_VAULT, 0);
		assertEquals(0L, firstFree.fee());
		assertEquals(0L, standard.fee());
		assertEquals(FeeKind.STANDARD, standard.kind());
		assertEquals(Refusal.STALE_QUOTE, FacilityAuthorization.plan(updated, south, firstFree, 0, 0));
		assertEquals(updated, assertInstanceOf(Plan.class,
				FacilityAuthorization.plan(updated, south, standard, 0, 0)).nextEntitlements());
	}

	@Test
	void alreadyAuthorizedCampRefusesWithoutConsumingAnEntitlement() {
		Quote quote = FacilityAuthorization.quote(world, north, WEAPON_VAULT, STANDARD_FEE);
		CampAuthorizations authorized = new CampAuthorizations(north.campId(), Set.of(WEAPON_VAULT));
		assertEquals(Refusal.ALREADY_AUTHORIZED,
				FacilityAuthorization.plan(world, authorized, quote, STANDARD_FEE, 100));
		assertTrue(world.claimed().isEmpty());
	}

	@Test
	void changedCurrentStandardFeeRequiresARequoteAndNegativeFeesAreRejected() {
		WorldEntitlements updated = new WorldEntitlements(world.worldId(), Set.of(WEAPON_VAULT));
		Quote quote = FacilityAuthorization.quote(updated, south, WEAPON_VAULT, STANDARD_FEE);
		assertEquals(Refusal.STALE_QUOTE,
				FacilityAuthorization.plan(updated, south, quote, STANDARD_FEE - 1, 100));
		assertThrows(IllegalArgumentException.class,
				() -> FacilityAuthorization.quote(world, south, WEAPON_VAULT, -1));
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
}
