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

	static void leaper(Skin skin, PartDefinition root) {
		var b = skin.piece().box(INK, 0, 0, 0, 9, 6, 8).box(MUSCLE, 0, -2, 0, 7, 3, 8)
				.on(root, "body", 0, 17, 0);
		skin.piece().box(SHELL, 0, -1, 4, 11, 8, 10).box(STEEL, 0, -4, 4, 9, 3, 8)
				.box(EMBER, 0, -5.5f, 4, 2, 1, 6).box(BONE, 0, 0, 8, 7, 4, 3)
				.on(b, "abdomen", 0, 0, 2, .15f, 0, 0);
		var face = skin.piece().box(SHALE, 0, -1, 0, 8, 5, 5).box(INK, 0, -1.5f, -2.5f, 8, 3, 1);
		for (int s : SIDES) {
			face.box(EMBER, s*1.5f, -1, -3, 2, 1.5f, 1).box(HEART, s*3, -2, -3, 1, 1, 1)
					.box(BONE, s*2, 1.4f, -2, 2, 3, 2).box(IVORY, s*2, 3, -2.6f, 1, 2, 1);
		}
		face.on(b, "head", 0, 0, -5);
		for (int i=0; i<8; i++) {
			int s = i % 2 == 0 ? -1 : 1;
			int pair = i / 2;
			int span = pair == 0 ? 10 : 7;
			var knee = skin.piece().box(SHELL, s*span*.5f, 0, 0, span, 2, 2.4f)
					.box(pair == 0 ? BONE : STEEL, s*(span-1), 0, 0, 3, 3, 3)
					.on(root, "leg"+i, 3*s, 17, (pair-1.5f)*2, 0, s*(.93f-.59f*pair), -s*.41f);
			skin.piece().box(TENDON, 0, 3, 0, 2, 7, 2).box(INK, 0, 8, 0, 1.6f, 6, 1.6f)
					.box(pair == 0 ? IVORY : STEEL, 0, 10.6f, 0, 1, 3, 1)
					.on(knee, "tarsus", s*span, 0, 0, 0, 0, s*(pair == 0 ? -.02f : -.21f));
		}
		insignia(skin, b, -4, -3);
	}
}
