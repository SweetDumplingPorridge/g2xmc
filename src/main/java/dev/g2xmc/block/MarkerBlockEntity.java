package dev.g2xmc.block;

import dev.g2xmc.world.MarkerRegistry;
import dev.g2xmc.world.camp.SignalCompassData;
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
 * after a 1200–3600 second cooldown when a player is close.
 */
public class MarkerBlockEntity extends BlockEntity {
	public static final int RADIUS = 32;
	public static final int SUMMON_INTERVAL_SECONDS = 1200;

	private boolean activated = true;
	private int guardMask;
	/** Seconds, not ticks: the clock only advances once per 20 ticks. */
	private final SummonClock summonClock = new SummonClock(SUMMON_INTERVAL_SECONDS);

	public MarkerBlockEntity(BlockPos pos, BlockState state) {
		super(dev.g2xmc.registry.G2Blocks.MARKER_BE, pos, state);
	}

	@Override
	public void setLevel(Level level) {
		super.setLevel(level);
		if (level instanceof ServerLevel server) {
			if (activated) MarkerRegistry.add(server, worldPosition);
			SignalCompassData.data(server.getServer()).marker(server.dimension(), worldPosition, activated);
		}
	}

	@Override
	public void preRemoveSideEffects(BlockPos pos, BlockState old) {
		// Actual destruction only. A normal chunk unload must retain the known location.
		if (level instanceof ServerLevel server) {
			SignalCompassData.data(server.getServer()).marker(server.dimension(), pos, false);
		}
		super.preRemoveSideEffects(pos, old);
	}

	@Override
	public void setRemoved() {
		if (this.level instanceof ServerLevel) {
			MarkerRegistry.remove(this.level, this.worldPosition);
		}
		super.setRemoved();
	}

	/** New sites contain a single eye. Stacks placed manually still share a driver. */
	public static boolean isCore(net.minecraft.world.level.BlockGetter level, BlockPos pos) {
		return !level.getBlockState(pos.below()).is(dev.g2xmc.registry.G2Blocks.MARKER);
	}

	public boolean isActivated() {
		return activated;
	}

	public void setActivated(boolean activated) {
		if (this.level != null && this.level.isClientSide()) return;
		this.activated = activated;
		if (level instanceof ServerLevel server) {
			SignalCompassData.data(server.getServer()).marker(server.dimension(), worldPosition, activated);
			if (activated) MarkerRegistry.add(server, worldPosition);
			else MarkerRegistry.remove(server, worldPosition);
			server.setBlock(worldPosition, getBlockState().setValue(MarkerBlock.LIT, activated), 2);
		}
		setChanged();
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
		if (guardMask != 3 && summonClock.ticksUntilNextSecond() == 20
				&& NecromorphSpawner.nearestPlayer(server, worldPosition, 24.0) != null) {
			int before = guardMask;
			if ((guardMask & 1) == 0 && NecromorphSpawner.placeNear(server, worldPosition, 3, 6,
					dev.g2xmc.entity.Variant.BRUTE, true, false)) guardMask |= 1;
			if ((guardMask & 2) == 0 && NecromorphSpawner.placeNear(server, worldPosition, 3, 6,
					dev.g2xmc.entity.Variant.RANGED, true, false)) guardMask |= 2;
			if (before != guardMask) setChanged();
		}
		if (!summonClock.tick()) {
			// Mark the chunk dirty as the clock advances, including after the first save.
			if (summonClock.ticksUntilNextSecond() == 20) setChanged();
			return;
		}
		boolean summoned = NecromorphSpawner.summonAtMarker(server, this.worldPosition, server.getRandom());
		summonClock.reset(dev.g2xmc.world.MarkerCooldowns.nextDelaySeconds(summoned,
				server.getRandom().nextInt(dev.g2xmc.world.MarkerCooldowns.SUCCESS_SPREAD_SECONDS)));
		this.setChanged();
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putBoolean("activated", activated);
		// Persist the subsecond phase as well so reloading cannot postpone a summon.
		output.putInt("summon_timer", summonClock.seconds());
		output.putInt("summon_subsecond", summonClock.ticksUntilNextSecond());
		output.putInt("guard_mask", guardMask);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		this.activated = input.getBooleanOr("activated", true);
		this.summonClock.restore(input.getIntOr("summon_timer", SUMMON_INTERVAL_SECONDS),
				input.getIntOr("summon_subsecond", 20));
		this.guardMask = input.getIntOr("guard_mask", 0) & 3;
	}

	/** Seconds left before the next summon roll; exposed so tests can assert the pace. */
	public int remainingTicks() {
		return Math.max(0, summonClock.seconds() - 1) * 20 + summonClock.ticksUntilNextSecond();
	}

	public int secondsUntilSummon() {
		return summonClock.seconds();
	}
}
