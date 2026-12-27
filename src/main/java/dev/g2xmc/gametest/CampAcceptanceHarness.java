package dev.g2xmc.gametest;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import dev.g2xmc.attachment.Attachment;
import dev.g2xmc.attachment.AttachmentCompatibility;
import dev.g2xmc.attachment.AttachmentInstall;
import dev.g2xmc.attachment.AttachmentItems;
import dev.g2xmc.attachment.AttachmentMarket;
import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.combat.ArmoryService;
import dev.g2xmc.combat.GunState;
import dev.g2xmc.combat.WeaponReserve;
import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.player.Profiles;
import dev.g2xmc.world.camp.CampPurchases;
import dev.g2xmc.world.camp.CampSavedData;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilitySettlement;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;

/**
 * Two-phase acceptance on a <b>real dedicated server</b>: starts, charges, stops,
 * starts again and lets the real join path finish the purchase.
 *
 * <p>Why this exists (cloud review on `dfe4aac`, item 1): the in-process tests and the
 * separate-JVM probe both pre-seed or replay state. Neither exercises "the server wrote
 * its world and player files, was restarted, and a player joined". This harness does,
 * using the same {@code placeNewPlayer} path a connection takes (which is also what fires
 * Fabric's JOIN event, so {@code recoverFor} runs for real).
 *
 * <h2>How it is driven</h2>
 * The server is started twice through the {@code campAcceptance} run. A phase file in
 * that run directory decides what each start does; when the file is absent the harness
 * does nothing, so normal development servers are untouched.
 *
 * <ul>
 *   <li><b>phase 1</b> - place a payer, give it credits, buy a paid facility, and make the
 *       authorization step fail <em>after</em> the charge. Stop the server normally, which
 *       writes the world (intent: paid, not authorized) and the player (balance reduced,
 *       settlement recorded). Then write phase 2 with the camp id.</li>
 *   <li><b>phase 2</b> - place the same payer again. The JOIN handler runs recovery before
 *       the harness body. Assert the authorization landed, the balance did not move
 *       again, and the receipt is complete.</li>
 * </ul>
 *
 * <p>Results go to stdout as {@code ACCEPTANCE ...} lines and to a result file next to the
 * phase file, so a run can be checked without reading the whole log.
 */
public final class CampAcceptanceHarness {
	private static final String PHASE_FILE = "g2-camp-acceptance.phase";
	private static final String RESULT_FILE = "g2-camp-acceptance.result";

	/** Stable across both runs: the player file is keyed by this id. */
	private static final UUID PAYER = UUID.fromString("00000000-0000-0000-0000-0000000a0001");
	private static final UUID SETTLEMENT = UUID.fromString("00000000-0000-0000-0000-0000000a0002");
	/** Second purchase, used for the "world write lost" order. */
	private static final UUID SETTLEMENT_2 = UUID.fromString("00000000-0000-0000-0000-0000000a0003");
	private static final int CAMP_X = 8;
	private static final int CAMP_Y = 64;
	private static final int CAMP_Z = 8;
	private static final String PART_NAME = "acceptance armory part";
	private static final String PART_MARKER = "g2xmc_armory_acceptance";

	private CampAcceptanceHarness() {
	}

	/** Registers the start hook only when this run directory asks for the acceptance. */
	public static void registerIfRequested() {
		// Two gates: the JVM has to be started for it (the Gradle run sets this, a normal
		// server does not), and the run directory has to contain the phase file. Either
		// alone is not enough to make a production server place players and stop itself
		// (PR #34 review, BLOCK-3).
		if (!Boolean.getBoolean("g2xmc.campAcceptance")) {
			return;
		}
		Path dir = FabricLoader.getInstance().getGameDir();
		if (!Files.exists(dir.resolve(PHASE_FILE))) {
			return;
		}
		ServerLifecycleEvents.SERVER_STARTED.register(CampAcceptanceHarness::run);
	}

