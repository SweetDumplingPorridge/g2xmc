package dev.g2xmc.client;

import dev.g2xmc.G2xmc;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.client.renderer.entity.state.ZombieRenderState;
import net.minecraft.resources.Identifier;

/**
 * Reuses the vanilla zombie model (so the entity animates and renders like a
 * humanoid) but with the necromorph skin.
 */
public final class NecromorphRenderer extends ZombieRenderer {
	private static final Identifier TEXTURE = G2xmc.id("textures/entity/necromorph.png");

	public NecromorphRenderer(EntityRendererProvider.Context context) {
		super(context);
	}

	@Override
	public Identifier getTextureLocation(ZombieRenderState state) {
		return TEXTURE;
	}
}
