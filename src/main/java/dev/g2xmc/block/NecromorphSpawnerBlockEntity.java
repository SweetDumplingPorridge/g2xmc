package dev.g2xmc.block;

import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.entity.Variant;
import dev.g2xmc.world.NecromorphSpawner;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

/**
 * Marker-attached spawner. Emits necromorphs while a player is close, with its
 * own local cap so a site cannot flood the area.
 */
public class NecromorphSpawnerBlockEntity extends BlockEntity {
	public static final int PERIOD_TICKS = 200;
	public static final int JITTER_TICKS = 200;
	public static final int RADIUS = 16;
	public static final int CAP = 6;

	private int cooldown = PERIOD_TICKS;

	public NecromorphSpawnerBlockEntity(BlockPos pos, BlockState state) {
		super(dev.g2xmc.registry.G2Blocks.SPAWNER_BE, pos, state);
	}

	public void tick() {
		if (!(this.level instanceof ServerLevel server)) {
			return;
		}
		if (--cooldown > 0) {
			return;
		}
		cooldown = PERIOD_TICKS + server.getRandom().nextInt(JITTER_TICKS);
		if (NecromorphSpawner.nearestPlayer(server, this.worldPosition, RADIUS) == null) {
			return;
		}
		AABB area = AABB.ofSize(net.minecraft.world.phys.Vec3.atCenterOf(this.worldPosition), 24, 16, 24);
		if (server.getEntitiesOfClass(Mob.class, area, mob -> mob instanceof NecromorphMob).size() >= CAP) {
			return;
		}
		BlockPos spawn = NecromorphSpawner.surfaceNear(server, this.worldPosition, 2, 6, server.getRandom());
		Variant variant = server.getRandom().nextBoolean() ? Variant.RANGED : Variant.MELEE;
		NecromorphSpawner.spawn(server, spawn, variant, false, false);
		this.setChanged();
	}

	@Override
	protected void saveAdditional(ValueOutput output) {
		super.saveAdditional(output);
		output.putInt("cooldown", cooldown);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		this.cooldown = input.getIntOr("cooldown", PERIOD_TICKS);
	}

	@SuppressWarnings("unused")
	private static Level levelOf(BlockEntity entity) {
		return entity.getLevel();
	}
}
