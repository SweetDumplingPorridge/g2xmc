package dev.g2xmc.client.screen;

import dev.g2xmc.block.CommissionBoard;
import dev.g2xmc.workstation.WorkstationMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import static dev.g2xmc.client.screen.StationArt.*;

/** Read-only briefing on the left, selectable missions on the right. The paid
 * refresh is always a separate control, never a task in the middle of the list. */
final class DailyBoardView {
	private static final int ROLL = CommissionBoard.REROLL_INDEX;
	private static final int MINT = 0xFF89D9BF;
	private final WorkstationMenu menu;
	private int selected = -1, armed = -1, revision = -1;
	private int x, y, w, h, list, side, count, pitch;

	DailyBoardView(WorkstationMenu menu) { this.menu = menu; }

	private String caption(int slot) { return menu.getSlot(slot).getItem().getHoverName().getString(); }
	private int state(int slot) { return menu.taskProgress(slot); }
	private static int row(int i) { return CommissionBoard.row(i); }
	private int bottom() { return y + h - 22; }

	private int hit(double mx, double my) {
		if (over(mx, my, list, bottom(), side, 20)) return ROLL;
		for (int i = 0; i < count; i++)
			if (over(mx, my, list, y + 33 + pitch * i, side, pitch - 2)) return row(i);
		return -1;
	}

	private boolean canAct(int slot) {
		int value = state(slot);
		return value == CommissionBoard.AVAILABLE || value >= 0 && value < 100;
	}

	/** Return a menu slot only after the player explicitly confirms the action. */
	int click(double mx, double my) {
		if (revision != menu.quoteRevision()) return -1;
		int hit = hit(mx, my);
		if (hit == ROLL && canAct(ROLL)) {
			if (armed == ROLL) { armed = -1; return ROLL; }
			armed = ROLL;
		} else if (hit >= 0 && hit != ROLL) {
			selected = hit;
			armed = -1;
		} else if (selected >= 0 && over(mx, my, x, bottom(), w, 20) && canAct(selected)) {
			if (state(selected) >= 0 && armed != selected) { armed = selected; return -1; }
			armed = -1;
			return selected;
		} else armed = -1;
		return -1;
	}

