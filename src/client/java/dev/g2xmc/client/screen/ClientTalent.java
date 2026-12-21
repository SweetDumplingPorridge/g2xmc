package dev.g2xmc.client.screen;

import java.util.ArrayList;
import java.util.List;

import dev.g2xmc.net.TalentSyncPayload;

/**
 * Client mirror of the last talent snapshot.
 *
 * <p>Kept separately from {@link TalentScreen} so a snapshot that arrives while
 * the screen is closed still updates the model, and reopening the screen shows
 * current data instead of the state at the previous open.
 */
public final class ClientTalent {
	private static int points;
	private static double foodGain;

	public static double foodGain() {
		return foodGain;
	}
	private static final List<TalentSyncPayload.Entry> LEVELS = new ArrayList<>();

	private ClientTalent() {
	}

	public static void apply(TalentSyncPayload payload) {
		points = payload.points();
		LEVELS.clear();
		LEVELS.addAll(payload.levels());
		var snapshot = new dev.g2xmc.player.CharacterState();
		for (var entry : LEVELS) snapshot.talents.put(entry.id(), entry.level());
		foodGain = dev.g2xmc.talent.TalentModifiers.effect(snapshot,
				dev.g2xmc.loot.S08FoodHeal.FOOD_HEALING_TALENT_KEY);
	}

	public static TalentSyncPayload snapshot() {
		return new TalentSyncPayload(points, List.copyOf(LEVELS));
	}

	public static int points() {
		return points;
	}

	public static void reset() {
		points = 0;
		foodGain = 0;
		LEVELS.clear();
	}
}
