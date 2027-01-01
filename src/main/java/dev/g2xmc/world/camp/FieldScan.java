package dev.g2xmc.world.camp;

import dev.g2xmc.G2xmc;
import dev.g2xmc.combat.ActionGate;
import dev.g2xmc.combat.CombatBackpackMenu;
import dev.g2xmc.equipment.GearMenu;
import dev.g2xmc.net.RequestBudget;
import dev.g2xmc.net.SignalCompassPayload;
import dev.g2xmc.registry.G2Blocks;
import dev.g2xmc.world.camp.SignalCompassState.Mode;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** A pulse samples one bearing. There is no tracking or periodic disclosure of coordinates. */
public final class FieldScan {
	private static final AttachmentType<SignalCompassState> STATE = AttachmentRegistry
			.<SignalCompassState>builder().persistent(SignalCompassState.CODEC).copyOnDeath()
			.initializer(() -> SignalCompassState.DEFAULT).buildAndRegister(G2xmc.id("scanner"));
	private static final AttachmentType<BlockPos> SEARCH = AttachmentRegistry.create(G2xmc.id("camp_scan_origin"));

	private record Glow(int id, BlockPos pos, long end) {}
	private static final AttachmentType<Glow> GLOW = AttachmentRegistry.<Glow>builder().copyOnDeath()
			.buildAndRegister(G2xmc.id("scan_outline"));

	private FieldScan() {}

