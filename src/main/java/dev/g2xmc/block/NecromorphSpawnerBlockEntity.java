package dev.g2xmc.block;

import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.entity.Variant;
import dev.g2xmc.world.NecromorphSpawner;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.network.chat.Component;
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
	// MC adaptation: a few aimed hits. Never store damage on ordinary blocks or vanilla spawners.
	public static final int DURABILITY = Math.clamp(Integer.getInteger("g2xmc.spawnerHealth", 40), 1, 100000);
	private float integrity = DURABILITY;

	/** Call only for an authoritative hit, after range, occlusion and resource checks. */
	public static void strike(ServerPlayer player, HitResult hit, double damage) {
		if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK
				|| !Double.isFinite(damage) || damage <= 0 || !player.mayBuild() || !player.isAlive()
				|| !dev.g2xmc.combat.CombatState.isActive(player.getUUID())) return;
		ServerLevel world = player.level();
		BlockPos pos = block.getBlockPos();
		if (!world.hasChunkAt(pos) || !(world.getBlockEntity(pos) instanceof NecromorphSpawnerBlockEntity cage)
				|| !world.mayInteract(player, pos) || !world.getWorldBorder().isWithinBounds(pos)) return;
		if (damage >= cage.integrity) {
			if (world.destroyBlock(pos, false, player)) {
				player.sendOverlayMessage(Component.translatable("g2xmc.spawner.broken"));
			}
			return;
		}
		cage.integrity -= (float) damage;
		cage.setChanged();
		world.sendParticles(net.minecraft.core.particles.ParticleTypes.CRIT, hit.getLocation().x,
				hit.getLocation().y, hit.getLocation().z, 5, .13, .13, .13, .04);
		player.sendOverlayMessage(Component.translatable("g2xmc.spawner.hit", (int) Math.ceil(cage.integrity), DURABILITY));
	}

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
		output.putFloat("integrity", integrity);
	}

	@Override
	protected void loadAdditional(ValueInput input) {
		super.loadAdditional(input);
		this.cooldown = input.getIntOr("cooldown", PERIOD_TICKS);
		float saved = input.getFloatOr("integrity", DURABILITY);
		integrity = Float.isFinite(saved) && saved > 0 ? Math.min(DURABILITY, saved) : DURABILITY;
	}

	@SuppressWarnings("unused")
	private static Level levelOf(BlockEntity entity) {
		return entity.getLevel();
	}
}
