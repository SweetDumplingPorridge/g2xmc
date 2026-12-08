package dev.g2xmc.net;

import dev.g2xmc.combat.Bars;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * The server -> client mirror of the combat resource bars (stamina, shield,
 * armour plate and pain tolerance).
 *
 * <p>This is a <em>separate</em> packet from {@link CombatSyncPayload} on
 * purpose (B7 HUD, DECISIONS D66): the weapon snapshot is sent only when the
 * loadout changes, while these four numbers move every tick. Folding them into
 * the weapon packet would either make the weapon data stale or turn every
 * decision already-sent slot into a full retransmit at 20 Hz.
 *
 * <p>It stays a plain data envelope: {@link Bars#of} reads only server-side
 * values, and the byte format is written by {@link Bars#encode} and read by
 * {@link Bars#decode} so it can be pinned by a unit test without a game
 * bootstrap.
 *
 * <h2>Why the channel id carries a version</h2>
 * A preview build of this branch shipped the same type id with a trailing
 * varint countdown. {@code canSend} answers "did this client declare the
 * channel", which is exactly the question it cannot answer for that build: the
 * channel matches, the layout does not, so the client would read eight floats
 * and then hand the leftover varint to the next packet. That is the SEC-04
 * lesson (never change a shipped layout under the same id), so the four-bar
 * layout is registered as a <em>new</em> id. An old preview jar declares the
 * old id, is never sent the new one, and the two cannot cross-read.
 */
public record CombatResourcesPayload(double stamina, double staminaMax, double shield, double shieldMax,
		double armour, double armourMax, double pain, double painMax)
		implements CustomPacketPayload {

	public static final CustomPacketPayload.Type<CombatResourcesPayload> TYPE = new CustomPacketPayload.Type<>(
			dev.g2xmc.G2xmc.id("combat_resources_v2"));

	/**
	 * The wire format lives in {@link Bars} so it can be unit-tested without the
	 * registry bootstrap this record's static initialiser needs.
	 */
	public static final net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf,
			CombatResourcesPayload> CODEC = Bars.CODEC;

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	/**
	 * Upper bound for any one bar value on the wire.
	 *
	 * <p>Stat-driven caps are far below this (stamina is 100 plus a VIT channel,
	 * pain is half of max health). The guard exists so a hostile or buggy server
	 * cannot make the client draw a bar at {@code NaN} or {@code 1e300}, where the
	 * float-to-pixel conversion would overflow (security audit SEC-04 applies to
	 * every decoded number, not only collection sizes).
	 */
	public static final double MAX_BAR_VALUE = 10_000.0;
}