	private static void run(MinecraftServer server) {
		Path dir = FabricLoader.getInstance().getGameDir();
		String phase;
		try {
			// The file carries the phase on its first line and the purchase identity on
			// the following ones, so phase 2 does not have to guess which camp it is.
			phase = Files.readString(dir.resolve(PHASE_FILE), StandardCharsets.UTF_8)
					.split("\\R", 2)[0].trim();
		} catch (IOException e) {
			report(dir, "FAIL cannot read phase: " + e);
			server.halt(false);
			return;
		}
		try {
			switch (phase) {
				case "1" -> phaseOne(server, dir);
				case "2" -> phaseTwo(server, dir);
				case "3" -> phaseThree(server, dir);
				case "4" -> phaseFour(server, dir);
				case "5" -> phaseFive(server, dir);
				case "ecology-write", "ecology-read" -> {
					dev.g2xmc.world.NoiseRaidGameTest.restart(server.overworld(), phase.equals("ecology-read"));
					report(dir, "PASS " + phase);
				}
				default -> report(dir, "FAIL unknown phase '" + phase + "'");
			}
		} catch (Throwable t) {
			report(dir, "FAIL " + phase + ": " + t);
			t.printStackTrace();
		} finally {
			server.halt(false);
		}
	}

	/** Charge, then fail before the authorization; stop with that state on disk. */
	private static void phaseOne(MinecraftServer server, Path dir) throws IOException {
		ServerLevel level = server.overworld();
		ServerPlayer player = place(server, level);
		PlayerProfile profile = Profiles.get(player);
		profile.credits = 100;

		CampSavedData data = CampPurchases.data(server);
		// A claimed world entitlement makes this a paid purchase (40), which is the case
		// that has money to lose. A free one would charge nothing and prove nothing.
		data.claim(Facility.WEAPON_VAULT);
		CampSavedData.Camp camp = data.registerCamp(level.dimension(), CAMP_X, CAMP_Y, CAMP_Z);

		try {
			CampPurchases.buy(server, data, player, SETTLEMENT, camp.campId(), Facility.WEAPON_VAULT,
					failingAuthorization());
			report(dir, "FAIL phase1: the purchase unexpectedly succeeded");
			return;
		} catch (RuntimeException expected) {
			// This is the interruption the restart is supposed to survive.
		}

		long balance = dev.g2xmc.player.Economy.get(Profiles.get(player), CampPurchases.CURRENCY);
		boolean paid = data.receipt(SETTLEMENT).map(CampSavedData.Receipt::paid).orElse(false);
		boolean authorized = data.receipt(SETTLEMENT)
				.map(CampSavedData.Receipt::authorized).orElse(false);
		boolean complete = data.receipt(SETTLEMENT).map(CampSavedData.Receipt::complete).orElse(false);
		if (balance != 60 || !paid || authorized || complete) {
			report(dir, "FAIL phase1 state: balance=" + balance + " paid=" + paid
					+ " authorized=" + authorized + " complete=" + complete);
			return;
		}
		Files.writeString(dir.resolve(PHASE_FILE),
				"2\n" + camp.campId() + "\n" + SETTLEMENT + "\n", StandardCharsets.UTF_8);
		report(dir, "PASS phase1 balance=" + balance + " paid=" + paid
				+ " authorized=false complete=false camp=" + camp.campId());
	}

