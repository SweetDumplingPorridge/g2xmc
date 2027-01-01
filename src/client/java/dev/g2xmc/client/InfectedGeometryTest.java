package dev.g2xmc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.g2xmc.entity.Variant;
import java.util.ArrayList;
import org.joml.Vector3f;

/** Check actual baked mesh coordinates, including rotations and deformations. */
final class InfectedGeometryTest {
	private record Face(String name, Vector3f normal, Vector3f[] corners) {
		boolean separates(Face other) {
			for (int k = 1; k <= 3; k += 2) {
				var axis = new Vector3f(corners[k]).sub(corners[0]).normalize();
				float min = Float.POSITIVE_INFINITY, max = Float.NEGATIVE_INFINITY;
				for (var v : other.corners) {
					float d = axis.dot(v) - axis.dot(corners[0]);
					min = Math.min(min, d);
					max = Math.max(max, d);
				}
				if (max < .0001f || min > corners[k].distance(corners[0]) - .0001f) return true;
			}
			return false;
		}

		boolean overlaps(Face b) {
			if (normal.dot(b.normal) < .999999f) return false;
			for (var p : b.corners) if (Math.abs(normal.dot(p) - normal.dot(corners[0])) > .00002f) return false;
			return !separates(b) && !b.separates(this);
		}
	}

	static void check() {
		var conflicts = new ArrayList<String>();
		for (var variant : Variant.values()) {
			var model = new InfectedModel(variant);
			checkPose(model, variant + "/bind", conflicts);
			for (int i = 0; i <= 24; i++) {
				var state = new NecromorphRenderer.State();
				state.ageInTicks = i * 3.7f;
				state.walkAnimationPos = i * .63f;
				state.elite = i % 2 == 1;
				state.walkAnimationSpeed = i == 0 ? 0 : i % 2 == 0 ? 1 : .85f;
				state.draw = state.fuse = i / 24f;
				state.clock = i == 0 ? -1 : state.draw * (variant.windup + variant.action);
				model.setupAnim(state);
				checkPose(model, variant + "/pose_" + i, conflicts);
			}
		}
		if (!conflicts.isEmpty()) throw new AssertionError("Coplanar infected surfaces " + conflicts);
	}

	private static void checkPose(InfectedModel model, String sample, ArrayList<String> conflicts) {
		var faces = new ArrayList<Face>();
		model.root().visit(new PoseStack(), (pose, path, i, cube) -> {
			int side = 0;
			for (var polygon : cube.polygons) {
				var points = new Vector3f[4];
				for (int j = 0; j < 4; j++) {
					var v = polygon.vertices()[j];
					points[j] = pose.pose().transformPosition(v.worldX(), v.worldY(), v.worldZ(), new Vector3f());
				}
				var face = new Face(path + "#" + i + "." + side++, pose.transformNormal(polygon.normal(), new Vector3f()).normalize(), points);
				for (var previous : faces) if (face.overlaps(previous))
					conflicts.add(sample + previous.name + " & " + face.name);
				faces.add(face);
			}
		});
	}
}
