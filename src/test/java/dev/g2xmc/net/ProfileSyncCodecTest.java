package dev.g2xmc.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.g2xmc.player.PlayerProfile;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;

class ProfileSyncCodecTest {
	private static RegistryFriendlyByteBuf buffer() {
		return new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
	}

	@Test
	void aSnapshotRoundTrips() {
		Map<String, Integer> stats = new LinkedHashMap<>();
		stats.put("str", 12);
		stats.put("vit", 8);
		stats.put("dex", 5);
		stats.put("agi", 4);
		stats.put("int", 7);
		stats.put("pow", 3);
		Map<String, Integer> skills = new LinkedHashMap<>();
		skills.put("aya_active", 1);
		skills.put("aya_ultimate", 3);
		ProfileSyncPayload original = new ProfileSyncPayload("aya", 5, 2, stats, skills,
				0x8000000000000001L);

		RegistryFriendlyByteBuf buffer = buffer();
		ProfileSyncPayload.CODEC.encode(buffer, original);
		assertEquals(original, ProfileSyncPayload.CODEC.decode(buffer));
	}

	@Test
	void theWireLayoutIsPinned() {
		RegistryFriendlyByteBuf buffer = buffer();
		buffer.writeUtf("aya");
		buffer.writeVarInt(4);
		buffer.writeVarInt(1);
		buffer.writeVarInt(2);
		buffer.writeUtf("str");
		buffer.writeVarInt(7);
		buffer.writeUtf("vit");
		buffer.writeVarInt(3);
		buffer.writeVarInt(1);
		buffer.writeUtf("aya_active");
		buffer.writeVarInt(1);
		buffer.writeLong(99L);

		ProfileSyncPayload decoded = ProfileSyncPayload.CODEC.decode(buffer);
		assertEquals("aya", decoded.active());
		assertEquals(4, decoded.statePoints());
		assertEquals(1, decoded.skillPoints());
		assertEquals(Map.of("str", 7, "vit", 3), decoded.stats());
		assertEquals(Map.of("aya_active", 1), decoded.unlockedSkills());
		assertEquals(99L, decoded.version());
	}

	@Test
	void unknownOrDuplicateStatsAreRejected() {
		RegistryFriendlyByteBuf unknown = buffer();
		unknown.writeUtf("aya");
		unknown.writeVarInt(0);
		unknown.writeVarInt(0);
		unknown.writeVarInt(1);
		unknown.writeUtf("luck");
		unknown.writeVarInt(1);
		assertThrows(DecoderException.class, () -> ProfileSyncPayload.CODEC.decode(unknown));

		RegistryFriendlyByteBuf duplicate = buffer();
		duplicate.writeUtf("aya");
		duplicate.writeVarInt(0);
		duplicate.writeVarInt(0);
		duplicate.writeVarInt(2);
		duplicate.writeUtf("str");
		duplicate.writeVarInt(1);
		duplicate.writeUtf("str");
		duplicate.writeVarInt(2);
		assertThrows(DecoderException.class, () -> ProfileSyncPayload.CODEC.decode(duplicate));
	}

	@Test
	void oversizedListsAndNegativePointsAreRejected() {
		RegistryFriendlyByteBuf tooManyStats = buffer();
		tooManyStats.writeUtf("aya");
		tooManyStats.writeVarInt(0);
		tooManyStats.writeVarInt(0);
		tooManyStats.writeVarInt(1000);
		assertThrows(DecoderException.class, () -> ProfileSyncPayload.CODEC.decode(tooManyStats));

		RegistryFriendlyByteBuf negative = buffer();
		negative.writeUtf("aya");
		negative.writeVarInt(-1);
		assertThrows(DecoderException.class, () -> ProfileSyncPayload.CODEC.decode(negative));
	}

	@Test
	void invalidSkillIdsOrLevelsAreRejected() {
		RegistryFriendlyByteBuf unknown = buffer();
		unknown.writeUtf("aya");
		unknown.writeVarInt(0);
		unknown.writeVarInt(0);
		unknown.writeVarInt(0);
		unknown.writeVarInt(1);
		unknown.writeUtf("not_a_skill");
		unknown.writeVarInt(1);
		assertThrows(DecoderException.class, () -> ProfileSyncPayload.CODEC.decode(unknown));

		RegistryFriendlyByteBuf overLevel = buffer();
		overLevel.writeUtf("aya");
		overLevel.writeVarInt(0);
		overLevel.writeVarInt(0);
		overLevel.writeVarInt(0);
		overLevel.writeVarInt(1);
		overLevel.writeUtf("aya_active");
		overLevel.writeVarInt(2);
		assertThrows(DecoderException.class, () -> ProfileSyncPayload.CODEC.decode(overLevel));
	}

	@Test
	void versionIsStableAndCoversAllCharacterState() {
		PlayerProfile base = new PlayerProfile();
		base.ensureDefaults();
		long baseline = ProfileSync.version(base);

		PlayerProfile same = new PlayerProfile();
		same.ensureDefaults();
		assertEquals(baseline, ProfileSync.version(same));

		PlayerProfile points = new PlayerProfile();
		points.ensureDefaults();
		points.of("aya").statePoints = 1;
		assertNotEquals(baseline, ProfileSync.version(points));

		PlayerProfile stats = new PlayerProfile();
		stats.ensureDefaults();
		stats.of("aya").stats.put("str", 1);
		assertNotEquals(baseline, ProfileSync.version(stats));

		PlayerProfile skills = new PlayerProfile();
		skills.ensureDefaults();
		skills.of("aya").skills.put("aya_active", 1);
		assertNotEquals(baseline, ProfileSync.version(skills));

		PlayerProfile otherCharacter = new PlayerProfile();
		otherCharacter.ensureDefaults();
		otherCharacter.of("mmj").talents.put("battle_005", 1);
		assertNotEquals(baseline, ProfileSync.version(otherCharacter));

		PlayerProfile active = new PlayerProfile();
		active.ensureDefaults();
		active.active = "ten";
		assertNotEquals(baseline, ProfileSync.version(active));
	}
}
