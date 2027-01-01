package dev.g2xmc.combat;

import dev.g2xmc.G2xmc;
import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.data.GameplayData;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;

/** Server playback follows accepted actions only. NoiseBus still owns enemy perception. */
public final class WeaponSounds {
	private record Pair(SoundEvent shot, SoundEvent reload) {}
	private static final Map<String, Pair> SOUNDS = new HashMap<>();

	private WeaponSounds() {}

	public enum Skill {
		SPELL_CHARGE("ultra_charge", .86f), ULTRA("ultra_burst", .86f), CHARGE("laser_charge", .62f), BEAM("laser_fire", .73f), EXO("exo_fire", .64f),
		RACK("slide_release", .66f), PISTOL_DRY("light_pistol_dry", .53f),
		PISTOL_SUPPRESSED("light_pistol_suppressed", .6f);
		private final SoundEvent event;
		private final float volume;

		Skill(String name, float volume) {
			this.event = register(name);
			this.volume = volume;
		}

		public SoundEvent event() {
			return event;
		}

		public void play(LivingEntity player) {
			player.level().playSound(null, player.blockPosition(), event, SoundSource.PLAYERS, volume, 1f);
		}
	}

	public static void init() {
		Skill.values(); // Initialize all events before the sound registry freezes.
		for (String id : GameplayData.weapons().keySet()) {
			SOUNDS.put(id, new Pair(register(id.equals("camera") ? "camera_shutter" : id + "_fire"),
					register(id + "_reload")));
		}
	}

	private static SoundEvent register(String name) {
		var id = G2xmc.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	/** Only a fitted suppressor changes the recording. Noise talents do not change the gun. */
	static void shot(LivingEntity player, GunState gun) {
		if ("light_pistol".equals(gun.model()) && gun.attachments().get(AttachmentSlot.MUZZLE)
				.filter(id -> AttachmentEffects.isSuppressor(gun.model(), AttachmentSlot.MUZZLE, id)).isPresent()) {
			Skill.PISTOL_SUPPRESSED.play(player);
		} else {
			shot(player, gun.model());
		}
	}

	public static void shot(LivingEntity player, String id) {
		player.level().playSound(null, player.blockPosition(), SOUNDS.get(id).shot(), SoundSource.PLAYERS,
				"camera".equals(id) ? .85f : .66f, 1f);
	}

	public static void reload(LivingEntity player, String id) {
		player.level().playSound(null, player.blockPosition(), SOUNDS.get(id).reload(), SoundSource.PLAYERS,
				"revolve".equals(id) ? .28f : .76f, 1f);
	}
}