	/** Rejoin: the JOIN handler must finish the purchase without charging again. */
	private static void phaseTwo(MinecraftServer server, Path dir) throws IOException {
		String[] lines = Files.readString(dir.resolve(PHASE_FILE), StandardCharsets.UTF_8)
				.split("\\R");
		UUID campId = UUID.fromString(lines[1].trim());

		// placeNewPlayer fires Fabric's JOIN event, which is where recoverFor runs.
		ServerPlayer player = place(server, server.overworld());
		PlayerProfile profile = Profiles.get(player);
		report(dir, "INFO phase2 profile credits=" + profile.credits
				+ " settled=" + profile.settled.size()
				+ " hasSettled=" + profile.hasSettled(SETTLEMENT));

		long balance = dev.g2xmc.player.Economy.get(Profiles.get(player), CampPurchases.CURRENCY);
		CampSavedData data = CampPurchases.data(server);
		boolean authorized = data.receipt(SETTLEMENT)
				.map(CampSavedData.Receipt::authorized).orElse(false);
		boolean complete = data.receipt(SETTLEMENT).map(CampSavedData.Receipt::complete).orElse(false);
		boolean campOwns = data.authorized(campId).contains(Facility.WEAPON_VAULT);

		boolean pass = balance == 60 && authorized && complete && campOwns;
		report(dir, (pass ? "PASS" : "FAIL") + " phase2 balance=" + balance
				+ " authorized=" + authorized + " complete=" + complete
				+ " campOwns=" + campOwns + " (expected balance 60, all true)");
		if (pass) {
			// The first start after the restart proves recovery works; the second proves a
			// later login changes nothing. Only the second one moves on to phase 3.
			Path idempotence = dir.resolve("g2-camp-acceptance.idem");
			if (Files.exists(idempotence)) {
				Files.writeString(dir.resolve(PHASE_FILE), "3\n" + campId + "\n",
						StandardCharsets.UTF_8);
				report(dir, "PASS phase2 second login left the state unchanged; advancing to phase 3");
			} else {
				Files.writeString(idempotence, "1", StandardCharsets.UTF_8);
				report(dir, "INFO phase2 first check; run again for the second login");
			}
		}
	}

	/**
	 * Charges a second purchase and then drops its world receipt before the save.
	 *
	 * <p>This is the reverse persist order: the player save (with the charge and the
	 * pending intent) lands, the world write (which would have created the receipt) does
	 * not. The server then stops normally, so the missing receipt really is what is on disk.
	 */
	private static void phaseThree(MinecraftServer server, Path dir) throws IOException {
		ServerLevel level = server.overworld();
		ServerPlayer player = place(server, level);
		PlayerProfile profile = Profiles.get(player);
		long before = dev.g2xmc.player.Economy.get(profile, CampPurchases.CURRENCY);

		CampSavedData data = CampPurchases.data(server);
		CampSavedData.Camp camp = data.registerCamp(level.dimension(), CAMP_X + 4, CAMP_Y, CAMP_Z + 4);
		try {
			CampPurchases.buy(server, data, player, SETTLEMENT_2, camp.campId(),
					Facility.WEAPON_VAULT, failingAuthorization());
			report(dir, "FAIL phase3: the purchase unexpectedly succeeded");
			return;
		} catch (RuntimeException expected) {
			// Money moved; the authorization did not.
		}

		boolean dropped = data.forgetReceipt(SETTLEMENT_2);
		long after = dev.g2xmc.player.Economy.get(profile, CampPurchases.CURRENCY);
		boolean pending = profile.pending.stream()
				.anyMatch(p -> p.settlementId().equals(SETTLEMENT_2));
		if (!dropped || after != before - 40 || !pending) {
			report(dir, "FAIL phase3 state: dropped=" + dropped + " balance=" + before + "->" + after
					+ " pending=" + pending);
			return;
		}
		Files.writeString(dir.resolve(PHASE_FILE), "4\n" + camp.campId() + "\n",
				StandardCharsets.UTF_8);
		report(dir, "PASS phase3 balance=" + after + " receipt=dropped pending=true camp="
				+ camp.campId());
	}

