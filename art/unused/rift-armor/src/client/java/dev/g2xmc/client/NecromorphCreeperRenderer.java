package dev.g2xmc.client;

import static dev.g2xmc.client.InfectedModel.*;

import dev.g2xmc.entity.NecromorphCreeper;
import dev.g2xmc.entity.Variant;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

final class NecromorphCreeperRenderer extends NecromorphRenderer<NecromorphCreeper> {
	NecromorphCreeperRenderer(EntityRendererProvider.Context context) {
		super(context, Variant.BOMBER, .47f);
	}

	@Override
	protected float getWhiteOverlayProgress(State state) {
		return state.fuse * state.pulse();
	}

	static void bomber(Skin skin, PartDefinition root) {
		for (int i=0; i<4; i++) {
			skin.piece().box(SHALE, 0, 3, 0, 4, 6, 4).box(INK, 0, 5, 0, 4.2f, 2, 4.2f)
					.on(root, "leg"+i, i%2==0 ? -2.2f : 2.2f, 18, i<2 ? -2.5f : 2.5f);
		}
		var b = skin.piece().box(INK, 0, -5, 0, 6, 12, 5).box(TENDON, 0, -2, 0, 7, 2, 5.5f)
				.on(root, "body", 0, 18, 0);
		var sac = skin.piece().box(MUSCLE, 0, 0, 0, 9, 8, 8).box(RUST, 0, 0, 0, 8, 9, 9)
				.box(ACID, 0, 0, -4.5f, 2, 6, 1).box(ACID, 0, 0, 4.5f, 3, 5, 1)
				.on(b, "sac", 0, -7, 0);
		for (int s : SIDES) {
			skin.piece().box(SHELL, 0, 0, 0, 3, 8, 8).box(BONE, 0, 1, -4, 2, 5, 2)
					.box(RUST, 0, -2, 2, 4, 4, 4).box(ACID, s*1.8f, -2, 2, 1, 2, 2)
					.on(sac, "shell"+s, 4.3f*s, 0, 0, 0, -.14f*s, .36f*s);
		}
		skin.piece().box(HIDE, 0, -4, 0, 8, 8, 7).box(SHELL, 0, -7, .3f, 8.4f, 2, 7.4f)
				.box(ACID, -2, -4.5f, -3.6f, 2, 1.7f, 1).box(ACID, 2, -4.5f, -3.6f, 2, 1.7f, 1)
				.box(INK, 0, -2, -3.6f, 2, 3, 1).box(INK, -1.5f, -1, -3.6f, 1, 2, 1)
				.box(INK, 1.5f, -1, -3.6f, 1, 2, 1).on(b, "head", 0, -11, -.8f);
		insignia(skin, b, -7, -5.6f);
	}
}
