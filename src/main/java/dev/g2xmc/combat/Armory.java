package dev.g2xmc.combat;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.g2xmc.player.SchemaCompat;

/**
 * Player-owned gun collection. Guns are kept in insertion order (the order they
 * entered the armory), and slots in {@link WeaponLoadout} only reference their
 * ids. The first-open claim marker lives here because it is saved with the same
 * player profile.
 */
public final class Armory {
	private static final Set<String> FIELDS = Set.of("guns", "claimed", "pending_ammo", "preferred_light_pistol");

	private static final Codec<List<GunState>> GUN_LIST = GunState.CODEC.listOf()
			.comapFlatMap(Armory::validateGuns, Function.identity());

	private static final Codec<Armory> RAW = RecordCodecBuilder.<Armory>create(instance -> instance.group(
			GUN_LIST.optionalFieldOf("guns", List.<GunState>of()).forGetter(Armory::guns),
			Codec.BOOL.optionalFieldOf("claimed", false).forGetter(Armory::claimed),
			Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("pending_ammo", 0)
					.forGetter(Armory::pendingAmmo),
			net.minecraft.core.UUIDUtil.CODEC.optionalFieldOf("preferred_light_pistol")
					.forGetter(a -> java.util.Optional.ofNullable(a.preferredLightPistol))
	).apply(instance, Armory::fromCodec));

	public static final Codec<Armory> CODEC = SchemaCompat.preservingUnknown(
			WeaponCodecSupport.validated(RAW, Armory::validate), FIELDS,
			Armory::unknownFields, Armory::setUnknownFields);

	private final Map<UUID, GunState> guns = new LinkedHashMap<>();
	private boolean claimed;
	private int pendingAmmo;
	private UUID preferredLightPistol;
	private WeaponLoadout owner;
	private Map<String, Dynamic<?>> unknownFields = Map.of();

	public Armory() {
	}

	public static Armory empty() {
		return new Armory();
	}

	private static Armory fromCodec(List<GunState> guns, boolean claimed, int pendingAmmo,
			java.util.Optional<UUID> preferred) {
		Armory armory = new Armory();
		for (GunState gun : guns) {
			armory.guns.put(gun.id(), gun);
		}
		armory.claimed = claimed;
		armory.pendingAmmo = Math.max(0, pendingAmmo);
		armory.preferredLightPistol = preferred.orElse(null);
		return armory;
	}

	private static DataResult<List<GunState>> validateGuns(List<GunState> guns) {
		if (guns == null) {
			return DataResult.error(() -> "armory guns must be a list");
		}
		Set<UUID> seen = new HashSet<>();
		for (GunState gun : guns) {
			DataResult<GunState> checked = GunState.validate(gun);
			if (checked.error().isPresent()) {
				String message = checked.error().get().message();
				return DataResult.error(() -> message);
			}
			if (!seen.add(gun.id())) {
				String message = "duplicate gun instance " + gun.id();
				return DataResult.error(() -> message);
			}
		}
		return DataResult.success(guns);
	}

	private static DataResult<Armory> validate(Armory armory) {
		if (armory == null) {
			return DataResult.error(() -> "armory is null");
		}
		if (armory.pendingAmmo < 0) {
			return DataResult.error(() -> "pending armory ammo must not be negative");
		}
		Set<UUID> seen = new HashSet<>();
		for (GunState gun : armory.guns.values()) {
			DataResult<GunState> checked = GunState.validate(gun);
			if (checked.error().isPresent()) {
				String message = checked.error().get().message();
				return DataResult.error(() -> message);
			}
			if (!seen.add(gun.id())) {
				String message = "duplicate gun instance " + gun.id();
				return DataResult.error(() -> message);
			}
		}
		return DataResult.success(armory);
	}

	void attach(WeaponLoadout owner) {
		this.owner = owner;
		for (GunState gun : guns.values()) {
			gun.bind(owner);
			if (owner != null) {
				owner.adoptPending(gun);
			}
		}
	}

	/** Copies the armory contents into this armory and binds every copy to its owner. */
	void copyStateFrom(Armory source) {
		if (source == null) {
			return;
		}
		guns.clear();
		for (GunState gun : source.guns.values()) {
			GunState copy = gun.copyPersistent();
			guns.put(copy.id(), copy);
			copy.bind(owner);
			if (owner != null) {
				owner.adoptPending(copy);
			}
		}
		claimed = source.claimed;
		pendingAmmo = source.pendingAmmo;
		preferredLightPistol = source.preferredLightPistol;
		unknownFields = source.unknownFields;
	}

	public void add(GunState gun) {
		if (gun == null || gun.isEmpty()) {
			return;
		}
		GunState existing = guns.get(gun.id());
		if (existing == gun) {
			return;
		}
		if (existing != null) {
			throw new IllegalArgumentException("duplicate gun instance " + gun.id());
		}
		guns.put(gun.id(), gun);
		gun.bind(owner);
		if (owner != null) {
			owner.adoptPending(gun);
		}
	}

	public void remove(UUID id) {
		if (id == null) {
			return;
		}
		if (owner != null && owner.onLoan(id)) return;
		GunState removed = guns.get(id);
		if (removed == null) {
			return;
		}
		if (owner != null) {
			owner.detachGun(id, removed);
		}
		guns.remove(id);
		if (id.equals(preferredLightPistol)) preferredLightPistol = null;
		removed.release();
	}

	public boolean claimed() {
		return claimed;
	}

	public void markClaimed() {
		claimed = true;
	}

	public UUID preferredLightPistol() {
		return preferredLightPistol;
	}

	void preferLightPistol(UUID id) {
		preferredLightPistol = id;
	}

	public int pendingAmmo() {
		return pendingAmmo;
	}

	public void setPendingAmmo(int rounds) {
		pendingAmmo = Math.max(0, rounds);
	}

	public GunState find(UUID id) {
		if (id == null) {
			return GunState.EMPTY;
		}
		GunState gun = guns.get(id);
		return gun == null ? GunState.EMPTY : gun;
	}

	public List<GunState> guns() {
		return List.copyOf(guns.values());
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
		if (!(other instanceof Armory that)) {
			return false;
		}
		return List.copyOf(guns.values()).equals(List.copyOf(that.guns.values()))
				&& claimed == that.claimed
				&& pendingAmmo == that.pendingAmmo
				&& Objects.equals(preferredLightPistol, that.preferredLightPistol)
				&& unknownFields.equals(that.unknownFields);
	}

	@Override
	public int hashCode() {
		return Objects.hash(List.copyOf(guns.values()), claimed, pendingAmmo, preferredLightPistol, unknownFields);
	}

	@Override
	public String toString() {
		return "Armory[guns=" + guns.size() + ", claimed=" + claimed
				+ ", pendingAmmo=" + pendingAmmo + "]";
	}
}
