package dev.g2xmc.player;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Persistent two-phase disassembly ledger (D122).
 *
 * <p>It is a player-scoped Fabric attachment: the pending intent and completed
 * receipt live with the player's profile and inventory, so a restart between
 * prepare and commit leaves the pending request recoverable. Completed receipts
 * are kept for idempotent replays; pending entries are the write-ahead part of
 * the two-phase transaction. There is no global counter here.
 */
public final class DisassemblyLedger {
	public static final int MAX_COMPLETED = 256;

	public static final String PLAYER_SOURCE = "player";
	public static final String MACHINE_SOURCE = "machine";

	public record Pending(String itemId, int slot, int count, long scrapPerItem, long scrap,
			String source, long machinePos) {
		public Pending(String itemId, int slot, int count, long scrapPerItem, long scrap) {
			this(itemId, slot, count, scrapPerItem, scrap, PLAYER_SOURCE, 0L);
		}

		public Pending {
			if (itemId == null || itemId.isBlank() || slot < 0 || count <= 0
					|| scrapPerItem <= 0 || scrap <= 0) {
				throw new IllegalArgumentException("invalid pending disassembly");
			}
			if (source == null || source.isBlank()) {
				throw new IllegalArgumentException("pending source must not be blank");
			}
		}

		static final Codec<Pending> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.STRING.fieldOf("item").forGetter(Pending::itemId),
				Codec.INT.fieldOf("slot").forGetter(Pending::slot),
				Codec.INT.fieldOf("count").forGetter(Pending::count),
				Codec.LONG.fieldOf("scrap_per_item").forGetter(Pending::scrapPerItem),
				Codec.LONG.fieldOf("scrap").forGetter(Pending::scrap),
				Codec.STRING.optionalFieldOf("source", PLAYER_SOURCE).forGetter(Pending::source),
				Codec.LONG.optionalFieldOf("machine_pos", 0L).forGetter(Pending::machinePos)
		).apply(instance, Pending::new));
	}

	public record Receipt(int consumed, long scrap) {
		public Receipt {
			if (consumed <= 0 || scrap <= 0) {
				throw new IllegalArgumentException("invalid disassembly receipt");
			}
		}

		static final Codec<Receipt> CODEC = RecordCodecBuilder.create(instance -> instance.group(
				Codec.INT.fieldOf("consumed").forGetter(Receipt::consumed),
				Codec.LONG.fieldOf("scrap").forGetter(Receipt::scrap)
		).apply(instance, Receipt::new));
	}

	public static final Codec<DisassemblyLedger> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			Codec.unboundedMap(Codec.STRING, Pending.CODEC)
					.optionalFieldOf("pending", Map.of())
					.forGetter(ledger -> ledger.pending),
			Codec.unboundedMap(Codec.STRING, Receipt.CODEC)
					.optionalFieldOf("completed", Map.of())
					.forGetter(ledger -> ledger.completed)
	).apply(instance, DisassemblyLedger::fromCodec));

	private final LinkedHashMap<String, Pending> pending = new LinkedHashMap<>();
	private final LinkedHashMap<String, Receipt> completed = new LinkedHashMap<>();

	public DisassemblyLedger() {
	}

	private static DisassemblyLedger fromCodec(Map<String, Pending> pending, Map<String, Receipt> completed) {
		DisassemblyLedger ledger = new DisassemblyLedger();
		ledger.pending.putAll(pending);
		ledger.completed.putAll(completed);
		while (ledger.completed.size() > MAX_COMPLETED) {
			ledger.completed.pollFirstEntry();
		}
		return ledger;
	}

	public Pending pending(String requestId) {
		return requestId == null ? null : pending.get(requestId);
	}

	public Receipt completed(String requestId) {
		return requestId == null ? null : completed.get(requestId);
	}

	public void putPending(String requestId, Pending value) {
		pending.put(requestId, value);
	}

	public Pending removePending(String requestId) {
		return pending.remove(requestId);
	}

	public void complete(String requestId, Receipt receipt) {
		completed.remove(requestId);
		completed.put(requestId, receipt);
		while (completed.size() > MAX_COMPLETED) {
			completed.pollFirstEntry();
		}
	}

	public Set<String> pendingIds() {
		return Set.copyOf(pending.keySet());
	}
}
