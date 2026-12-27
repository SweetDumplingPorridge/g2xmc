package dev.g2xmc.client.hud;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;

/**
 * One vanilla GUI element per contiguous group of pixel-art fills. Submitting
 * every span separately makes GUI layer intersection sorting quadratic.
 * Finish the batch before changing the pose, clip or foreground text.
 */
final class HudQuads {
	private int[] data;
	private int size;
	private int x0 = Integer.MAX_VALUE, y0 = Integer.MAX_VALUE;
	private int x1 = Integer.MIN_VALUE, y1 = Integer.MIN_VALUE;

	HudQuads(int capacity) {
		data = new int[5 * capacity];
	}

	void fill(int left, int top, int right, int bottom, int color) {
		if (left == right || top == bottom) return;
		int l = Math.min(left, right), t = Math.min(top, bottom);
		int r = Math.max(left, right), b = Math.max(top, bottom);
		x0 = Math.min(x0, l);
		y0 = Math.min(y0, t);
		x1 = Math.max(x1, r);
		y1 = Math.max(y1, b);
		if (size == data.length) data = Arrays.copyOf(data, size * 2);
		data[size++] = l;
		data[size++] = t;
		data[size++] = r;
		data[size++] = b;
		data[size++] = color;
	}

	void submit(GuiGraphicsExtractor g) {
		if (size == 0) return;
		var pose = new Matrix3x2f(g.pose());
		var clip = g.scissorStack.peek();
		var bounds = new ScreenRectangle(x0, y0, x1 - x0, y1 - y0).transformMaxBounds(pose);
		if (clip != null) bounds = bounds.intersection(clip);
		if (bounds != null) g.guiRenderState.addGuiElement(new Batch(pose, clip, bounds, data, size));
	}

	private record Batch(Matrix3x2f pose, ScreenRectangle scissorArea, ScreenRectangle bounds,
			int[] data, int size) implements GuiElementRenderState {
		@Override public RenderPipeline pipeline() { return RenderPipelines.GUI; }
		@Override public TextureSetup textureSetup() { return TextureSetup.noTexture(); }

		@Override
		public void buildVertices(VertexConsumer out) {
			for (int i = 0; i < size; i += 5) {
				int l = data[i], t = data[i + 1], r = data[i + 2], b = data[i + 3], color = data[i + 4];
				out.addVertexWith2DPose(pose, l, t).setColor(color);
				out.addVertexWith2DPose(pose, l, b).setColor(color);
				out.addVertexWith2DPose(pose, r, b).setColor(color);
				out.addVertexWith2DPose(pose, r, t).setColor(color);
			}
		}
	}
}
