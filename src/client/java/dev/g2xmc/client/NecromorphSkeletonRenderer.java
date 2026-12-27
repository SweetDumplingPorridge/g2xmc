package dev.g2xmc.client;

import static dev.g2xmc.client.InfectedModel.*;

import dev.g2xmc.entity.NecromorphSkeleton;
import dev.g2xmc.entity.Variant;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

final class NecromorphSkeletonRenderer extends NecromorphRenderer<NecromorphSkeleton> {
	NecromorphSkeletonRenderer(EntityRendererProvider.Context context) {
		super(context, Variant.RANGED, .4f);
	}

	static void archer(PartDefinition root) {
		stride(root, 12, 2, BONE);
		var b = new Piece().box(SINEW, 0, -5, 0, 2.7f, 12, 3).box(BONE, 0, -1, 0, 6, 2, 3)
				.box(MUSCLE, 1, -8, 0, 5.2f, 7, 4).box(SCAB, -2.1f, -9, 0, 3, 4.6f, 3.4f)
				.box(BONE, -.8f, -6, 1.7f, 1.6f, 11, 2).on(root, "body", 0, 12, 0, .12f, .04f, -.13f);
		ribs(b, 3.84f, -10, -2.51f, 4);
		for (int s : SIDES) {
			new Piece().box(BONE, 0, 2, 0, 2, 6, 2).box(s<0 ? SINEW : MARROW, 0, 7, 0, 2.2f, 5, 2.3f)
					.box(BONE, 0, 10, -.3f, 2, 2, 2).box(TOOTH, .61f, 11, -1, 1, 3, 1)
					.on(b, "arm"+s, s*4.6f, s<0 ? -9 : -10, 0, -.39f, .11f, -s*.22f);
			// The bow is the host's elongated scapulae, tethered by red sinews.
			var bow = new Piece().box(MUSCLE, 0, 1, 0, 2.71f, 10, 3.1f)
					.box(BONE, .16f, 0, -1.24f, 1.65f, 10, 1.45f)
					.on(b, "bow"+s, s*5.9f, -9, 2, -.26f, 0, s*.87f);
			new Piece().box(BONE, 0, -2, 0, 2, 6, 2).box(TOOTH, 0, -6, 0, 1, 3, 1)
					.box(SINEW, -.37f*s, -3.82f, -.77f, 1.2f, 2.46f, 1)
					.on(bow, "hook", 0, -4, 0, .3f, 0, -s*.85f);
			new Piece().box(BONE, 0, 4, 0, 1.5f, 9, 2)
					.box(TENDON, s*.5f, 3, -.96f, .66f, 7, .78f)
					.on(bow, "limb", 0, 4, 0, -.24f, 0, -s*.88f);
		}
		new Piece().box(SCAB, 0, 0, 0, 1, 1, 12).box(BONE, 0, 0, -6, 2, 2, 2)
				.on(b, "nock", -1, -11, -12);
		skull(b, BONE, -11, -1.33f, -.25f);
		growth(b, 3.6f, -5, -1.5f, 1.73f);
	}
}
