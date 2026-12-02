package dev.placeholder.mod.gametest;

import dev.placeholder.mod.PlaceholderMod;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

/**
 * Smoke tests that prove the in-game (GameTest) harness works headless and that
 * the mod is present on the GameTest runtime classpath.
 *
 * <p>Run with {@code ./gradlew runGameTest}. The empty 8x8 structure shipped by
 * {@code fabric-gametest-api-v1} is used, so no structure files are needed.
 * Real behaviour tests belong here once the mod has behaviour.
 */
public final class WorkspaceGameTest {
	@GameTest(maxTicks = 40)
	public void harnessAndModCodeAreAvailable(GameTestHelper helper) {
		Identifier dimension = helper.getLevel().dimension().identifier();

		if (!Level.OVERWORLD.identifier().equals(dimension)) {
			throw new AssertionError("GameTest server should run in the overworld, was " + dimension);
		}

		if (!PlaceholderMod.MOD_ID.equals(PlaceholderMod.id("gametest_probe").getNamespace())) {
			throw new AssertionError("Identifier built by the mod must use the mod id as namespace");
		}

		helper.succeed();
	}
}
