package dev.g2xmc.gametest;

import dev.g2xmc.registry.PreviewItems;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

/**
 * Guards the art-preview stubs.
 *
 * <p>The point of these items is to be looked at in an inventory, so the things
 * that can silently break are the *ids*: a stub registered under the wrong
 * namespace, or a texture/stub mismatch, produces a missing-texture checkerboard
 * that looks like a generation failure rather than a wiring mistake. This test
 * fails loudly in that case.
 *
 * <p>It lives in its own class for readability but is <b>invoked from
 * SliceGameTest</b>: the {@code fabric-gametest} entrypoint in fabric.mod.json
 * names a single class, and only methods on that class are discovered. A standalone
 * annotated class compiles, runs under no test, and silently adds zero coverage --
 * which is exactly what happened on the first attempt. The guard test inside
 * SliceGameTest asserts that this class is reached.
 */
public final class PreviewItemsGameTest {
	private PreviewItemsGameTest() {
	}

	/**
	 * Every stub is registered under {@code preview:} and nothing else is.
	 *
	 * <p>Also checks the id round-trips through the registry, which is what the
	 * client uses to look up {@code assets/preview/...}.
	 */
	public static void assertStubsAreRegistered() {
		if (PreviewItems.all().isEmpty()) {
			throw new AssertionError("no preview stubs registered");
		}
		for (var entry : PreviewItems.all().entrySet()) {
			String name = entry.getKey();
			Item item = entry.getValue();
			Identifier expected = Identifier.fromNamespaceAndPath(PreviewItems.NAMESPACE, name);

			Identifier actual = BuiltInRegistries.ITEM.getKey(item);
			if (!expected.equals(actual)) {
				throw new AssertionError("stub '" + name + "' registered as " + actual
						+ ", expected " + expected);
			}
			if (BuiltInRegistries.ITEM.getValue(expected) != item) {
				throw new AssertionError("registry lookup by id failed for " + expected);
			}
			// A g2xmc: id here would mean the isolation the review asked for is gone.
			if ("g2xmc".equals(actual.getNamespace())) {
				throw new AssertionError("stub '" + name + "' leaked into the g2xmc namespace");
			}
		}
	}
}
