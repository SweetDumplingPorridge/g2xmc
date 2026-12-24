package dev.g2xmc.combat;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.data.GameplayData;
import dev.g2xmc.data.WeaponDefinition;
import dev.g2xmc.player.SchemaCompat;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStack;
import java.util.List;

/**
 * One owned gun instance. Identity, model, origin, attachments and dismantled
 * parts live here; the magazine and per-model reserve live in the owning
 * {@link WeaponLoadout}, addressed by this instance.
 *
 * <p>A gun that is still independent of any loadout may carry temporary values
 * for tests ({@link #setMagazine(int)} / {@link #setReserve(AmmoReserve)}).
 * Once bound, those reads and writes go through the loadout. Persistence never
 * writes ammunition: equipped rounds belong to the slot, reserve to the model.
 */
public final class GunState {
	public enum Origin {
		STARTER, PISTOL, EXCLUSIVE, SEARCH, DEBUG;

		public static final Codec<Origin> CODEC = Codec.STRING.comapFlatMap(
				raw -> {
					if (raw == null || raw.isBlank()) {
						return DataResult.error(() -> "missing gun origin");
					}
					try {
						return DataResult.success(Origin.valueOf(raw.trim().toUpperCase(Locale.ROOT)));
					} catch (IllegalArgumentException error) {
						return DataResult.error(() -> "unknown gun origin: " + raw);
					}
				},
				Origin::name);
	}

	public static final GunState EMPTY = new GunState(null, "", null,
			WeaponAttachments.EMPTY, List.of());

	private static final Set<String> FIELDS = Set.of("id", "model", "origin", "attachments", "parts");

	private static final Codec<GunState> RAW = RecordCodecBuilder.<GunState>create(instance -> instance.group(
			UUIDUtil.CODEC.fieldOf("id").forGetter(GunState::id),
			Codec.STRING.fieldOf("model").forGetter(GunState::model),
			Origin.CODEC.fieldOf("origin").forGetter(GunState::origin),
			WeaponAttachments.CODEC.optionalFieldOf("attachments", WeaponAttachments.EMPTY)
					.forGetter(GunState::attachments),
			ItemStack.OPTIONAL_CODEC.listOf(0, 8).optionalFieldOf("parts", List.of())
					.forGetter(GunState::parts)
	).apply(instance, GunState::fromCodec));

	public static final Codec<GunState> CODEC = SchemaCompat.preservingUnknown(
			WeaponCodecSupport.validated(RAW, GunState::validate), FIELDS,
			GunState::unknownFields, GunState::setUnknownFields);

	private final UUID id;
	private final String model;
	private final Origin origin;
	private WeaponAttachments attachments;
	private List<ItemStack> parts;

	/** Loadout that owns this instance, or {@code null} while it is independent. */
	private WeaponLoadout owner;
	private int pendingMagazine;
	private AmmoReserve pendingReserve = AmmoReserve.EMPTY;
	private boolean pendingReserveSet;
	private Map<String, Dynamic<?>> unknownFields = Map.of();

	private GunState(UUID id, String model, Origin origin, WeaponAttachments attachments,
			List<ItemStack> parts) {
		this.id = id;
		this.model = model == null ? "" : model;
		this.origin = origin;
		this.attachments = attachments == null ? WeaponAttachments.EMPTY : attachments;
		this.parts = parts == null ? List.of() : parts.stream().map(ItemStack::copy).toList();
	}

	private static GunState fromCodec(UUID id, String model, Origin origin, WeaponAttachments attachments,
			List<ItemStack> parts) {
		return new GunState(id, model, origin, attachments, parts);
	}

	/** Debug/test gun of {@code model}: DEBUG origin, empty magazine and reserve. */
	public static GunState create(String model) {
		return create(model, Origin.DEBUG);
	}

	public static GunState create(String model, Origin origin) {
		Objects.requireNonNull(model, "model");
		Objects.requireNonNull(origin, "origin");
		if (GameplayData.weapon(model) == null) {
			throw new IllegalArgumentException("no weapon definition for '" + model + "'");
		}
		return new GunState(UUID.randomUUID(), model, origin, WeaponAttachments.EMPTY,
				List.of());
	}

	static DataResult<GunState> validate(GunState state) {
		if (state == null || state.isEmpty() || state.id == null) {
			return DataResult.error(() -> "empty gun cannot be persisted");
		}
		if (state.model == null || state.model.isBlank()) {
			return DataResult.error(() -> "gun is missing a weapon model");
		}
		if (GameplayData.weapon(state.model) == null) {
			return DataResult.error(() -> "unknown weapon model: " + state.model);
		}
		if (state.origin == null) {
			return DataResult.error(() -> "gun is missing an origin");
		}
		if (state.attachments == null || state.parts == null) {
			return DataResult.error(() -> "gun components must not be null");
		}
		return DataResult.success(state);
	}

	public boolean isEmpty() {
		return id == null;
	}

	public UUID id() {
		return id;
	}

	public String model() {
		return model;
	}

