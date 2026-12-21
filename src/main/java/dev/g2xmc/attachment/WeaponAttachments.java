package dev.g2xmc.attachment;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToDoubleFunction;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.g2xmc.player.SchemaCompat;
import dev.g2xmc.registry.G2Components;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * The attachment state of one gun stack. All eight decoded slots coexist.
 *
 * <p>Persistence keeps the legacy {@code muzzle}/{@code optic} keys and adds
 * {@code laser}/{@code grip}/{@code knife}/{@code butt}/{@code mag}/{@code tripod}.
 * Keys this build does not own are retained verbatim through
 * {@link SchemaCompat}, so loading and saving an older or newer stack does not
 * erase them.
 *
 * <p>The legacy two-identifier constructor remains available for old fixtures.
 * Known definitions are still checked against their slot. Unknown ids and
 * numeric decoded-table references are persisted as state only and grant no
 * effect; effect lookups continue to resolve only real definitions.
 *
 * <p>Network format is versioned with a magic first byte because the old
 * two-field stream had no version marker. Decoding still accepts the old
 * {@code muzzle}, {@code optic} layout.
 */
public final class WeaponAttachments {
	private static final int WIRE_MAGIC = 0x47;
	private static final int WIRE_SLOT_COUNT = 8;

	private static final Set<String> KNOWN_FIELDS = Set.of(
			"laser", "grip", "knife", "butt", "mag", "optic", "muzzle", "tripod");

	private final Optional<Identifier> muzzle;
	private final Optional<Identifier> optic;
	private final Optional<Identifier> laser;
	private final Optional<Identifier> grip;
	private final Optional<Identifier> knife;
	private final Optional<Identifier> butt;
	private final Optional<Identifier> mag;
	private final Optional<Identifier> tripod;

	/** Set only by the persistence decoder; immutable values copied from it keep the map. */
	private Map<String, Dynamic<?>> unknownFields;

	/** No attachments. */
	public static final WeaponAttachments EMPTY =
			new WeaponAttachments(Optional.empty(), Optional.empty());

	private static final Codec<WeaponAttachments> KNOWN_CODEC =
			RecordCodecBuilder.<WeaponAttachments>create(instance -> instance.group(
					Identifier.CODEC.optionalFieldOf("muzzle").forGetter(WeaponAttachments::muzzle),
					Identifier.CODEC.optionalFieldOf("optic").forGetter(WeaponAttachments::optic),
					Identifier.CODEC.optionalFieldOf("laser").forGetter(WeaponAttachments::laser),
					Identifier.CODEC.optionalFieldOf("grip").forGetter(WeaponAttachments::grip),
					Identifier.CODEC.optionalFieldOf("knife").forGetter(WeaponAttachments::knife),
					Identifier.CODEC.optionalFieldOf("butt").forGetter(WeaponAttachments::butt),
					Identifier.CODEC.optionalFieldOf("mag").forGetter(WeaponAttachments::mag),
					Identifier.CODEC.optionalFieldOf("tripod").forGetter(WeaponAttachments::tripod))
					.apply(instance, WeaponAttachments::new))
			.validate(WeaponAttachments::checked);

	/** Persistence codec that preserves unknown keys as their original dynamic value. */
	public static final Codec<WeaponAttachments> CODEC = SchemaCompat.preservingUnknown(
			KNOWN_CODEC, KNOWN_FIELDS,
			WeaponAttachments::unknownFields, WeaponAttachments::setUnknownFields);

	/** Versioned eight-slot stream, with read compatibility for the old two-slot stream. */
	public static final StreamCodec<RegistryFriendlyByteBuf, WeaponAttachments> STREAM_CODEC =
			new StreamCodec<>() {
				@Override
				public WeaponAttachments decode(RegistryFriendlyByteBuf buffer) {
					int first = buffer.readUnsignedByte();
					WeaponAttachments value;

					if (first == WIRE_MAGIC) {
						value = EMPTY;
						for (int code = 0; code < WIRE_SLOT_COUNT; code++) {
							AttachmentSlot slot = AttachmentSlot.byCode(code);
							if (slot == null) {
								throw new DecoderException("Missing attachment slot for wire code " + code);
							}
							value = value.replaceSlot(slot, readOptionalId(buffer));
						}
					} else if (first <= 1) {
						// Pre-WP6 stream: optional muzzle, optional optic.
						Optional<Identifier> oldMuzzle = first == 1
								? Optional.of(readId(buffer))
								: Optional.empty();
						Optional<Identifier> oldOptic = readOptionalId(buffer);
						value = new WeaponAttachments(oldMuzzle, oldOptic);
					} else {
						throw new DecoderException("Unknown attachment wire header " + first);
					}

					return decodedOrRejected(value);
				}

				@Override
				public void encode(RegistryFriendlyByteBuf buffer, WeaponAttachments value) {
					WeaponAttachments checked = encodedOrRejected(value);
					buffer.writeByte(WIRE_MAGIC);
					for (int code = 0; code < WIRE_SLOT_COUNT; code++) {
						AttachmentSlot slot = AttachmentSlot.byCode(code);
						writeOptionalId(buffer, checked.get(slot));
					}
				}
			};

