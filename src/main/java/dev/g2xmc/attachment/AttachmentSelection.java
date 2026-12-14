package dev.g2xmc.attachment;

/**
 * One display-only confirmation at a time. No implicit retry or prediction:
 * an inventory observation invalidates both stages of the old selection.
 */
public final class AttachmentSelection {
	private boolean armed;
	private int waiting;
	private boolean unconfirmed;
	private boolean observed;

	public boolean confirm(boolean eligible, boolean unchanged) {
		if (!eligible || !unchanged || waiting > 0) {
			armed = false;
			return false;
		}
		unconfirmed = false;
		if (!armed) {
			armed = true;
			return false;
		}
		armed = false;
		observed = false;
		waiting = 40;
		return true;
	}

	public void changed() {
		observed = true;
		armed = false;
		unconfirmed = false;
	}

	public void tick() {
		if (waiting > 0 && --waiting == 0) unconfirmed = !observed;
	}

	public boolean armed() { return armed; }
	public boolean waiting() { return waiting > 0; }
	public boolean unconfirmed() { return unconfirmed; }
}
