package dev.g2xmc.client;

import java.util.EnumMap;
import java.util.EnumSet;

import com.mojang.blaze3d.platform.InputConstants;
import dev.g2xmc.client.screen.CombatBackpackInput;
import dev.g2xmc.client.screen.TalentScreen;
import dev.g2xmc.combat.CombatBindings;
import dev.g2xmc.combat.CombatBindings.Action;
import dev.g2xmc.combat.CombatHandPolicy;
import dev.g2xmc.combat.CombatInteractionPolicy;
import dev.g2xmc.net.CombatActionPayload;
import dev.g2xmc.net.DodgePayload;
import dev.g2xmc.net.SkillCastPayload;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** Separate rebindable keys. Never replace a vanilla binding in Options. */
public final class CombatInput {
	private static final EnumMap<Action, KeyMapping> KEYS = new EnumMap<>(Action.class);
	private static final EnumSet<Action> HELD = EnumSet.noneOf(Action.class);
	private static boolean owned;
	private static boolean ready;
	private static boolean downed;
	private static int sightSlot = -1;
	private static int pendingFire = -1;
	private static int lastShoulder, lastHeld = -1;
	private static boolean dodgePending;
	private static boolean jumpPressed;
	private static int wallTicks;
	private static boolean beamKeyDown;
	private static final java.util.Set<Integer> PRESSED = new java.util.HashSet<>();

	// OS repeat must never count as a fresh press after a mode or focus change.
	public static boolean ignoreRepeat(int key, int action) {
		if (action == 0) PRESSED.remove(key);
		if (action == 1) PRESSED.add(key);
		return action == 2 && (owned || !PRESSED.contains(key));
	}

	private CombatInput() {}

	public static KeyMapping backpackKey() {
		return KEYS.get(Action.BACKPACK);
	}

	public static void init() {
		for (Action action : Action.values()) {
			var type = action.mouse ? InputConstants.Type.MOUSE : InputConstants.Type.KEYSYM;
			KEYS.put(action, KeyMappingHelper.registerKeyMapping(new KeyMapping(
					action.id, type, action.key, KeyMapping.Category.GAMEPLAY)));
		}
	}

	public static boolean managed(Minecraft client) {
		return client.player != null && ClientCombat.isActive() && CombatHandPolicy.isManagedPlayer(client.player);
	}

	static boolean available(Minecraft client) {
		return CombatBindings.owns(ClientCombat.isActive(),
				client.player != null && CombatHandPolicy.isManagedPlayer(client.player),
				client.isWindowActive(), client.gui.screen() != null);
	}

	private static boolean clicked(KeyMapping key) {
		boolean result = false;
		while (key.consumeClick()) result = true;
		return result;
	}

	public static void reset() {
		sightSlot = -1;
		pendingFire = -1;
		lastHeld = -1;
		dodgePending = beamKeyDown = jumpPressed = false;
		wallTicks = 0;
		HELD.clear();
		PRESSED.clear();
		owned = ready = false;
		KeyMapping.releaseAll();
	}

