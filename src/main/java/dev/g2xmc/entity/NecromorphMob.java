package dev.g2xmc.entity;

/** Marker interface implemented by every necromorph body type. */
public interface NecromorphMob {
	/**
	 * Stops running vanilla target-selector goals so a target cleared by the
	 * hearing priority cannot be re-asserted by a running goal's
	 * {@code canContinueToUse} (26.2 {@code TargetGoal} re-sets its cached target
	 * every cleanup tick). Implemented by each body type because the protected
	 * {@code Mob#targetSelector} is only reachable from a {@code Mob} subclass.
	 */
	void releaseTargetGoals();

	/** A single synced game time per committed attack. Never restored from a save. */
	interface Striker extends NecromorphMob {
		long strikeStart();
		void strikeStart(long time);
	}
}
