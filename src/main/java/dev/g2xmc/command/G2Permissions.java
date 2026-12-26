package dev.g2xmc.command;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.permissions.Permissions;

/**
 * Permission gates for the {@code /g2} command tree.
 *
 * <p>Why this exists (security audit SEC-01): the slice originally registered
 * every subcommand open to anyone, so an ordinary player could hand themselves
 * levels, skill points, attribute points, equipment, spawned mobs and a marker
 * structure, and could switch character while in combat. Those are operator
 * actions and are now gated with {@code .requires(...)}.
 *
 * <p>Two gates, because they answer different questions:
 * <ul>
 *   <li>{@link #admin} — may this source change game state? Requires the
 *       {@code commands/gamemaster} permission, the same bar vanilla puts on
 *       {@code /gamemode} and {@code /give}.</li>
 *   <li>{@link #debug} — is the diagnostic tooling (spawn a mob, force a
 *       conversion, search 200 chunks) available at all? This also honours the
 *       {@code g2xmc.debugCommands} system property, so an operator can turn the
 *       commands off on a production server even for an OP.</li>
 * </ul>
 *
 * <p>A branch with no gate is open to everyone, which is the intended default for
 * read-only and self-service commands ({@code info}, {@code combat},
 * {@code skill list}, casting your own skill).
 *
 * <p>The predicate runs on the server against the {@link CommandSourceStack},
 * never against anything the client sends, so a modified client cannot talk past
 * it. {@code requires} also hides the branch from tab completion for sources that
 * would be refused. The {@link #admin} gate is also shared by the disassembly
 * workstation block (D128).
 *
 * <p>26.2 note: {@code CommandSourceStack} no longer exposes
 * {@code hasPermission(int)}; it carries a {@code PermissionSet} and the level
 * check is {@code permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)}.
 */
public final class G2Permissions {
	/** System property an operator sets to {@code true} to enable the debug commands. */
	public static final String DEBUG_FLAG = "g2xmc.debugCommands";

	private G2Permissions() {
	}

	/** True when the diagnostic commands are enabled on this server. */
	public static boolean debugEnabled() {
		return "true".equalsIgnoreCase(System.getProperty(DEBUG_FLAG, "false"));
	}

	/** Gate for state-changing commands: operator only. */
	public static boolean admin(CommandSourceStack source) {
		return source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
	}

	/** Gate for diagnostic commands: operator only, local owner by default or explicit opt-in. */
	public static boolean debug(CommandSourceStack source) {
		if (!admin(source)) return false;
		// An explicit flag wins, including false. LAN guests and dedicated servers stay opt-in.
		if (System.getProperty(DEBUG_FLAG) != null) return debugEnabled();
		var server = source.getServer();
		return !server.isDedicatedServer() && source.getPlayer() != null
				&& server.isSingleplayerOwner(source.getPlayer().nameAndId());
	}
}
