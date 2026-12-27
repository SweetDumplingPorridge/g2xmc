package dev.g2xmc.world.camp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.g2xmc.G2xmc;
import dev.g2xmc.world.camp.FacilityAuthorization.CampAuthorizations;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityAuthorization.FeeKind;
import dev.g2xmc.world.camp.FacilityAuthorization.WorldEntitlements;
import dev.g2xmc.world.camp.FacilitySettlement.Record;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * The world's camp ledger: camps, authorizations, the first-free record and the
 * settlement journal, all in one world-level save.
 *
 * <p>Server-level on purpose ({@code server.getDataStorage()}, the same storage vanilla
 * uses for map data): the design says a facility is free once <b>per world</b>, not per
 * dimension, so putting this in a per-dimension store would hand out one free purchase
 * per dimension. See {@code docs/STATE-OWNERSHIP-M0.md} §3a.
 *
 * <p><b>Journal and ledger are the same object.</b> The settlement protocol requires
 * that admission reads the ledger the effects write; keeping them in one {@code
 * SavedData} is how that is guaranteed rather than promised. {@link #reader()} hands out
 * the read side, {@link #commitAuthorization} etc. are the write side, and both touch
 * the same maps, so there is no second copy to drift.
 *
 * <p>26.2 note: {@code SavedData} has no save/load methods any more. The codec in
 * {@link #TYPE} does all of it, and {@code setDirty()} is what schedules a write.
 */
public final class CampSavedData extends SavedData {
	/** One registered camp. Identity is the id, never the coordinates. */
	public record Camp(UUID campId, ResourceKey<Level> dimension, int x, int y, int z, boolean active) {
		public Camp {
			Objects.requireNonNull(campId, "campId");
			Objects.requireNonNull(dimension, "dimension");
		}

		public Camp withActive(boolean value) {
			return new Camp(campId, dimension, x, y, z, value);
		}
	}

	/** A settlement that reached a terminal state, kept so a replay can find it. */
	public record Receipt(UUID settlementId, UUID worldId, UUID campId, Facility facility, UUID payer,
			FeeKind kind, long fee, boolean giftDue, boolean paid, boolean authorized,
			boolean giftDone, boolean complete) {
		public Receipt {
			Objects.requireNonNull(settlementId, "settlementId");
			Objects.requireNonNull(worldId, "worldId");
			Objects.requireNonNull(campId, "campId");
			Objects.requireNonNull(payer, "payer");
			Objects.requireNonNull(facility, "facility");
			Objects.requireNonNull(kind, "kind");
		}
	}

	// --- codecs ------------------------------------------------------------

	private static final Codec<ResourceKey<Level>> DIMENSION_CODEC =
			ResourceKey.codec(Registries.DIMENSION);

	/**
	 * Enum codecs that do not blow up the whole save on an unknown name.
	 *
	 * <p>{@code xmap} with {@code valueOf} throws on an unknown constant, and inside a
	 * receipt list that means one bad entry makes the entire ledger unreadable. These report
	 * a decode error per entry instead, so {@code Codec.listOf()} can decide what to do.
	 */
	private static final Codec<Facility> FACILITY_CODEC = Codec.STRING.comapFlatMap(
			name -> {
				try {
					return com.mojang.serialization.DataResult.success(Facility.valueOf(name));
				} catch (IllegalArgumentException e) {
					return com.mojang.serialization.DataResult.error(
							() -> "unknown facility '" + name + "'");
				}
			}, Facility::name);

	private static final Codec<FeeKind> FEE_KIND_CODEC = Codec.STRING.comapFlatMap(
			name -> {
				try {
					return com.mojang.serialization.DataResult.success(FeeKind.valueOf(name));
				} catch (IllegalArgumentException e) {
					return com.mojang.serialization.DataResult.error(
							() -> "unknown fee kind '" + name + "'");
				}
			}, FeeKind::name);

	private static final Codec<Camp> CAMP_CODEC = RecordCodecBuilder.create(i -> i.group(
			UUIDUtil.CODEC.fieldOf("id").forGetter(Camp::campId),
			DIMENSION_CODEC.fieldOf("dimension").forGetter(Camp::dimension),
			Codec.INT.fieldOf("x").forGetter(Camp::x),
			Codec.INT.fieldOf("y").forGetter(Camp::y),
			Codec.INT.fieldOf("z").forGetter(Camp::z),
			Codec.BOOL.optionalFieldOf("active", true).forGetter(Camp::active)
	).apply(i, Camp::new));

	/** One workstation bound to one camp's facility channel. */
	public record StationBinding(UUID campId, Facility facility, ResourceKey<Level> dimension,
			int x, int y, int z) {
		public StationBinding {
			Objects.requireNonNull(campId, "campId");
			Objects.requireNonNull(facility, "facility");
			Objects.requireNonNull(dimension, "dimension");
		}
	}

	private record BindingKey(UUID campId, Facility facility) {
	}

	private static final Codec<StationBinding> STATION_BINDING_CODEC = RecordCodecBuilder.create(i -> i.group(
			UUIDUtil.CODEC.fieldOf("camp").forGetter(StationBinding::campId),
			FACILITY_CODEC.fieldOf("facility").forGetter(StationBinding::facility),
			DIMENSION_CODEC.fieldOf("dimension").forGetter(StationBinding::dimension),
			Codec.INT.fieldOf("x").forGetter(StationBinding::x),
			Codec.INT.fieldOf("y").forGetter(StationBinding::y),
			Codec.INT.fieldOf("z").forGetter(StationBinding::z)
	).apply(i, StationBinding::new));

	private static final Codec<Receipt> RECEIPT_CODEC = RecordCodecBuilder.create(i -> i.group(
			UUIDUtil.CODEC.fieldOf("settlement").forGetter(Receipt::settlementId),
			UUIDUtil.CODEC.fieldOf("world").forGetter(Receipt::worldId),
			UUIDUtil.CODEC.fieldOf("camp").forGetter(Receipt::campId),
			FACILITY_CODEC.fieldOf("facility").forGetter(Receipt::facility),
			UUIDUtil.CODEC.fieldOf("payer").forGetter(Receipt::payer),
			FEE_KIND_CODEC.fieldOf("kind").forGetter(Receipt::kind),
			Codec.LONG.optionalFieldOf("fee", 0L).forGetter(Receipt::fee),
			Codec.BOOL.optionalFieldOf("gift_due", false).forGetter(Receipt::giftDue),
			Codec.BOOL.optionalFieldOf("paid", false).forGetter(Receipt::paid),
			Codec.BOOL.optionalFieldOf("authorized", false).forGetter(Receipt::authorized),
			Codec.BOOL.optionalFieldOf("gift_done", false).forGetter(Receipt::giftDone),
			Codec.BOOL.optionalFieldOf("complete", false).forGetter(Receipt::complete)
	).apply(i, Receipt::new));

	/** Pass-through codec for any tag, so a list can be walked entry by entry. */
	private static final Codec<Tag> ANY_TAG = Codec.PASSTHROUGH.xmap(
			dynamic -> dynamic.convert(NbtOps.INSTANCE).getValue(),
			tag -> new Dynamic<>(NbtOps.INSTANCE, tag));

	/**
	 * A list codec that drops entries it cannot decode instead of failing the list.
	 *
	 * <p>Note on the actual impact: {@code SavedDataStorage.readSavedData} reads with
	 * {@code resultOrPartial}, and the codecs used here report bad entries as <em>partial</em>
	 * results, so a bad entry did not in fact erase the ledger — it only produced an error log
	 * and a partial value. Making both layers lenient turns the load into a clean success and
	 * lets each dropped entry be logged with its settlement id, which is the handle needed to
	 * reconcile a charge whose authorization was lost. It also keeps the ledger safe if a
	 * caller ever switches from {@code resultOrPartial} to {@code result}.
	 */
	private static <T> Codec<List<T>> lenientList(Codec<T> element, String what) {
		return ANY_TAG.listOf().xmap(
				tags -> {
					List<T> kept = new ArrayList<>();
					for (Tag tag : tags) {
						if (!(tag instanceof CompoundTag compound)) {
							G2xmc.LOGGER.warn("camp ledger: dropping a non-compound {} entry of type {}",
									what, tag.getType());
							continue;
						}
						element.parse(NbtOps.INSTANCE, compound)
								.resultOrPartial(error -> G2xmc.LOGGER.warn(
										"camp ledger: dropping unreadable {} {}: {}", what,
										describe(compound), error))
								.ifPresent(kept::add);
					}
					return kept;
				},
				values -> {
					List<Tag> tags = new ArrayList<>();
					for (T value : values) {
						element.encodeStart(NbtOps.INSTANCE, value)
								.resultOrPartial(error -> G2xmc.LOGGER.warn(
										"camp ledger: cannot encode a {}: {}", what, error))
								.ifPresent(tags::add);
					}
					return tags;
				});
	}

	/**
	 * Names a dropped entry well enough to reconcile it later.
	 *
	 * <p>A dropped receipt is not merely lost: its settlement may already have charged the
	 * player while the authorization never landed. The settlement id is the only handle back
	 * to that, so it is logged whenever the broken entry still carries one (PR #32 review,
	 * NOTE-3).
	 */
	private static String describe(CompoundTag tag) {
		String settlement = tag.getStringOr("settlement", "");
		String camp = tag.getStringOr("camp", "");
		return settlement.isEmpty()
				? "(no settlement id, camp '" + camp + "')"
				: settlement + " (camp '" + camp + "')";
	}

	/**
	 * A UUID codec that cannot fail: an unreadable value decodes to the sentinel.
	 *
	 * <p>{@code optionalFieldOf} only supplies its default when the field is <em>absent</em>;
	 * a present-but-garbage {@code world} value fails the whole ledger (verified — the test
	 * for it fails without this codec). Falling back to the sentinel keeps every camp
	 * loadable, and {@code fromCodec} mints a fresh id (PR #32 review, NOTE-2).
	 */
	private static final Codec<UUID> LENIENT_UUID = Codec.either(UUIDUtil.CODEC, ANY_TAG)
			.xmap(either -> either.left().orElse(new UUID(0, 0)),
					uuid -> com.mojang.datafixers.util.Either.left(uuid));

	private static final Codec<CampSavedData> CODEC = RecordCodecBuilder.create(i -> i.group(
			// A missing or unreadable world id must not fail the ledger: it is regenerated on
			// load, which is recoverable, while the camps are not.
			LENIENT_UUID.optionalFieldOf("world", new UUID(0, 0)).forGetter(d -> d.worldId),
			Codec.STRING.listOf().optionalFieldOf("claimed", List.of())
					.forGetter(d -> namesOf(d.claimed)),
			lenientList(CAMP_CODEC, "camp").optionalFieldOf("camps", List.of())
					.forGetter(d -> new ArrayList<>(d.camps.values())),
			Codec.unboundedMap(Codec.STRING, Codec.STRING.listOf()).optionalFieldOf("authorized", Map.of())
					.forGetter(CampSavedData::authorizedView),
			lenientList(RECEIPT_CODEC, "receipt").optionalFieldOf("receipts", List.of())
					.forGetter(d -> new ArrayList<>(d.receipts.values())),
			lenientList(STATION_BINDING_CODEC, "binding").optionalFieldOf("bindings", List.of())
					.forGetter(CampSavedData::bindingsView),
			Codec.LONG.comapFlatMap(value -> value > 0L && value <= Integer.MAX_VALUE
					? com.mojang.serialization.DataResult.success(value)
					: com.mojang.serialization.DataResult.<Long>error(() -> "invalid camp standard_fee"),
					java.util.function.Function.identity())
					.optionalFieldOf("standard_fee", CampPurchases.STANDARD_FEE)
					.forGetter(CampSavedData::standardFee)
	).apply(i, CampSavedData::fromCodec));

	public static final SavedDataType<CampSavedData> TYPE = new SavedDataType<>(
			G2xmc.id("camp_ledger"), CampSavedData::new, CODEC, null);

	// --- state -------------------------------------------------------------

	/**
	 * Stable per-save id, created on first use and then persisted.
	 *
	 * <p>Not the storage key: that constant is shared by every save, so using it would
	 * name every world the same (PR #30 review).
	 */
	private UUID worldId = UUID.randomUUID();
	private final Set<Facility> claimed = new HashSet<>();
	private final Map<UUID, Camp> camps = new HashMap<>();
	private final Map<UUID, Set<Facility>> authorized = new HashMap<>();
	private final Map<BindingKey, StationBinding> stationBindings = new java.util.LinkedHashMap<>();
	private final Map<UUID, Receipt> receipts = new java.util.LinkedHashMap<>();
	/** Receipts that were already complete in the file this instance was loaded from. */
	private final Set<UUID> completeAtLoad = new HashSet<>();

	private final long standardFee;

	public CampSavedData() {
		this(dev.g2xmc.config.ServerConfig.current().initialCampFee());
	}

	private CampSavedData(long standardFee) {
		this.standardFee = standardFee;
	}

	public long standardFee() {
		return standardFee;
	}

	/** The world id this ledger belongs to. */
	public UUID worldId() {
		return worldId;
	}

	/** Keeps an existing id rather than minting a new one on import or test setup. */
	public void worldId(UUID id) {
		if (!receipts.isEmpty() && !worldId.equals(id)) {
			throw new IllegalStateException("cannot reassign a world with camp receipts");
		}
		worldId = Objects.requireNonNull(id, "id");
		setDirty();
	}

	// --- read side ---------------------------------------------------------

	/**
	 * The read side the settlement protocol plans against.
	 *
	 * <p>Returns live views on purpose: this object <em>is</em> the ledger the effects
	 * write, so a caller that reads and a caller that writes must not be looking at two
	 * different snapshots.
	 */
	public FacilitySettlement.Ledger reader() {
		return new FacilitySettlement.Ledger() {
			@Override
			public WorldEntitlements world() {
				return new WorldEntitlements(worldId, Set.copyOf(claimed));
			}

			@Override
			public CampAuthorizations camp(UUID campId) {
				return new CampAuthorizations(campId, Set.copyOf(authorized.getOrDefault(campId, Set.of())));
			}
		};
	}

	public Optional<Camp> camp(UUID campId) {
		return Optional.ofNullable(camps.get(campId));
	}

	public boolean nearActiveCamp(ResourceKey<Level> dimension, net.minecraft.core.BlockPos pos, int radius) {
		for (Camp camp : camps.values()) {
			if (!camp.active() || !dimension.equals(camp.dimension())) continue;
			double dx = camp.x() - pos.getX(), dz = camp.z() - pos.getZ();
			if (Math.abs(camp.y() - pos.getY()) <= 12 && dx * dx + dz * dz <= radius * radius) return true;
		}
		return false;
	}

	public List<Camp> camps() {
		return List.copyOf(camps.values());
	}

	public Set<Facility> claimed() {
		return Set.copyOf(claimed);
	}

	public Set<Facility> authorized(UUID campId) {
		return Set.copyOf(authorized.getOrDefault(campId, Set.of()));
	}

	public Optional<Receipt> receipt(UUID settlementId) {
		return Optional.ofNullable(receipts.get(settlementId));
	}

	public List<Receipt> receipts() {
		return List.copyOf(receipts.values());
	}

	/**
	 * Receipts that were started but never marked complete.
	 *
	 * <p>Insertion-ordered: recovery walks this list, and a test relies on the first
	 * inserted record being first here. {@code receipts} is a {@code LinkedHashMap} for
	 * exactly that reason — a plain {@code HashMap} made the order unpredictable.
	 */
	public List<Receipt> unfinished() {
		List<Receipt> out = new ArrayList<>();
		for (Receipt r : receipts.values()) {
			if (!r.complete()) {
				out.add(r);
			}
		}
		return out;
	}

	// --- write side --------------------------------------------------------

	/**
	 * Registers a camp, or returns the existing one at the same terminal.
	 *
	 * <p>One terminal is one camp: registering the same block twice must not create two
	 * identities, because the id is what authorizations hang off.
	 *
	 * <p>A camp found at the same coordinates but <b>inactive</b> is reactivated rather than
	 * duplicated. Demolishing a terminal disables its camp (design §2), so putting a new
	 * one back in the same place is how a player turns it on again; minting a second id
	 * there would leave the old authorizations stranded on a dead camp.
	 */
	public Camp registerCamp(ResourceKey<Level> dimension, int x, int y, int z) {
		for (Camp camp : camps.values()) {
			if (camp.dimension().equals(dimension) && camp.x() == x && camp.y() == y && camp.z() == z) {
				if (!camp.active()) {
					Camp revived = camp.withActive(true);
					camps.put(revived.campId(), revived);
					setDirty();
					return revived;
				}
				return camp;
			}
		}
		Camp created = new Camp(UUID.randomUUID(), dimension, x, y, z, true);
		camps.put(created.campId(), created);
		setDirty();
		return created;
	}

	/** Turns off the camp registered at a terminal that no longer exists. */
	public boolean deactivateCampAt(ResourceKey<Level> dimension, int x, int y, int z) {
		for (Camp camp : camps.values()) {
			if (camp.dimension().equals(dimension) && camp.x() == x && camp.y() == y
					&& camp.z() == z && camp.active()) {
				camps.put(camp.campId(), camp.withActive(false));
				setDirty();
				return true;
			}
		}
		return false;
	}

	/** Enables or disables a camp; disabling is what demolishing the terminal does. */
	public boolean setCampActive(UUID campId, boolean active) {
		Camp camp = camps.get(campId);
		if (camp == null || camp.active() == active) {
			return false;
		}
		camps.put(campId, camp.withActive(active));
		setDirty();
		return true;
	}

	/** Marks a facility's world first-free as consumed. */
	public void claim(Facility facility) {
		if (claimed.add(facility)) {
			setDirty();
		}
	}

	/** Records that a camp owns a facility's public binding right. */
	public void authorize(UUID campId, Facility facility) {
		Set<Facility> owned = authorized.computeIfAbsent(campId, key -> new HashSet<>());
		if (owned.add(facility)) {
			setDirty();
		}
	}

	public void putReceipt(Receipt receipt) {
		if (!worldId.equals(receipt.worldId())) {
			throw new IllegalArgumentException("foreign camp receipt");
		}
		receipts.put(receipt.settlementId(), receipt);
		setDirty();
	}

	/**
	 * Drops a receipt outright, as if the write that would have created it never landed.
	 *
	 * <p>The settlement protocol itself never removes a record — that would lose the
	 * evidence a charge happened. This exists for tests and the real-server acceptance,
	 * which have to reproduce the state "the player save landed, the world write did not".
	 */
	public boolean forgetReceipt(UUID settlementId) {
		boolean removed = receipts.remove(settlementId) != null;
		if (removed) {
			setDirty();
		}
		return removed;
	}

	/**
	 * Writes a settlement journal entry as a receipt, so the two views cannot disagree.
	 *
	 * <p>The protocol's {@link Record} carries what the purchase is; the receipt adds
	 * which of the three effects have landed. Consolidating here keeps one record per
	 * settlement instead of a journal entry plus a completion marker that could drift.
	 */
	public void putJournal(Record record, boolean paid, boolean authorizedDone, boolean giftDone) {
		if (!worldId.equals(record.worldId())) {
			throw new IllegalArgumentException("foreign camp journal");
		}
		Receipt previous = receipts.get(record.settlementId());
		boolean alreadyPaid = previous != null && previous.paid();
		boolean alreadyAuthorized = previous != null && previous.authorized();
		boolean alreadyGifted = previous != null && previous.giftDone();
		// Every flag is OR-ed, completion included: a replay must never walk a landed step
		// backwards, and "complete" is just the fourth such step.
		boolean complete = record.complete() || (previous != null && previous.complete());
		putReceipt(new Receipt(record.settlementId(), worldId, record.campId(), record.facility(),
				record.payer(), record.kind(), record.fee(), record.giftDue(),
				alreadyPaid || paid, alreadyAuthorized || authorizedDone,
				alreadyGifted || giftDone, complete));
	}

	// --- codec plumbing ----------------------------------------------------

	/**
	 * Round-trips this data through the codec the save file uses.
	 *
	 * <p>Tests need "what happens after a restart" without actually restarting. This is
	 * the same encode/decode pair {@code SavedDataStorage} runs, so a field that does not
	 * survive here would not survive a real reload either.
	 */
	public CampSavedData roundTrip() {
		// NbtOps, not JsonOps: the save file is NBT, and a value that survives JSON can
		// still fail NBT (numeric subtypes differ).
		var ops = net.minecraft.nbt.NbtOps.INSTANCE;
		var encoded = CODEC.encodeStart(ops, this).getOrThrow();
		return CODEC.parse(ops, encoded).getOrThrow();
	}

	private static CampSavedData fromCodec(UUID world, List<String> claimed, List<Camp> camps,
			Map<String, List<String>> authorized, List<Receipt> receipts,
			List<StationBinding> bindings, long standardFee) {
		CampSavedData data = new CampSavedData(standardFee);
		// The sentinel means "the save did not carry a usable world id"; minting one keeps
		// the ledger usable instead of discarding it.
		data.worldId = world.equals(new UUID(0, 0)) ? UUID.randomUUID() : world;
		data.claimed.addAll(facilitiesOf(claimed));
		for (Camp camp : camps) {
			data.camps.put(camp.campId(), camp);
		}
		authorized.forEach((campId, names) -> data.authorized.put(UUID.fromString(campId),
				new HashSet<>(facilitiesOf(names))));
		for (Receipt receipt : receipts) {
			if (!data.worldId.equals(receipt.worldId())
					|| (receipt.kind() == FeeKind.FIRST_FREE ? receipt.fee() != 0
							: receipt.fee() != data.standardFee() || receipt.giftDue())) {
				G2xmc.LOGGER.warn("camp ledger: ignoring foreign or invalid receipt {}", receipt.settlementId());
				continue;
			}
			data.receipts.put(receipt.settlementId(), receipt);
			if (receipt.complete()) {
				data.completeAtLoad.add(receipt.settlementId());
			}
		}
		for (StationBinding binding : bindings) {
			Camp camp = data.camps.get(binding.campId());
			if (camp == null || !camp.dimension().equals(binding.dimension())
					|| !data.installBinding(binding)) {
				G2xmc.LOGGER.warn("camp ledger: dropping invalid binding for camp {} in {} at {} {} {}",
						binding.campId(), binding.dimension().identifier(),
						binding.x(), binding.y(), binding.z());
			}
		}
		return data;
	}

	/**
	 * Settlement ids whose receipt was already complete <b>in the saved file</b> this
	 * instance was loaded from.
	 *
	 * <p>Cloud review on `431fba5`: the player save drops a pending intent once the world
	 * receipt is complete, but "complete in memory" is not "written to disk". If the player
	 * save landed and the world write did not, the next login had only the charged id and
	 * could not re-authorize. Clearing only for receipts that were complete at load time
	 * means the world really did persist them; a write that never landed stays pending and
	 * is rebuilt on the next login.
	 */
	public Set<UUID> completeAtLoad() {
		return Set.copyOf(completeAtLoad);
	}

	private Map<String, List<String>> authorizedView() {
		Map<String, List<String>> out = new HashMap<>();
		authorized.forEach((campId, set) -> out.put(campId.toString(), namesOf(set)));
		return out;
	}

	/** Facility names in a stable order, so a save does not churn on set iteration. */
	private static List<String> namesOf(Set<Facility> facilities) {
		List<String> names = new ArrayList<>();
		for (Facility facility : Facility.values()) {
			if (facilities.contains(facility)) {
				names.add(facility.name());
			}
		}
		return names;
	}

	private static List<Facility> facilitiesOf(List<String> names) {
		List<Facility> out = new ArrayList<>();
		for (String name : names) {
			try {
				out.add(Facility.valueOf(name));
			} catch (IllegalArgumentException ignored) {
				// A facility this build does not know about: drop it rather than fail the
				// whole load. The alternative is an unreadable save after a downgrade.
			}
		}
		return out;
	}
	public Optional<StationBinding> binding(UUID campId, Facility facility) {
		if (campId == null || facility == null) {
			return Optional.empty();
		}
		return Optional.ofNullable(stationBindings.get(new BindingKey(campId, facility)));
	}

	public Optional<StationBinding> bindingAt(ResourceKey<Level> dimension, int x, int y, int z) {
		if (dimension == null) {
			return Optional.empty();
		}
		for (StationBinding binding : stationBindings.values()) {
			if (binding.dimension().equals(dimension) && binding.x() == x
					&& binding.y() == y && binding.z() == z) {
				return Optional.of(binding);
			}
		}
		return Optional.empty();
	}

	public List<StationBinding> bindings() {
		return List.copyOf(stationBindings.values());
	}

	public boolean bindStation(UUID campId, Facility facility, ResourceKey<Level> dimension,
			int x, int y, int z) {
		if (campId == null || facility == null || dimension == null) {
			return false;
		}
		Camp camp = camps.get(campId);
		if (camp == null || !camp.dimension().equals(dimension)) {
			return false;
		}
		if (!installBinding(new StationBinding(campId, facility, dimension, x, y, z))) {
			return false;
		}
		setDirty();
		return true;
	}

	public boolean unbindStationAt(ResourceKey<Level> dimension, int x, int y, int z) {
		if (dimension == null) {
			return false;
		}
		boolean removed = false;
		var iterator = stationBindings.values().iterator();
		while (iterator.hasNext()) {
			StationBinding binding = iterator.next();
			if (binding.dimension().equals(dimension) && binding.x() == x
					&& binding.y() == y && binding.z() == z) {
				iterator.remove();
				removed = true;
			}
		}
		if (removed) {
			setDirty();
		}
		return removed;
	}

	public boolean unbindStation(UUID campId, Facility facility) {
		if (campId == null || facility == null) {
			return false;
		}
		boolean removed = stationBindings.remove(new BindingKey(campId, facility)) != null;
		if (removed) {
			setDirty();
		}
		return removed;
	}

	private boolean installBinding(StationBinding binding) {
		BindingKey key = new BindingKey(binding.campId(), binding.facility());
		if (stationBindings.containsKey(key)) {
			return false;
		}
		for (StationBinding existing : stationBindings.values()) {
			if (existing.dimension().equals(binding.dimension())
					&& existing.x() == binding.x() && existing.y() == binding.y()
					&& existing.z() == binding.z()) {
				return false;
			}
		}
		stationBindings.put(key, binding);
		return true;
	}

	private List<StationBinding> bindingsView() {
		List<StationBinding> list = new ArrayList<>(stationBindings.values());
		list.sort(java.util.Comparator
				.comparing((StationBinding binding) -> binding.campId().toString())
				.thenComparingInt(binding -> binding.facility().ordinal())
				.thenComparingInt(StationBinding::x)
				.thenComparingInt(StationBinding::y)
				.thenComparingInt(StationBinding::z));
		return list;
	}
}
