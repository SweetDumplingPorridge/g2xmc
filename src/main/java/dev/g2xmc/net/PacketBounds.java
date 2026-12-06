package dev.g2xmc.net;

import net.minecraft.network.FriendlyByteBuf;

/**
 * Bounds checks for collection counts read off the network.
 *
 * <p>Security audit SEC-04: four packets read a collection length straight from
 * the wire and used it to size an array or list. A hostile or buggy peer could
 * send a negative length (which throws deep inside the allocation) or a huge one
 * (which makes the client try to allocate that many entries before any real data
 * arrives), so a malformed packet could crash or exhaust the client.
 *
 * <p>Every count now goes through {@link #count}, which rejects a value outside
 * {@code 0..max} with an exception the vanilla packet pipeline turns into a
 * disconnect — the correct outcome for a peer that is lying about its own
 * message shape. The caller supplies the upper bound, because only it knows what
 * the payload can legitimately contain.
 */
public final class PacketBounds {
	private PacketBounds() {
	}

	/**
	 * Reads a collection length and checks it against a hard ceiling.
	 *
	 * @param buffer the packet buffer positioned at the length prefix
	 * @param max    the largest count this payload can legitimately carry
	 * @param what   the field name, so the failure names the offending payload
	 * @return the validated count
	 * @throws io.netty.handler.codec.DecoderException when the count is out of range
	 */
	public static int count(FriendlyByteBuf buffer, int max, String what) {
		int size = buffer.readVarInt();
		if (size < 0 || size > max) {
			throw new io.netty.handler.codec.DecoderException(
					"g2xmc: " + what + " count " + size + " is outside 0.." + max);
		}
		return size;
	}

	/**
	 * Reads a bounded UTF string.
	 *
	 * <p>{@code readUtf()} with no argument accepts up to 32767 chars, which is far
	 * more than any id or name this mod sends; passing an explicit limit makes a
	 * hostile peer fail the decode instead of handing the client a megabyte of
	 * string.
	 */
	public static String string(FriendlyByteBuf buffer, int maxChars, String what) {
		return buffer.readUtf(maxChars);
	}
}
