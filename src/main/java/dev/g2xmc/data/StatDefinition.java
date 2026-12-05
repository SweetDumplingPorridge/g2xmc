package dev.g2xmc.data;

import java.util.List;

import dev.g2xmc.stats.StatChannel;

/** One of the six stat definitions from {@code stats.json}. */
public record StatDefinition(String id, String display, List<Gain> gains) {

	public record Gain(StatChannel channel, double perPoint) {
	}

	public double perPoint(StatChannel channel) {
		for (Gain gain : gains) {
			if (gain.channel() == channel) {
				return gain.perPoint();
			}
		}
		return 0.0;
	}

	public boolean feeds(StatChannel channel) {
		for (Gain gain : gains) {
			if (gain.channel() == channel) {
				return true;
			}
		}
		return false;
	}
}
