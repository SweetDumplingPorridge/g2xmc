package dev.g2xmc.combat;

import dev.g2xmc.G2xmc;
import dev.g2xmc.net.RequestBudget;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Intents only: the server owns the menu, source inventory, and progress. */
public final class CombatBackpackNetwork {
	private CombatBackpackNetwork() {
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(OpenPayload.TYPE, OpenPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(EatPayload.TYPE, EatPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(PickupPayload.TYPE, PickupPayload.CODEC);
		// Only announce receivers to pilot participants. The client leaves E to
		// vanilla on all other connections rather than swallowing the key.
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			if (CombatBackpack.clientEntryAllowed(handler.player)) {
				ServerPlayNetworking.registerReceiver(handler, OpenPayload.TYPE,
						(payload, context) -> requestOpen(context.player()));
				ServerPlayNetworking.registerReceiver(handler, EatPayload.TYPE,
						(payload, context) -> requestEat(context.player(), payload));
				ServerPlayNetworking.registerReceiver(handler, PickupPayload.TYPE,
						(payload, context) -> requestPickup(context.player(), payload));
			}
		});
	}

	public static boolean requestOpen(ServerPlayer player) {
		if (!CombatBackpack.clientEntryAllowed(player)) {
			player.sendOverlayMessage(Component.translatable("menu.g2xmc.combat_backpack.disabled"));
			return false;
		}
		if (!RequestBudget.tryConsume(player.getUUID(), player.level().getGameTime(), RequestBudget.Channel.BACKPACK)) {
			return false;
		}
		if (!CombatBackpack.openMenu(player)) {
			player.sendOverlayMessage(Component.translatable("menu.g2xmc.combat_backpack.unavailable"));
			return false;
		}
		return true;
	}

	public static boolean requestEat(ServerPlayer player, EatPayload payload) {
		if (!payload.valid() || !CombatBackpack.clientEntryAllowed(player)
				|| !(player.containerMenu instanceof CombatBackpackMenu menu)
				|| menu.containerId != payload.menuId() || !menu.stillValid(player)
				|| !RequestBudget.tryConsume(player.getUUID(), player.level().getGameTime(), RequestBudget.Channel.EAT)) {
			return false;
		}
		return menu.acceptEat(player, payload);
	}

	public static boolean requestPickup(ServerPlayer player, PickupPayload payload) {
		if (payload == null || !payload.valid() || !CombatBackpack.clientEntryAllowed(player)
				|| !(player.containerMenu instanceof CombatBackpackMenu menu)
				|| menu.containerId != payload.menuId() || !menu.stillValid(player)
				|| !RequestBudget.tryConsume(player.getUUID(), player.level().getGameTime(),
						RequestBudget.Channel.PICKUP)) {
			return false;
		}
		return menu.acceptPickup(player, payload);
	}

	public record OpenPayload() implements CustomPacketPayload {
		public static final OpenPayload INSTANCE = new OpenPayload();
		public static final Type<OpenPayload> TYPE = new Type<>(G2xmc.id("combat_backpack_open_v2"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenPayload> CODEC =
				CustomPacketPayload.codec((payload, buffer) -> { }, buffer -> INSTANCE);

		@Override
		public Type<OpenPayload> type() {
			return TYPE;
		}
	}

	public record EatPayload(int menuId, int slot, long session, long request) implements CustomPacketPayload {
		public static final Type<EatPayload> TYPE = new Type<>(G2xmc.id("combat_backpack_eat_v2"));
		public static final StreamCodec<RegistryFriendlyByteBuf, EatPayload> CODEC = CustomPacketPayload.codec(
				(payload, buffer) -> {
					buffer.writeVarInt(payload.menuId());
					buffer.writeByte(payload.slot());
					buffer.writeLong(payload.session());
					buffer.writeLong(payload.request());
				}, buffer -> new EatPayload(buffer.readVarInt(), buffer.readUnsignedByte(), buffer.readLong(), buffer.readLong()));

		public boolean valid() {
			return menuId > 0 && slot >= 0 && slot <= CombatEating.MAX_SLOT && session > 0 && request > 0;
		}

		@Override
		public Type<EatPayload> type() {
			return TYPE;
		}
	}

	public record PickupPayload(int menuId, long entityMost, long entityLeast, long session, long request)
			implements CustomPacketPayload {
		public static final Type<PickupPayload> TYPE = new Type<>(G2xmc.id("combat_backpack_pickup_v1"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PickupPayload> CODEC =
				CustomPacketPayload.codec((payload, buffer) -> {
					buffer.writeVarInt(payload.menuId());
					buffer.writeLong(payload.entityMost());
					buffer.writeLong(payload.entityLeast());
					buffer.writeLong(payload.session());
					buffer.writeLong(payload.request());
				}, buffer -> new PickupPayload(buffer.readVarInt(), buffer.readLong(), buffer.readLong(),
						buffer.readLong(), buffer.readLong()));

		public boolean valid() {
			return menuId > 0 && session > 0 && request > 0
					&& !(entityMost == 0L && entityLeast == 0L);
		}

		@Override
		public Type<PickupPayload> type() {
			return TYPE;
		}
	}
}
