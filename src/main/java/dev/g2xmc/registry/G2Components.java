package dev.g2xmc.registry;

import dev.g2xmc.G2xmc;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;

/** Data components owned by this mod. */
public final class G2Components {
	/**
	 * The decoded G2 equipment quality on one stack (D114 first slice).
	 *
	 * <p>Persisted and network-synchronised; an absent component is the old
	 * behaviour. Only the fixed test source currently writes it, and no stat,
	 * price, affix or drop reads it yet.
	 */
	public static final DataComponentType<dev.g2xmc.equipment.EquipmentQuality> QUALITY =
			Registry.register(
					net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE,
					G2xmc.id("quality"),
					DataComponentType.<dev.g2xmc.equipment.EquipmentQuality>builder()
							.persistent(dev.g2xmc.equipment.EquipmentQuality.CODEC)
							.networkSynchronized(dev.g2xmc.equipment.EquipmentQuality.STREAM_CODEC)
							.build());

	/**
	 * One VIT affix on an equipment stack (D115 first slice). Persisted and
	 * network-synchronised; an absent component is the pre-affix behaviour.
	 */
	public static final DataComponentType<dev.g2xmc.equipment.EquipmentAffix> AFFIX =
			Registry.register(
					net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE,
					G2xmc.id("affix"),
					DataComponentType.<dev.g2xmc.equipment.EquipmentAffix>builder()
							.persistent(dev.g2xmc.equipment.EquipmentAffix.CODEC)
							.networkSynchronized(dev.g2xmc.equipment.EquipmentAffix.STREAM_CODEC)
							.build());

	/**
	 * Equipment set membership on an equipment stack (D118 first slice).
	 *
	 * <p>Persisted and network-synchronised; an absent component is the old
	 * non-set behaviour. Only the field armour fixture currently carries it.
	 */
	public static final DataComponentType<dev.g2xmc.equipment.EquipmentSet> EQUIPMENT_SET =
			Registry.register(
					net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE,
					G2xmc.id("equipment_set"),
					DataComponentType.<dev.g2xmc.equipment.EquipmentSet>builder()
							.persistent(dev.g2xmc.equipment.EquipmentSet.CODEC)
							.networkSynchronized(dev.g2xmc.equipment.EquipmentSet.STREAM_CODEC)
							.build());

	/**
	 * Stat points granted by an equipped item (stat id -> points).
	 *
	 * <p>Equipment in this mod grants stat points instead of armour: the defensive
	 * part of those points converts to armour through VIT, so a piece cannot
	 * double-dip. See DECISIONS D46.
	 */
	public static final DataComponentType<java.util.Map<String, Integer>> STAT_POINTS = Registry.register(
			net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE,
			G2xmc.id("stat_points"),
			DataComponentType.<java.util.Map<String, Integer>>builder()
					.persistent(StatPointsCodec.CODEC)
					.networkSynchronized(StatPointsCodec.STREAM_CODEC)
					.build());

	/**
	 * Per-item disassembly recycle amount (D129 first slice).
	 *
	 * <p>Persisted and network-synchronised; an absent component means zero and
	 * the machine skips the stack. Item definitions may stamp this from decoded
	 * data later; tests stamp fixture values separately.
	 */
	public static final DataComponentType<dev.g2xmc.player.RecycleAmount> RECYCLE_AMOUNT =
			Registry.register(
					net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE,
					G2xmc.id("recycle_amount"),
					DataComponentType.<dev.g2xmc.player.RecycleAmount>builder()
							.persistent(dev.g2xmc.player.RecycleAmount.CODEC)
							.networkSynchronized(dev.g2xmc.player.RecycleAmount.STREAM_CODEC)
							.build());

	/** Full per-point rolls are kept apart from the legacy VIT-only fixture. */
	public static final DataComponentType<dev.g2xmc.equipment.GearRolls.State> GEAR_ROLL = Registry.register(
			net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE,
			G2xmc.id("gear_roll"),
			DataComponentType.<dev.g2xmc.equipment.GearRolls.State>builder()
					.persistent(dev.g2xmc.equipment.GearRollCodec.CODEC)
					.networkSynchronized(dev.g2xmc.equipment.GearRollCodec.STREAM_CODEC)
					.build());

	private G2Components() {
	}

	public static final DataComponentType<dev.g2xmc.equipment.ArmorPlateState> ARMOR_PLATE =
			Registry.register(
					net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE,
					G2xmc.id("armor_plate"),
					DataComponentType.<dev.g2xmc.equipment.ArmorPlateState>builder()
							.persistent(dev.g2xmc.equipment.ArmorPlateState.CODEC)
							.networkSynchronized(dev.g2xmc.equipment.ArmorPlateState.STREAM_CODEC)
							.build());

	public static void init() {
		// Force class initialisation so the registry entries above are created.
	}
}