	/** Compatibility constructor for old fixtures: muzzle and optic only. */
	public WeaponAttachments(Optional<Identifier> muzzle, Optional<Identifier> optic) {
		this(muzzle, optic, Optional.empty(), Optional.empty(), Optional.empty(),
				Optional.empty(), Optional.empty(), Optional.empty(), Map.of());
	}

	private WeaponAttachments(Optional<Identifier> muzzle, Optional<Identifier> optic,
			Optional<Identifier> laser, Optional<Identifier> grip, Optional<Identifier> knife,
			Optional<Identifier> butt, Optional<Identifier> mag, Optional<Identifier> tripod) {
		this(muzzle, optic, laser, grip, knife, butt, mag, tripod, Map.of());
	}

	private WeaponAttachments(Optional<Identifier> muzzle, Optional<Identifier> optic,
			Optional<Identifier> laser, Optional<Identifier> grip, Optional<Identifier> knife,
			Optional<Identifier> butt, Optional<Identifier> mag, Optional<Identifier> tripod,
			Map<String, Dynamic<?>> unknownFields) {
		this.muzzle = Objects.requireNonNull(muzzle, "muzzle");
		this.optic = Objects.requireNonNull(optic, "optic");
		this.laser = Objects.requireNonNull(laser, "laser");
		this.grip = Objects.requireNonNull(grip, "grip");
		this.knife = Objects.requireNonNull(knife, "knife");
		this.butt = Objects.requireNonNull(butt, "butt");
		this.mag = Objects.requireNonNull(mag, "mag");
		this.tripod = Objects.requireNonNull(tripod, "tripod");
		this.unknownFields = Map.copyOf(Objects.requireNonNull(unknownFields, "unknownFields"));
	}

	public static WeaponAttachments of(ItemStack stack) {
		return stack.getOrDefault(G2Components.ATTACHMENTS, EMPTY);
	}

	public Optional<Identifier> muzzle() {
		return muzzle;
	}

	public Optional<Identifier> optic() {
		return optic;
	}

	public Optional<Identifier> laser() {
		return laser;
	}

	public Optional<Identifier> grip() {
		return grip;
	}

	public Optional<Identifier> knife() {
		return knife;
	}

	public Optional<Identifier> butt() {
		return butt;
	}

	public Optional<Identifier> mag() {
		return mag;
	}

	public Optional<Identifier> tripod() {
		return tripod;
	}

	public Optional<Identifier> get(AttachmentSlot slot) {
		return switch (slot) {
			case MUZZLE -> muzzle;
			case OPTIC -> optic;
			case LASER -> laser;
			case GRIP -> grip;
			case KNIFE -> knife;
			case BUTT -> butt;
			case MAG -> mag;
			case TRIPOD -> tripod;
		};
	}

	public boolean isEmpty() {
		return muzzle.isEmpty() && optic.isEmpty() && laser.isEmpty() && grip.isEmpty()
				&& knife.isEmpty() && butt.isEmpty() && mag.isEmpty() && tripod.isEmpty();
	}

	/**
	 * Mounts {@code id} in {@code slot}. A known definition must match the slot;
	 * decoded numeric references are state-only and may be stored in any slot
	 * until the catalogue supplies ownership validation.
	 */
	public WeaponAttachments with(AttachmentSlot slot, Identifier id) {
		Objects.requireNonNull(slot, "slot");
		Objects.requireNonNull(id, "attachment id");
		Attachment definition = Attachments.byId(id);
		if (definition == null) {
			if (!Attachments.isValidReference(id)) {
				throw new IllegalArgumentException("unknown attachment " + id);
			}
		} else if (definition.slot() != slot) {
			throw new IllegalArgumentException("attachment " + id + " fits " + definition.slot()
					+ ", not " + slot);
		}
		return replaceSlot(slot, Optional.of(id));
	}

