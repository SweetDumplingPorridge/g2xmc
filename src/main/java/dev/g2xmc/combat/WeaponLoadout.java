package dev.g2xmc.combat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.player.SchemaCompat;
import net.minecraft.world.item.ItemStack;

/**
 * Weapon slots that live outside the inventory: two main weapons, one sidearm
 * and one melee weapon.
 *
 * <p>Slots 0–2 reference gun instances in {@link #armory()}; slot 3 holds the
 * melee {@link ItemStack}. The loadout itself stores the three slot references,
 * the three slot magazines, the player's per-model reserves and the melee item.
 * Mutating methods ({@link #equip(int, GunState)}, {@link #store(int)}) update
 * this instance in place; {@link #with(int, GunState)} and
 * {@link #withMelee(ItemStack)} return independent copies for tests.
 */
public final class WeaponLoadout {
	/** Total number of slots: two main weapons, one sidearm, one melee. */
	public static final int SIZE = 4;
	/** First main-weapon slot index. */
	public static final int MAIN_FIRST = 0;
	/** How many main-weapon slots exist (0–2 main weapons). */
	public static final int MAIN_COUNT = 2;
	/** The fixed sidearm slot. */
	public static final int SIDEARM = 2;
	/** The melee slot; its swap time reuses vanilla {@code attack_speed}. */
	public static final int MELEE = 3;
	/** Number of gun slots (0–2); the melee slot is separate. */
	public static final int GUN_SLOTS = 3;

	private static final Set<String> FIELDS = Set.of("armory", "slots", "magazines", "reserves", "melee");

	private static final Codec<Optional<UUID>> SLOT_ID =
			Codec.STRING.comapFlatMap(WeaponLoadout::decodeSlotId, WeaponLoadout::encodeSlotId);

	public static final Codec<List<Optional<UUID>>> SLOTS_CODEC =
			SLOT_ID.listOf().comapFlatMap(WeaponLoadout::checkSlotCount, Function.identity());

	private static final Codec<List<Integer>> MAGAZINES_CODEC =
			Codec.intRange(0, Integer.MAX_VALUE).listOf()
					.comapFlatMap(WeaponLoadout::checkMagazineCount, Function.identity());

	private static final Codec<WeaponLoadout> RAW = RecordCodecBuilder.<WeaponLoadout>create(instance -> instance.group(
			Armory.CODEC.optionalFieldOf("armory", Armory.empty()).forGetter(WeaponLoadout::armory),
			SLOTS_CODEC.optionalFieldOf("slots", List.<Optional<UUID>>of()).forGetter(WeaponLoadout::encodedSlots),
			MAGAZINES_CODEC.optionalFieldOf("magazines", List.<Integer>of())
					.forGetter(WeaponLoadout::encodedMagazines),
			Codec.unboundedMap(Codec.STRING, AmmoReserve.CODEC)
					.optionalFieldOf("reserves", Map.<String, AmmoReserve>of())
					.forGetter(WeaponLoadout::encodedReserves),
			ItemStack.OPTIONAL_CODEC.optionalFieldOf("melee", ItemStack.EMPTY)
					.forGetter(WeaponLoadout::encodedMelee)
	).apply(instance, WeaponLoadout::fromCodec));

	public static final Codec<WeaponLoadout> CODEC = SchemaCompat.preservingUnknown(
			WeaponCodecSupport.validated(RAW, WeaponLoadout::validate), FIELDS,
			WeaponLoadout::unknownFields, WeaponLoadout::setUnknownFields);

	private final Armory armory;
	private final UUID[] slotIds = new UUID[GUN_SLOTS];
	private final int[] magazines = new int[GUN_SLOTS];
	private final Map<String, AmmoReserve> reserves = new LinkedHashMap<>();
	private CompanionGun issued;

	public boolean onLoan(UUID id) {
		return issued != null && issued.id().equals(id);
	}

	int committed(String model) {
		return issued != null && issued.model().equals(model) ? issued.remaining() : 0;
	}

	boolean issue(CompanionGun loan) {
		if (issued != null || slotOf(loan.id()) >= 0 || armory.find(loan.id()).isEmpty()) return false;
		var after = reserveFor(loan.model()).withdraw(AmmoKind.DEF, loan.remaining());
		if (after == null) return false;
		putReserve(loan.model(), after);
		issued = loan;
		return true;
	}

	void release(CompanionGun loan) {
		if (loan != issued || issued == null) return;
		putReserve(loan.model(), returned(loan));
		issued = null;
	}