	public record Request(boolean cycle) implements CustomPacketPayload {
		public static final Type<Request> TYPE = new Type<>(G2xmc.id("scan_request"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC =
				CustomPacketPayload.codec((p, b) -> b.writeBoolean(p.cycle), b -> new Request(b.readBoolean()));
		@Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
	}

	public static void init() {
		SignalCompassTargets.init();
		PayloadTypeRegistry.clientboundPlay().register(SignalCompassPayload.TYPE, SignalCompassPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Request.TYPE, Request.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Request.TYPE, (intent, ctx) -> {
			var p = ctx.player();
			if (!RequestBudget.tryConsume(p.getUUID(), p.level().getGameTime(), RequestBudget.Channel.SCAN)) return;
			if (intent.cycle()) cycle(p);
			else scan(p);
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> sync(handler.player));
		ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, from, to) -> sync(player));
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (var player : server.getPlayerList().getPlayers()) {
				var glow = player.getAttached(GLOW);
				if (glow != null && (player.level().getGameTime() >= glow.end() || !player.isAlive()
						|| !player.level().hasChunkAt(glow.pos()) || !validBlock(player, glow.pos()))) clearGlow(player);
				if (server.getTickCount() % 5 != 0) continue;
				var origin = player.getAttached(SEARCH);
				if (origin == null || !(player.level() instanceof ServerLevel level)) continue;
				var state = state(player);
				var anchor = SignalCompassData.data(server).searchAnchor(level, origin);
				if (anchor == null && state.readyAt() - level.getGameTime() > SignalCompassState.COOLDOWN - 160) continue;
				player.removeAttached(SEARCH);
				// Asynchronous worldgen candidates are only bearings, never glows.
				ServerPlayNetworking.send(player, result(level, state, origin.getX() + .5,
						origin.getY() + .5, origin.getZ() + .5, anchor, anchor != null, false));
			}
		});
	}

	public static SignalCompassState state(ServerPlayer p) {
		return p.getAttachedOrCreate(STATE, () -> SignalCompassState.DEFAULT);
	}

	private static boolean validBlock(ServerPlayer p, BlockPos pos) {
		var block = p.level().getBlockState(pos);
		return block.is(G2Blocks.CAMP_TERMINAL) || block.is(G2Blocks.MARKER)
				&& p.level().getBlockEntity(pos) instanceof dev.g2xmc.block.MarkerBlockEntity eye && eye.isActivated();
	}

	private static void clearGlow(ServerPlayer player) {
		var glow = player.removeAttached(GLOW);
		if (glow != null) player.connection.send(new net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket(glow.id()));
	}

	// One viewer only. Vanilla renders the display's entity outline through walls.
	// Inset its surface to avoid competing with the real block in the depth buffer.
	private static void showGlow(ServerPlayer p, BlockPos pos) {
		var display = new net.minecraft.world.entity.Display.BlockDisplay(net.minecraft.world.entity.EntityTypes.BLOCK_DISPLAY, p.level());
		display.setBlockState(p.level().getBlockState(pos));
		display.setTransformation(new com.mojang.math.Transformation(
				new org.joml.Matrix4f().translate(.01f, .01f, .01f).scale(.98f)));
		display.setGlowingTag(true);
		display.setGlowColorOverride(state(p).mode() == Mode.MARKER ? 0xff5145 : 0xffc55a);
		p.connection.send(new net.minecraft.network.protocol.game.ClientboundAddEntityPacket(display, 0, pos));
		p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket(display.getId(),
				java.util.Objects.requireNonNull(display.getEntityData().getNonDefaultValues())));
		p.setAttached(GLOW, new Glow(display.getId(), pos, p.level().getGameTime() + SignalCompassState.GLOW));
	}

	public static void sync(ServerPlayer p) {
		clearGlow(p);
		sendMode(p);
	}

	private static void sendMode(ServerPlayer p) {
		p.removeAttached(SEARCH);
		var s = state(p);
		ServerPlayNetworking.send(p, new SignalCompassPayload(p.level().dimension().identifier(), s.mode(),
				s.readyAt(), null, null, false, false));
	}

	public static boolean cycle(ServerPlayer p) {
		var menu = p.containerMenu;
		if (!(menu instanceof GearMenu || menu instanceof CombatBackpackMenu)
				|| !menu.stillValid(p) || !menu.getCarried().isEmpty()) return false;
		p.setAttached(STATE, state(p).nextMode());
		sendMode(p);
		return true;
	}

	public static boolean scan(ServerPlayer p) {
		if (!(p.level() instanceof ServerLevel level) || !ActionGate.canAct(p)
				|| p.isSpectator() || p.containerMenu != p.inventoryMenu) return false;
		var state = state(p);
		long now = level.getGameTime();
		if (!state.ready(now)) return false;
		state = state.start(now);
		p.setAttached(STATE, state);
		var origin = p.blockPosition();
		BlockPos target = state.mode() == Mode.MARKER
				? SignalCompassTargets.marker(level, origin)
				: SignalCompassTargets.resolve(level, origin, state.mode() == Mode.UNEXPLORED);
		boolean candidate = state.mode() == Mode.UNEXPLORED && target == null
				&& level.dimension() == net.minecraft.world.level.Level.OVERWORLD
				&& level.structureManager().shouldGenerateStructures();
		if (candidate) target = SignalCompassData.data(level.getServer()).searchAnchor(level, origin);
		boolean pending = candidate && target == null;
		if (pending) p.setAttached(SEARCH, origin.immutable());
		var result = result(level, state, p.getX(), p.getY(), p.getZ(), target, candidate && !pending, pending);
		ServerPlayNetworking.send(p, result);
		if (result.highlight() != null) showGlow(p, result.highlight());
		return true;
	}

	public static SignalCompassPayload result(ServerLevel level, SignalCompassState s, double x, double y, double z,
			BlockPos target, boolean approximate, boolean searching) {
		var dir = target == null ? null : SignalCompassGeometry.direction(x, z, target.getX(), target.getZ());
		boolean close = target != null && !approximate && target.distToCenterSqr(x, y, z) <= 32 * 32
				&& level.hasChunkAt(target) && (s.mode() == Mode.MARKER
				? level.getBlockEntity(target) instanceof dev.g2xmc.block.MarkerBlockEntity eye && eye.isActivated()
				: level.getBlockState(target).is(G2Blocks.CAMP_TERMINAL));
		return new SignalCompassPayload(level.dimension().identifier(), s.mode(), s.readyAt(), dir,
				close ? target : null, approximate, searching);
	}
}
