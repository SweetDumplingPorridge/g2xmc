package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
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
	private static final Pattern DATE_LINE = Pattern.compile("(?m)^- \\*\\*日期\\*\\*");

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
	void everyEntryCarriesADate() throws IOException {
		List<String> lines = Files.readAllLines(DECISIONS, StandardCharsets.UTF_8);
		for (int i = 0; i < lines.size(); i++) {
			Matcher m = Pattern.compile("^## D(\\d+)").matcher(lines.get(i));
			if (!m.find()) {
				continue;
			}
			String id = "D" + m.group(1);
			// The date is one of the leading bullets; a superseded entry may put
			// **状态** before it, so scan the bullet block rather than the first line.
			boolean dated = false;
			for (int j = i + 1; j < lines.size(); j++) {
				String line = lines.get(j);
				if (line.startsWith("## ") || line.startsWith("---")) {
					break;
				}
				if (DATE_LINE.matcher(line).find()) {
					dated = true;
					break;
				}
			}
			assertTrue(dated, id + " has no **日期** line");
		}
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
