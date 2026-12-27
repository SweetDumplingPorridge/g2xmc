package dev.g2xmc.client;

import static dev.g2xmc.client.InfectedModel.*;

import dev.g2xmc.entity.NecromorphEnderman;
import dev.g2xmc.entity.Variant;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

final class NecromorphEndermanRenderer extends NecromorphRenderer<NecromorphEnderman> {
	NecromorphEndermanRenderer(EntityRendererProvider.Context context) {
		super(context, Variant.STALKER, .45f);
	}

	static void stalker(Skin skin, PartDefinition root) {
		stride(skin, root, 21, 2, INK);
		var b = skin.piece().box(INK, 0, -8, 0, 6, 16, 4).box(SHALE, 0, -12, 0, 8, 6, 5)
				.box(VIOLET, .5f, -9, -2.7f, 1, 9, .7f).box(SHELL, 1, -3, 0, 5, 4, 5)
				.on(root, "body", 0, 3, 0, .07f, 0, -.12f);
		for (int s : SIDES) {
			int length = s < 0 ? 30 : 34;
			var arm = skin.piece().box(INK, 0, length*.5f, 0, 2.6f, length, 3)
					.box(SHALE, 0, length-6, 0, 3.2f, 10, 3.3f).box(VIOLET, 0, length-4, 0, 3.3f, .8f, 3.4f)
					.box(BONE, -1, length, 0, 1, 4, 1).box(BONE, 1, length, 0, 1, 4, 1)
					.on(b, "arm"+s, 5*s, s<0 ? -11 : -15, 0, -.06f, 0, .12f-s*.05f);
			if (s>0) {
				skin.piece().box(SHALE, 0, 0, 0, 5, 6, 6).box(STEEL, 0, -4, 0, 4, 7, 4)
						.box(VIOLET, 0, -5, -2, 1, 5, 1).box(BONE, 0, -9, 0, 2, 6, 2)
						.on(arm, "spire", 0, 0, 0, -.34f, 0, .54f);
			}
		}
		skin.piece().box(INK, 0, -4, 0, 7, 8, 7).box(VIOLET, -1.9f, -4, -3.5f, 3, 1, .6f)
				.box(VIOLET, 1.9f, -4, -3.5f, 3, 1, .6f).box(STEEL, -2, -6, -3, 3, 2, 2)
				.box(SHALE, 0, -.6f, -1, 6, 1, 6).on(b, "head", 0, -16, -.8f, -.1f, 0, .16f);
		skin.piece().box(VIOLET, -7, 0, 0, .65f, 24, .65f).box(VIOLET, 8, -8, 0, .6f, 17, .6f)
				.box(VIOLET, -9, -10, 0, .6f, 10, .6f).on(b, "rift", 0, -6, 1);
		insignia(skin, b, -11, -3);
	}
}