	/**
	 * Restarts with the world receipt missing: the player save must rebuild it.
	 *
	 * <p>The JOIN handler runs recovery before this body. The pending intent has to
	 * recreate the receipt, finish the authorization, and must not charge again.
	 */
	private static void phaseFour(MinecraftServer server, Path dir) throws IOException {
		UUID campId = UUID.fromString(Files.readString(dir.resolve(PHASE_FILE),
				StandardCharsets.UTF_8).split("\\R")[1].trim());
		ServerPlayer player = place(server, server.overworld());
		PlayerProfile profile = Profiles.get(player);

		CampSavedData data = CampPurchases.data(server);
		long balance = dev.g2xmc.player.Economy.get(profile, CampPurchases.CURRENCY);
		report(dir, "INFO phase4 profile credits=" + profile.credits
				+ " pending=" + profile.pending.size());
		boolean authorized = data.receipt(SETTLEMENT_2)
				.map(CampSavedData.Receipt::authorized).orElse(false);
		boolean complete = data.receipt(SETTLEMENT_2).map(CampSavedData.Receipt::complete).orElse(false);
		boolean campOwns = data.authorized(campId).contains(Facility.WEAPON_VAULT);
		// The receipt was completed in this process, so its world write has not been
		// confirmed yet; the pending intent must survive this login (BLOCK-1).
		boolean stillPending = profile.pending.stream()
				.anyMatch(p -> p.settlementId().equals(SETTLEMENT_2));

		boolean pass = balance == 20 && authorized && complete && campOwns && stillPending;
		if (!pass) {
			report(dir, "FAIL phase4 balance=" + balance
					+ " authorized=" + authorized + " complete=" + complete
					+ " campOwns=" + campOwns + " pendingKept=" + stillPending
					+ " (expected balance 20, all true)");
			return;
		}
		ArmoryExpected expected = prepareArmory(player, data, campId);
		Files.writeString(dir.resolve(PHASE_FILE),
				"5\n" + campId + "\n" + expected.encode() + "\n", StandardCharsets.UTF_8);
		report(dir, "PASS phase4 balance=" + balance
				+ " authorized=" + authorized + " complete=" + complete
				+ " campOwns=" + campOwns + " pendingKept=" + stillPending
				+ " armory=prepared gun=" + expected.gunId() + " reserve=" + expected.reserve()
				+ " (expected balance 20, all true)");
		report(dir, "INFO phase4 rebuilt the receipt; the next start confirms it was saved");
	}

	/**
	 * The receipt is complete in the <b>loaded</b> save: only now may the pending entry go.
	 *
	 * <p>This is the second-interruption check (BLOCK-1): phase 4 completed the receipt in
	 * memory and deliberately kept the pending intent. A restart re-reads the world file;
	 * if the write really landed, the intent is confirmed and dropped, and the balance does
	 * not move. If the write had been lost, phase 4's state would be reproduced instead of
	 * confirmed.
	 */
	private static void phaseFive(MinecraftServer server, Path dir) throws IOException {
		String[] lines = Files.readString(dir.resolve(PHASE_FILE), StandardCharsets.UTF_8).split("\\R");
		UUID campId = UUID.fromString(lines[1].trim());
		ArmoryExpected expected = ArmoryExpected.decode(lines, 2);
		ServerPlayer player = place(server, server.overworld());
		PlayerProfile profile = Profiles.get(player);

		CampSavedData data = CampPurchases.data(server);
		long balance = dev.g2xmc.player.Economy.get(profile, CampPurchases.CURRENCY);
		boolean authorized = data.receipt(SETTLEMENT_2)
				.map(CampSavedData.Receipt::authorized).orElse(false);
		boolean complete = data.receipt(SETTLEMENT_2).map(CampSavedData.Receipt::complete).orElse(false);
		boolean campOwns = data.authorized(campId).contains(Facility.WEAPON_VAULT);
		boolean cleared = profile.pending.stream()
				.noneMatch(p -> p.settlementId().equals(SETTLEMENT_2));
		String armoryProblem = verifyArmory(player, data, campId, expected);

		boolean pass = balance == 20 && authorized && complete && campOwns && cleared
				&& armoryProblem == null;
		report(dir, (pass ? "PASS" : "FAIL") + " phase5 balance=" + balance
				+ " authorized=" + authorized + " complete=" + complete
				+ " campOwns=" + campOwns + " pendingCleared=" + cleared
				+ " armory=" + (armoryProblem == null ? "preserved" : armoryProblem)
				+ " (expected balance 20, all true)");
	}

