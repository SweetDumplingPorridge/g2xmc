package dev.g2xmc.workstation;

/** The six independent workstations and their stable menu indices. */
public enum WorkstationKind {
	MARKET(0, "raccoon_market"),
	WAREHOUSE(1, "warehouse"),
	RESPEC(2, "respec_station"),
	WEAPON(3, "weapon_bench"),
	ARMOR(4, "armor_bench"),
	BOARD(5, "commission_board");

	private final int id;
	private final String blockId;

	WorkstationKind(int id, String blockId) {
		this.id = id;
		this.blockId = blockId;
	}

	public int id() {
		return id;
	}

	public String blockId() {
		return blockId;
	}

	public static WorkstationKind byId(int id) {
		for (WorkstationKind kind : values()) {
			if (kind.id == id) {
				return kind;
			}
		}
		return null;
	}
}
