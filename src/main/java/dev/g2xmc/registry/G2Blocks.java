package dev.g2xmc.registry;

import java.util.Set;

import dev.g2xmc.G2xmc;
import dev.g2xmc.block.MarkerBlock;
import dev.g2xmc.block.MarkerBlockEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Blocks and their block entity types. */
public final class G2Blocks {
	/** Obsidian-grade hardness/blast resistance, no drops. */
	public static final Block MARKER = Registry.register(
			BuiltInRegistries.BLOCK,
			G2xmc.id("marker"),
			new MarkerBlock(BlockBehaviour.Properties.of()
					.setId(ResourceKey.create(Registries.BLOCK, G2xmc.id("marker")))
					.strength(50.0f, 1200.0f)
					.requiresCorrectToolForDrops()
					.noLootTable()
					.lightLevel(state -> state.getValue(MarkerBlock.LIT) ? 14 : 0)
					.noOcclusion().sound(SoundType.STONE)));

	public static final Block MARKER_BASE = Registry.register(
			BuiltInRegistries.BLOCK,
			G2xmc.id("marker_base"),
			new Block(BlockBehaviour.Properties.of()
					.setId(ResourceKey.create(Registries.BLOCK, G2xmc.id("marker_base")))
					.strength(50.0f, 1200.0f)
					.requiresCorrectToolForDrops()
					.noLootTable()
					.sound(SoundType.DEEPSLATE_BRICKS)));

	public static final Block AMMO_PRESS = Registry.register(
			BuiltInRegistries.BLOCK,
			G2xmc.id("ammo_press"),
			new dev.g2xmc.block.AmmoPressBlock(BlockBehaviour.Properties.of()
					.setId(ResourceKey.create(Registries.BLOCK, G2xmc.id("ammo_press")))
					.strength(3.5f, 6.0f)
					.requiresCorrectToolForDrops()
					.sound(SoundType.METAL)));

	public static final Item AMMO_PRESS_ITEM = Registry.register(
			BuiltInRegistries.ITEM,
			G2xmc.id("ammo_press"),
			new BlockItem(AMMO_PRESS, new Item.Properties()
					.setId(ResourceKey.create(Registries.ITEM, G2xmc.id("ammo_press")))
					.useBlockDescriptionPrefix()));

	public static final Block WEAPON_VAULT = Registry.register(
			BuiltInRegistries.BLOCK,
			G2xmc.id("weapon_vault"),
			new dev.g2xmc.block.WeaponVaultBlock(BlockBehaviour.Properties.of()
					.setId(ResourceKey.create(Registries.BLOCK, G2xmc.id("weapon_vault")))
					.strength(3.5f, 6.0f)
					.requiresCorrectToolForDrops()
					.sound(SoundType.METAL)));

	public static final Item WEAPON_VAULT_ITEM = Registry.register(
			BuiltInRegistries.ITEM,
			G2xmc.id("weapon_vault"),
			new BlockItem(WEAPON_VAULT, new Item.Properties()
					.setId(ResourceKey.create(Registries.ITEM, G2xmc.id("weapon_vault")))
					.useBlockDescriptionPrefix()));

	public static final Block MEMBER_STATION = Registry.register(
			BuiltInRegistries.BLOCK,
			G2xmc.id("member_station"),
			new dev.g2xmc.block.MemberStationBlock(BlockBehaviour.Properties.of()
					.setId(ResourceKey.create(Registries.BLOCK, G2xmc.id("member_station")))
					.strength(3.5f, 6.0f)
					.requiresCorrectToolForDrops()
					.sound(SoundType.METAL)));

	public static final Item MEMBER_STATION_ITEM = Registry.register(
			BuiltInRegistries.ITEM,
			G2xmc.id("member_station"),
			new BlockItem(MEMBER_STATION, new Item.Properties()
					.setId(ResourceKey.create(Registries.ITEM, G2xmc.id("member_station")))
					.useBlockDescriptionPrefix()));

	public static final Block TRAVEL_BEACON = Registry.register(
			BuiltInRegistries.BLOCK,
			G2xmc.id("travel_beacon"),
			new dev.g2xmc.block.TravelBeaconBlock(BlockBehaviour.Properties.of()
					.setId(ResourceKey.create(Registries.BLOCK, G2xmc.id("travel_beacon")))
					.strength(3.5f, 6.0f)
					.lightLevel(state -> 10)
					.requiresCorrectToolForDrops()
					.sound(SoundType.METAL)));

	public static final Item TRAVEL_BEACON_ITEM = Registry.register(
			BuiltInRegistries.ITEM,
			G2xmc.id("travel_beacon"),
			new BlockItem(TRAVEL_BEACON, new Item.Properties()
					.setId(ResourceKey.create(Registries.ITEM, G2xmc.id("travel_beacon")))
					.useBlockDescriptionPrefix()));

