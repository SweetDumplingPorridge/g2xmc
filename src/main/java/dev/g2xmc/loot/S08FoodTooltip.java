package dev.g2xmc.loot;

import java.util.Optional;

import dev.g2xmc.data.FormalS08FoodTable;

/**
 * Shared food classification and tooltip preview. Only the 11 formal foods enter S08 rolls.
 *
 * <p>Only the short {@code type_text} line containing {@code {X}} is shown; the
 * remaining description lines are skipped so long text cannot flood or truncate
 * the tooltip. The client uses the same talent gain as the server.
 */
public final class S08FoodTooltip {
	public static final String S3_TALENT_ID = "special_003";

	private S08FoodTooltip() {
	}

	/** All 103 rows have the same first line in table_EQ_info. */
	public static Optional<String> healingLine(int id, boolean s3On, double foodGain) {
		return S08FoodHeal.isHealingFood(id) ? lineFor(isListed(id) ? id : 668, s3On, foodGain) : Optional.empty();
	}

	public static boolean isListed(int globalId) {
		return FormalS08FoodTable.current().contains(globalId);
	}

	public static Optional<String> lineFor(int globalId, int special003Level) {
		return lineFor(globalId, special003Level > 0);
	}

	public static Optional<String> lineFor(int globalId, boolean s3On) {
		return lineFor(globalId, s3On, 0);
	}

	public static Optional<String> lineFor(int globalId, boolean s3On, double foodGain) {
		FormalS08FoodTable.Entry entry = FormalS08FoodTable.current().entry(globalId);
		if (entry == null) {
			return Optional.empty();
		}
		return formatLine(entry.typeText(), s3On, foodGain);
	}

	public static Optional<String> formatLine(String typeText, boolean s3On) {
		return formatLine(typeText, s3On, 0);
	}

	private static Optional<String> formatLine(String typeText, boolean s3On, double foodGain) {
		String line = shortPlaceholderLine(typeText);
		if (line.isEmpty()) {
			return Optional.empty();
		}
		return Optional.of(S08FoodHeal.formatTypeText(line, foodGain, 0.0, 0.0, s3On));
	}

	private static String shortPlaceholderLine(String typeText) {
		if (typeText == null || typeText.isBlank()) {
			return "";
		}
		String best = "";
		for (String raw : typeText.split("\\R")) {
			String line = raw.strip();
			if (!line.contains("{X}")) {
				continue;
			}
			if (best.isEmpty() || line.length() < best.length()) {
				best = line;
			}
		}
		return best;
	}
}