	private static List<GunState> ordinaryGuns(PlayerProfile profile) {
		return profile.loadout.armory().guns().stream()
				.filter(g -> g.origin() != GunState.Origin.EXCLUSIVE).toList();
	}

	private static ArmoryExpected prepareArmory(ServerPlayer player, CampSavedData data, UUID campId) {
		CampSavedData.Camp camp = data.camp(campId).orElseThrow(() ->
				new IllegalStateException("phase4: camp " + campId + " is missing"));
		if (!camp.active() || !data.authorized(campId).contains(Facility.WEAPON_VAULT)) {
			throw new IllegalStateException("phase4: camp is not active and authorized for WEAPON_VAULT");
		}
		player.setPos(camp.x() + 0.5, camp.y() + 1.0, camp.z() + 0.5);
		PlayerProfile profile = Profiles.get(player);
		if (!ordinaryGuns(profile).isEmpty()) {
			throw new IllegalStateException("phase4: armory must start empty");
		}
		String open = ArmoryService.open(player);
		if (!open.isEmpty()) {
			throw new IllegalStateException("phase4: first armory open refused: " + open);
		}
		List<GunState> granted = ordinaryGuns(profile);
		if (granted.size() != 1) {
			throw new IllegalStateException("phase4: first open granted " + granted.size() + " guns");
		}
		GunState starter = granted.get(0);
		if (!ArmoryService.STARTER_MODEL.equals(starter.model())
				|| starter.origin() != GunState.Origin.STARTER) {
			throw new IllegalStateException("phase4: starter gun has the wrong model or origin");
		}
		String reopen = ArmoryService.open(player);
		if (!reopen.isEmpty() || ordinaryGuns(profile).size() != 1) {
			throw new IllegalStateException("phase4: reopening must not grant a second gun");
		}

		AttachmentMarket.Offer offer = null;
		Attachment definition = null;
		for (AttachmentMarket.Offer candidate : AttachmentMarket.offers()) {
			Attachment candidateDefinition = Attachments.byId(candidate.itemId());
			if (candidateDefinition != null && AttachmentCompatibility.allows(starter, candidateDefinition)) {
				offer = candidate;
				definition = candidateDefinition;
				break;
			}
		}
		if (offer == null || definition == null) {
			throw new IllegalStateException("phase4: no attachment is compatible with the starter gun");
		}
		ItemStack part = AttachmentItems.stackOf(definition);
		if (part.isEmpty()) {
			throw new IllegalStateException("phase4: attachment item is missing");
		}
		part.set(DataComponents.CUSTOM_NAME, Component.literal(PART_NAME));
		CompoundTag marker = new CompoundTag();
		marker.putBoolean(PART_MARKER, true);
		part.set(DataComponents.CUSTOM_DATA, CustomData.of(marker));
		AttachmentInstall.Result installed = AttachmentInstall.install(player, starter, part, offer.slot());
		if (!installed.changed() || !part.isEmpty()) {
			throw new IllegalStateException("phase4: attachment install failed: " + installed.outcome());
		}
		if (!WeaponAttachments.of(starter).get(offer.slot()).filter(offer.itemId()::equals).isPresent()) {
			throw new IllegalStateException("phase4: installed attachment id is not mounted");
		}
		List<ItemStack> installedParts = starter.parts();
		ItemStack keptPart = offer.slot().code() < installedParts.size()
				? installedParts.get(offer.slot().code()) : ItemStack.EMPTY;
		if (!keepsPartComponents(keptPart)) {
			throw new IllegalStateException("phase4: installed part components were lost");
		}

		String equip = ArmoryService.equip(player, starter.id(), 0);
		if (!equip.isEmpty()) {
			throw new IllegalStateException("phase4: equipping the starter gun failed: " + equip);
		}
		starter.setMagazine(7);
		long techBefore = profile.tech;
		long scrapBefore = profile.scrap;
		String store = ArmoryService.store(player, starter.id());
		if (!store.isEmpty()) {
			throw new IllegalStateException("phase4: storing the starter gun failed: " + store);
		}
		int expectedReserve = ArmoryService.starterAmmo() + 7;
		if (starter.magazine() != 0 || WeaponReserve.of(starter) != expectedReserve
				|| profile.loadout.armory().pendingAmmo() != 0
				|| profile.tech != techBefore || profile.scrap != scrapBefore) {
			throw new IllegalStateException("phase4: store did not unload into reserve cleanly");
		}
		return new ArmoryExpected(starter.id(), offer.slot().code(), offer.itemId().toString(),
				expectedReserve, techBefore, scrapBefore);
	}

