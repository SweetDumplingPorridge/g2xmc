package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;

/**
 * Keeps {@code DECISIONS.md} self-consistent: the index table and the numbered
 * entries must list exactly the same decisions.
 *
 * <p>Why this is a test: the index drifted three entries behind the body (D56,
 * D57, D58 were written but never added to the table) and nothing caught it.
 * {@code AGENTS.md} §10 requires a numbered entry for every decision, and the
 * index is how those entries are found, so a silent gap is a broken contract.
 */
class DecisionsIndexTest {
	private static final Path DECISIONS = Path.of("DECISIONS.md");

	private static final Pattern BODY_ENTRY = Pattern.compile("(?m)^## D(\\d+)");
	private static final Pattern INDEX_ROW = Pattern.compile("(?m)^\\|\\s*\\[D(\\d+)\\]");
	private static final Pattern BODY_HEADING = Pattern.compile("^## (D\\d+)\\h+(.+)$");
	private static final Pattern INDEX_LINK = Pattern.compile(
			"(?m)^\\|\\h*\\[(D\\d+)\\]\\(#([^)]*)\\)\\h*\\|\\h*([^|]*?)\\h*\\|");
	private static final Pattern DATE_LINE = Pattern.compile("^- \\*\\*日期\\*\\*[：:]\\h*(\\d{4}-\\d{2}-\\d{2})\\h*$");

	private record IndexEntry(String anchor, String date) {}

	@Test
	void everyEntryHasAnIndexRow() throws IOException {
		String text = Files.readString(DECISIONS, StandardCharsets.UTF_8);
		List<Integer> body = numbers(BODY_ENTRY, text);
		Set<Integer> index = new LinkedHashSet<>(numbers(INDEX_ROW, text));

		List<Integer> missing = new ArrayList<>(body);
		missing.removeAll(index);
		assertTrue(missing.isEmpty(),
				"DECISIONS.md has entries with no index row: " + missing
						+ " — add them to 索引 so the decision is findable");

		List<Integer> extra = new ArrayList<>(index);
		extra.removeAll(body);
		assertTrue(extra.isEmpty(),
				"the index lists decisions that have no entry: " + extra);
	}

	@Test
	void indexAndBodyCountsMatch() throws IOException {
		String text = Files.readString(DECISIONS, StandardCharsets.UTF_8);
		assertEquals(numbers(BODY_ENTRY, text).size(), numbers(INDEX_ROW, text).size(),
				"index rows and numbered entries must be one-to-one");
	}

	@Test
	void decisionNumbersAreUnique() throws IOException {
		List<Integer> body = numbers(BODY_ENTRY,
				Files.readString(DECISIONS, StandardCharsets.UTF_8));
		// Numbers only ever increase (AGENTS.md §10); a duplicate means a rewrite.
		assertEquals(new LinkedHashSet<>(body).size(), body.size(),
				"a decision number is reused; numbers must only be added");
	}

	@Test
	void indexLinksAndDatesMatchTheBody() throws IOException {
		checkLinksAndDates(Files.readString(DECISIONS, StandardCharsets.UTF_8));
	}

	@Test
	void rejectsAnIndexLinkToTheWrongHeading() {
		String text = """
				| [D1](#d2--另一个标题) | 2026-12-06 |
				## D1 — 标题
				- **日期**：2026-12-06
				""";
		assertTrue(assertThrows(AssertionError.class, () -> checkLinksAndDates(text))
				.getMessage().contains("D1 index anchor"));
	}

	@Test
	void rejectsBlankInvalidAndMismatchedDates() {
		for (String date : List.of("", "2026-02-30", "2026-12-05")) {
			String text = """
					| [D1](#d1--标题) | 2026-12-06 |
					## D1 — 标题
					- **日期**：%s
					""".formatted(date);
			assertTrue(assertThrows(AssertionError.class, () -> checkLinksAndDates(text))
					.getMessage().contains("D1 date"), "must reject body date " + date);
		}
	}

	private static void checkLinksAndDates(String text) {
		Map<String, IndexEntry> index = new HashMap<>();
		Matcher row = INDEX_LINK.matcher(text);
		while (row.find()) {
			index.put(row.group(1), new IndexEntry(row.group(2), row.group(3)));
		}
		List<String> lines = text.lines().toList();
		for (int i = 0; i < lines.size(); i++) {
			Matcher heading = BODY_HEADING.matcher(lines.get(i));
			if (!heading.matches()) {
				continue;
			}
			String id = heading.group(1);
			IndexEntry entry = index.get(id);
			assertNotNull(entry, id + " index row must contain a section link");
			assertEquals(sectionAnchor(id + " " + heading.group(2)), entry.anchor(),
					id + " index anchor must target its own heading");

			String date = null;
			for (int j = i + 1; j < lines.size(); j++) {
				String line = lines.get(j);
				if (line.startsWith("## ") || line.startsWith("---")) {
					break;
				}
				Matcher value = DATE_LINE.matcher(line);
				if (value.matches()) {
					date = value.group(1);
					break;
				}
			}
			assertNotNull(date, id + " date must be written as YYYY-MM-DD");
			String bodyDate = date;
			assertDoesNotThrow(() -> LocalDate.parse(bodyDate), id + " date must be a valid calendar date");
			assertEquals(bodyDate, entry.date(), id + " date must match the index");
		}
	}

	// GitHub section links for the decision-heading syntax used in this file.
	// The unique decision number also makes each resulting anchor unique.
	private static String sectionAnchor(String heading) {
		return heading.strip().toLowerCase(Locale.ROOT)
				.replaceAll("[^\\p{L}\\p{M}\\p{N}_ -]", "")
				.replace(' ', '-');
	}

	private static List<Integer> numbers(Pattern pattern, String text) {
		List<Integer> found = new ArrayList<>();
		Matcher m = pattern.matcher(text);
		while (m.find()) {
			found.add(Integer.parseInt(m.group(1)));
		}
		return found;
	}
}
