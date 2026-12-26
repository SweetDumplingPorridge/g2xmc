package dev.g2xmc.combat;

import dev.g2xmc.G2xmc;
import dev.g2xmc.data.GameplayData;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** Server playback follows accepted actions only. NoiseBus still owns enemy perception. */
public final class WeaponSounds {
	private record Pair(SoundEvent shot, SoundEvent reload) {}
	private static final Map<String, Pair> SOUNDS = new HashMap<>();

	private WeaponSounds() {}

	public static void init() {
		for (String id : GameplayData.weapons().keySet()) {
			SOUNDS.put(id, new Pair(register(id.equals("camera") ? "camera_shutter" : id + "_fire"),
					register(id + "_reload")));
		}
	}

	private static SoundEvent register(String name) {
		var id = G2xmc.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void shot(ServerPlayer player, String id) {
		player.level().playSound(null, player.blockPosition(), SOUNDS.get(id).shot(), SoundSource.PLAYERS,
				"camera".equals(id) ? .85f : .66f, 1f);
	}

	public static void reload(ServerPlayer player, String id) {
		player.level().playSound(null, player.blockPosition(), SOUNDS.get(id).reload(), SoundSource.PLAYERS,
				"revolve".equals(id) ? .28f : .76f, 1f);
	}
}
