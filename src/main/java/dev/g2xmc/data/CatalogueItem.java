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
 * @param description   flavour text; decoded from the extraction workbook
 * @param slot          equipment slot, decoded from {@code item_class_main_5}
 * @param quality       quality tier 1..6, decoded from {@code item_LV_28}
 * @param suit          set id, or {@code null} for a standalone piece
 * @param stats         attribute-point grants this piece carries
 * @param price         sell and dismantle value, generated in a range
 * @param icon          texture path relative to {@code textures/item}, or {@code null}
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
		String icon,
		Provenance provenance) {

	/**
	 * What the item is worth.
	 *
	 * <p>Both values are the midpoint of a range the extraction workbook decoded
	 * per item, so the numbers are fractional (the original's own tables use
	 * percentages of a base price). The range is kept next to the value so a
	 * vendor screen can show "182–273" instead of a single number.
	 *
	 * @param sell           credit points a vendor pays for the item
	 * @param dismantle      material points the item breaks down into
	 * @param sellRange      the original's sell window for this item
	 * @param dismantleRange the original's dismantle window for this item
	 */
	public record Price(double sell, double dismantle, Range sellRange, Range dismantleRange) {
	}

	/** Inclusive window a price or draw is expressed in; fractional in the original. */
	public record Range(double low, double high) {
		public Range {
			if (low > high) {
				throw new IllegalArgumentException("range low " + low + " > high " + high);
			}
		}

		public double width() {
			return high - low;
		}

		public boolean contains(double value) {
			// Prices are rounded to one decimal in the data, so allow that slack.
			return value >= low - 1e-9 && value <= high + 1e-9;
		}

		public double midpoint() {
			return (low + high) / 2.0;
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
	 * <p>Decoded from {@code table_EQ_suit_info} (name and flavour) and the
	 * extraction workbook (the 47 named effect channels with their original
	 * increment). Each tier names the channel it drives, so the effect can be
	 * wired to a stat without re-parsing the display text.
	 *
	 * @param id      suit index from the original table
	 * @param name    display name
	 * @param flavour the original's one-line description
	 * @param tiers   staged bonuses, ascending by {@code pieces}
	 */
	public record Suit(String id, String name, String flavour, List<SuiteTier> tiers) {
		public Suit {
			tiers = List.copyOf(tiers);
		}

		/**
		 * @param pieces  number of worn pieces required
		 * @param channel the original's effect channel name (e.g. 暴击率), empty if
		 *                the workbook had no channel for this tier
		 * @param value   the original increment, {@code null} if unknown
		 * @param text    the human-readable bonus, from the original's own text
		 */
		public record SuiteTier(int pieces, String channel, Double value, String text) {
		}
	}
}
