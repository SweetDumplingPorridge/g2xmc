package dev.g2xmc.attachment;

/** A view grant belongs to one connection, player and level. Not a server permission. */
public final class AttachmentSession {
	private Object connection;
	private Object player;
	private Object level;
	private int lifetime;

	public void receive(Object source, Object current, Object owner, Object world, boolean allowed) {
		if (source == null || source != current) return;
		clear();
		if (allowed && owner != null && world != null) {
			connection = source;
			player = owner;
			level = world;
			lifetime = 100;
		}
	}

	public boolean allows(Object current, Object owner, Object world) {
		return lifetime > 0 && connection == current && player == owner && level == world;
	}

	public void tick(Object current, Object owner, Object world) {
		if (!allows(current, owner, world) || --lifetime == 0) clear();
	}

	public void clear() {
		connection = player = level = null;
		lifetime = 0;
	}
}
