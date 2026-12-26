package dev.g2xmc.client;

import java.util.List;

import dev.g2xmc.G2xmc;
import dev.g2xmc.client.hud.SignalCompassHud;
import dev.g2xmc.net.SignalCompassPayload;
import dev.g2xmc.world.camp.SignalCompassGeometry;
import dev.g2xmc.world.camp.SignalCompassItem;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class SignalCompassClient {
	private static volatile SignalCompassPayload current;

	private SignalCompassClient() {
	}

	public static void init() {
		net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperties.ID_MAPPER
				.put(G2xmc.id("signal_direction"), SignalDirection.CODEC);
		ClientPlayNetworking.registerGlobalReceiver(SignalCompassPayload.TYPE, (payload, context) ->
				context.client().execute(() -> current = payload));
		ClientPlayConnectionEvents.DISCONNECT.register((listener, client) ->
				client.execute(() -> current = null));
		ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> appendTooltip(stack, lines));
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, G2xmc.id("signal_compass_hud"),
				new SignalCompassHud());
	}

	public static SignalCompassPayload currentFor(Minecraft minecraft) {
		SignalCompassPayload payload = current;
		if (payload == null || minecraft == null || minecraft.level == null) {
			return null;
		}
		return payload.dimension().equals(minecraft.level.dimension().identifier()) ? payload : null;
	}

	public static boolean holdingCompass(Player player) {
		if (player == null) {
			return false;
		}
		return player.getMainHandItem().is(SignalCompassItem.ITEM)
				|| player.getOffhandItem().is(SignalCompassItem.ITEM);
	}

	public static String hudLine(Player player, SignalCompassPayload payload) {
		String prefix = "信号指南针 · " + modeLabel(payload);
		if (!payload.hasTarget()) {
			return prefix + " · 暂无目标";
		}
		SignalCompassGeometry.Direction direction = SignalCompassGeometry.direction(
				player.getX(), player.getZ(), payload.x(), payload.z());
		long distance = SignalCompassGeometry.distanceBlocks(
				player.getX(), player.getZ(), payload.x(), payload.z());
		return prefix + " · " + direction.label() + " " + distance + " 格";
	}

	private static String modeLabel(SignalCompassPayload signal) {
		if (signal.approximate()) return "营地搜索区";
		return signal.exploring() ? "未激活通讯台" : "已激活通讯台";
	}

	private static void appendTooltip(ItemStack stack, List<Component> lines) {
		if (stack == null || stack.isEmpty() || !stack.is(SignalCompassItem.ITEM)) {
			return;
		}
		SignalCompassPayload payload = current;
		if (payload == null) {
			lines.add(Component.literal("信号指南针：正在同步目标位置…"));
			return;
		}
		lines.add(Component.literal("追踪：" + modeLabel(payload)));
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft.player == null || minecraft.level == null
				|| !payload.dimension().equals(minecraft.level.dimension().identifier())) {
			return;
		}
		if (!payload.hasTarget()) {
			lines.add(Component.literal("附近没有" + modeLabel(payload)));
			return;
		}
		Player player = minecraft.player;
		SignalCompassGeometry.Direction direction = SignalCompassGeometry.direction(
				player.getX(), player.getZ(), payload.x(), payload.z());
		long distance = SignalCompassGeometry.distanceBlocks(
				player.getX(), player.getZ(), payload.x(), payload.z());
		lines.add(Component.literal("方向：" + direction.label() + "  距离：" + distance + " 格"));
	}
}
