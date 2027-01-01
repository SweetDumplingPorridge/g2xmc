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

	static void bomber(PartDefinition root) {
		for (int i=0; i<4; i++) {
			new Piece().box(i==1 ? SINEW : ROT, 0, 2.7f, 0, 3.86f, 5.4f, 3.92f)
					.box(BRUISE, 0, 5, 0, 4.2f, 2, 4.2f).box(BONE, .5f, 4, -1.73f, 1.21f, 3, .97f)
					.on(root, "leg"+i, (i%2 == 0 ? -1 : 1) * (i < 2 ? 2.2f : 2.45f), 18,
							i < 2 ? -2.82f : 2.82f, i < 2 ? .17f : -.17f, 0, 0);
		}
		var b = new Piece().box(ROT, 0, -5, 0, 6, 12, 5).box(SINEW, 0, -2, 0, 7, 2, 5.5f)
				.on(root, "body", 0, 18, 0);
		var sac = new Piece().box(SINEW, 0, 0, 0, 10, 8, 8).box(MUSCLE, 0, 0, 0, 8, 9, 9)
				.box(BILE, -1, 0, -1, 7.6f, 8.67f, 8.82f)
				.on(b, "sac", 0, -6, 0, .07f, -.09f, -.26f);
		for (int i=0; i<5; i++) {
			float x = i%2==0 ? 1 : -1;
			float size = 5-i*.46f;
			new Piece().box(i%2==0 ? FAT : BILE, 0, 0, 0, size, size*.92f, size)
					.box(MARROW, -.54f, .32f, -size*.48f, size*.6f, size*.58f, 1.07f)
					.on(sac, "cyst"+i, x*(i==0 ? 3.5f : 2.8f), i*1.25f-2, -3.48f, .07f*i, -.2f*i, i*.65f);
		}
		ribs(sac, 5.6f, -2.4f, -4.83f, 3);
		new Piece().box(ROT, 0, -4, 0, 7.74f, 7.8f, 7).box(SCAB, 2, -3, -3, 4, 6, 2)
				.box(MOUTH, -2, -4.5f, -3.6f, 2, 1.7f, 1).box(MOUTH, 2, -4.5f, -4, 2, 1.7f, 1)
				.box(MOUTH, 0, -2, -3.6f, 2, 3, 1).box(MOUTH, -1.5f, -1, -3.6f, 1, 2, 1)
				.box(MOUTH, 1.5f, -1, -4, 1, 2, 1).box(BONE, 3.41f, -3, -3.68f, 1, 4, 1)
				.on(b, "head", -.67f, -11, -.78f, .06f, -.12f, .24f);
		growth(b, -4, -8, 0, -1.4f);
	}
}
