package dev.g2xmc.client;

import dev.g2xmc.G2xmc;
import net.minecraft.client.renderer.entity.CreeperRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.CreeperRenderState;
import net.minecraft.resources.Identifier;

public final class NecromorphCreeperRenderer extends CreeperRenderer {
	private static final Identifier TEXTURE = G2xmc.id("textures/entity/necromorph_creeper.png");

	public NecromorphCreeperRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public Identifier getTextureLocation(CreeperRenderState state) {
		return TEXTURE;
	}
}
