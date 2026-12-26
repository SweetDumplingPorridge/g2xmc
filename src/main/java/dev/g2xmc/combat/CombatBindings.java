package dev.g2xmc.combat;

public final class CombatBindings {
	private CombatBindings() {
	}

	public static boolean owns(boolean active, boolean managed, boolean focused, boolean screenOpen) {
		return active && managed && focused && !screenOpen;
	}

	public static int selectSlot(int number) {
		return switch (number) {
			case 1 -> 0;
			case 2 -> 1;
			case 3 -> 2;
			default -> -1;
		};
	}

	public enum Action {
		FIRE("key.g2xmc.combat_fire", 0, true),
		AIM("key.g2xmc.combat_aim", 1, true),
		SCOPE("key.g2xmc.combat_scope", 2, true),
		PRIMARY("key.g2xmc.combat_primary", 49, false),
		SECONDARY("key.g2xmc.combat_secondary", 50, false),
		SIDEARM("key.g2xmc.combat_sidearm", 51, false),
		LIGHT("key.g2xmc.combat_light", 52, false),
		HOLSTER("key.g2xmc.combat_holster", 53, false),
		RELOAD("key.g2xmc.combat_reload", 82, false),
		MELEE("key.g2xmc.combat_melee", 70, false),
		ROLL("key.g2xmc.combat_roll", 67, false),
		FIRE_MODE("key.g2xmc.combat_fire_mode", 66, false),
		SKILL("key.g2xmc.skill_one", 81, false),
		ULTIMATE("key.g2xmc.skill_two", 71, false),
		MEDICINE("key.g2xmc.combat_medicine", 84, false),
		FOOD("key.g2xmc.combat_food", 89, false),
		GIVE("key.g2xmc.combat_give", 72, false),
		BACKPACK("key.g2xmc.combat_backpack", 73, false),
		USE("key.g2xmc.combat_use", 69, false),
		TALENT("key.g2xmc.talent_screen", 75, false),
		MAP("key.g2xmc.combat_map", 77, false),
		CAMERA("key.g2xmc.combat_camera", 90, false),
		SIDE("key.g2xmc.combat_side", 258, false),
		LOOK("key.g2xmc.combat_look", 86, false),
		SPRINT("key.g2xmc.combat_sprint", 340, false),
		CROUCH("key.g2xmc.combat_crouch", 341, false),
		JUMP("key.g2xmc.combat_jump", 32, false),
		VAULT("key.g2xmc.combat_vault", 342, false);

		public final String id;
		public final int key;
		public final boolean mouse;

		Action(String id, int key, boolean mouse) {
			this.id = id;
			this.key = key;
			this.mouse = mouse;
		}
	}
}
