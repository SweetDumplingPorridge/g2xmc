package dev.g2xmc.client;

import dev.g2xmc.G2xmc;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.SpiderRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

public final class NecromorphSpiderRenderer extends SpiderRenderer {
	private static final Identifier TEXTURE = G2xmc.id("textures/entity/necromorph_spider.png");

	public NecromorphSpiderRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public Identifier getTextureLocation(LivingEntityRenderState state) {
		return TEXTURE;
	}
}
