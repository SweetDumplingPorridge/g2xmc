package dev.g2xmc.attachment;

import java.util.Objects;
import java.util.Optional;
import java.util.function.ToDoubleFunction;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.g2xmc.registry.G2Components;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/**
 * The attachments mounted on one gun stack: at most one muzzle and one optic.
 *
 * <p>This is the value of the {@code g2xmc:attachments} data component, so it is
 * persisted with the stack and synchronised with it — a gun keeps its
 * attachments through inventory moves, world reloads and dimension changes, and
 * the client sees the same value the server resolved the shot with.
 *
 * <p><b>Empty is the baseline.</b> {@link #EMPTY} carries no fields at all (the
 * codec writes nothing, exactly like a stack that never had the component), and
 * both effect lookups then return {@code 1.0}. Multiplying by {@code 1.0} is
 * exact in IEEE-754, so a gun with no attachments resolves to the same noise,
 * cone and damage numbers it did before this component existed.
 *
 * <p><b>Illegal combinations.</b> An id that this build does not know, or that
 * belongs to the other slot, is refused in two places: the codec rejects it with
 * a {@link DataResult} error (so a hand-edited save or a packet cannot install
 * it), and {@link #with} throws, which is the programmatic guard the future
 * install UI (S4-4) has to go through. The effect lookups additionally ignore a
 * mis-filed id, so even a record built directly with the canonical constructor
 * cannot apply its bonus to the wrong slot.
 *
 * @param muzzle the id mounted in {@link AttachmentSlot#MUZZLE}, if any
 * @param optic  the id mounted in {@link AttachmentSlot#OPTIC}, if any
 */
public record WeaponAttachments(Optional<Identifier> muzzle, Optional<Identifier> optic) {
	/** No attachments: the numbers every gun had before S4. */
	public static final WeaponAttachments EMPTY = new WeaponAttachments(Optional.empty(), Optional.empty());

	/**
	 * Persistence codec. Field names are {@code muzzle} / {@code optic};
	 * an absent field decodes to {@link Optional#empty()}, so a stack saved
	 * without attachments and a stack saved as {@code EMPTY} are the same value.
	 */
	public static final Codec<WeaponAttachments> CODEC = RecordCodecBuilder.<WeaponAttachments>create(
			instance -> instance.group(
					Identifier.CODEC.optionalFieldOf("muzzle").forGetter(WeaponAttachments::muzzle),
					Identifier.CODEC.optionalFieldOf("optic").forGetter(WeaponAttachments::optic))
				.apply(instance, WeaponAttachments::new))
			.validate(WeaponAttachments::checked);

	/** Network codec: two presence flags, then the ids that are present. */
	public static final StreamCodec<RegistryFriendlyByteBuf, WeaponAttachments> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.<ByteBuf, Identifier>optional(Identifier.STREAM_CODEC), WeaponAttachments::muzzle,
			ByteBufCodecs.<ByteBuf, Identifier>optional(Identifier.STREAM_CODEC), WeaponAttachments::optic,
			WeaponAttachments::new);

	public WeaponAttachments {
		Objects.requireNonNull(muzzle, "muzzle");
		Objects.requireNonNull(optic, "optic");
	}

	/** The attachments on {@code stack}, or {@link #EMPTY} when it has none. */
	public static WeaponAttachments of(ItemStack stack) {
		return stack.getOrDefault(G2Components.ATTACHMENTS, EMPTY);
	}

	/** The id mounted in {@code slot}, if any. */
	public Optional<Identifier> get(AttachmentSlot slot) {
		return switch (slot) {
			case MUZZLE -> this.muzzle;
			case OPTIC -> this.optic;
		};
	}

	public boolean isEmpty() {
		return this.muzzle.isEmpty() && this.optic.isEmpty();
	}

	/**
	 * Mounts {@code id} in {@code slot}, replacing whatever was there.
	 *
	 * @throws IllegalArgumentException when the id is unknown to this build or
	 *                                  belongs to a different slot
	 */
	public WeaponAttachments with(AttachmentSlot slot, Identifier id) {
		Attachment definition = Attachments.byId(id);
		if (definition == null) {
			throw new IllegalArgumentException("unknown attachment " + id);
		}
		if (definition.slot() != slot) {
			throw new IllegalArgumentException("attachment " + id + " fits " + definition.slot()
					+ ", not " + slot);
		}
		return switch (slot) {
			case MUZZLE -> new WeaponAttachments(Optional.of(id), this.optic);
			case OPTIC -> new WeaponAttachments(this.muzzle, Optional.of(id));
		};
	}

	/** Unmounts whatever sits in {@code slot}; unmounting an empty slot is a no-op. */
	public WeaponAttachments without(AttachmentSlot slot) {
		return switch (slot) {
			case MUZZLE -> new WeaponAttachments(Optional.empty(), this.optic);
			case OPTIC -> new WeaponAttachments(this.muzzle, Optional.empty());
		};
	}

	/**
	 * Factor on a shot's {@code NoiseBus} loudness: the mounted suppressor's
	 * value, or {@code 1.0}. Only the muzzle is read — an optic can never make a
	 * gun quieter.
	 */
	public double noiseMultiplier() {
		return multiplier(AttachmentSlot.MUZZLE, Attachment::noiseMultiplier);
	}

	/**
	 * Factor on the aimed (ADS) cone half-angle: the mounted scope's value, or
	 * {@code 1.0}. Only the optic is read, and the caller applies it to the ADS
	 * cone alone so hip fire is untouched.
	 */
	public double adsSpreadMultiplier() {
		return multiplier(AttachmentSlot.OPTIC, Attachment::adsSpreadMultiplier);
	}

	private double multiplier(AttachmentSlot slot, ToDoubleFunction<Attachment> knob) {
		Attachment definition = Attachments.byId(get(slot).orElse(null));
		if (definition == null || definition.slot() != slot) {
			// Unknown id, or an id filed under the wrong slot by a direct
			// construction: no effect rather than a wrong effect.
			return Attachment.MAX_MULTIPLIER;
		}
		return knob.applyAsDouble(definition);
	}

	private static DataResult<WeaponAttachments> checked(WeaponAttachments value) {
		for (AttachmentSlot slot : AttachmentSlot.values()) {
			Optional<Identifier> id = value.get(slot);
			if (id.isEmpty()) {
				continue;
			}
			Attachment definition = Attachments.byId(id.get());
			if (definition == null) {
				return DataResult.error(() -> "unknown attachment " + id.get());
			}
			if (definition.slot() != slot) {
				return DataResult.error(() -> "attachment " + id.get() + " fits "
						+ definition.slot() + ", not " + slot);
			}
		}
		return DataResult.success(value);
	}
}
