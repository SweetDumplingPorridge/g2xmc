package dev.g2xmc.client;

import static dev.g2xmc.client.InfectedModel.*;

import dev.g2xmc.entity.NecromorphSpider;
import dev.g2xmc.entity.Variant;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

final class NecromorphSpiderRenderer extends NecromorphRenderer<NecromorphSpider> {
	NecromorphSpiderRenderer(EntityRendererProvider.Context context) {
		super(context, Variant.LEAPER, .68f);
	}

	static void leaper(PartDefinition root) {
		var b = new Piece().box(CHITIN, 0, 0, 0, 9, 6, 8).box(MUSCLE, 0, -2, 0, 7, 3, 8)
				.on(root, "body", 0, 17, 0);
		new Piece().box(SINEW, 0, -1, 4, 11, 8, 10).box(SCAB, 0, -4, 4, 9, 3, 8)
				.box(MUSCLE, 1, -4.1f, 3, 7, 4, 7).box(ROT, 0, 0, 8, 7, 4, 3)
				.box(FAT, 2, -5.4f, 2, 3, 2, 3)
				.on(b, "abdomen", 0, 0, 2, .15f, 0, 0);
		var face = new Piece().box(BRUISE, 0, -1, 0, 8, 5, 5).box(CHITIN, 0, -1.5f, -2.5f, 8, 3, 1);
		for (int s : SIDES) {
			face.box(MARROW, s*1.5f, -1, -3, 2, 1.5f, 1).box(EYE, s*3, -2, -3, 1, 1, 1)
					.box(BONE, s*2, 1.4f, -2, 2, 3, 2).box(TOOTH, s*2, 3, -2.6f, 1, 2, 1);
		}
		var head = face.box(MOUTH, 0, 1.16f, -2.45f, 3, 3, 3)
				.on(b, "head", 0, 0, -5, -.15f, .04f, -.16f);
		for (int s : SIDES) {
			new Piece().box(MUSCLE, 0, -1, 0, 2, 5, 2).box(BONE, 0, -4, -.5f, 1.3f, 4, 1.48f)
					.box(TOOTH, 0, -6.3f, -.61f, .88f, 2, .8f)
					.on(head, "fang"+s, s*2.84f, .12f, -2.5f, .88f, 0, s*.53f);
			for (int i=0; i<3; i++) {
				new Piece().box(BONE, 0, -2, 0, 1.66f, 5-i*.78f, 2).box(TOOTH, 0, -4, 0, 1, 1.56f, 1)
						.on(b, "rib"+s+"_"+i, 4.5f*s, -2.37f, 3+i*2.69f, -.43f, 0, -s*.52f);
			}
		}
		for (int i=0; i<8; i++) {
			int s = i % 2 == 0 ? -1 : 1;
			int pair = i / 2;
			int span = pair == 0 ? 10 : 7;
			var knee = new Piece().box(SINEW, s*span*.5f, 0, 0, span, 2 + pair * .09f, 2.4f)
					.box(pair == 0 ? BONE : SCAB, s*(span-1), 0, 0, 3, 3 - pair * .10f, 3)
					.on(root, "leg"+i, 3*s, 17, (pair-1.5f)*2, 0, s*(.93f-.59f*pair), -s*.41f);
			new Piece().box(TENDON, 0, 3, 0, 2, 7, 2).box(CHITIN, 0, 8, 0, 1.6f, 6, 1.6f)
					.box(pair == 0 ? TOOTH : SCAB, 0, 10.6f, 0, 1, 3, 1)
					.on(knee, "tarsus", s*span, 0, 0, 0, 0, s*(pair == 0 ? -.02f : -.21f));
		}
		growth(b, -3.5f, -1, 2.82f, -1.33f);
	}
}
