package dev.g2xmc.player;

import dev.g2xmc.G2xmc;
import dev.g2xmc.loot.LootPity;
import dev.g2xmc.loot.S08FoodTalent;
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

	/** Persistent player-scoped pity counters (D126), separate from global state and drop wiring. */
	public static final AttachmentType<LootPity> LOOT_PITY = AttachmentRegistry
			.<LootPity>builder()
			.persistent(LootPity.CODEC)
			.copyOnDeath()
			.initializer(LootPity::new)
			.buildAndRegister(G2xmc.id("loot_pity"));

	/**
	 * Persistent S08 food-guarantee state (D145), not wired to kills or drops yet.
	 * Fresh attachments default to original saved cache1/ready (D159), so under the
	 * static model a fresh save with survival_008 active reports due on its first
	 * death (D160 consequence test); actual relogin/switch runtime is UNVERIFIED.
	 */
	public static final AttachmentType<S08FoodTalent> S08_FOOD_TALENT = AttachmentRegistry
			.<S08FoodTalent>builder()
			.persistent(S08FoodTalent.CODEC)
			.copyOnDeath()
			.initializer(S08FoodTalent::originalDefault)
			.buildAndRegister(G2xmc.id("s08_food_talent"));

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

	public static LootPity pity(Player player) {
		return player.getAttachedOrCreate(LOOT_PITY, LootPity::new);
	}

	public static void setPity(Player player, LootPity pity) {
		player.setAttached(LOOT_PITY, pity);
	}

	public static S08FoodTalent s08FoodTalent(Player player) {
		return player.getAttachedOrCreate(S08_FOOD_TALENT, S08FoodTalent::originalDefault);
	}

	public static void setS08FoodTalent(Player player, S08FoodTalent talent) {
		player.setAttached(S08_FOOD_TALENT, talent);
	}
}
