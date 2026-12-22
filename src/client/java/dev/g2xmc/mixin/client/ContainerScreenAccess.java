package dev.g2xmc.mixin.client;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Fabric mouse events omit the recipe-book offset and vanilla slot hit test. */
@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccess {
	@Accessor("leftPos") int g2$left();
	@Invoker("getHoveredSlot") Slot g2$slotAt(double x, double y);
}
