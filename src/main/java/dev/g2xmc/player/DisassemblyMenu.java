package dev.g2xmc.player;

import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.ActionGate;
import dev.g2xmc.registry.G2Items;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Read-only server-owned workstation menu (D123).
 *
 * <p>The menu only re-exposes the player's same 36 inventory slots; clicking
 * it cannot move anything. A pick request is a C2S intent resolved on the
 * server, and every request carries a menu/session/sequence tuple so the D122
 * ledger can make retries idempotent. The fixed 5-scrap/item rule is the
 * test-only fixture, not a production price; the block remains operator-gated.
 */
public final class DisassemblyMenu extends AbstractContainerMenu {
	public static final int SLOTS = Inventory.INVENTORY_SIZE;
	/** D113 test fixture rule (5 scrap per junk item), not a production price. */
	public static final Disassembly.Rule RULE = new Disassembly.Rule(G2Items.JUNK_VALUABLE, 5L);
	public static final ExtendedMenuType<DisassemblyMenu, Long> TYPE =
			new ExtendedMenuType<>((id, inventory, token) -> new DisassemblyMenu(id, inventory, token, null),
					ByteBufCodecs.LONG);
	private final Inventory inventory;
	private final ServerPlayer owner;
	private final Level openedLevel;
	private final long token;
	private final DataSlot response = addDataSlot(DataSlot.standalone());
	private long sentRequest;
	private long acceptedRequest;

	public static void init() {
		Registry.register(BuiltInRegistries.MENU, G2xmc.id("disassembly_machine"), TYPE);
	}

	private DisassemblyMenu(int id, Inventory inventory, long token, ServerPlayer owner) {
		super(TYPE, id);
		this.inventory = inventory;
		this.owner = owner;
		this.openedLevel = owner == null ? null : owner.level();
		this.token = token;
		for (int i = 0; i < SLOTS; i++) {
			int x = 16 + i % 9 * 20;
			int y = i < 9 ? 120 : 52 + (i - 9) / 9 * 20;
			addSlot(new Slot(inventory, i, x, y) {
				@Override public boolean mayPlace(ItemStack stack) { return false; }
				@Override public boolean mayPickup(Player player) { return false; }
			});
		}
	}

	private static long newToken() {
		// A fresh positive long per menu, not a process-local counter: a server
		// restart must not reuse token=1 and collide with a persistent ledger receipt.
		long token = UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE;
		return token == 0L ? 1L : token;
	}

	static DisassemblyMenu forServer(int menuId, ServerPlayer player) {
		return new DisassemblyMenu(menuId, player.getInventory(), newToken(), player);
	}

	public static boolean openFor(ServerPlayer player) {
		return player.openMenu(new ExtendedMenuProvider<Long>() {
			private DisassemblyMenu menu;

			@Override public Component getDisplayName() {
				return Component.translatable("menu.g2xmc.disassembly");
			}

			@Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player viewer) {
				if (viewer != player || inventory != player.getInventory()) {
					return null;
				}
				menu = forServer(id, player);
				return menu;
			}

			@Override public Long getScreenOpeningData(ServerPlayer viewer) {
				return menu == null ? 0L : menu.token;
			}
		}).isPresent();
	}

	@Override
	public boolean stillValid(Player player) {
		if (owner == null) {
			return player.getInventory() == inventory;
		}
		return player == owner && owner.containerMenu == this && owner.level() == openedLevel
				&& ActionGate.canAct(owner);
	}

	@Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }

	@Override public void clicked(int slot, int button, ContainerInput input, Player player) {
		// Read-only view of the same 36 slots: no transfer or mutation here.
	}
	@Override public void removed(Player player) {
		super.removed(player);
	}

	public dev.g2xmc.player.DisassemblyNetwork.Payload disassembleRequest(int slot) {
		if (slot < 0 || slot >= SLOTS || token <= 0) {
			return null;
		}
		return new dev.g2xmc.player.DisassemblyNetwork.Payload(containerId, slot, token, ++sentRequest);
	}

	boolean accept(ServerPlayer player, dev.g2xmc.player.DisassemblyNetwork.Payload request) {
		if (request == null || !request.valid() || !stillValid(player)
				|| request.menuId() != containerId || request.session() != token
				|| request.slot() < 0 || request.slot() >= SLOTS
				|| request.request() <= 0 || request.request() < acceptedRequest) {
			return false;
		}
		acceptedRequest = Math.max(acceptedRequest, request.request());
		String requestId = "menu:" + token + ":" + request.request();
		Disassembly.Result result = Disassembly.dismantleOnce(player, requestId, request.slot(), 1, RULE);
		response.set(result.status().ordinal() + 1);
		player.containerMenu.broadcastChanges();
		return result.status() == Disassembly.Status.DISMANTLED
				|| result.status() == Disassembly.Status.REPLAYED;
	}

	public int responseCode() {
		return response.get();
	}

	/** Stable menu token, exposed for tests that simulate a reconnect/replay. */
	long token() {
		return token;
	}

	String requestId(long request) {
		return "menu:" + token + ":" + request;
	}

	static UUID requestKey(long token, long request) {
		return new UUID(token, request);
	}
}