	private AmmoReserve returned(CompanionGun loan) {
		var pool = reserveFor(loan.model());
		return pool.withCount(AmmoKind.DEF, Math.addExact(pool.count(AmmoKind.DEF), loan.remaining()));
	}
	private ItemStack melee = ItemStack.EMPTY;
	/** Fields of a newer schema, preserved so a save cannot downgrade them away. */
	private Map<String, Dynamic<?>> unknownFields = Map.of();

	private WeaponLoadout(Armory sourceArmory, List<Optional<UUID>> slotRefs, List<Integer> slotMagazines,
			Map<String, AmmoReserve> sourceReserves, ItemStack melee) {
		this.armory = new Armory();
		this.armory.attach(this);
		for (int i = 0; i < GUN_SLOTS; i++) {
			if (slotRefs != null && i < slotRefs.size()) {
				Optional<UUID> ref = slotRefs.get(i);
				this.slotIds[i] = ref == null ? null : ref.orElse(null);
			}
			if (slotMagazines != null && i < slotMagazines.size()) {
				Integer value = slotMagazines.get(i);
				this.magazines[i] = value == null ? 0 : value;
			}
		}
		if (sourceReserves != null) {
			for (Map.Entry<String, AmmoReserve> entry : sourceReserves.entrySet()) {
				if (entry.getKey() != null && entry.getValue() != null) {
					this.reserves.put(entry.getKey(), entry.getValue());
				}
			}
		}
		this.melee = melee == null || melee.isEmpty() ? ItemStack.EMPTY : melee.copy();
		if (sourceArmory != null) {
			this.armory.copyStateFrom(sourceArmory);
		}
	}

	private static WeaponLoadout fromCodec(Armory armory, List<Optional<UUID>> slots, List<Integer> mags,
			Map<String, AmmoReserve> reserves, ItemStack melee) {
		return new WeaponLoadout(armory, slots, mags, reserves, melee);
	}

	public static WeaponLoadout empty() {
		return new WeaponLoadout(null, List.of(), List.of(), Map.of(), ItemStack.EMPTY);
	}

	private static DataResult<Optional<UUID>> decodeSlotId(String raw) {
		if (raw == null || raw.isEmpty()) {
			return DataResult.success(Optional.empty());
		}
		try {
			return DataResult.success(Optional.of(UUID.fromString(raw)));
		} catch (IllegalArgumentException error) {
			return DataResult.error(() -> "invalid gun reference id: " + raw);
		}
	}

	private static String encodeSlotId(Optional<UUID> id) {
		return id == null || id.isEmpty() ? "" : id.get().toString();
	}

	private static DataResult<List<Optional<UUID>>> checkSlotCount(List<Optional<UUID>> slots) {
		return slots != null && slots.size() <= GUN_SLOTS
				? DataResult.success(slots)
				: DataResult.error(() -> "weapon loadout has too many slot references");
	}

	private static DataResult<List<Integer>> checkMagazineCount(List<Integer> mags) {
		return mags != null && mags.size() <= GUN_SLOTS
				? DataResult.success(mags)
				: DataResult.error(() -> "weapon loadout has too many magazines");
	}

	private static DataResult<WeaponLoadout> validate(WeaponLoadout loadout) {
		if (loadout == null || loadout.armory == null || loadout.melee == null) {
			return DataResult.error(() -> "weapon loadout is incomplete");
		}
		Set<UUID> seen = new HashSet<>();
		for (int slot = 0; slot < GUN_SLOTS; slot++) {
			final int index = slot;
			UUID id = loadout.slotIds[slot];
			if (id == null) {
				if (loadout.magazines[slot] != 0) {
					return DataResult.error(() -> "slot " + index + " has a magazine without a gun");
				}
				continue;
			}
			if (!seen.add(id)) {
				return DataResult.error(() -> "the same gun occupies more than one weapon slot");
			}
			if (loadout.armory.find(id).isEmpty()) {
				return DataResult.error(() -> "unknown gun reference " + id + " in slot " + index);
			}
			if (loadout.magazines[slot] < 0) {
				return DataResult.error(() -> "negative magazine in slot " + index);
			}
		}
		for (GunState gun : loadout.armory.guns()) {
			DataResult<GunState> checked = GunState.validate(gun);
			if (checked.error().isPresent()) {
				String message = checked.error().get().message();
				return DataResult.error(() -> message);
			}
		}
		for (Map.Entry<String, AmmoReserve> entry : loadout.reserves.entrySet()) {
			String model = entry.getKey();
			if (model == null || model.isBlank() || GameplayData.weapon(model) == null) {
				return DataResult.error(() -> "unknown weapon model in reserve: " + model);
			}
			if (entry.getValue() == null) {
				return DataResult.error(() -> "missing reserve for " + model);
			}
		}
		return DataResult.success(loadout);
	}

