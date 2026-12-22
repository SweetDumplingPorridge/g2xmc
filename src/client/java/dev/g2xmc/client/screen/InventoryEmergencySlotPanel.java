package dev.g2xmc.client.screen;

import dev.g2xmc.client.ClientCombat;
import dev.g2xmc.client.InventoryEmergencySlotClient;
import dev.g2xmc.net.InventoryEmergencySlotPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** 只附着在原版 InventoryScreen 上；不添加菜单槽，也不调整原版槽位。 */
public final class InventoryEmergencySlotPanel {
	private static final int VANILLA_WIDTH = 176;
	private static final int VANILLA_HEIGHT = 166;
	private static final int BUTTON_WIDTH = 36;
	private static final int BUTTON_HEIGHT = 20;

	private final Minecraft client;
	private final InventoryScreen screen;
	private final Button button;

	public InventoryEmergencySlotPanel(Minecraft client, InventoryScreen screen) {
		this.client = client;
		this.screen = screen;
		this.button = Button.builder(Component.empty(), ignored -> InventoryEmergencySlotClient.sendSwap(InventoryEmergencySlotPayload.CURSOR))
				.bounds(buttonX(), buttonY(), BUTTON_WIDTH, BUTTON_HEIGHT)
				.build();
	}

	public void install() {
		Screens.getWidgets(screen).add(button);
		ScreenEvents.afterTick(screen).register(ignored -> tick());
		ScreenEvents.afterExtract(screen).register(
				(ignored, graphics, mouseX, mouseY, tickDelta) -> draw(graphics, mouseX, mouseY));
		ScreenMouseEvents.allowMouseClick(screen).register((ignored, click) -> {
			if (!contains(click.x(), click.y())) return true;
			if (click.button() == 0 && canAct()) {
				InventoryEmergencySlotClient.sendSwap(click.hasShiftDown()
						? InventoryEmergencySlotPayload.QUICK_MOVE : InventoryEmergencySlotPayload.CURSOR);
			}
			return false;
		});

		if (screenUsable()) {
			// 每次打开都重新查询，避免显示上一屏或上一个玩家的旧内容。
			InventoryEmergencySlotClient.requestSnapshot();
		}
		tick();
	}

	private int buttonX() {
		int guiLeft = (screen.width - VANILLA_WIDTH) / 2;
		int right = guiLeft + VANILLA_WIDTH + 4;
		if (right + BUTTON_WIDTH <= screen.width) {
			return right;
		}
		int left = guiLeft - BUTTON_WIDTH - 4;
		if (left >= 0) {
			return left;
		}
		return Math.max(2, screen.width - BUTTON_WIDTH - 2);
	}

	private int buttonY() {
		return Math.max(2, (screen.height - VANILLA_HEIGHT) / 2 + 4);
	}

	private boolean screenUsable() {
		return client.player != null
				&& screen.getMenu() == client.player.inventoryMenu
				&& !ClientCombat.isActive()
				&& ClientPlayNetworking.canSend(InventoryEmergencySlotPayload.TYPE);
	}

	private boolean canAct() {
		return screenUsable() && InventoryEmergencySlotClient.known();
	}

	private void tick() {
		button.active = canAct();
	}

	private boolean contains(double mouseX, double mouseY) {
		return mouseX >= button.getX() && mouseX < button.getX() + button.getWidth()
				&& mouseY >= button.getY() && mouseY < button.getY() + button.getHeight();
	}

	private void draw(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int x = button.getX();
		int y = button.getY();
		int width = button.getWidth();
		int height = button.getHeight();
		ItemStack stack = InventoryEmergencySlotClient.stack();

		if (!InventoryEmergencySlotClient.known()) {
			graphics.text(client.font, "…", x + (width - client.font.width("…")) / 2,
					y + 6, 0xFFBAC4C4, false);
		} else if (stack.isEmpty()) {
			String label = Component.translatable("screen.g2xmc.emergency_slot").getString();
			String clipped = client.font.width(label) <= width - 4
					? label : client.font.plainSubstrByWidth(label, Math.max(0, width - 4));
			graphics.text(client.font, clipped,
					x + (width - client.font.width(clipped)) / 2,
					y + 6, 0xFFE6D8B8, false);
		} else {
			graphics.item(stack, x + 2, y + 2);
			String count = Integer.toString(stack.getCount());
			graphics.text(client.font, count,
					x + width - client.font.width(count) - 2, y + height - 8,
					0xFFFFFFFF, true);
			if (contains(mouseX, mouseY)) {
				graphics.setTooltipForNextFrame(client.font, stack, mouseX, mouseY);
			}
		}
	}
}
