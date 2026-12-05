package dev.g2xmc.block;

import dev.g2xmc.world.MarkerRegistry;
import dev.g2xmc.world.NecromorphSpawner;
import dev.g2xmc.world.SummonClock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Marker core. While activated it converts nearby deaths and summons elites
 * every 1200 seconds when a player is close.
 */
public class MarkerBlockEntity extends BlockEntity {
	public static final int RADIUS = 32;
	public static final int SUMMON_INTERVAL_SECONDS = 1200;

	private boolean activated = true;
	private boolean guardsSpawned;
	/** Seconds, not ticks: the clock only advances once per 20 ticks. */
	private final SummonClock summonClock = new SummonClock(SUMMON_INTERVAL_SECONDS);

	public MarkerBlockEntity(BlockPos pos, BlockState state) {
		super(dev.g2xmc.registry.G2Blocks.MARKER_BE, pos, state);
	}

	@Override
	public void setLevel(Level level) {
		super.setLevel(level);
		if (level != null && !level.isClientSide()) {
			MarkerRegistry.add(level, this.worldPosition);
		}
	}

	@Override
	public void setRemoved() {
		if (this.level != null) {
			MarkerRegistry.remove(this.level, this.worldPosition);
		}
		super.setRemoved();
	}

	/**
	 * A Marker pillar is several stacked Marker blocks, and every one of them owns
	 * a block entity. Only the bottom block may act as the core, otherwise each
	 * block of the pillar would run its own guard roll and summon timer (a 3-tall
	 * pillar summoned three elites per cycle).
	 */
	public static boolean isCore(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
		return !level.getBlockState(pos.below()).is(dev.g2xmc.registry.G2Blocks.MARKER);
	}

	public boolean isActivated() {
		return activated;
	}

	public void setActivated(boolean activated) {
		this.activated = activated;
		this.setChanged();
	}

	public void tick() {
		if (!(this.level instanceof ServerLevel server) || !activated) {
			return;
		}
		// Stacked pillar blocks are decoration; the core below drives the timer.
		if (!isCore(server, this.worldPosition)) {
			return;
		}
		// Natural Markers have no entities baked in (worldgen cannot spawn mobs),
		// so the first player to come close triggers the guard pair once.
		if (!guardsSpawned && NecromorphSpawner.nearestPlayer(server, this.worldPosition, 24.0) != null) {
			BlockPos left = NecromorphSpawner.surfaceNear(server, this.worldPosition, 3, 6, server.getRandom());
			BlockPos right = NecromorphSpawner.surfaceNear(server, this.worldPosition, 3, 6, server.getRandom());
			NecromorphSpawner.spawn(server, left, dev.g2xmc.entity.Variant.BRUTE, true, false);
			NecromorphSpawner.spawn(server, right, dev.g2xmc.entity.Variant.RANGED, true, false);
			guardsSpawned = true;
			this.setChanged();
		}

		// The counter is in seconds while this method runs once per tick; the
		// clock folds 20 ticks into one second (see SummonClock).
		if (!summonClock.tick()) {
			return;
		}
		// Success -> 20..60 min; nothing summoned (no player, cap reached) -> 1 min.
		boolean summoned = NecromorphSpawner.summonAtMarker(server, this.worldPosition, server.getRandom());
		summonClock.reset(dev.g2xmc.world.MarkerCooldowns.nextDelaySeconds(summoned,
				server.getRandom().nextInt(dev.g2xmc.world.MarkerCooldowns.SUCCESS_SPREAD_SECONDS)));
		this.setChanged();
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putBoolean("activated", activated);
		// Seconds; the sub-second remainder is deliberately not persisted (<= 1 s drift).
		output.putInt("summon_timer", summonClock.seconds());
		output.putBoolean("guards_spawned", guardsSpawned);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		this.activated = input.getBooleanOr("activated", true);
		this.summonClock.reset(input.getIntOr("summon_timer", SUMMON_INTERVAL_SECONDS));
		this.guardsSpawned = input.getBooleanOr("guards_spawned", false);
	}

	/** Seconds left before the next summon roll; exposed so tests can assert the pace. */
	public int secondsUntilSummon() {
		return summonClock.seconds();
	}
}
