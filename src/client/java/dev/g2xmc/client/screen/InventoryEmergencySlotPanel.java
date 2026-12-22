package dev.g2xmc.client.screen;

import dev.g2xmc.mixin.client.ContainerScreenAccess;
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
	private static final int SNAPSHOT_RETRY_TICKS = 20;

	private final Minecraft client;
	private final InventoryScreen screen;
	private final Button button;
	private boolean panelPress;
	private boolean externalDrag;
	private boolean requestedSnapshot;
	private int snapshotRetryTicks;

	public InventoryEmergencySlotPanel(Minecraft client, InventoryScreen screen) {
		this.client = client;
		this.screen = screen;
		this.button = Button.builder(Component.empty(), ignored -> InventoryEmergencySlotClient.sendSwap(InventoryEmergencySlotPayload.CURSOR))
				.bounds(buttonX(), buttonY(), buttonWidth(), BUTTON_HEIGHT)
				.build();
	}

	public void install() {
		Screens.getWidgets(screen).add(button);
		ScreenEvents.afterTick(screen).register(ignored -> tick());
		ScreenEvents.afterExtract(screen).register(
				(ignored, graphics, mouseX, mouseY, tickDelta) -> draw(graphics, mouseX, mouseY));
		ScreenMouseEvents.allowMouseClick(screen).register((ignored, click) -> {
			if (click.button() != 0) {
				return !contains(click.x(), click.y());
			}
			externalDrag = false;
			if (contains(click.x(), click.y())) {
				panelPress = true;
				return false;
			}
			// 空光标按在原版槽上会立即拾取；此时不会进入原版 quick-craft 状态。
			externalDrag = screenUsable() && !click.hasShiftDown()
					&& screen.getMenu().getCarried().isEmpty();
			return true;
		});
		ScreenMouseEvents.allowMouseDrag(screen).register((ignored, drag, dx, dy) -> {
			return !panelPress || drag.button() != 0;
		});
		ScreenMouseEvents.allowMouseRelease(screen).register((ignored, release) -> {
			if (release.button() != 0) {
				return !contains(release.x(), release.y());
			}
			if (panelPress) {
				panelPress = false;
				if (contains(release.x(), release.y())) {
					if (canAct()) {
						InventoryEmergencySlotClient.sendSwap(release.hasShiftDown()
								? InventoryEmergencySlotPayload.QUICK_MOVE
								: InventoryEmergencySlotPayload.CURSOR);
					}
				} else if (!release.hasShiftDown() && canAct()
						&& screen.getMenu().getCarried().isEmpty()
						&& !InventoryEmergencySlotClient.stack().isEmpty()) {
					int target = inventorySlotAt(release.x(), release.y());
					if (target >= 0) {
						InventoryEmergencySlotClient.sendSwap(target);
					}
				}
				return false;
			}
			if (externalDrag) {
				externalDrag = false;
				if (contains(release.x(), release.y()) && canAct()
						&& !screen.getMenu().getCarried().isEmpty()) {
					InventoryEmergencySlotClient.sendSwap(InventoryEmergencySlotPayload.CURSOR);
					return false;
				}
			}
			return true;
		});

		tick();
	}

	private int inventorySlotAt(double x, double y) {
		var slot = ((ContainerScreenAccess) screen).g2$slotAt(x, y);
		if (slot == null || slot.container != client.player.getInventory()) return -1;
		int index = slot.getContainerSlot();
		return index >= 0 && index < net.minecraft.world.entity.player.Inventory.INVENTORY_SIZE ? index : -1;
	}

	// At widths just above the side-by-side recipe book breakpoint the left
	// margin contains the book. Keep a square item slot in the right margin.
	private int buttonWidth() {
		int left = ((ContainerScreenAccess) screen).g2$left();
		return screen.width - (left + VANILLA_WIDTH + 4) >= BUTTON_WIDTH ? BUTTON_WIDTH : BUTTON_HEIGHT;
	}

	private int buttonX() {
		int guiLeft = ((ContainerScreenAccess) screen).g2$left();
		int right = guiLeft + VANILLA_WIDTH + 4;
		if (right + buttonWidth() <= screen.width) {
			return right;
		}
		int left = guiLeft - buttonWidth() - 4;
		if (left >= 0) {
			return left;
		}
		return Math.max(2, screen.width - buttonWidth() - 2);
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
		button.setWidth(buttonWidth());
		button.setX(buttonX());
		if (snapshotRetryTicks > 0) snapshotRetryTicks--;
		// 每次打开先查询；首次查询被暂时拒绝时，只重试只读快照，不重试交换。
		if (screenUsable() && (!requestedSnapshot || !InventoryEmergencySlotClient.known())
				&& snapshotRetryTicks == 0 && InventoryEmergencySlotClient.requestSnapshot()) {
			requestedSnapshot = true;
			snapshotRetryTicks = SNAPSHOT_RETRY_TICKS;
		}
		button.active = canAct();
	}

	private boolean contains(double mouseX, double mouseY) {
		return mouseX >= button.getX() && mouseX < button.getX() + button.getWidth()
				&& mouseY >= button.getY() && mouseY < button.getY() + button.getHeight();
	}

	private void draw(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		// 26.2 AbstractRecipeBookScreen skips all widget rendering when the
		// recipe book covers the inventory. Draw our frame with its contents.
		if (screen.width < 379 && client.player != null
				&& client.player.getRecipeBook().isOpen(screen.getMenu().getRecipeBookType())) {
			button.extractRenderState(graphics, mouseX, mouseY, 0.0F);
		}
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