	public List<Optional<UUID>> encodedSlots() {
		if (slotIds[0] == null && slotIds[1] == null && slotIds[2] == null) {
			return List.of();
		}
		List<Optional<UUID>> result = new ArrayList<>(GUN_SLOTS);
		for (int i = 0; i < GUN_SLOTS; i++) {
			result.add(Optional.ofNullable(slotIds[i]));
		}
		return result;
	}

	private List<Integer> encodedMagazines() {
		if (magazines[0] == 0 && magazines[1] == 0 && magazines[2] == 0) {
			return List.of();
		}
		return List.of(magazines[0], magazines[1], magazines[2]);
	}

	private Map<String, AmmoReserve> encodedReserves() {
		// Entities and deployments never persist. Write precisely the state after a recall
		// in this same profile snapshot, even for autosave during a reload or crash.
		if (issued == null || issued.remaining() == 0) return reserves.isEmpty() ? Map.of() : new LinkedHashMap<>(reserves);
		var saved = new LinkedHashMap<>(reserves);
		saved.put(issued.model(), returned(issued));
		return saved;
	}

	private ItemStack encodedMelee() {
		return melee.isEmpty() ? ItemStack.EMPTY : melee.copy();
	}

	public Armory armory() {
		return armory;
	}

	public GunState get(int slot) {
		if (slot < 0 || slot >= GUN_SLOTS) {
			return GunState.EMPTY;
		}
		UUID ref = slotIds[slot];
		if (ref == null) {
			return GunState.EMPTY;
		}
		GunState gun = armory.find(ref);
		return gun == null ? GunState.EMPTY : gun;
	}

	public ItemStack melee() {
		return melee.isEmpty() ? ItemStack.EMPTY : melee.copy();
	}

	public void setMelee(ItemStack stack) {
		this.melee = stack == null || stack.isEmpty() ? ItemStack.EMPTY : stack.copy();
	}

	public boolean occupied(int slot) {
		if (slot == MELEE) {
			return !melee.isEmpty();
		}
		if (slot < 0 || slot >= GUN_SLOTS) {
			return false;
		}
		UUID ref = slotIds[slot];
		return ref != null && !armory.find(ref).isEmpty();
	}

	public int slotOf(UUID id) {
		if (id == null) {
			return -1;
		}
		for (int slot = 0; slot < GUN_SLOTS; slot++) {
			if (id.equals(slotIds[slot])) {
				return slot;
			}
		}
		return -1;
	}

	/**
	 * Moves {@code gun} into {@code slot} in place. A gun already carried in
	 * another slot is moved (its magazine follows); a different gun displaced from
	 * the target slot stays in the armory and its finite magazine returns to the
	 * per-model reserve. Returns {@code this} for callers that rebind the field.
	 */
	public WeaponLoadout equip(int slot, GunState gun) {
		if (slot < 0 || slot >= GUN_SLOTS) {
			return this;
		}
		if (gun == null || gun.isEmpty()) {
			store(slot);
			return this;
		}
		if (onLoan(gun.id())) return this;
		GunState member = armory.find(gun.id());
		int source = member.isEmpty() ? -1 : slotOf(member.id());
		if (source == slot) {
			member.clearPendingMagazine();
			return this;
		}
		UUID targetId = slotIds[slot];
		if (targetId != null && (member.isEmpty() || !targetId.equals(member.id()))) {
			unloadSlot(slot);
		}
		if (member.isEmpty()) {
			armory.add(gun);
			member = armory.find(gun.id());
			if (member.isEmpty()) {
				return this;
			}
			source = -1;
		}
		int carried;
		if (source >= 0) {
			// Moving between sidearm and main slots must not turn an
			// unlimited magazine into finite ammunition.
			if (source == SIDEARM || slot == SIDEARM) unloadSlot(source);
			carried = magazines[source];
			slotIds[source] = null;
			magazines[source] = 0;
		} else {
			carried = Math.max(0, member.pendingMagazine());
			member.clearPendingMagazine();
		}
		slotIds[slot] = member.id();
		magazines[slot] = carried;
		member.bind(this);
		return this;
	}

