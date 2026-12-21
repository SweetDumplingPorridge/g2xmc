package dev.g2xmc.player;

import java.util.Objects;

import dev.g2xmc.G2xmc;
import dev.g2xmc.loot.LootPity;
import dev.g2xmc.loot.S08CharacterCounts;
import dev.g2xmc.loot.S08FoodTalent;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.player.Player;

/** Attachment wiring for {@link PlayerProfile}. */
public final class Profiles {
	public static final AttachmentType<Long> CREDIT_SPEND_REWARD = AttachmentRegistry
			.<Long>builder()
			.persistent(com.mojang.serialization.Codec.LONG)
			.copyOnDeath()
			.initializer(() -> 0L)
			.buildAndRegister(G2xmc.id("credit_spend_reward"));

	public static final AttachmentType<PlayerProfile> PROFILE = AttachmentRegistry
			.<PlayerProfile>builder()
			.persistent(PlayerProfile.CODEC)
			.copyOnDeath()
			.initializer(PlayerProfile::new)
			.buildAndRegister(G2xmc.id("profile"));

	/** Persistent two-phase disassembly ledger (D122), player-scoped like the profile. */
	public static final AttachmentType<DisassemblyLedger> DISASSEMBLY_LEDGER = AttachmentRegistry
			.<DisassemblyLedger>builder()
			.persistent(DisassemblyLedger.CODEC)
			.copyOnDeath()
			.initializer(DisassemblyLedger::new)
			.buildAndRegister(G2xmc.id("disassembly_ledger"));

	/** Persistent player-scoped pity counters (D126), separate from global state and drop wiring. */
	public static final AttachmentType<LootPity> LOOT_PITY = AttachmentRegistry
			.<LootPity>builder()
			.persistent(LootPity.CODEC)
			.copyOnDeath()
			.initializer(LootPity::new)
			.buildAndRegister(G2xmc.id("loot_pity"));

	/**
	 * Legacy single-counter S08 attachment kept registered so pre-six-slot saves load
	 * and can be migrated. It intentionally has no initializer: {@code hasAttached}
	 * must not fabricate a legacy value on fresh players.
	 */
	public static final AttachmentType<S08FoodTalent> S08_FOOD_TALENT = AttachmentRegistry
			.<S08FoodTalent>builder()
			.persistent(S08FoodTalent.CODEC)
			.copyOnDeath()
			.buildAndRegister(G2xmc.id("s08_food_talent"));

	/**
	 * Persistent six-character S08 counters. Fresh attachments default every slot to
	 * original CDO cache1/ready (D158/D159); runtime relogin sentinel ambiguity remains
	 * UNVERIFIED. Death copies the attachment (copyOnDeath).
	 */
	public static final AttachmentType<S08CharacterCounts> S08_CHARACTER_COUNTS = AttachmentRegistry
			.<S08CharacterCounts>builder()
			.persistent(S08CharacterCounts.CODEC)
			.copyOnDeath()
			.buildAndRegister(G2xmc.id("s08_character_counts"));

	private Profiles() {
	}

	public static void init() {
		// Class initialisation registers the attachment types.
	}

	private static PlayerProfile profileForAttachment(Player player) {
		PlayerProfile profile = player.getAttachedOrCreate(PROFILE, PlayerProfile::new);
		profile.ensureDefaults();
		return profile;
	}

	/**
	 * Migrates the legacy single-counter attachment only into the active character of
	 * the first access, leaving other slots at default1/ready. Called from {@link #get}
	 * so character switching (which reads the profile first) migrates before active
	 * changes. The legacy attachment is always removed to prevent duplicate migration,
	 * and an already-present six-slot attachment is never overwritten.
	 */
	private static void migrateLegacyS08(Player player, PlayerProfile profile) {
		if (!player.hasAttached(S08_FOOD_TALENT)) {
			return;
		}
		S08FoodTalent legacy = player.getAttached(S08_FOOD_TALENT);
		if (legacy != null && !player.hasAttached(S08_CHARACTER_COUNTS)) {
			S08CharacterCounts counts = new S08CharacterCounts();
			counts.setSlot(profile.active, legacy);
			player.setAttached(S08_CHARACTER_COUNTS, counts);
		}
		player.removeAttached(S08_FOOD_TALENT);
	}

	public static PlayerProfile get(Player player) {
		PlayerProfile profile = profileForAttachment(player);
		migrateLegacyS08(player, profile);
		return profile;
	}

	public static void set(Player player, PlayerProfile profile) {
		player.setAttached(PROFILE, profile);
	}

	public static DisassemblyLedger ledger(Player player) {
		return player.getAttachedOrCreate(DISASSEMBLY_LEDGER, DisassemblyLedger::new);
	}

	public static void setLedger(Player player, DisassemblyLedger ledger) {
		player.setAttached(DISASSEMBLY_LEDGER, ledger);
	}

	public static LootPity pity(Player player) {
		return player.getAttachedOrCreate(LOOT_PITY, LootPity::new);
	}

	public static void setPity(Player player, LootPity pity) {
		player.setAttached(LOOT_PITY, pity);
	}

	public static S08CharacterCounts s08CharacterCounts(Player player) {
		PlayerProfile profile = profileForAttachment(player);
		migrateLegacyS08(player, profile);
		return player.getAttachedOrCreate(S08_CHARACTER_COUNTS, S08CharacterCounts::new);
	}

	/** Returns the active character's slot, preserving the legacy single-counter API. */
	public static S08FoodTalent s08FoodTalent(Player player) {
		PlayerProfile profile = profileForAttachment(player);
		migrateLegacyS08(player, profile);
		return player.getAttachedOrCreate(S08_CHARACTER_COUNTS, S08CharacterCounts::new).slot(profile.active);
	}

	/** Replaces only the active character's slot, preserving the legacy setter API. */
	public static void setS08FoodTalent(Player player, S08FoodTalent talent) {
		Objects.requireNonNull(talent, "talent");
		PlayerProfile profile = profileForAttachment(player);
		migrateLegacyS08(player, profile);
		S08CharacterCounts counts = player.getAttachedOrCreate(S08_CHARACTER_COUNTS, S08CharacterCounts::new);
		counts.setSlot(profile.active, talent);
		player.setAttached(S08_CHARACTER_COUNTS, counts);
	}
}
