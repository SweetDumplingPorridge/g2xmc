package dev.g2xmc.world.camp;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.g2xmc.G2xmc;
import dev.g2xmc.net.SignalCompassPayload;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public final class SignalCompassItem extends Item {
	public static final String ITEM_ID = "signal_compass";
	private static final int SYNC_PERIOD_TICKS = 20;

	public static final Item ITEM = register();

	private static final AttachmentType<SignalCompassState> ATTACHMENT = AttachmentRegistry
			.<SignalCompassState>builder()
			.persistent(SignalCompassState.CODEC)
			.copyOnDeath()
			.initializer(() -> SignalCompassState.DEFAULT)
			.buildAndRegister(G2xmc.id("signal_compass_state"));

	private static final Map<UUID, SignalCompassPayload> LAST_SENT = new HashMap<>();

	public SignalCompassItem(Properties properties) {
		super(properties);
	}

	private static Item register() {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, G2xmc.id(ITEM_ID));
		Item.Properties properties = new Item.Properties().stacksTo(1);
		properties.setId(key);
		return Registry.register(BuiltInRegistries.ITEM, G2xmc.id(ITEM_ID), new SignalCompassItem(properties));
	}

	public static void init() {
		SignalCompassTargets.init();
		PayloadTypeRegistry.clientboundPlay().register(SignalCompassPayload.TYPE, SignalCompassPayload.CODEC);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ensureJoined(handler.player);
			server.execute(() -> {
				if (handler.player.level() instanceof ServerLevel level) {
					sendIfChanged(handler.player, level);
				}
			});
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
				LAST_SENT.remove(handler.player.getUUID()));
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, origin, destination) -> {
			if (player.level() instanceof ServerLevel level) {
				sendIfChanged(player, level);
			}
		});
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			if (server.getTickCount() % SYNC_PERIOD_TICKS != 0) {
				return;
			}
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				if (player.level() instanceof ServerLevel level && hasCompass(player)) {
					sendIfChanged(player, level);
				}
			}
		});
	}

	public static void ensureJoined(ServerPlayer player) {
		LAST_SENT.remove(player.getUUID());
		SignalCompassState state = state(player);
		if (!state.granted()) {
			setState(player, state.withGranted(true));
			if (!hasCompass(player)) {
				ItemStack stack = new ItemStack(ITEM);
				if (!player.getInventory().add(stack)) {
					player.drop(stack, false);
				}
			}
			player.sendSystemMessage(Component.literal(
					"已获得信号指南针：默认追踪最近的已激活通讯台，潜行右键可切换追踪未激活通讯台"));
		}
		if (player.level() instanceof ServerLevel level) {
			sendIfChanged(player, level);
		}
	}

	public static SignalCompassState state(ServerPlayer player) {
		return player.getAttachedOrCreate(ATTACHMENT, () -> SignalCompassState.DEFAULT);
	}

	private static void setState(ServerPlayer player, SignalCompassState state) {
		player.setAttached(ATTACHMENT, state);
	}

	public static boolean hasCompass(ServerPlayer player) {
		if (player == null) {
			return false;
		}
		Inventory inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			if (inventory.getItem(slot).is(ITEM)) {
				return true;
			}
		}
		return false;
	}

	public static boolean toggle(ServerPlayer player) {
		SignalCompassState next = state(player).toggled();
		setState(player, next);
		player.sendOverlayMessage(Component.literal(next.exploring()
				? "信号指南针：追踪未激活通讯台（潜行右键切回已激活）"
				: "信号指南针：追踪已激活通讯台（潜行右键切换未激活）"));
		if (player.level() instanceof ServerLevel level) {
			sendIfChanged(player, level);
		}
		return next.exploring();
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) {
			return InteractionResult.SUCCESS;
		}
		if (!(player instanceof ServerPlayer serverPlayer) || !player.isShiftKeyDown()) {
			return InteractionResult.PASS;
		}
		toggle(serverPlayer);
		return InteractionResult.CONSUME;
	}

	@Override
	public InteractionResult useOn(UseOnContext context) {
		if (!context.isSecondaryUseActive()) {
			return super.useOn(context);
		}
		Player player = context.getPlayer();
		if (player == null) {
			return InteractionResult.PASS;
		}
		return use(context.getLevel(), player, context.getHand());
	}

	public static BlockPos target(ServerLevel level, BlockPos origin, boolean exploring) {
		return SignalCompassTargets.resolve(level, origin, exploring);
	}

	public static void sendIfChanged(ServerPlayer player, ServerLevel level) {
		if (player == null || level == null) {
			return;
		}
		SignalCompassState state = state(player);
		BlockPos target = target(level, player.blockPosition(), state.exploring());
		boolean approximate = state.exploring() && target == null;
		if (approximate) target = SignalCompassData.data(level.getServer()).search.next(level, player.blockPosition());
		SignalCompassPayload payload = new SignalCompassPayload(state.exploring(), target != null,
				target == null ? 0 : target.getX(),
				target == null ? 0 : target.getY(),
				target == null ? 0 : target.getZ(),
				level.dimension().identifier(), approximate && target != null);
		if (payload.equals(LAST_SENT.get(player.getUUID()))) {
			return;
		}
		ServerPlayNetworking.send(player, payload);
		LAST_SENT.put(player.getUUID(), payload);
	}
}
