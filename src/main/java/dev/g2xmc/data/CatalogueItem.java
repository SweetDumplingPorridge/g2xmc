package dev.g2xmc.data;

import java.util.List;
import java.util.Map;

/**
 * One catalogue item: the original's equipment row as the mod needs it.
 *
 * <p>The shipped {@code table_EQ_info} carries 1516 rows, of which 666 are
 * equipment. Three things are authoritative in that table: the name
 * ({@code item_name_11}), the slot and main class, and the quality tier. Three
 * things are <b>not</b>: the original leaves {@code item_price_*} at 0 on every
 * row, {@code item_text_13} null on every row, and {@code item_suit_type_162} at
 * -1 on every row. Those three are therefore filled in by the generator instead
 * of being copied, which is why this record keeps {@link Price} and
 * {@link Provenance} separate from the decoded fields.
 *
 * @param id            stable id, e.g. {@code eq_0001}; the item registry key
 * @param sourceRow     the original table row this came from (1-based)
 * @param name          display name, decoded from {@code item_name_11}
 * @param description   flavour text; authored, because the original is null
 * @param slot          equipment slot, decoded from {@code item_class_main_5}
 * @param quality       quality tier 1..6, decoded from {@code item_LV_28}
 * @param suit          set id, or {@code null} for a standalone piece
 * @param stats         attribute-point grants this piece carries
 * @param price         sell and dismantle value, generated in a range
 * @param provenance    where each non-original field came from
 */
public record CatalogueItem(
		String id,
		int sourceRow,
		String name,
		String description,
		Slot slot,
		int quality,
		String suit,
		Map<String, Integer> stats,
		Price price,
		Provenance provenance) {

	/**
	 * What the item is worth.
	 *
	 * <p>Both values are generated, not decoded: the original leaves every price
	 * column at 0 and keeps the real price in {@code table_price_info}, keyed by
	 * quality. That table gives one number per tier, so the generator turns it
	 * into a ±window around that number and picks a value with a normal
	 * distribution — see {@code CatalogueGenerator}.
	 *
	 * @param sell        credit points a vendor pays for the item
	 * @param dismantle   material points the item breaks down into
	 * @param sellRange   the (low, high) window {@code sell} was drawn from
	 * @param dismantleRange the (low, high) window {@code dismantle} was drawn from
	 */
	public record Price(int sell, int dismantle, Range sellRange, Range dismantleRange) {
	}

	/** Inclusive integer window a generated value is drawn from. */
	public record Range(int low, int high) {
		public Range {
			if (low > high) {
				throw new IllegalArgumentException("range low " + low + " > high " + high);
			}
		}

		public int width() {
			return high - low;
		}

		public boolean contains(int value) {
			return value >= low && value <= high;
		}
	}

	/**
	 * Which fields are decoded and which were generated.
	 *
	 * <p>Kept per item rather than globally because the two kinds of value sit
	 * side by side in the same record, and a later decode pass may fill in a
	 * field that is generated today. {@code UNVERIFIED} is the default: nothing
	 * is claimed decoded until a script proves it against the raw dump.
	 */
	public enum Provenance {
		/** Copied from the original table. */
		DECODED,
		/** Written by the generator because the original is empty. */
		AUTHORED,
		/** Copied from the original but not yet re-verified against the raw dump. */
		UNVERIFIED
	}

	/**
	 * Equipment slots, matching {@code item_class_main_5}.
	 *
	 * <p>The original has twelve (glove, cloth, weapon, knife, jacket, def,
	 * shield, armor, backpack, color, sock, mage); the slice only needs to tell
	 * armour pieces from the rest, because only armour is worn in a vanilla slot.
	 */
	public enum Slot {
		GLOVE("glove"),
		/** Bayonet / melee knife. */
		KNIFE("knife"),
		/** The main weapon class; ammunition shares this slot in the original. */
		WEAPON("weapon"),
		JACKET("jacket"),
		/** Defence items: the mod's armour slot. */
		DEFENCE("def"),
		SHIELD("shield"),
		ARMOR("armor"),
		BACKPACK("backpack"),
		/** Dye / colour. */
		COLOR("color"),
		/** Cosmetic sock (涂装). */
		SOCK("sock"),
		/** Magic-class weapon. */
		MAGE("mage"),
		CLOTH("cloth");

		private final String id;

		Slot(String id) {
			this.id = id;
		}

		public String id() {
			return id;
		}

		public static Slot byId(String id) {
			for (Slot slot : values()) {
				if (slot.id.equals(id)) {
					return slot;
				}
			}
			return null;
		}
	}

	/**
	 * A set: pieces of the same suit activate staged bonuses.
	 *
	 * <p>Decoded from {@code table_EQ_suit_info}: 75 suits, each with a name
	 * ({@code suit_name_6}), a flavour line ({@code suit_chat_8}) and up to six
	 * staged bonus maps whose text is already resolved
	 * ({@code suit_gain_info_1..3}).
	 *
	 * @param id     suit index from the original table
	 * @param name   display name
	 * @param flavour the original's one-line description
	 * @param tiers  staged bonuses; index 0 is the 2-piece tier
	 */
	public record Suit(String id, String name, String flavour, List<SuiteTier> tiers) {
		public Suit {
			tiers = List.copyOf(tiers);
		}

		/**
		 * @param pieces number of worn pieces required
		 * @param text   the human-readable bonus, taken verbatim from the original
		 */
		public record SuiteTier(int pieces, String text) {
		}
	}
}
