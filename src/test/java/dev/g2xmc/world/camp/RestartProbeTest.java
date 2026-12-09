package dev.g2xmc.world.camp;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.g2xmc.player.PlayerProfile;
import dev.g2xmc.world.camp.FacilityAuthorization.Facility;
import dev.g2xmc.world.camp.FacilityAuthorization.FeeKind;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/**
 * Restart verification with a real process boundary (PR #34 review, NOTE-1).
 *
 * <p>The other restart tests round-trip a codec inside one JVM. That still shares every
 * static, so it cannot show that a fresh process — no cached profile, no ledger object —
 * makes the same decision from the files alone. This test writes both saves, runs
 * {@link RestartProbe} in a separate JVM, and asserts on what it reports.
 */
class RestartProbeTest {
	private static final ResourceKey<Level> OVERWORLD =
			ResourceKey.create(Registries.DIMENSION, Identifier.parse("minecraft:overworld"));
	private static final UUID PAYER = new UUID(0x51, 0x1);
	private static final UUID SETTLEMENT = new UUID(0x51, 0x3);
	private static final long FEE = 40L;

	@Test
	void thePlayerSaveThatLandedMeansNothingIsOwedEvenWithALostAuthorization(@TempDir Path dir)
			throws Exception {
		// Order A: the player save landed (debited, settled), the world receipt lost its
		// paid flag and the authorization. A fresh process must owe nothing.
		PlayerProfile profile = profile(60L, true);
		CampSavedData world = world(false, false);

		String line = runProbe(dir, world, profile, false);
		assertTrue(line.contains("unpaid="), line);
		assertTrue(line.contains("unpaid= balance=60 settled=1 authorized=false charged=0"),
				"the player save is authoritative, so nothing is owed: " + line);
	}

	@Test
	void aCompletedWorldReceiptIsChargedOnceAndThenStaysCharged(@TempDir Path dir) throws Exception {
		// Order B: the world save landed complete, the player save did not. A fresh process
		// must see the money as owed, charge it, save that, and the next process must agree.
		PlayerProfile profile = profile(100L, false);
		CampSavedData world = world(true, true);

		String first = runProbe(dir, world, profile, false);
		assertTrue(first.contains("unpaid=" + SETTLEMENT + ":" + FEE), first);
		assertTrue(first.contains("balance=100 settled=0 authorized=true charged=0"), first);

		String charged = runProbe(dir, world, profile, true);
		assertTrue(charged.contains("charged=1"), "the probe must charge the lost receipt: " + charged);
		assertTrue(charged.contains("unpaid= balance=60 settled=1 authorized=true"), charged);

		// A third process reads the profile the second one wrote: the charge is durable and
		// is not repeated.
		String after = runProbe(dir, world, profile, false);
		assertTrue(after.contains("charged=0"), after);
		assertTrue(after.contains("unpaid= balance=60 settled=1"), "no second charge: " + after);
	}

	private static PlayerProfile profile(long credits, boolean settled) {
		PlayerProfile profile = new PlayerProfile();
		profile.credits = credits;
		if (settled) {
			profile.markSettled(SETTLEMENT);
		}
		return profile;
	}

	private static CampSavedData world(boolean paid, boolean complete) {
		CampSavedData data = new CampSavedData();
		UUID campId = data.registerCamp(OVERWORLD, 0, 64, 0).campId();
		data.putReceipt(new CampSavedData.Receipt(SETTLEMENT, data.worldId(), campId,
				Facility.WEAPON_VAULT, PAYER, FeeKind.STANDARD, FEE,
				false, paid, complete, false, complete));
		if (complete) {
			data.authorize(campId, Facility.WEAPON_VAULT);
		}
		return data;
	}

	/**
	 * Runs the probe process against the given state.
	 *
	 * <p>The world file is written every time; the profile file only when it does not exist
	 * yet, because a {@code --charge} probe writes it back and the next probe has to read
	 * what that process saved.
	 *
	 * <p>The classpath goes through the {@code CLASSPATH} environment variable rather than
	 * the command line: it is long enough to exceed the Windows limit, and an argument file
	 * would need every backslash escaped.
	 */
	private static String runProbe(Path dir, CampSavedData world, PlayerProfile profile, boolean charge)
			throws IOException, InterruptedException {
		Path worldFile = dir.resolve("camp_ledger.nbt");
		Path profileFile = dir.resolve("profile.nbt");
		NbtIo.writeCompressed((CompoundTag) CampSavedData.TYPE.codec()
				.encodeStart(NbtOps.INSTANCE, world).getOrThrow(), worldFile);
		if (!java.nio.file.Files.exists(profileFile)) {
			NbtIo.writeCompressed((CompoundTag) PlayerProfile.CODEC
					.encodeStart(NbtOps.INSTANCE, profile).getOrThrow(), profileFile);
		}
		UUID campId = world.camps().get(0).campId();

		Path java = Path.of(System.getProperty("java.home"), "bin",
				System.getProperty("os.name").toLowerCase().contains("win") ? "java.exe" : "java");
		ProcessBuilder builder = new ProcessBuilder(java.toString(),
				RestartProbe.class.getName(),
				worldFile.toAbsolutePath().toString(),
				profileFile.toAbsolutePath().toString(),
				PAYER.toString(), campId.toString());
		if (charge) {
			builder.command().add("--charge");
		}
		builder.environment().put("CLASSPATH", System.getProperty("java.class.path"));
		builder.redirectErrorStream(true);
		Process process = builder.start();
		String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
		assertTrue(process.waitFor(120, TimeUnit.SECONDS), "the probe process must finish");
		assertEquals(0, process.exitValue(), () -> "probe failed:\n" + output);
		for (String line : output.lines().toList()) {
			if (line.startsWith("PROBE ")) {
				return line;
			}
		}
		throw new AssertionError("the probe printed no result:\n" + output);
	}
}