	void draw(GuiGraphicsExtractor g, Font font, int left, int top, int width, int height,
			int mx, int my, Component status) {
		x = left;
		y = top;
		h = height;
		side = width / 3;
		list = x + width - side;
		w = width - side - 7;
		count = 0;
		while (count < CommissionBoard.MAX_OFFERS && !menu.getSlot(row(count)).getItem().isEmpty()) count++;
		pitch = (h - 58) / Math.max(1, count);
		if (revision != menu.quoteRevision()) {
			armed = -1;
			revision = menu.quoteRevision();
			if (selected < 0 || menu.getSlot(selected).getItem().isEmpty()) selected = 0;
		}
		if (count == 0) return;
		int hover = hit(mx, my);
		int paid = menu.paidCount(), limit = menu.dailyLimit();
		int active = 0;
		for (int i = 0; i < count; i++) {
			int p = state(row(i));
			if (p >= 0 && p <= 100) active++;
		}
		title(g, font, "DAILY   /   " + count, "日常委托", x, y, w);
		String balance = "信用点 " + menu.balance(false) + "   科研点 " + menu.balance(true);
		label(g, font, balance, x + 76, y + 12, w - 76, INK);
		label(g, font, "完成 " + paid + "/" + limit + "    执行 " + active, list, y, side, GOLD);
		String info = menu.heldRewards() > 0 ? "暂存装备 " + menu.heldRewards() + " 件" : count < Math.max(6, limit + 2) ? "探索野外获取更多委托"
				: limit > 3 ? "得过且过   +" + (limit - 3) : "今日委托";
		label(g, font, status != null ? status.getString() : info, list, y + 13, side, MUTED);

		for (int i = 0; i < count; i++) {
			int slot = row(i), v = y + 33 + pitch * i, ch = pitch - 2;
			String[] lines = caption(slot).split("\\n");
			if (lines.length < 5) continue;
			int p = state(slot);
			boolean done = p == CommissionBoard.PAID;
			int base = done ? 0xFF1C3330 : p >= 0 ? 0xFF42301E : tint(lines[1]);
			boolean focus = selected == slot;
			panel(g, list, v, side, ch, base);
			if (focus || slot == hover) panel(g, list, v, side, ch, focus ? 0x42FFBD4B : 0x23FFFFFF);
			g.fill(list, v, list + (focus ? 4 : 2), v + ch, done ? MINT : focus ? GOLD : MUTED);
			String shortName = lines[0].substring(lines[0].indexOf('：') + 1);
			boolean two = ch >= 23;
			String state = done ? "完成" : p == 100 ? "待结算" : p >= 0 ? p + "%" : lines[1].split(" · ")[0];
			int yy = two ? v + 3 : v + (ch - 8) / 2;
			int tw = font.width(state);
			label(g, font, shortName, list + 7, yy, side - tw - 13, focus ? GOLD : INK);
			g.text(font, state, list + side - tw - 4, yy, done ? MINT : p >= 0 ? GOLD : MUTED, false);
			if (two) label(g, font, lines[2], list + 7, v + ch - 11, side - 10, MUTED);
			if (p >= 0) g.fill(list + 3, v + ch - 1, list + 3 + (side - 3) * Math.min(p, 100) / 100,
					v + ch, done ? MINT : GOLD);
		}

		int p = state(selected);
		String[] lines = caption(selected).split("\\n");
		if (lines.length < 5) return;
		boolean large = h >= 280 && w >= 237;
		int padding = w >= 270 ? 15 : 7;
		int tx = x + padding, space = w - 2 * padding;
		int v = y + 32;
		panel(g, x, v, w, h - 60, 0xFF211B20);
		panel(g, x, v, w, large ? 48 : 29, tint(lines[1]));
		g.fill(tx, v - 3, tx + 53, v, GOLD);
		for (int r = 0; r < space; r += 5)
			g.fill(tx + r, bottom() - 9 - (r % 20 == 0 ? 4 : 2), tx + r + 1, bottom() - 9, 0x6659666E);
		label(g, font, lines[0], tx, v + (large ? 10 : 5), space - (large ? 55 : 0), INK);
		String phase = p == CommissionBoard.PAID ? "报酬已到账" : p == 100 ? "等待结算"
				: p >= 0 ? "已接受 · 执行中" : p == CommissionBoard.LOCKED ? "无剩余名额" : "可接受";
		label(g, font, lines[1] + "   /   " + phase, tx, v + (large ? 27 : 17), space, GOLD);
		if (large && space > 218) disk(g, x + w - padding - 51, v + 4);
		v += large ? 52 : 32;
		g.fill(x, v, x + w, v + (large ? 31 : 19), 0xFF0D1013);
		label(g, font, lines[2], tx, v + (large ? 10 : 5), space, INK);
		v += large ? 31 : 19;
		g.fill(tx, v, tx + space, v + 2, LINE);
		g.fill(tx, v, tx + space * Math.clamp(p, 0, 100) / 100, v + 2, p > 100 ? MINT : GOLD);
		v += large ? 14 : 6;
		if (large) {
			g.text(font, "任务简报", tx, v, GOLD, false);
			v += 14;
		}
		for (var line : font.split(Component.literal(lines[3]), space)) {
			g.text(font, line, tx, v, INK, false);
			v += 10;
		}
		v += large ? 12 : 3;
		if (large) {
			g.text(font, "任务报酬", tx, v, GOLD, false);
			v += 14;
		}
		for (var line : font.split(Component.literal(lines[4]), space)) {
			g.text(font, line, tx, v, 0xFFFFA192, false);
			v += 10;
		}
		String bonus = "第三条 +" + CommissionBoard.BONUS + " 科研点" + (paid >= 3 ? "  已领" : "");
		if (large && v < bottom() - 40) label(g, font, count < Math.max(6, limit + 2)
				? "探索新的补给营或侵染巢后可获得更多委托" : "达标自动发奖  ·  进度跨日保留", tx, bottom() - 41, space, MUTED);
		if (v < bottom() - 25) label(g, font, bonus, tx, bottom() - 25, space, paid >= 3 ? MINT : GOLD);
		String action = p == CommissionBoard.PAID ? "已完成" : p == 100 ? "等待自动结算" : p >= 0 ?
				(armed == selected ? "确认放弃并清空进度" : "放弃委托") : p == CommissionBoard.LOCKED ?
				(paid >= limit ? "今日已完成" : "接取名额已满") : "接受委托";
		button(g, font, action, x, bottom(), w, 20, over(mx, my, x, bottom(), w, 20), canAct(selected));
		String reroll = armed == ROLL ? "确认扣 " + CommissionBoard.REROLL_COST : "重掷未接  " + CommissionBoard.REROLL_COST;
		button(g, font, reroll, list, bottom(), side, 20, hover == ROLL, canAct(ROLL));
		if (hover == ROLL) g.setTooltipForNextFrame(font, Component.literal(caption(ROLL) + "，保留执行中和已完成的任务"), mx, my);
	}

	private static int tint(String rank) {
		return rank.startsWith("高") ? 0xFF4B202A : rank.startsWith("中") ? 0xFF292A46 : 0xFF18313C;
	}

	private static void disk(GuiGraphicsExtractor g, int u, int v) {
		panel(g, u + 11, v + 4, 38, 37, 0xFF131319);
		panel(g, u, v, 39, 38, 0xFF33343A);
		g.fill(u + 8, v, u + 32, v + 15, 0xFFBBBDBE);
		g.fill(u + 13, v + 2, u + 18, v + 12, BLACK);
		g.fill(u + 12, v + 18, u + 27, v + 30, BLACK);
		panel(g, u + 14, v + 18, 11, 11, 0xFF97999C);
		g.fill(u + 18, v + 22, u + 21, v + 25, BLACK);
		g.fill(u + 5, v + 32, u + 33, v + 35, 0xFF17171C);
		g.fill(u + 6, v + 32, u + 16, v + 34, GOLD);
	}
}
