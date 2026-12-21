package dev.g2xmc.stats;

/** Optional channel-level bonus carried by an effective-stat map. */
public interface ChannelBonus {
	double bonus(StatChannel channel);
}
