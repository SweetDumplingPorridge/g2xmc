package dev.g2xmc.client;

import dev.g2xmc.G2xmc;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.SkeletonRenderer;
import net.minecraft.client.renderer.entity.state.SkeletonRenderState;
import net.minecraft.resources.Identifier;

public final class NecromorphSkeletonRenderer extends SkeletonRenderer {
	private static final Identifier TEXTURE = G2xmc.id("textures/entity/necromorph_skeleton.png");

	public NecromorphSkeletonRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public Identifier getTextureLocation(SkeletonRenderState state) {
		return TEXTURE;
	}
}
