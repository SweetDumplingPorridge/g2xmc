package dev.g2xmc.registry;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

import dev.g2xmc.G2xmc;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

/**
 * Items that exist only so the art pipeline can be looked at in an inventory.
 *
 * <p>These are <b>not</b> game content: no recipe, no loot, no drop, no definition
 * row, nothing references them from gameplay code. They exist because the issue #9
 * review asked to judge generated 16x16 sprites "at 1x on a light and a dark
 * inventory slot" inside the actual game rather than on a composed sheet.
 *
 * <p>They live in their own {@code preview:} namespace rather than under
 * {@code g2xmc:} on purpose:
 *
 * <ul>
 *   <li>a resource pack or a later real item can take a {@code g2xmc:} id without
 *       colliding with a preview stub;</li>
 *   <li>anything that enumerates real content by namespace skips them;</li>
 *   <li>deleting this one class plus {@code assets/preview/} removes every trace,
 *       which is what "isolated preview" has to mean.</li>
 * </ul>
 *
 * <p>The item set is fixed and small, so it is a static list rather than a table
 * read from JSON -- there is nothing to configure, and a stale JSON row would
 * outlive the class that reads it.
 */
public final class PreviewItems {
	/** Namespace for every preview stub; deliberately not {@code g2xmc}. */
	public static final String NAMESPACE = "preview";

	/**
	 * Boots, candidate 1: the frozen baseline (boot shaft and toe read apart).
	 * Candidate 0 is kept beside it because the review asked for the pair.
	 */
	public static final Item BOOTS_A = stub("preview_boots_a");
	public static final Item BOOTS_B = stub("preview_boots_b");

	/** Helmet, candidate 0: eye band and visor read at 1x. */
	public static final Item HELMET = stub("preview_helmet");

	/** Blade, candidate 0: clean diagonal silhouette, kept as a gear control. */
	public static final Item BLADE = stub("preview_blade");

	private static final Map<String, Item> ALL = collect();

	private PreviewItems() {
	}

	public static void init() {
		// Class initialisation registers every stub.
	}

	/** Immutable view, keyed by the id used in {@code /give}. */
	public static Map<String, Item> all() {
		return ALL;
	}

	private static Map<String, Item> collect() {
		Map<String, Item> out = new LinkedHashMap<>();
		out.put("preview_boots_a", BOOTS_A);
		out.put("preview_boots_b", BOOTS_B);
		out.put("preview_helmet", HELMET);
		out.put("preview_blade", BLADE);
		return Collections.unmodifiableMap(out);
	}

	/** Same shape as {@link G2Items}' helper, but pinned to the preview namespace. */
	private static Item stub(String name) {
		Identifier id = Identifier.fromNamespaceAndPath(NAMESPACE, name);
		Item.Properties properties = new Item.Properties().stacksTo(1);
		properties.setId(ResourceKey.create(Registries.ITEM, id));
		return Registry.register(BuiltInRegistries.ITEM, id, new Item(properties));
	}
}
