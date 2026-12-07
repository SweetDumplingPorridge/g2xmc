package dev.g2xmc.guide;

import java.util.List;

/** Stable chapter IDs, order and status shared by the vanilla book and future guide adapters. */
public final class GuideContents {
	private static final String PREFIX = "guide.g2xmc.";

	public enum Status {
		AVAILABLE("available"), PARTIAL("partial"), ADMIN("admin"), UNIMPLEMENTED("unimplemented");

		private final String id;

		Status(String id) {
			this.id = id;
		}

		public String translationKey() {
			return PREFIX + "status." + id;
		}
	}

	public record Chapter(String id, Status status) {
		public String titleKey() {
			return PREFIX + id + ".title";
		}

		public String bodyKey() {
			return PREFIX + id + ".body";
		}
	}

	public static final List<Chapter> CHAPTERS = List.of(
			new Chapter("start", Status.AVAILABLE),
			new Chapter("markers", Status.AVAILABLE),
			new Chapter("infected", Status.AVAILABLE),
			new Chapter("progress", Status.PARTIAL),
			new Chapter("combat", Status.AVAILABLE),
			new Chapter("test_gear", Status.ADMIN),
			new Chapter("ammo", Status.PARTIAL),
			new Chapter("gear", Status.UNIMPLEMENTED),
			new Chapter("economy", Status.UNIMPLEMENTED),
			new Chapter("bosses", Status.UNIMPLEMENTED),
			new Chapter("hud", Status.UNIMPLEMENTED));

	private GuideContents() {
	}
}
