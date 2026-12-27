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

	static void stalker(PartDefinition root) {
		stride(root, 21, 2, CHITIN);
		var b = new Piece().box(MOUTH, 0, -8, 0, 5.4f, 16, 4).box(CHITIN, .8f, -12, 0, 8, 6, 5)
				.box(MUSCLE, -1.2f, -10, -2.33f, 3.2f, 11, 2)
				.box(SCAB, 1, -3, 0, 5, 4, 5).box(BONE, -.6f, -6, -2.4f, 1, 5, 1.7f)
				.on(root, "body", 0, 3, 0, .09f, 0, -.15f);
		ribs(b, 3.7f, -12, -2.95f, 3);
		for (int s : SIDES) {
			int length = s < 0 ? 25 : 30;
			var arm = new Piece().box(CHITIN, 0, length*.25f, 0, 3, length*.52f, 3.1f)
					.box(SINEW, .21f, length*.55f, .61f, 3, 6, 4)
					.box(s>0 ? BRUISE : MUSCLE, 0, length*.78f, 0, 2.9f, length*.47f, 3)
					.box(BONE, s*.68f, length-5, -1.31f, 1.21f, 12, 1.2f)
					.on(b, "arm"+s, 5*s, s<0 ? -10 : -16, 0, -.1f, 0, .15f-s*.081f);
			for (int i=0; i<3; i++) {
				new Piece().box(i==0 ? BONE : MARROW, 0, 1.12f, 0, .94f, 4+i, 1.33f)
						.box(SCAB, 0, 3+i*.5f, -.4f, .8f, 2, .86f)
						.on(arm, "finger"+i, i-1, length, -.6f, -.27f*i, 0, .31f*(i-1));
			}
			if (s>0) new Piece().box(BRUISE, 0, 0, 0, 6, 6, 6).box(MUSCLE, 0, -3, 0, 4, 5, 4)
					.box(BONE, 0, -6, -1, 2, 7, 2).box(TOOTH, -.25f, -9, -1, .9f, 3, 1.22f)
					.on(arm, "spur", 0, 0, 0, -.46f, 0, .73f);
		}
		var face = new Piece().box(CHITIN, 0, -4.5f, 0, 7, 6.1f, 7)
				.box(SINEW, -1.88f, -4, -3, 3.82f, 5.25f, 2)
				.box(EYE, -1.95f, -4.3f, -4, 2.2f, .7f, .57f).box(EYE, 2, -4, -3.56f, 2.2f, .7f, .5f)
				.box(MOUTH, 0, -.65f, -.63f, 5, 4, 5).box(TENDON, 2.4f, -.33f, -2.1f, .78f, 5, 1)
				.box(BONE, 0, -2, -3.55f, 3, 1.45f, .9f)
				.on(b, "head", -1.6f, -15.52f, -1.8f, -.21f, 0, .37f);
		new Piece().box(BRUISE, 0, 0, 0, 6, 1.5f, 5).box(TOOTH, -1, -.5f, -2, 1, 1.5f, 1)
				.on(face, "jaw", 0, 1.7f, -1.25f, .18f, 0, -.2f);
		growth(b, -4, -11, .5f, -1.2f);
	}
}
