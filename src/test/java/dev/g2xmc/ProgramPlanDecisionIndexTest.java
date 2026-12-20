package dev.g2xmc;

import static org.junit.jupiter.api.Assertions.assertThrows;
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
 * Keeps the decision mirror in {@code handoffs/program/PLAN.md} honest: every
 * {@code D<n>=...} entry in its 决策索引 must point at a decision that exists in
 * {@code DECISIONS.md}, and no decision number may be listed twice.
 */
class ProgramPlanDecisionIndexTest {
	private static final Path PLAN = Path.of("handoffs", "program", "PLAN.md");
	private static final Path DECISIONS = Path.of("DECISIONS.md");

	private static final Pattern INDEX_ENTRY = Pattern.compile(
			"(?:\\*\\*)?D(\\d+)(?:\\s*(?:[–—-]\\s*D?(\\d+)|/(?:\\*\\*)?D(\\d+)))?\\s*=");
	private static final Pattern BODY_ENTRY = Pattern.compile("(?m)^## D(\\d+)");

	@Test
	void everyIndexEntryRefersToADecisionInDecisionsMd() throws IOException {
		assertNoDangling(Files.readString(PLAN, StandardCharsets.UTF_8),
				Files.readString(DECISIONS, StandardCharsets.UTF_8));
	}

	@Test
	void indexNumbersAreUnique() throws IOException {
		assertUniqueNumbers(Files.readString(PLAN, StandardCharsets.UTF_8));
	}

	@Test
	void rejectsADanglingIndexEntry() {
		String plan = """
				## 决策索引

				- D1=#1，D2=#2
				- 新决策从 D3 起
				""";
		AssertionError error = assertThrows(AssertionError.class,
				() -> assertNoDangling(plan, "## D1 — 标题\n"));
		assertTrue(error.getMessage().contains("[2]"), error.getMessage());
	}

	@Test
	void rejectsADuplicateIndexNumberIncludingRanges() {
		String plan = """
				## 决策索引

				- D1=#1，D2–D3=#2，D3=#3
				- 新决策从 D4 起
				""";
		AssertionError error = assertThrows(AssertionError.class, () -> assertUniqueNumbers(plan));
		assertTrue(error.getMessage().contains("[3]"), error.getMessage());
	}

	@Test
	void slashListsOnlyTheNamedDecisions() {
		assertNoDangling("## 决策索引\n- D2/D5=#7", "## D2 — a\n## D5 — b");
	}

	private static void assertNoDangling(String plan, String decisions) {
		List<Integer> referenced = indexNumbers(plan);
		assertTrue(!referenced.isEmpty(), "the 决策索引 must contain entries");
		Set<Integer> body = new LinkedHashSet<>(numbers(BODY_ENTRY, decisions));
		List<Integer> dangling = new ArrayList<>(new LinkedHashSet<>(referenced));
		dangling.removeAll(body);
		assertTrue(dangling.isEmpty(),
				"handoffs/program/PLAN.md 决策索引 lists decisions missing from DECISIONS.md: "
						+ dangling);
	}

	private static void assertUniqueNumbers(String plan) {
		List<Integer> referenced = indexNumbers(plan);
		assertTrue(!referenced.isEmpty(), "the 决策索引 must contain entries");
		List<Integer> duplicates = new ArrayList<>();
		Set<Integer> seen = new LinkedHashSet<>();
		for (Integer number : referenced) {
			if (!seen.add(number) && !duplicates.contains(number)) {
				duplicates.add(number);
			}
		}
		assertTrue(duplicates.isEmpty(),
				"handoffs/program/PLAN.md 决策索引 lists a decision number more than once: "
						+ duplicates);
	}

	private static List<Integer> indexNumbers(String plan) {
		int start = plan.indexOf("## 决策索引");
		assertTrue(start >= 0, "PLAN.md must have a 决策索引 section");
		String section = plan.substring(start + "## 决策索引".length());
		int nextBullet = section.indexOf("\n- 新决策从");
		if (nextBullet >= 0) {
			section = section.substring(0, nextBullet);
		}
		List<Integer> numbers = new ArrayList<>();
		Matcher matcher = INDEX_ENTRY.matcher(section);
		while (matcher.find()) {
			int first = Integer.parseInt(matcher.group(1));
			int last = first;
			if (matcher.group(2) != null) {
				last = Integer.parseInt(matcher.group(2));
			} else if (matcher.group(3) != null) {
				numbers.add(first);
				numbers.add(Integer.parseInt(matcher.group(3)));
				continue;
			}
			assertTrue(first > 0 && last >= first && last - first < 1000, "invalid range: " + matcher.group());
			for (long number = first; number <= last; number++) {
				numbers.add((int) number);
			}
		}
		return numbers;
	}

	private static List<Integer> numbers(Pattern pattern, String text) {
		List<Integer> found = new ArrayList<>();
		Matcher matcher = pattern.matcher(text);
		while (matcher.find()) {
			found.add(Integer.parseInt(matcher.group(1)));
		}
		return found;
	}
}