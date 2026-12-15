package dev.g2xmc.hearing;

/** Which sense wins when sound and weak vision compete (S6-2, {@code D101}). */
public enum HearingPriority {
	/** Hearing first: a valid new sound resets vision progress and takes priority. */
	HEARING_FIRST,
	/** Vision first: vision confirmation keeps its progress and takes priority. */
	VISION_FIRST
}