	public Origin origin() {
		return origin;
	}

	public WeaponDefinition definition() {
		return isEmpty() ? null : GameplayData.weapon(model);
	}

	/** Rounds loaded in the owning loadout slot, or the pending test value. */
	public int magazine() {
		if (isEmpty()) {
			return 0;
		}
		if (owner == null) {
			return pendingMagazine;
		}
		int slot = owner.slotOf(id);
		return slot < 0 ? 0 : owner.magazineAt(slot);
	}

	public void setMagazine(int rounds) {
		requireMutable();
		int value = Math.max(0, rounds);
		if (owner != null) {
			int slot = owner.slotOf(id);
			if (slot >= 0) {
				owner.setMagazineAt(slot, value);
				return;
			}
			pendingMagazine = value;
			return;
		}
		pendingMagazine = value;
	}

	/** Per-model reserve shared by every gun of the same model in the loadout. */
	public int loadedForModel(boolean finiteOnly) {
		return owner == null ? magazine() : owner.loaded(model, finiteOnly);
	}

	public int equippedSlot() {
		return owner == null ? -1 : owner.slotOf(id);
	}

	public AmmoReserve reserve() {
		if (isEmpty()) {
			return AmmoReserve.EMPTY;
		}
		if (owner != null) {
			return owner.reserveFor(model);
		}
		return pendingReserve;
	}

	public void setReserve(AmmoReserve reserve) {
		requireMutable();
		AmmoReserve value = reserve == null ? AmmoReserve.EMPTY : reserve;
		if (owner != null) {
			owner.setReserveFor(model, value);
			return;
		}
		pendingReserve = value;
		pendingReserveSet = true;
	}

	public WeaponAttachments attachments() {
		return attachments;
	}

	public void setAttachments(WeaponAttachments attachments) {
		requireMutable();
		this.attachments = attachments == null ? WeaponAttachments.EMPTY : attachments;
	}

	public List<ItemStack> parts() {
		return parts.stream().map(ItemStack::copy).toList();
	}

	public void setParts(List<ItemStack> parts) {
		requireMutable();
		this.parts = parts == null ? List.of() : parts.stream().map(ItemStack::copy).toList();
	}

	/** Snapshot copy with the current magazine/reserve values, independent of any loadout. */
	public GunState copy() {
		if (isEmpty()) {
			return EMPTY;
		}
		GunState copy = new GunState(id, model, origin, attachments, parts);
		copy.unknownFields = unknownFields;
		copy.pendingMagazine = magazine();
		AmmoReserve snapshot = reserve();
		copy.pendingReserve = snapshot;
		copy.pendingReserveSet = pendingReserveSet || !snapshot.isEmpty();
		return copy;
	}

	/** Copy of the persisted identity and contents only, with no pending ammunition. */
	GunState copyPersistent() {
		GunState copy = new GunState(id, model, origin, attachments, parts);
		copy.unknownFields = unknownFields;
		return copy;
	}

	/** Refreshes persisted contents on an armory member from an edited snapshot. */
	void copyPersistentFrom(GunState source) {
		if (isEmpty() || source == null || source.isEmpty()) {
			return;
		}
		this.attachments = source.attachments;
		this.parts = source.parts;
		this.unknownFields = source.unknownFields;
	}

	private void requireMutable() {
		if (isEmpty()) {
			throw new UnsupportedOperationException("the empty gun is immutable");
		}
	}

	WeaponLoadout owner() {
		return owner;
	}

	void bind(WeaponLoadout loadout) {
		if (!isEmpty() && loadout != null) {
			this.owner = loadout;
		}
	}

	void release() {
		this.owner = null;
		this.pendingMagazine = 0;
		this.pendingReserve = AmmoReserve.EMPTY;
		this.pendingReserveSet = false;
	}

	int pendingMagazine() {
		return pendingMagazine;
	}

	void clearPendingMagazine() {
		this.pendingMagazine = 0;
	}

	boolean pendingReserveSet() {
		return pendingReserveSet;
	}

	AmmoReserve pendingReserve() {
		return pendingReserve;
	}

	void clearPendingReserve() {
		this.pendingReserve = AmmoReserve.EMPTY;
		this.pendingReserveSet = false;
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
		if (!(other instanceof GunState that)) {
			return false;
		}
		if (isEmpty() || that.isEmpty()) {
			return isEmpty() && that.isEmpty();
		}
		return Objects.equals(id, that.id)
				&& model.equals(that.model)
				&& origin == that.origin
				&& Objects.equals(attachments, that.attachments)
				&& ItemStack.listMatches(parts, that.parts)
				&& unknownFields.equals(that.unknownFields);
	}

	@Override
	public int hashCode() {
		if (isEmpty()) {
			return 0;
		}
		return Objects.hash(id, model, origin, attachments, ItemStack.hashStackList(parts), unknownFields);
	}

	@Override
	public String toString() {
		return isEmpty() ? "GunState[EMPTY]"
				: "GunState[id=" + id + ", model=" + model + ", origin=" + origin + "]";
	}
}
