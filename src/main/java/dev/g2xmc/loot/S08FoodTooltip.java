package dev.g2xmc.loot;

import java.util.Optional;

import dev.g2xmc.data.FormalS08FoodTable;

/**
 * Client tooltip preview for the 11 formal S08 foods (D164).
 *
 * <p>Only the short {@code type_text} line containing {@code {X}} is shown; the
 * remaining description lines are skipped so long text cannot flood or truncate
 * the tooltip. The percentage reuses {@link S08FoodHeal#formatTypeText} with
 * zero skill/equipment/suit gain: 5% by default, 7% when the existing
 * {@code special_003} talent has level &gt; 0.
 */
public final class S08FoodTooltip {
	public static final String S3_TALENT_ID = "special_003";

	private S08FoodTooltip() {
	}

	public static boolean isListed(int globalId) {
		return FormalS08FoodTable.current().contains(globalId);
	}

	public static Optional<String> lineFor(int globalId, int special003Level) {
		return lineFor(globalId, special003Level > 0);
	}

	public static Optional<String> lineFor(int globalId, boolean s3On) {
		FormalS08FoodTable.Entry entry = FormalS08FoodTable.current().entry(globalId);
		if (entry == null) {
			return Optional.empty();
		}
		return formatLine(entry.typeText(), s3On);
	}

	public static Optional<String> formatLine(String typeText, boolean s3On) {
		String line = shortPlaceholderLine(typeText);
		if (line.isEmpty()) {
			return Optional.empty();
		}
		return Optional.of(S08FoodHeal.formatTypeText(line, 0.0, 0.0, 0.0, s3On));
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