	private static String verifyArmory(ServerPlayer player, CampSavedData data, UUID campId,
			ArmoryExpected expected) {
		CampSavedData.Camp camp = data.camp(campId).orElse(null);
		if (camp == null || !camp.active() || !data.authorized(campId).contains(Facility.WEAPON_VAULT)) {
			return "camp-not-ready";
		}
		player.setPos(camp.x() + 0.5, camp.y() + 1.0, camp.z() + 0.5);
		PlayerProfile profile = Profiles.get(player);
		String reopen = ArmoryService.open(player);
		if (!reopen.isEmpty()) {
			return "reopen-refused:" + reopen;
		}
		List<GunState> guns = ordinaryGuns(profile);
		if (guns.size() != 1) {
			return "gun-count:" + guns.size();
		}
		GunState gun = guns.get(0);
		if (!expected.gunId().equals(gun.id())) {
			return "gun-id-changed";
		}
		if (!ArmoryService.STARTER_MODEL.equals(gun.model())
				|| gun.origin() != GunState.Origin.STARTER) {
			return "starter-changed";
		}
		if (profile.loadout.slotOf(gun.id()) >= 0) {
			return "gun-still-equipped";
		}
		if (gun.magazine() != 0) {
			return "magazine:" + gun.magazine();
		}
		if (WeaponReserve.of(gun) != expected.reserve()) {
			return "reserve:" + WeaponReserve.of(gun);
		}
		if (profile.loadout.armory().pendingAmmo() != 0) {
			return "pending-ammo:" + profile.loadout.armory().pendingAmmo();
		}
		if (profile.tech != expected.tech() || profile.scrap != expected.scrap()) {
			return "points:" + profile.tech + "/" + profile.scrap;
		}
		AttachmentSlot slot = AttachmentSlot.byCode(expected.slotCode());
		if (slot == null) {
			return "slot-invalid:" + expected.slotCode();
		}
		String mounted = WeaponAttachments.of(gun).get(slot)
				.map(id -> id.toString()).orElse("none");
		if (!expected.attachmentId().equals(mounted)) {
			return "attachment:" + mounted;
		}
		List<ItemStack> parts = gun.parts();
		ItemStack part = slot.code() < parts.size() ? parts.get(slot.code()) : ItemStack.EMPTY;
		if (!keepsPartComponents(part)) {
			return "part-components-lost";
		}
		return null;
	}

	private static boolean keepsPartComponents(ItemStack part) {
		if (part == null || part.isEmpty()) {
			return false;
		}
		Component name = part.get(DataComponents.CUSTOM_NAME);
		CustomData data = part.get(DataComponents.CUSTOM_DATA);
		return name != null && PART_NAME.equals(name.getString())
				&& data != null && data.copyTag().getBooleanOr(PART_MARKER, false);
	}

