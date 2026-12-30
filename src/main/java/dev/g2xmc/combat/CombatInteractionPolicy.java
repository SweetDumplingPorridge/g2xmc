package dev.g2xmc.combat;

import java.util.Map;

import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Which blocks stay usable while combat mode is on.
 *
 * <p>The requirement is: combat mode limits *work-station* interaction (so a
 * fight cannot accidentally open a crafting table, furnace, chest, ...) but
 * still lets the player throw a lever, press a button, open a door, ... because
 * those are evasion/terrain tools, not work.
 *
 * <p>The classification is a pure function of the block class, so it is
 * unit-testable without a world. It is expressed as an allow-list of vanilla
 * block families rather than a block tag so no new data file (and no datapack
 * override surface) is introduced; see DECISIONS D39.
 */
public final class CombatInteractionPolicy {
	private CombatInteractionPolicy() {
	}

	/** Which block callback is asking: a right-click "use", or a left-click "break". */
	public enum Action {
		/** Right-click: open, press, toggle, sleep. */
		USE,
		/** Left-click: start breaking the block. */
		ATTACK
	}

	/**
	 * Blocks that remain interactive during combat mode: pure "devices" with no
	 * crafting/inventory semantics.
	 */
	public static boolean isDevice(BlockState state) {
		return isDevice(state.getBlock());
	}

	public static boolean isDevice(Block block) {
		return block instanceof LeverBlock
				|| block instanceof ButtonBlock
				|| block instanceof DoorBlock
				|| block instanceof TrapDoorBlock
				|| block instanceof FenceGateBlock
				|| block instanceof BedBlock;
	}

	/**
	 * Whether a right-click on {@code state} must be blocked in combat mode.
	 *
	 * @param state the targeted block state
	 * @return {@code true} when the interaction should be refused
	 */
	public static boolean blocksInteraction(BlockState state) {
		return !isDevice(state);
	}

	/**
	 * Whether this action on {@code state} must be refused in combat mode.
	 *
	 * <p><b>Using a device is not the same as breaking it.</b> A door may be
	 * opened, a lever thrown, a bed slept in, but nothing may be broken — a fight
	 * must not be able to demolish terrain, and a break the server refuses leaves
	 * the client with a ghost block and the placed block lost on rollback
	 * (manual acceptance 2026-12-07, issue #22 item B).
	 *
	 * @param action the callback asking
	 * @param state  the targeted block state
	 * @return {@code true} when the interaction must be refused
	 */
	public static boolean refuses(Action action, BlockState state) {
		if (action == Action.ATTACK) {
			return true;
		}
		return !isDevice(state);
	}

	/**
	 * Whether this action must be refused, given what the player is holding.
	 *
	 * <p>Three states (PLAN §8.1, DECISIONS D67):
	 * <ul>
	 *   <li>{@code NORMAL} — vanilla, nothing is refused;</li>
	 *   <li>{@code COMBAT_DRAWN} — a weapon is out, so the world is off limits
	 *       entirely: no using doors, no breaking anything. Sheathe to get the
	 *       devices back;</li>
	 *   <li>{@code COMBAT_HOLSTERED} — everything is put away, so the device
	 *       whitelist works again while breaking stays refused.</li>
	 * </ul>
	 */
	public static boolean refuses(CombatHandPolicy.Stance stance, Action action, BlockState state) {
		return refuses(stance, action, isDevice(state));
	}

	/**
	 * Entity-free form of {@link #refuses(CombatHandPolicy.Stance, Action, BlockState)}.
	 *
	 * <p>Needed because {@code Blocks.*} cannot be initialised in this project's
	 * bootstrap-free unit tests, and the stance rule is the part most worth pinning:
	 * sheathing is what reopens the devices.
	 *
	 * @param stance   what the player is holding
	 * @param action   use or attack
	 * @param isDevice whether the targeted block is a device
	 */
	public static boolean refuses(CombatHandPolicy.Stance stance, Action action, boolean isDevice) {
		return switch (stance) {
			case NORMAL -> false;
			case COMBAT_DRAWN -> true;
			case COMBAT_HOLSTERED -> refuses(action, isDevice);
		};
	}

	/**
	 * Entity-free form of {@link #refuses(Action, BlockState)}.
	 *
	 * @param action   use or attack
	 * @param isDevice whether the targeted block is a device
	 */
	public static boolean refuses(Action action, boolean isDevice) {
		if (action == Action.ATTACK) {
			return true;
		}
		return !isDevice;
	}

	/** Human-readable reason for the refusal, used by the player feedback message. */
	public static String refusalMessage(BlockState state) {
		return "战斗模式下无法交互 " + state.getBlock().getName().getString() + "（先退出战斗模式）";
	}

	/** Diagnostic grouping, kept small and stable for logs/tests. */
	public static Map<String, Boolean> describe(BlockState state) {
		return Map.of("device", isDevice(state), "blocked", blocksInteraction(state));
	}

	/** Only a request to the server's field check. This never enables general use or breaking. */
	public static boolean fieldTarget(BlockState state) {
		return state.is(net.minecraft.world.level.block.Blocks.CHEST) || state.is(net.minecraft.world.level.block.Blocks.HAY_BLOCK);
	}
}
