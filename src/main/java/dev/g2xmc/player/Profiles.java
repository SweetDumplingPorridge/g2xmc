package dev.g2xmc.player;

import java.util.Objects;

import dev.g2xmc.G2xmc;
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

	public static PlayerProfile get(Player player) {
		PlayerProfile profile = player.getAttachedOrCreate(PROFILE, PlayerProfile::new);
		profile.ensureDefaults();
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

	public static S08CharacterCounts s08CharacterCounts(Player player) {
		return player.getAttachedOrCreate(S08_CHARACTER_COUNTS, S08CharacterCounts::new);
	}

	/** Returns the active character's slot, preserving the legacy single-counter API. */
	public static S08FoodTalent s08FoodTalent(Player player) {
		return s08CharacterCounts(player).slot(get(player).active);
	}

	/** Replaces only the active character's slot, preserving the legacy setter API. */
	public static void setS08FoodTalent(Player player, S08FoodTalent talent) {
		Objects.requireNonNull(talent, "talent");
		S08CharacterCounts counts = s08CharacterCounts(player);
		counts.setSlot(get(player).active, talent);
		player.setAttached(S08_CHARACTER_COUNTS, counts);
	}
}
