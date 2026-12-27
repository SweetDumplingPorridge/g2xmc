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

	static void archer(Skin skin, PartDefinition root) {
		stride(skin, root, 12, 2, BONE);
		var b = skin.piece().box(TENDON, 0, -5, 0, 2, 12, 3).box(BONE, 0, -1, 0, 6, 2, 3)
				.box(SHALE, 0, -8, 0, 8, 6, 4).box(ICE, 0, -7, -2, 1, 5, 1)
				.on(root, "body", 0, 12, 0, .08f, 0, 0);
		for (int s : SIDES) {
			var ribs = skin.piece();
			for (int i=0; i<4; i++) ribs.box(BONE, 0, i*1.7f, 0, 3.6f-i*.47f, 1, 1);
			ribs.on(b, "ribs"+s, s*2.4f, -9, -2.4f, 0, 0, -s*.13f);
			skin.piece().box(BONE, 0, 2, 0, 2, 6, 2).box(STEEL, 0, 7, 0, 2.2f, 5, 2.3f)
					.box(IVORY, 0, 10, -.3f, 2, 2, 2).on(b, "arm"+s, s*4.8f, -10, 0, -.22f, 0, -s*.18f);
			var bow = skin.piece().box(STEEL, 0, 0, 0, 2.7f, 11, 3).box(ICE, 0, 0, -1.6f, 1, 9, .8f)
					.on(b, "bow"+s, s*6, -9, 2, -.19f, 0, s*.76f);
			skin.piece().box(BONE, 0, -2, 0, 2, 6, 2).box(IVORY, 0, -6, 0, 1, 3, 1)
					.box(ICE, 0, -5, -.8f, 1.3f, 1, 1).on(bow, "hook", 0, -4, 0, .3f, 0, -s*.85f);
			skin.piece().box(BONE, 0, 4, 0, 1.5f, 9, 2).on(bow, "limb", 0, 4, 0, -.24f, 0, -s*.88f);
		}
		skin.piece().box(ICE, 0, 0, 0, 1, 1, 12).box(IVORY, 0, 0, -6, 2, 2, 2)
				.on(b, "nock", -1, -11, -12);
		skin.piece().box(BONE, 0, -4, 0, 6, 6, 6).box(INK, 0, -3, -3, 6.2f, 2, 1)
				.box(ICE, -1.6f, -3, -3.5f, 1.7f, 1, .6f).box(ICE, 1.6f, -3, -3.5f, 1.7f, 1, .6f)
				.box(IVORY, 0, -1, -2, 4, 2, 3).box(INK, 0, -.7f, -3.5f, 1, 1, .4f)
				.on(b, "head", 0, -11, -.75f);
		insignia(skin, b, -7, -3);
	}
}
