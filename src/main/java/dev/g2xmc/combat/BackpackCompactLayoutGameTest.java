package dev.g2xmc.combat;

import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

/** D148: compact backpack list geometry clears the eating progress bar at #120 sizes. */
public final class BackpackCompactLayoutGameTest {
	private static final int ROW_HEIGHT = BackpackLayout.COMPACT_ROW_HEIGHT;
	private static final int STATUS_HEIGHT = BackpackLayout.COMPACT_STATUS_HEIGHT;

	@GameTest(maxTicks = 40)
	public void compactListReservesEatingProgressBarAt381x180AndKeeps336x168Control(GameTestHelper helper) {
		BackpackLayout narrow = BackpackLayout.fit(381, 180);
		helper.assertTrue(narrow.x() == 6 && narrow.y() == 6 && narrow.pitch() == 27
						&& narrow.width() == 369 && narrow.height() == 168 && narrow.side()
						&& narrow.compact(),
				"381x180 must resolve to the compact side layout, got " + narrow);
		int narrowBarY = narrow.actionY() - 8;
		helper.assertTrue(narrowBarY == 123, "381x180 eating bar must sit at y=123, got " + narrowBarY);
		int narrowRows = narrow.compactRows(5, true, true);
		int narrowBottom = narrow.compactListY() + narrowRows * ROW_HEIGHT + STATUS_HEIGHT;
		helper.assertTrue(narrowRows == 4,
				"381x180 with pickup status and eating bar must show 4 rows, got " + narrowRows);
		helper.assertTrue(narrowBottom == 109 && narrowBottom <= narrowBarY,
				"381x180 list bottom " + narrowBottom + " must stay at or above bar y " + narrowBarY);
		helper.assertTrue(narrow.compactRows(5, true, false) == 5,
				"without the eating bar 381x180 must still show all 5 compact rows");

		BackpackLayout control = BackpackLayout.fit(336, 168);
		helper.assertTrue(control.x() == 6 && control.y() == 10 && control.pitch() == 22
						&& control.width() == 324 && control.height() == 148 && control.side()
						&& control.compact(),
				"336x168 must resolve to the compact side control layout, got " + control);
		int controlBarY = control.actionY() - 8;
		helper.assertTrue(controlBarY == 107,
				"336x168 eating bar must sit at y=107, got " + controlBarY);
		int controlRows = control.compactRows(5, true, true);
		int controlBottom = control.compactListY() + controlRows * ROW_HEIGHT + STATUS_HEIGHT;
		helper.assertTrue(controlRows == 3 && controlBottom == 95 && controlBottom <= controlBarY,
				"336x168 control must stay 3 rows and clear bar 107, got rows=" + controlRows
						+ " bottom=" + controlBottom);

		BackpackLayout nonSide = BackpackLayout.fit(300, 150);
		helper.assertTrue(!nonSide.side() && nonSide.compact(),
				"300x150 must be a compact non-side layout, got " + nonSide);
		int nonSideRows = nonSide.compactRows(5, true, true);
		int nonSideBottom = nonSide.compactListY() + nonSideRows * ROW_HEIGHT + STATUS_HEIGHT;
		int nonSideBarY = nonSide.actionY() + 21;
		helper.assertTrue(nonSideRows == 4 && nonSideBottom <= nonSide.actionY() - 4
						&& nonSideBottom <= nonSideBarY,
				"non-side compact list must stay above the action row and bar, got rows=" + nonSideRows
						+ " bottom=" + nonSideBottom + " actionY=" + nonSide.actionY());
		helper.succeed();
	}

	@GameTest(maxTicks = 40)
	public void compactPitch23WidthsReserveEatingBarWithNoOverlap(GameTestHelper helper) {
		int[] widths = {345, 352, 353};
		int[] expectedX = {6, 9, 10};
		for (int index = 0; index < widths.length; index++) {
			BackpackLayout layout = BackpackLayout.fit(widths[index], 168);
			helper.assertTrue(layout.pitch() == 23 && layout.width() == 333
							&& layout.height() == 152 && layout.y() == 8
							&& layout.x() == expectedX[index] && layout.side() && layout.compact(),
					"width " + widths[index] + " must use pitch 23 compact side geometry, got " + layout);
			int barY = layout.actionY() - 8;
			helper.assertTrue(layout.actionY() == 117 && barY == 109,
					"width " + widths[index] + " must place bar at y=109");
			int rows = layout.compactRows(5, true, true);
			int bottom = layout.compactListY() + rows * ROW_HEIGHT + STATUS_HEIGHT;
			helper.assertTrue(rows == 3 && bottom == 93 && bottom <= barY,
					"width " + widths[index] + " must reserve the eating bar: rows=" + rows
							+ " bottom=" + bottom + " barY=" + barY);
			int rowsWithoutBar = layout.compactRows(5, true, false);
			int bottomWithoutBar = layout.compactListY() + rowsWithoutBar * ROW_HEIGHT + STATUS_HEIGHT;
			helper.assertTrue(rowsWithoutBar == 4 && bottomWithoutBar == 111 && bottomWithoutBar > barY,
					"width " + widths[index] + " without the bar guard would reach 4 rows/111 over 109");
		}
		helper.succeed();
	}
}
