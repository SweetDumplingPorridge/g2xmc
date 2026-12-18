package dev.g2xmc.player;

import dev.g2xmc.G2xmc;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.player.Player;

/** Attachment wiring for {@link PlayerProfile}. */
public final class Profiles {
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

	private Profiles() {
	}

	public static void init() {
		// Class initialisation registers the attachment type.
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
}
