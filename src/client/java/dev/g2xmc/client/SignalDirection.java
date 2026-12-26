package dev.g2xmc.client;

import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.properties.numeric.CompassAngle;
import net.minecraft.client.renderer.item.properties.numeric.CompassAngleState;
import net.minecraft.client.renderer.item.properties.numeric.RangeSelectItemModelProperty;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.LodestoneTracker;

/** Vanilla needle physics, using a render-only target so no stack is rebound or renamed. */
public final class SignalDirection implements RangeSelectItemModelProperty {
	static final MapCodec<SignalDirection> CODEC = MapCodec.unit(SignalDirection::new);
	private final CompassAngle needle = new CompassAngle(true, CompassAngleState.CompassTarget.LODESTONE);

	@Override
	public float get(ItemStack stack, ClientLevel level, ItemOwner owner, int seed) {
		var signal = SignalCompassClient.currentFor(Minecraft.getInstance());
		if (level != null && signal != null && signal.hasTarget()) {
			var pos = new BlockPos(signal.x(), signal.y(), signal.z());
			stack = stack.copy();
			stack.set(DataComponents.LODESTONE_TRACKER,
					new LodestoneTracker(Optional.of(GlobalPos.of(level.dimension(), pos)), false));
		}
		return needle.get(stack, level, owner, seed);
	}

	@Override
	public MapCodec<SignalDirection> type() { return CODEC; }
}
