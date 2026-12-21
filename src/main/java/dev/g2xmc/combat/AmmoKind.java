package dev.g2xmc.combat;

import java.util.Locale;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

/** 原作内容清单的 8 个弹药枚举。 */
public enum AmmoKind {
	DEF("def"),
	LIGHT("light"),
	HP("hp"),
	DAM("dam"),
	FIRE("fire"),
	AP("ap"),
	NS("ns"),
	BAD("bad");

	public static final Codec<AmmoKind> CODEC = Codec.STRING.comapFlatMap(
			raw -> {
				AmmoKind kind = byId(raw);
				return kind == null
						? DataResult.error(() -> "unknown ammo kind " + raw)
						: DataResult.success(kind);
			},
			AmmoKind::id);

	private final String id;

	AmmoKind(String id) {
		this.id = id;
	}

	public String id() {
		return this.id;
	}

	/** 接受 def、ammo_light、g2xmc:ammo_light 三种既有写法。 */
	public static AmmoKind byId(String raw) {
		if (raw == null) {
			return null;
		}
		String id = raw.trim().toLowerCase(Locale.ROOT);
		int colon = id.indexOf(':');
		if (colon >= 0) {
			id = id.substring(colon + 1);
		}
		if (id.startsWith("ammo_")) {
			id = id.substring(5);
		}
		for (AmmoKind kind : values()) {
			if (kind.id.equals(id)) {
				return kind;
			}
		}
		return null;
	}
}