	/**
	 * Stows the gun in {@code slot}: the reference leaves the slot, the gun stays
	 * in the armory, and a finite magazine is returned to the per-model reserve.
	 * Unlimited rounds (sidearm slot, or an infinite weapon's DEF rounds) are not
	 * converted into the finite pool.
	 */
	public void store(int slot) {
		if (slot < 0 || slot >= GUN_SLOTS || slotIds[slot] == null) {
			return;
		}
		unloadSlot(slot);
		slotIds[slot] = null;
		magazines[slot] = 0;
	}

	/** Returns a copy with one slot replaced; used by tests and explicit snapshots. */
	public WeaponLoadout with(int slot, GunState gun) {
		if (slot < 0 || slot >= GUN_SLOTS) {
			return this;
		}
		WeaponLoadout copy = testCopy();
		if (gun == null || gun.isEmpty()) {
			copy.store(slot);
			return copy;
		}
		GunState existing = copy.armory.find(gun.id());
		if (existing.isEmpty()) {
			GunState added = gun.copy();
			copy.store(slot);
			copy.armory.add(added);
			existing = copy.armory.find(gun.id());
			if (existing.isEmpty()) {
				return copy;
			}
		}
		if (existing != gun) {
			existing.copyPersistentFrom(gun);
			if (gun.pendingReserveSet()) {
				copy.putReserve(existing.model(), gun.pendingReserve());
			}
		}
		int sourceSlot = copy.slotOf(existing.id());
		copy.equip(slot, existing);
		boolean crossesSidearm = sourceSlot >= 0
				&& (sourceSlot == SIDEARM) != (slot == SIDEARM);
		if (!crossesSidearm && copy.slotOf(existing.id()) == slot) {
			copy.magazines[slot] = Math.max(0, gun.magazine());
		}
		return copy;
	}

	/** Returns a copy with a different melee stack; used by tests and snapshots. */
	public WeaponLoadout withMelee(ItemStack stack) {
		WeaponLoadout copy = testCopy();
		copy.setMelee(stack);
		return copy;
	}

	private WeaponLoadout testCopy() {
		WeaponLoadout copy = new WeaponLoadout(null, null, null, null, ItemStack.EMPTY);
		copy.armory.copyStateFrom(this.armory);
		System.arraycopy(slotIds, 0, copy.slotIds, 0, GUN_SLOTS);
		System.arraycopy(magazines, 0, copy.magazines, 0, GUN_SLOTS);
		copy.reserves.clear();
		copy.reserves.putAll(this.reserves);
		copy.melee = this.melee.isEmpty() ? ItemStack.EMPTY : this.melee.copy();
		copy.unknownFields = this.unknownFields;
		return copy;
	}

	int magazineAt(int slot) {
		return slot < 0 || slot >= GUN_SLOTS ? 0 : magazines[slot];
	}

	void setMagazineAt(int slot, int rounds) {
		if (slot >= 0 && slot < GUN_SLOTS) {
			magazines[slot] = Math.max(0, rounds);
		}
	}

	int loaded(String model, boolean finiteOnly) {
		int rounds = 0;
		for (int slot = 0; slot < GUN_SLOTS; slot++) {
			GunState gun = get(slot);
			if (!gun.isEmpty() && gun.model().equals(model)
					&& (!finiteOnly || !WeaponReserve.unlimited(gun.definition(), slot, gun))) {
				rounds += magazines[slot];
			}
		}
		return rounds;
	}

	AmmoReserve reserveFor(String model) {
		return model == null ? AmmoReserve.EMPTY : reserves.getOrDefault(model, AmmoReserve.EMPTY);
	}

	void setReserveFor(String model, AmmoReserve reserve) {
		putReserve(model, reserve);
	}

	void adoptPending(GunState gun) {
		if (gun == null || gun.isEmpty() || !gun.pendingReserveSet()) {
			return;
		}
		putReserve(gun.model(), gun.pendingReserve());
		gun.clearPendingReserve();
	}

	private void putReserve(String model, AmmoReserve reserve) {
		if (model == null) {
			return;
		}
		if (reserve == null || reserve.equals(AmmoReserve.EMPTY)) {
			reserves.remove(model);
		} else {
			reserves.put(model, reserve);
		}
	}

