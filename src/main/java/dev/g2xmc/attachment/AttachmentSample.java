package dev.g2xmc.attachment;

import net.minecraft.server.permissions.Permissions;
import dev.g2xmc.G2xmc;
import dev.g2xmc.net.RequestBudget;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * Operator test supplies, not a shop or a persistent entitlement. A request specifies
 * only which of two slots to stock. Never accepts a stack, count, item id or destination.
 */
public record AttachmentSample(int slotCode) implements CustomPacketPayload {
	public static final Type<AttachmentSample> TYPE = new Type<>(G2xmc.id("attachment_sample_v1"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AttachmentSample> CODEC =
			CustomPacketPayload.codec((value, buf) -> buf.writeByte(value.slotCode()),
					buf -> new AttachmentSample(buf.readUnsignedByte()));

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	static void init() {
		PayloadTypeRegistry.serverboundPlay().register(TYPE, CODEC);
		ServerPlayNetworking.registerGlobalReceiver(TYPE, (payload, context) ->
				context.server().execute(() -> payload.request(context.player())));
	}

	public boolean valid() {
		return slotCode == AttachmentSlot.MUZZLE.code() || slotCode == AttachmentSlot.OPTIC.code();
	}

	enum Result { DENIED, INVALID, THROTTLED, PRESENT, FULL, GRANTED }

	Result request(ServerPlayer player) {
		// Recheck the live gates; the presentation hint is never an authorization.
		if (!AttachmentAccess.availableTo(player)
				|| !player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)) {
			return Result.DENIED;
		}
		return supply(player);
	}

	/** Same split as D93: headless fixtures have no operator permission. */
	Result supply(ServerPlayer player) {
		if (!valid()) return Result.INVALID;
		if (!RequestBudget.tryConsume(player.getUUID(), player.level().getGameTime(),
				RequestBudget.Channel.ATTACHMENT)) return Result.THROTTLED;

		var definition = slotCode == AttachmentSlot.MUZZLE.code() ? Attachments.SUPPRESSOR : Attachments.SCOPE;
		ItemStack one = AttachmentItems.stackOf(definition);
		if (one.isEmpty() || one.getCount() != 1) return Result.INVALID;
		Inventory bag = player.getInventory();
		int empty = Inventory.NOT_FOUND_INDEX;
		for (int i = 0; i < Inventory.INVENTORY_SIZE; i++) {
			ItemStack current = bag.getItem(i);
			if (current.isEmpty()) {
				if (empty == Inventory.NOT_FOUND_INDEX) empty = i;
			} else if (ItemStack.isSameItemSameComponents(current, one)) {
				player.sendOverlayMessage(Component.translatable("g2xmc.kit.stocked"));
				return Result.PRESENT;
			}
		}
		if (empty == Inventory.NOT_FOUND_INDEX) {
			player.sendOverlayMessage(Component.translatable("g2xmc.kit.full"));
			return Result.FULL;
		}
		bag.setItem(empty, one);
		player.containerMenu.broadcastChanges();
		player.sendOverlayMessage(Component.translatable("g2xmc.kit.granted", one.getHoverName()));
		return Result.GRANTED;
	}
}