	// Also called while a screen is open, when vanilla does not call handleKeybinds.
	public static void beforeTick(Minecraft client) {
		boolean next = managed(client);
		boolean focused = available(client) && client.player.isAlive();
		var speed = next ? client.player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED) : null;
		boolean restricted = speed != null && speed.hasModifier(dev.g2xmc.combat.Downed.SLOW_ID);
		if (owned != next || ready != focused || downed != restricted) {
			if (next && sightSlot >= 0) send(CombatActionPayload.AIM, 0);
			if (next && beamKeyDown) releaseBeam();
			downed = restricted;
			reset();
			owned = next;
			ready = focused;
		}
		if (!ready) {
			for (var entry : KEYS.entrySet()) {
				boolean pressed = clicked(entry.getValue());
				if (!next && pressed && entry.getKey() == Action.TALENT && client.player != null
						&& client.gui.screen() == null && client.isWindowActive()) TalentScreen.open();
			}
		}
	}

	// Remember a real key-down before vanilla dispatch, including a short Ctrl+Space
	// press whose release or another binding consumes the click in this same tick.
	public static void noteJump(net.minecraft.client.input.KeyEvent key) {
		if (ready && KEYS.get(Action.JUMP).matches(key)) jumpPressed = true;
	}

	public static Input movement(Input old) {
		if (!ready) return old;
		// A tap can start and end between keyboard ticks. Drain it here, exactly once,
		// so the local vault decision and the server input packet see the same edge.
		KeyMapping jump = KEYS.get(Action.JUMP);
		var client = Minecraft.getInstance();
		boolean crouch = KEYS.get(Action.CROUCH).isDown();
		boolean pressed = clicked(jump) || jumpPressed || jump.isDown() || (old.jump() && jump.same(client.options.keyJump));
		jumpPressed = false;
		if (crouch && !pressed) {
			var key = KeyMappingHelper.getBoundKeyOf(jump);
			if (key.getType() == InputConstants.Type.KEYSYM && key.getValue() >= 0 && available(client)) {
				pressed = InputConstants.isKeyDown(client.getWindow(), key.getValue());
				// Windows IMEs can consume Ctrl+Space before GLFW updates its key state.
				// Sample only Space in focused combat gameplay, never in a text field.
				if (!pressed && key.getValue() == InputConstants.KEY_SPACE && com.sun.jna.Platform.isWindows()
						&& org.lwjgl.glfw.GLFW.glfwGetWindowAttrib(client.getWindow().handle(),
								org.lwjgl.glfw.GLFW.GLFW_FOCUSED) == org.lwjgl.glfw.GLFW.GLFW_TRUE
						&& org.lwjgl.glfw.GLFW.glfwGetKey(client.getWindow().handle(), InputConstants.KEY_LCONTROL)
								== org.lwjgl.glfw.GLFW.GLFW_PRESS) {
					pressed = com.sun.jna.platform.win32.User32.INSTANCE.GetAsyncKeyState(0x20) < 0;
				}
			}
		}
		if (crouch && old.forward() && !old.backward() && client.player.horizontalCollision && client.player.onGround()) {
			if (++wallTicks == 6 && !pressed && dev.g2xmc.combat.TacticalVault.canVault(client.player)) {
				client.gui.hud.setOverlayMessage(net.minecraft.network.chat.Component.translatable("g2xmc.vault.hint",
						jump.getTranslatedKeyMessage(), KEYS.get(Action.VAULT).getTranslatedKeyMessage()), false);
			}
		} else {
			wallTicks = 0;
		}
		return new Input(old.forward(), old.backward(), old.left(), old.right(), pressed, crouch, KEYS.get(Action.SPRINT).isDown());
	}

	private static void send(int action, int slot) {
		ClientPlayNetworking.send(new CombatActionPayload(action, slot,
				action == CombatActionPayload.FIRE || action == CombatActionPayload.SHOULDER ? ShoulderCamera.shotSide() : 0));
	}

	// handleKeybinds precedes LocalPlayer.tick in MC 26.2. Vanilla must send
	// this tick's position and rotation before the shot or dodge reaches the server.
	static void afterMovement(Minecraft client) {
		int held = ClientCombat.isActive() ? ClientCombat.activeSlot() : -1;
		if (held >= 0 && held <= 2 && client.player != null) {
			int side = ShoulderCamera.shotSide();
			ClientAim.predict(client.player, held, side);
			if (held != lastHeld || side != lastShoulder) {
				send(CombatActionPayload.SHOULDER, held);
				lastShoulder = side;
			}
		}
		lastHeld = held;
		if (pendingFire >= 0) {
			int slot = pendingFire;
			pendingFire = -1;
			if (ready && available(client) && slot == ClientCombat.activeSlot()) send(CombatActionPayload.FIRE, slot);
		}
		if (dodgePending) {
			dodgePending = false;
			if (ready && available(client)) ClientPlayNetworking.send(new DodgePayload());
		}
		if (beamKeyDown && (!KEYS.get(Action.SKILL).isDown() || !available(client))) releaseBeam();
	}

	private static void releaseBeam() {
		beamKeyDown = false;
		ClientPlayNetworking.send(new SkillCastPayload(SkillCastPayload.RELEASE_BEAM));
	}

	public static void requestVault() {
		if (ready) send(CombatActionPayload.VAULT, 0);
	}

	public static boolean scroll(double y) {
		if (!managed(Minecraft.getInstance())) return true;
		if (ready && y != 0) send(CombatActionPayload.CYCLE, y > 0 ? -1 : 1);
		return false;
	}

	/** Only forward E for an allowed device or a possible teammate rescue. */
	public static boolean handle(Minecraft client) {
		boolean use = false;
		// The combat dispatcher owns Minecraft.handleKeybinds, including the
		// Gui.handleKeybinds call that would normally consume the F1 mapping.
		while (client.options.keyToggleGui.consumeClick()) client.gui.hud.toggle();
		// Keep the command prompt available for /g2 help and test commands.
		// A rebound combat action still owns a conflicting key (notably T for medicine).
		KeyMapping command = client.options.keyCommand;
		if (ready && clicked(command) && available(client) && client.gui.overlay() == null
				&& KEYS.values().stream().noneMatch(command::same)) {
			client.gui.openChatScreen(net.minecraft.client.gui.components.ChatComponent.ChatMethod.COMMAND);
		}
		int slot = ClientCombat.activeSlot();
		for (var entry : KEYS.entrySet()) {
			KeyMapping key = entry.getValue();
			Action action = entry.getKey();
			if (action == Action.JUMP) continue; // Consumed by movement() after key dispatch.
			boolean first = clicked(key) && !HELD.contains(action);
			if (!key.isDown()) HELD.remove(action);
			else HELD.add(action);
			if (!ready || !available(client)) continue;
			if (action == Action.AIM) {
				int wanted = key.isDown() ? slot : -1;
				if (wanted != sightSlot) {
					sightSlot = wanted;
					send(CombatActionPayload.AIM, wanted < 0 ? 0 : 1);
				}
				continue;
			}
			if (action == Action.FIRE) {
				if (slot >= 0 && (first || (key.isDown() && ClientCombat.isAutomatic(slot)))) {
					pendingFire = slot;
				}
				continue;
			}
			if (!first && action == Action.MELEE && key.isDown() && "res".equals(ClientProfile.active())
					&& ClientCombat.weaponVisual(slot) == null) {
				send(CombatActionPayload.MELEE, 0);
			}
			if (!first) continue;
			switch (action) {
				case PRIMARY, SECONDARY, SIDEARM -> send(CombatActionPayload.SELECT,
						CombatBindings.selectSlot(action == Action.PRIMARY ? 1 : action == Action.SECONDARY ? 2 : 3));
				case RELOAD -> { if (slot >= 0) send(CombatActionPayload.RELOAD, slot); }
				case MELEE -> send(CombatActionPayload.MELEE, 0);
				case ROLL -> dodgePending = true;
				case HOLSTER -> send(CombatActionPayload.HOLSTER, 0);
				case SKILL, ULTIMATE -> {
					ClientPlayNetworking.send(new SkillCastPayload(action == Action.SKILL ? 0 : 1));
					beamKeyDown |= action == Action.SKILL && "yuk".equals(ClientProfile.active());
				}
				case BACKPACK -> CombatBackpackInput.open(client);
				case LIGHT -> Flashlight.toggle(client.player);
				case VAULT -> send(CombatActionPayload.VAULT, 0);
				case MEDICINE -> send(CombatActionPayload.MEDICINE, 0);
				case FOOD -> send(CombatActionPayload.FOOD, 0);
				case TALENT -> TalentScreen.open();
				case USE -> {
					// The server rechecks the target. Never fall back to a hand item or general entity interaction.
					if (client.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit
							&& hit.getEntity() instanceof net.minecraft.world.entity.player.Player target) {
						var speed = target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
						use = speed != null && speed.hasModifier(dev.g2xmc.combat.Downed.SLOW_ID);
					} else if (client.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit
							&& hit.getEntity() instanceof dev.g2xmc.entity.FieldCompanion) {
						use = true;
					} else if (client.level != null && client.hitResult instanceof BlockHitResult hit
							&& hit.getType() == HitResult.Type.BLOCK) {
						var state = client.level.getBlockState(hit.getBlockPos());
						if (dev.g2xmc.combat.CombatContainerPolicy.searchable(state)
								|| slot < 0 && CombatInteractionPolicy.fieldTarget(state)) {
							send(CombatActionPayload.SEARCH, 0);
						} else {
							use = slot < 0 && CombatInteractionPolicy.isDevice(state);
						}
					}
				}
				case SIDE -> ShoulderCamera.swap();
				case CAMERA -> {
					client.options.setCameraType(client.options.getCameraType().isFirstPerson()
							? CameraType.THIRD_PERSON_BACK : CameraType.FIRST_PERSON);
					client.gameRenderer.checkEntityPostEffect(client.options.getCameraType().isFirstPerson()
							? client.getCameraEntity() : null);
				}
				default -> { /* Unimplemented G2 actions stay reserved, never forwarded to vanilla. */ }
			}
		}
		// 26.2 queues every mapping sharing the physical key, including vanilla drop/chat.
		for (KeyMapping key : client.options.keyMappings) {
			if (key.getName().startsWith("key.g2xmc.")) continue;
			clicked(key);
		}
		client.options.keyPlayerList.setDown(false);
		return use;
	}
}