	void detachGun(UUID id, GunState gun) {
		int slot = slotOf(id);
		if (slot < 0) {
			return;
		}
		int rounds = magazines[slot];
		slotIds[slot] = null;
		magazines[slot] = 0;
		if (rounds > 0 && gun != null && !gun.isEmpty()) {
			unloadRounds(gun, slot, rounds);
		}
	}

	private void unloadSlot(int slot) {
		if (slot < 0 || slot >= GUN_SLOTS) {
			return;
		}
		int rounds = magazines[slot];
		magazines[slot] = 0;
		if (rounds <= 0) {
			return;
		}
		GunState gun = get(slot);
		if (!gun.isEmpty()) {
			unloadRounds(gun, slot, rounds);
		}
	}

	private void unloadRounds(GunState gun, int slot, int rounds) {
		if (gun == null || gun.isEmpty() || rounds <= 0) {
			return;
		}
		String model = gun.model();
		WeaponDefinition def = GameplayData.weapon(model);
		if (def == null) {
			return;
		}
		AmmoReserve reserve = reserves.getOrDefault(model, AmmoReserve.EMPTY);
		AmmoKind active = reserve.active();
		boolean unlimited = active == AmmoKind.DEF
				&& (slot == SIDEARM
						|| GameplayData.economyRules().reserve().infiniteWeapons().contains(model));
		if (unlimited) {
			return;
		}
		// This is a transfer of rounds already owned. Capacity limits new
		// purchases, never destroys rounds when a bonus expires.
		AmmoReserve updated = reserve.withCount(active, Math.addExact(reserve.count(active), rounds));
		if (!updated.equals(reserve)) {
			putReserve(model, updated);
		}
	}

	/** Index of the first occupied slot (including melee), or -1. */
	public int firstOccupied() {
		for (int slot = 0; slot < SIZE; slot++) {
			if (occupied(slot)) {
				return slot;
			}
		}
		return -1;
	}

	/** True when {@code slot} is one of the two main-weapon slots. */
	public static boolean isMain(int slot) {
		return slot >= MAIN_FIRST && slot < MAIN_FIRST + MAIN_COUNT;
	}

	public int mainWeaponCount() {
		int count = 0;
		for (int i = MAIN_FIRST; i < MAIN_FIRST + MAIN_COUNT; i++) {
			if (occupied(i)) {
				count++;
			}
		}
		return count;
	}

	public int nextOccupied(int current) {
		return nextOccupied(current, false);
	}

	public int nextOccupied(int current, boolean reverse) {
		int start = current < 0 ? (reverse ? 0 : -1) : current;
		for (int step = 1; step <= SIZE; step++) {
			int candidate = Math.floorMod(start + (reverse ? -step : step), SIZE);
			if (occupied(candidate)) {
				return candidate;
			}
		}
		return -1;
	}

	public Set<String> unknownFieldNames() {
		return unknownFields.keySet();
	}

	Map<String, Dynamic<?>> unknownFields() {
		return unknownFields;
	}

	void setUnknownFields(Map<String, Dynamic<?>> fields) {
		unknownFields = fields == null ? Map.of() : Map.copyOf(fields);
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof WeaponLoadout that)) {
			return false;
		}
		return armory.equals(that.armory)
				&& Arrays.equals(slotIds, that.slotIds)
				&& Arrays.equals(magazines, that.magazines)
				&& reserves.equals(that.reserves)
				&& sameStack(melee, that.melee)
				&& unknownFields.equals(that.unknownFields);
	}

	private static boolean sameStack(ItemStack first, ItemStack second) {
		boolean firstEmpty = first == null || first.isEmpty();
		boolean secondEmpty = second == null || second.isEmpty();
		if (firstEmpty || secondEmpty) {
			return firstEmpty && secondEmpty;
		}
		return ItemStack.matches(first, second);
	}

	@Override
	public int hashCode() {
		int result = Objects.hash(armory, reserves, unknownFields);
		result = 31 * result + Arrays.hashCode(slotIds);
		result = 31 * result + Arrays.hashCode(magazines);
		result = 31 * result + (melee == null || melee.isEmpty() ? 0
				: Objects.hash(melee.getItem(), melee.getCount()));
		return result;
	}

	@Override
	public String toString() {
		return "WeaponLoadout[armory=" + armory.guns().size() + " guns, slots="
				+ Arrays.toString(slotIds) + ", magazines=" + Arrays.toString(magazines)
				+ ", melee=" + (melee.isEmpty() ? "empty" : melee.getItem())
				+ ", unknownFields=" + unknownFields.keySet() + "]";
	}
}
