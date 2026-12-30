package dev.g2xmc.skill;

/** Original AI_VIP_event_selecter weights. Safety and cooldown checks belong to the actor. */
final class CompanionDecision {
	private CompanionDecision() {}

	static double weight(int danger, double full, double ownerHP, double unitHP, boolean ultimate) {
		if (danger <= 0) return 0;
		double bonus = pressure(ownerHP) + pressure(unitHP);
		return Math.min(1, danger / Math.max(1, full) + (ultimate ? bonus / 2 : bonus));
	}

	private static double pressure(double hp) {
		return hp < .25 ? .10 : hp < .5 ? .05 : 0;
	}

	/** 0 keeps the gun, 1 chooses Q, 2 chooses G. Each ready action gets one independent roll. */
	static int choose(boolean emergency, double q, double g, double qRoll, double gRoll) {
		if (emergency && qRoll < q) return 1;
		if (gRoll < g) return 2;
		return qRoll < q ? 1 : 0;
	}
}
