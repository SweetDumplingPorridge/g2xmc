package dev.g2xmc.workstation;

import dev.g2xmc.G2xmc;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** Registers exactly six separate workstation blocks and their block items. */
public final class WorkstationBlocks {
	public static final WorkstationBlock MARKET = register(WorkstationKind.MARKET);
	public static final WorkstationBlock WAREHOUSE = register(WorkstationKind.WAREHOUSE);
	public static final WorkstationBlock RESPEC = register(WorkstationKind.RESPEC);
	public static final WorkstationBlock WEAPON = register(WorkstationKind.WEAPON);
	public static final WorkstationBlock ARMOR = register(WorkstationKind.ARMOR);
	public static final WorkstationBlock BOARD = register(WorkstationKind.BOARD);

	private WorkstationBlocks() {
	}

	private static WorkstationBlock register(WorkstationKind kind) {
		Identifier id = G2xmc.id(kind.blockId());
		WorkstationBlock block = Registry.register(BuiltInRegistries.BLOCK, id,
				new WorkstationBlock(BlockBehaviour.Properties.of()
						.setId(ResourceKey.create(Registries.BLOCK, id))
						.strength(3.5f, 6.0f)
						.requiresCorrectToolForDrops()
						.noLootTable()
						.sound(SoundType.METAL), kind));
		Registry.register(BuiltInRegistries.ITEM, id,
				new BlockItem(block, new Item.Properties()
						.setId(ResourceKey.create(Registries.ITEM, id))
						.useBlockDescriptionPrefix()));
		return block;
	}

	public static void init() {
		// Class initialisation registers the six blocks and their items.
	}
}