	private record ArmoryExpected(UUID gunId, int slotCode, String attachmentId, int reserve,
			long tech, long scrap) {
		String encode() {
			return gunId + "\n" + slotCode + "\n" + attachmentId + "\n" + reserve
					+ "\n" + tech + "\n" + scrap;
		}

		static ArmoryExpected decode(String[] lines, int start) {
			if (lines.length < start + 6) {
				throw new IllegalStateException("phase file is missing armory expectations");
			}
			return new ArmoryExpected(UUID.fromString(lines[start].trim()),
					Integer.parseInt(lines[start + 1].trim()),
					lines[start + 2].trim(),
					Integer.parseInt(lines[start + 3].trim()),
					Long.parseLong(lines[start + 4].trim()),
					Long.parseLong(lines[start + 5].trim()));
		}
	}

	private static java.util.function.UnaryOperator<FacilitySettlement.Effects> failingAuthorization() {
		return inner -> new FacilitySettlement.Effects() {
			@Override
			public boolean paymentApplied(FacilitySettlement.Record record) {
				return inner.paymentApplied(record);
			}

			@Override
			public void applyPayment(FacilitySettlement.Record record) {
				inner.applyPayment(record);
			}

			@Override
			public boolean authorizationApplied(UUID settlementId) {
				return inner.authorizationApplied(settlementId);
			}

			@Override
			public void applyAuthorization(FacilitySettlement.Record record) {
				throw new IllegalStateException("acceptance: crash before authorization");
			}

			@Override
			public boolean giftApplied(UUID settlementId) {
				return inner.giftApplied(settlementId);
			}

			@Override
			public void applyGift(FacilitySettlement.Record record) {
				inner.applyGift(record);
			}
		};
	}

	/**
	 * Places a server player the way a real connection does, without a client.
	 *
	 * <p>This deliberately mirrors {@code PrepareSpawnTask.spawn}: load the player file,
	 * apply it to the entity, then {@code placeNewPlayer}. Constructing a {@link ServerPlayer}
	 * and placing it without the load step would give it a fresh profile — the phase-2 run
	 * would then be testing a new player, not the one phase 1 charged. The placement also
	 * constructs the network handler, which is what fires Fabric's JOIN event.
	 */
	private static ServerPlayer place(MinecraftServer server, ServerLevel level) {
		var cookieProfile = new com.mojang.authlib.GameProfile(PAYER, "camp-acceptance");
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(cookieProfile, false);
		ServerPlayer player = new ServerPlayer(server, level, cookieProfile,
				net.minecraft.server.level.ClientInformation.createDefault()) {
			@Override
			public GameType gameMode() {
				return GameType.SURVIVAL;
			}
		};
		try (net.minecraft.util.ProblemReporter.ScopedCollector reporter =
				new net.minecraft.util.ProblemReporter.ScopedCollector(
						player.problemPath(), org.slf4j.LoggerFactory.getLogger("camp-acceptance"))) {
			server.getPlayerList()
					.loadPlayerData(new net.minecraft.server.players.NameAndId(PAYER, "camp-acceptance"))
					.map(tag -> net.minecraft.world.level.storage.TagValueInput.create(
							reporter, server.registryAccess(), tag))
					.ifPresent(player::load);
		}
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new io.netty.channel.embedded.EmbeddedChannel(connection);
		server.getPlayerList().placeNewPlayer(connection, player, cookie);
		return player;
	}

	private static void report(Path dir, String line) {
		System.out.println("ACCEPTANCE " + line);
		try {
			Files.writeString(dir.resolve(RESULT_FILE), line + System.lineSeparator(),
					StandardCharsets.UTF_8,
					java.nio.file.StandardOpenOption.CREATE,
					java.nio.file.StandardOpenOption.APPEND);
		} catch (IOException e) {
			System.out.println("ACCEPTANCE FAIL cannot write result: " + e);
		}
	}
}