	public static final Block DISASSEMBLY_MACHINE = Registry.register(
			BuiltInRegistries.BLOCK,
			G2xmc.id("disassembly_machine"),
			new dev.g2xmc.block.DisassemblyMachineBlock(BlockBehaviour.Properties.of()
					.setId(ResourceKey.create(Registries.BLOCK, G2xmc.id("disassembly_machine")))
					.strength(3.5f, 6.0f)
					.requiresCorrectToolForDrops()
					.sound(SoundType.METAL)));

	public static final Item DISASSEMBLY_MACHINE_ITEM = Registry.register(
			BuiltInRegistries.ITEM,
			G2xmc.id("disassembly_machine"),
			new BlockItem(DISASSEMBLY_MACHINE, new Item.Properties()
					.setId(ResourceKey.create(Registries.ITEM, G2xmc.id("disassembly_machine")))
					.useBlockDescriptionPrefix()));

	public static final BlockEntityType<dev.g2xmc.block.DisassemblyMachineBlockEntity> DISASSEMBLY_MACHINE_BE =
			Registry.register(
					BuiltInRegistries.BLOCK_ENTITY_TYPE,
					G2xmc.id("disassembly_machine"),
					new BlockEntityType<>(dev.g2xmc.block.DisassemblyMachineBlockEntity::new,
							Set.of(DISASSEMBLY_MACHINE, AMMO_PRESS)));

	public static final Block NECRO_SPAWNER = Registry.register(
			BuiltInRegistries.BLOCK,
			G2xmc.id("necro_spawner"),
			new dev.g2xmc.block.NecromorphSpawnerBlock(BlockBehaviour.Properties.of()
					.setId(ResourceKey.create(Registries.BLOCK, G2xmc.id("necro_spawner")))
					.strength(5.0f, 9.0f)
					.requiresCorrectToolForDrops()
					.noLootTable()
					.lightLevel(state -> 9)
					.noOcclusion().sound(SoundType.METAL)));

	public static final Item NECRO_SPAWNER_ITEM = Registry.register(
			BuiltInRegistries.ITEM,
			G2xmc.id("necro_spawner"),
			new BlockItem(NECRO_SPAWNER, new Item.Properties()
					.setId(ResourceKey.create(Registries.ITEM, G2xmc.id("necro_spawner")))
					.useBlockDescriptionPrefix()));

	public static final BlockEntityType<dev.g2xmc.block.NecromorphSpawnerBlockEntity> SPAWNER_BE = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			G2xmc.id("necro_spawner"),
			new BlockEntityType<>(dev.g2xmc.block.NecromorphSpawnerBlockEntity::new, Set.of(NECRO_SPAWNER)));

	public static final BlockEntityType<MarkerBlockEntity> MARKER_BE = Registry.register(
			BuiltInRegistries.BLOCK_ENTITY_TYPE,
			G2xmc.id("marker"),
			new BlockEntityType<>(MarkerBlockEntity::new, Set.of(MARKER)));

	public static final Item MARKER_ITEM = Registry.register(
			BuiltInRegistries.ITEM,
			G2xmc.id("marker"),
			new BlockItem(MARKER, new Item.Properties()
					.setId(ResourceKey.create(Registries.ITEM, G2xmc.id("marker")))
					.useBlockDescriptionPrefix()));

	public static final Item MARKER_BASE_ITEM = Registry.register(
			BuiltInRegistries.ITEM,
			G2xmc.id("marker_base"),
			new BlockItem(MARKER_BASE, new Item.Properties()
					.setId(ResourceKey.create(Registries.ITEM, G2xmc.id("marker_base")))
					.useBlockDescriptionPrefix()));

	/** Communications terminal: obsidian-grade, no drops (design §2). */
	public static final Block CAMP_TERMINAL = Registry.register(
			BuiltInRegistries.BLOCK,
			G2xmc.id("camp_terminal"),
			new dev.g2xmc.block.CampTerminalBlock(BlockBehaviour.Properties.of()
					.setId(ResourceKey.create(Registries.BLOCK, G2xmc.id("camp_terminal")))
					.strength(50.0f, 1200.0f)
					.requiresCorrectToolForDrops()
					.noLootTable()
					.lightLevel(state -> 6)
					.sound(SoundType.METAL)));

	public static final Item CAMP_TERMINAL_ITEM = Registry.register(
			BuiltInRegistries.ITEM,
			G2xmc.id("camp_terminal"),
			new BlockItem(CAMP_TERMINAL, new Item.Properties()
					.setId(ResourceKey.create(Registries.ITEM, G2xmc.id("camp_terminal")))
					.useBlockDescriptionPrefix()));

	private G2Blocks() {
	}

	public static void init() {
		// Class initialisation registers blocks, block entity type and block items.
	}
}