	public WeaponAttachments without(AttachmentSlot slot) {
		Objects.requireNonNull(slot, "slot");
		return replaceSlot(slot, Optional.empty());
	}

	private WeaponAttachments replaceSlot(AttachmentSlot slot, Optional<Identifier> value) {
		return new WeaponAttachments(
				slot == AttachmentSlot.MUZZLE ? value : muzzle,
				slot == AttachmentSlot.OPTIC ? value : optic,
				slot == AttachmentSlot.LASER ? value : laser,
				slot == AttachmentSlot.GRIP ? value : grip,
				slot == AttachmentSlot.KNIFE ? value : knife,
				slot == AttachmentSlot.BUTT ? value : butt,
				slot == AttachmentSlot.MAG ? value : mag,
				slot == AttachmentSlot.TRIPOD ? value : tripod,
				unknownFields);
	}

	public double noiseMultiplier() {
		return multiplier(AttachmentSlot.MUZZLE, Attachment::noiseMultiplier);
	}

	public double adsSpreadMultiplier() {
		return multiplier(AttachmentSlot.OPTIC, Attachment::adsSpreadMultiplier);
	}

	private double multiplier(AttachmentSlot slot, ToDoubleFunction<Attachment> knob) {
		Attachment definition = Attachments.byId(get(slot).orElse(null));
		if (definition == null || definition.slot() != slot) {
			return Attachment.MAX_MULTIPLIER;
		}
		return knob.applyAsDouble(definition);
	}

	private Map<String, Dynamic<?>> unknownFields() {
		return unknownFields;
	}

	private void setUnknownFields(Map<String, Dynamic<?>> fields) {
		this.unknownFields = Map.copyOf(fields);
	}

	private static DataResult<WeaponAttachments> checked(WeaponAttachments value) {
		String rejection = rejection(value);
		return rejection == null ? DataResult.success(value) : DataResult.error(() -> rejection);
	}

	private static String rejection(WeaponAttachments value) {
		for (AttachmentSlot slot : AttachmentSlot.values()) {
			Optional<Identifier> id = value.get(slot);
			if (id.isEmpty()) {
				continue;
			}
			Identifier identifier = id.get();
			Attachment definition = Attachments.byId(identifier);
			if (definition == null) {
				if (!Attachments.isValidReference(identifier)) {
					return "unknown attachment " + identifier;
				}
				continue;
			}
			if (definition.slot() != slot) {
				return "attachment " + identifier + " fits " + definition.slot() + ", not " + slot;
			}
		}
		return null;
	}

	private static WeaponAttachments decodedOrRejected(WeaponAttachments value) {
		String rejection = rejection(value);
		if (rejection != null) {
			throw new DecoderException("Rejected weapon attachments: " + rejection);
		}
		return value;
	}

	private static WeaponAttachments encodedOrRejected(WeaponAttachments value) {
		String rejection = rejection(value);
		if (rejection != null) {
			throw new IllegalStateException("Refusing to send illegal weapon attachments: " + rejection);
		}
		return value;
	}

	private static Identifier readId(RegistryFriendlyByteBuf buffer) {
		return Identifier.STREAM_CODEC.decode(buffer);
	}

	private static Optional<Identifier> readOptionalId(RegistryFriendlyByteBuf buffer) {
		return buffer.readBoolean() ? Optional.of(readId(buffer)) : Optional.empty();
	}

	private static void writeOptionalId(RegistryFriendlyByteBuf buffer, Optional<Identifier> id) {
		buffer.writeBoolean(id.isPresent());
		if (id.isPresent()) {
			Identifier.STREAM_CODEC.encode(buffer, id.get());
		}
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof WeaponAttachments that)) {
			return false;
		}
		return muzzle.equals(that.muzzle) && optic.equals(that.optic)
				&& laser.equals(that.laser) && grip.equals(that.grip)
				&& knife.equals(that.knife) && butt.equals(that.butt)
				&& mag.equals(that.mag) && tripod.equals(that.tripod)
				&& unknownFields.equals(that.unknownFields);
	}

	@Override
	public int hashCode() {
		return Objects.hash(muzzle, optic, laser, grip, knife, butt, mag, tripod, unknownFields);
	}
}
