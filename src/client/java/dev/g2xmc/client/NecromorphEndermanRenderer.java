package dev.g2xmc.client;

import dev.g2xmc.G2xmc;
import net.minecraft.client.renderer.entity.EndermanRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EndermanRenderState;
import net.minecraft.resources.Identifier;

public final class NecromorphEndermanRenderer extends EndermanRenderer {
	private static final Identifier TEXTURE = G2xmc.id("textures/entity/necromorph_enderman.png");

	public NecromorphEndermanRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public Identifier getTextureLocation(EndermanRenderState state) {
		return TEXTURE;
	}
}
