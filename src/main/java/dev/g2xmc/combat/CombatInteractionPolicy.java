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

	/** Human-readable reason for the refusal, used by the player feedback message. */
	public static String refusalMessage(BlockState state) {
		return "战斗模式下无法交互 " + state.getBlock().getName().getString() + "（先退出战斗模式）";
	}

	/** Diagnostic grouping, kept small and stable for logs/tests. */
	public static Map<String, Boolean> describe(BlockState state) {
		return Map.of("device", isDevice(state), "blocked", blocksInteraction(state));
	}
}
