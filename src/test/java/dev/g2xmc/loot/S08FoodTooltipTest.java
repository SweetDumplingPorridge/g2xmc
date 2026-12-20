package dev.g2xmc.loot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Optional;

import dev.g2xmc.data.FormalS08FoodTable;
import org.junit.jupiter.api.Test;

class S08FoodTooltipTest {
	private static final String DEFAULT_LINE = "— 消耗以恢复5%生命值 —";
	private static final String S3_LINE = "— 消耗以恢复7%生命值 —";

	@Test
	void onlyTheElevenFormalFoodsShowTheHealLine() {
		for (int globalId : FormalS08FoodTable.EXPECTED_GLOBAL_IDS) {
			assertTrue(S08FoodTooltip.isListed(globalId), "formal S08 food must be listed: " + globalId);
			assertEquals(Optional.of(DEFAULT_LINE), S08FoodTooltip.lineFor(globalId, 0));
			assertEquals(Optional.of(S3_LINE), S08FoodTooltip.lineFor(globalId, 1));
		}
		for (int globalId : List.of(0, 667, 669, 690, 9999)) {
			assertFalse(S08FoodTooltip.isListed(globalId), "non-S08 id must stay hidden: " + globalId);
			assertEquals(Optional.empty(), S08FoodTooltip.lineFor(globalId, 0));
			assertEquals(Optional.empty(), S08FoodTooltip.lineFor(globalId, 1));
		}
	}

	@Test
	void special003UsesSevenPercentOnlyAboveZero() {
		assertEquals(Optional.of(DEFAULT_LINE), S08FoodTooltip.lineFor(668, -1));
		assertEquals(Optional.of(DEFAULT_LINE), S08FoodTooltip.lineFor(668, 0));
		assertEquals(Optional.of(S3_LINE), S08FoodTooltip.lineFor(668, 1));
		assertEquals(Optional.of(S3_LINE), S08FoodTooltip.lineFor(668, 2));
	}

	@Test
	void keepsOnlyTheShortPlaceholderLineFromMultiLineText() {
		String multiLine = "很长的一段背景描述，不能塞进物品提示里\n"
				+ "— 消耗以恢复{X}生命值 —\n"
				+ "第二段长文同样必须忽略，避免截断和遮挡";
		assertEquals(Optional.of(DEFAULT_LINE), S08FoodTooltip.formatLine(multiLine, false));
		assertEquals(Optional.of(S3_LINE), S08FoodTooltip.formatLine(multiLine, true));

		String crlf = "第一行\r\n— 消耗以恢复{X}生命值 —\r\n第三行";
		assertEquals(Optional.of(DEFAULT_LINE), S08FoodTooltip.formatLine(crlf, false));

		String twoPlaceholderLines = "这是一条更长的恢复{X}说明行\n短{X}行";
		assertEquals(Optional.of("短5%行"),
				S08FoodTooltip.formatLine(twoPlaceholderLines, false));
	}

	@Test
	void missingOrBlankTextProducesNoTooltipLine() {
		assertEquals(Optional.empty(), S08FoodTooltip.formatLine(null, false));
		assertEquals(Optional.empty(), S08FoodTooltip.formatLine("   ", true));
		assertEquals(Optional.empty(), S08FoodTooltip.formatLine("没有占位符的长文", false));
	}

	@Test
	void realTableRowsDoNotLeakLongDescriptionLines() {
		FormalS08FoodTable table = FormalS08FoodTable.current();
		assertEquals(11, table.size());
		for (FormalS08FoodTable.Entry entry : table.entries()) {
			Optional<String> line = S08FoodTooltip.formatLine(entry.typeText(), false);
			assertTrue(line.isPresent(), "table row must produce a tooltip line: " + entry.globalId());
			assertEquals(DEFAULT_LINE, line.get());
			assertFalse(line.get().contains("\n") || line.get().contains("\r"));
			assertFalse(line.get().contains("野生") || line.get().contains("保鲜"));
			assertFalse(line.get().contains("{X}"));
		}
	}
}
