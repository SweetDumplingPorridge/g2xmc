package dev.g2xmc.combat;

import dev.g2xmc.net.CombatResourcesPayload;
import io.netty.handler.codec.DecoderException;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;

/**
 * The combat resource bars, as the client needs to see them (B7 HUD).
 *
 * <p>{@link CombatResources} and {@link G2Armor} hold the authoritative pools
 * and are session-scoped server state; this class is the read-only projection
 * plus the wire format that carries it. Keeping the codec here (rather than in
 * {@link CombatResourcesPayload}) means the arithmetic and the bounds checks can
 * be unit-tested: the test classloader has no registry bootstrap, so a payload
 * record whose static initialiser touches {@code G2xmc.id} cannot be loaded
 * there, while this class has no such static state.
 *
 * <h2>What is sent</h2>
 * <ul>
 *   <li>stamina, shield, armour plate, pain: current and maximum, as fractions of
 *       a likely-small number of units;</li>
 * </ul>
 *
 * <p>Deliberately four bars and nothing else (second-round review, PR #20): an
 * earlier revision also carried the fire-rate countdown, but nothing consumed
 * it. Shipping a wire field that no HUD reads is a promise the code does not
 * keep, and folding it into the throttle would either freeze it between floor
 * refreshes or force a packet per shot. It gets its own slice if it is wanted.
 */
public final class Bars {
	private Bars() {
	}

	/** Reads the four pools off a live player. */
	public static CombatResourcesPayload of(ServerPlayer player) {
		return new CombatResourcesPayload(
				sanitise(CombatResources.stamina(player)),
				sanitise(CombatResources.staminaMax(player)),
				sanitise(CombatResources.shield(player)),
				sanitise(CombatResources.shieldMax(player)),
				sanitise(G2Armor.capacity(player)),
				sanitise(G2Armor.maxCapacity(player)),
				sanitise(CombatResources.pain(player)),
				sanitise(CombatResources.painMax(player)));
	}

	/**
	 * Whether this client declared the four-bar channel.
	 *
	 * <p>Note what this can and cannot answer. It reports whether the client
	 * registered {@link CombatResourcesPayload#TYPE}; it says nothing about layout,
	 * which is why the id carries a version and an older preview build (same id,
	 * trailing varint) is kept apart by the id change rather than by this check.
	 * Sending to a client that never declared the channel is the case this guards.
	 */
	public static boolean canSend(ServerPlayer player) {
		return ServerPlayNetworking.canSend(player, CombatResourcesPayload.TYPE);
	}

	/**
	 * Clamps a value into the range the wire format allows.
	 *
	 * <p>Applied on <em>both</em> sides: the server never sends a value the client
	 * would reject, and the client never renders a value the server would not have
	 * sent. {@code NaN} maps to 0 rather than propagating into pixel arithmetic.
	 */
	public static double sanitise(double value) {
		if (Double.isNaN(value)) {
			return 0.0;
		}
		return Math.max(0.0, Math.min(CombatResourcesPayload.MAX_BAR_VALUE, value));
	}

	public static final StreamCodec<RegistryFriendlyByteBuf, CombatResourcesPayload> CODEC =
			net.minecraft.network.protocol.common.custom.CustomPacketPayload.codec(
					Bars::encode, Bars::decode);

	/**
	 * Writes the fixed layout: eight floats, no collection.
	 *
	 * <p>No length prefix and no collection: the field count is fixed by the
	 * protocol, so there is nothing for a hostile peer to make the client
	 * allocate (the SEC-04 lesson is that every decoded number still needs a
	 * range check, which {@link #decode} performs).
	 */
	public static void encode(CombatResourcesPayload payload, RegistryFriendlyByteBuf buffer) {
		buffer.writeFloat((float) sanitise(payload.stamina()));
		buffer.writeFloat((float) sanitise(payload.staminaMax()));
		buffer.writeFloat((float) sanitise(payload.shield()));
		buffer.writeFloat((float) sanitise(payload.shieldMax()));
		buffer.writeFloat((float) sanitise(payload.armour()));
		buffer.writeFloat((float) sanitise(payload.armourMax()));
		buffer.writeFloat((float) sanitise(payload.pain()));
		buffer.writeFloat((float) sanitise(payload.painMax()));
	}

	/**
	 * Reads and validates the fixed layout.
	 *
	 * @throws DecoderException when a bar is negative, not finite or above
	 *                          {@link CombatResourcesPayload#MAX_BAR_VALUE}
	 */
	public static CombatResourcesPayload decode(RegistryFriendlyByteBuf buffer) {
		double[] values = new double[8];
		for (int i = 0; i < values.length; i++) {
			values[i] = readBar(buffer, i);
		}
		return new CombatResourcesPayload(values[0], values[1], values[2], values[3],
				values[4], values[5], values[6], values[7]);
	}

	private static final String[] FIELD_NAMES = {
			"stamina", "stamina_max", "shield", "shield_max", "armour", "armour_max", "pain", "pain_max" };

	private static double readBar(RegistryFriendlyByteBuf buffer, int index) {
		float value = buffer.readFloat();
		if (!Float.isFinite(value) || value < 0.0f || value > CombatResourcesPayload.MAX_BAR_VALUE) {
			throw new DecoderException("g2xmc: combat_resources " + FIELD_NAMES[index]
					+ " out of range: " + value);
		}
		return value;
	}

	/**
	 * Fraction of a bar that is filled, clamped to {@code [0, 1]}.
	 *
	 * <p>Pure and shared by the renderer and its test. A zero or negative maximum
	 * reads as empty rather than dividing by zero: a stat combination can leave a
	 * pool at zero capacity and that must draw an empty bar, not {@code NaN}.
	 */
	public static double fraction(double value, double max) {
		if (!(max > 0.0)) {
			return 0.0;
		}
		double fraction = sanitise(value) / max;
		return Math.max(0.0, Math.min(1.0, fraction));
	}

	/**
	 * Width in pixels of the filled part of a bar of {@code width} pixels.
	 *
	 * <p>Rounds down, so a bar only shows a pixel that is actually filled; at
	 * least one pixel is shown for any non-zero fraction so "almost empty" stays
	 * distinguishable from "empty".
	 */
	public static int filledWidth(int width, double fraction) {
		if (width <= 0) {
			return 0;
		}
		double clamped = Math.max(0.0, Math.min(1.0, fraction));
		if (clamped <= 0.0) {
			return 0;
		}
		return (int) Math.max(1.0, Math.floor(clamped * width));
	}
}


