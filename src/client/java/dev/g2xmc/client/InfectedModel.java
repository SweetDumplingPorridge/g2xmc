package dev.g2xmc.client;

import dev.g2xmc.entity.Variant;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** In model space feet are at Y=24, the host faces -Z. All lengths are in sixteenths. */
final class InfectedModel extends EntityModel<NecromorphRenderer.State> {
	static final int MOUTH = 0, SCAB = 1, SKIN = 2, BONE = 3, ROT = 4, SINEW = 5, MUSCLE = 6, TOOTH = 7,
			BRUISE = 8, MARROW = 9, BILE = 10, CHITIN = 11, TENDON = 12, EYE = 13, CLOTH = 14, FAT = 15;
	static final int[] SIDES = {-1, 1};
	private final Variant role;
	private final ModelPart body, head, growth;
	private final ModelPart[] legs;

	/** Each box is centred at the given point in its joint's local space. */
	static final class Piece {
		private final CubeListBuilder cubes = CubeListBuilder.create();
		private int layer;

		Piece box(int ink, float x, float y, float z, float w, float h, float d) {
			// Offset successive tissue layers at bake time. Vanilla deformation leaves UVs intact.
			var skin = new net.minecraft.client.model.geom.builders.CubeDeformation(.013f * layer++);
			cubes.texOffs((ink % 4) * 64, (ink / 4) * 64).addBox(x-w/2, y-h/2, z-d/2, w, h, d, skin);
			return this;
		}

		PartDefinition on(PartDefinition parent, String name, float x, float y, float z) {
			return on(parent, name, x, y, z, 0, 0, 0);
		}

		PartDefinition on(PartDefinition parent, String name, float x, float y, float z, float rx, float ry, float rz) {
			return parent.addOrReplaceChild(name, cubes, PartPose.offsetAndRotation(x, y, z, rx, ry, rz));
		}
	}

	InfectedModel(Variant role) {
		super(bake(role));
		this.role = role;
		body = root().getChild("body");
		head = body.getChild("head");
		growth = body.getChild("growth");
		legs = new ModelPart[role == Variant.LEAPER ? 8 : role == Variant.BOMBER ? 4 : 2];
		for (int i = 0; i < legs.length; i++) legs[i] = root().getChild("leg" + i);
	}

	private static ModelPart bake(Variant role) {
		MeshDefinition mesh = new MeshDefinition();
		var root = mesh.getRoot();
		switch (role) {
			case MELEE, BRUTE -> blade(root, role == Variant.BRUTE);
			case RANGED -> NecromorphSkeletonRenderer.archer(root);
			case STALKER -> NecromorphEndermanRenderer.stalker(root);
			case LEAPER -> NecromorphSpiderRenderer.leaper(root);
			case BOMBER -> NecromorphCreeperRenderer.bomber(root);
		}
		return LayerDefinition.create(mesh, 256, 256).bakeRoot();
	}

	// Elites have a second irregular eruption from the shoulder or abdomen.
	// It grows out of the host, leaving its face and attack limb unobstructed.
	static void growth(PartDefinition body, float x, float y, float z, float roll) {
		var bud = new Piece().box(MUSCLE, 0, 0, 0, 4, 5, 4).box(SINEW, 1, 1, -1, 3, 5, 3)
				.box(FAT, -.6f, -.8f, -1.8f, 2, 2, 1.5f)
				.on(body, "growth", x, y, z, -.37f, -.24f, roll);
		for (int i = 0; i < 3; i++) {
			float h = i == 1 ? 7 : i == 0 ? 4.5f : 3;
			new Piece().box(BONE, 0, -h*.5f, 0, 1.6f, h, 1.6f)
					.box(TOOTH, 0, -h, -.3f, .8f, 2, 1)
					.on(bud, "spur" + i, i-1, -1, i-1, .3f*i, .2f, .58f*i-.66f);
		}
	}

	static void stride(PartDefinition root, int length, int width, int tissue) {
		for (int s : SIDES) {
			float offset = s*(width*.5f + (width == 2 ? .82f : .35f));
			var leg = new Piece().box(s < 0 ? tissue : MUSCLE, 0, length*.25f, 0, width, length*.51f, width)
					.box(BONE, 0, length*.54f, -.48f, width-.18f, 3, width)
					.box(s < 0 ? SINEW : tissue, 0, length*.75f, .25f, width*.76f, length*.47f, width*.79f)
					.box(SCAB, 0, length-1, -.6f, width*.92f, 2, width+1.65f);
			if (s < 0) leg.box(BONE, -.5f, length*.73f, -width*.33f, 1, length*.36f, 1);
			leg.on(root, s < 0 ? "leg0" : "leg1", offset, 24-length, 0, 0, -.12f*s, 0);
		}
	}

	static void ribs(PartDefinition body, float width, float y, float z, int count) {
		for (int s : SIDES) {
			for (int i = 0; i < count; i++) {
				float w = width - i*.44f - (s == 1 && i == 1 ? 1.6f : 0);
				new Piece().box(BONE, -s*w*.5f, 0, 0, w, 1.05f, 1.32f)
						.box(i%2 == 0 ? MARROW : TOOTH, -s*w, .28f, .08f, .86f, 1.12f, 1.1f)
						.on(body, "rib" + s + "_" + i, s*width, y+i*2, z, .2f, -s*.26f, -s*(.11f+i*.13f));
			}
		}
	}

	static void skull(PartDefinition body, int host, float y, float z, float tilt) {
		// The left half still has its cheek and staring eye. A torn masseter
		// leaves the other socket and a separately hinged jaw exposed.
		var head = new Piece().box(host, 0, -4, .22f, 6.9f, 6.4f, 6.1f)
				.box(host, -1.6f, -4, -2.65f, 3.7f, 5, 1.6f)
				.box(SINEW, 1.85f, -3.45f, -2.8f, 3, 5, 1.4f)
				.box(BONE, 1.7f, -5.76f, -2.88f, 3.25f, 1.44f, 1.8f)
				.box(MOUTH, -1.78f, -4.08f, -3.4f, 1.98f, 1.51f, .63f)
				.box(MOUTH, 1.75f, -3.7f, -3.5f, 2.21f, 2.3f, .63f)
				.box(EYE, -1.51f, -4.17f, -3.81f, .66f, .74f, .48f)
				.box(MOUTH, -.1f, -2.82f, -3.4f, 1.04f, 1.65f, .72f)
				.box(MOUTH, -.12f, -.76f, -2.3f, 4.55f, 3, 2.6f)
				.box(TOOTH, -.85f, -1.67f, -3.65f, 1.2f, 1.2f, .8f)
				.box(BONE, .72f, -1.55f, -3.6f, .77f, 1.51f, .7f)
				.on(body, "head", -.55f, y, z, -.17f, .08f, tilt);
		new Piece().box(MARROW, -.3f, 1, 0, 4.3f, 1.51f, 2.1f)
				.box(TOOTH, -1.62f, .25f, -.76f, .7f, 1.35f, .7f)
				.box(BONE, .8f, .15f, -.72f, 1, 1.64f, .68f)
				.box(SINEW, 1.89f, -.6f, .55f, 1, 4, 1)
				.on(head, "jaw", 0, -.32f, -2.6f, .25f, -.2f, -.22f);
	}

	private static void blade(PartDefinition root, boolean heavy) {
		stride(root, 11, heavy ? 6 : 4, heavy ? ROT : CLOTH);
		var torso = new Piece().box(SINEW, 0, -5, 0, 6, 11, 5).box(MUSCLE, 0, -9, .55f, 9, 7, 6)
				.box(heavy ? ROT : CLOTH, 0, -1, 0, 7.5f, 3, 5.5f)
				.box(MOUTH, -.5f, -7, -2.6f, 6, 7, 1.5f).box(MARROW, -1.3f, -7, -3.33f, 2, 6, .8f)
				.box(SKIN, 1.5f, -4, 0, 4.4f, 7, 5.85f);
		if (heavy) torso.box(MUSCLE, 0, -10, 2, 14, 13, 8).box(ROT, 1, -14, 3, 12, 7, 8)
				.box(SKIN, -1, -17, 3, 8, 4, 6).box(SCAB, 0, -10, 6, 8, 9, 3);
		var b = torso.on(root, "body", 0, 13, 0, heavy ? .33f : .21f, 0, heavy ? -.06f : .14f);
		ribs(b, heavy ? 5.1f : 3.86f, -10, -3.42f, heavy ? 4 : 3);
		if (heavy) {
			for (int s : SIDES) {
				var arm = new Piece().box(MUSCLE, 0, 4, 0, 6, 11, 7)
						.box(s < 0 ? ROT : BRUISE, s, 8, -.65f, 6, 8, 6)
						.box(BONE, s*2, 9, -3, 2, 10, 2)
						.on(b, "arm"+s, s*7, s<0 ? -10 : -12, 0, -.27f, 0, -s*.13f);
				var fist = new Piece().box(MUSCLE, 0, 2, 0, 6, 5, 6).box(SKIN, -.5f, 4, -.5f, 6, 4, 6)
						.on(arm, "wrist", s*.7f, 11, -.6f, -.48f, s*.25f, s*.31f);
				for (int i = 0; i < 3; i++) {
					new Piece().box(BONE, 0, 1, 0, 1.5f, 4, 2).box(SCAB, 0, 3, -.4f, 1.4f, 2, 1)
							.on(fist, "claw"+i, i*1.8f-2, 5, -2, -.25f, 0, .12f*(i-1));
				}
				var hump = new Piece().box(s<0 ? SKIN : ROT, 0, 0, 0, 8, 8, 9)
						.box(BRUISE, 1, -2, 1, 6, 6, 7).box(SINEW, -2, -1, -3, 4, 6, 4)
						.on(arm, "hump", 0, 0, 0, -.38f, -.32f*s, s*.35f);
				new Piece().box(BONE, 0, -2, 0, 3, 6, 4).box(TOOTH, 0, -5, -1, 1.6f, 3, 2)
						.on(hump, "tusk", 0, -2, -3, .98f, s*.14f, s*.32f);
			}
			for (int i=0; i<4; i++) new Piece().box(BONE, 0, 0, 0, 2.8f, 2.64f, 4)
					.on(b, "spine"+i, 1-i*.44f, -18+2*i, i+3, .45f, .25f*i, -.24f);
		} else {
			var right = new Piece().box(MUSCLE, 0, 3, 0, 4.5f, 9, 4.8f)
					.box(ROT, .5f, .5f, 0, 5, 4.6f, 5.3f).box(BONE, -.91f, 5, -1.7f, 1.6f, 6, 2)
					.on(b, "arm-1", -5.8f, -11, 0, -.22f, .34f, .62f);
			var hook = new Piece().box(SINEW, 0, 1, 0, 4.4f, 6, 4.2f).box(MARROW, 0, 4, -1, 3, 6, 3)
					.box(BONE, 0, 5, -2.22f, 2, 10, 3).box(TOOTH, 0, 6, -4, 1.3f, 8, 1.4f)
					.on(right, "scythe", 0, 6, 0, -.68f, 0, -.1f);
			new Piece().box(BONE, 0, 2, 0, 1.65f, 5, 2.8f).box(TOOTH, 0, 5, -.64f, 1, 3, 1)
					.on(hook, "tip", 0, 9, -2.8f, -.59f, 0, -.22f);
			new Piece().box(CLOTH, 0, 2, 0, 4, 6, 4).box(ROT, 0, 7, 0, 3, 6, 3)
					.box(MUSCLE, 0, 10, 0, 3, 3, 3).box(BONE, -1, 12, -.6f, 1, 4, 1)
					.box(SCAB, .85f, 13, -.6f, 1, 5, 1).on(b, "arm1", 5.52f, -8.7f, 0, -.42f, -.13f, -.13f);
		}
		skull(b, heavy ? SKIN : ROT, heavy ? -10 : -11, heavy ? -5 : -2.25f, heavy ? -.38f : .28f);
		growth(b, heavy ? 6 : -4, heavy ? -15 : -11, 1, heavy ? 1.17f : -.82f);
	}

	private static float unit(float x) {
		return Math.max(0, Math.min(1, x));
	}

	@Override
	public void setupAnim(NecromorphRenderer.State state) {
		super.setupAnim(state);
		growth.visible = state.elite;
		float t = state.ageInTicks;
		float step = state.walkAnimationPos * (role == Variant.BRUTE ? .51f : .67f);
		float gait = (float) Math.cos(step) * state.walkAnimationSpeed;
		float breath = (float) Math.sin(t * .13f);
		body.xRot += .025f * breath;
		head.yRot += state.yRot * .014f;
		head.xRot += state.xRot * .014f;
		float f = state.clock - role.windup;
		float wind = unit(state.clock / Math.max(1, role.windup));
		float recover = 1 - unit((f - role.action) / Math.max(1, role.recovery));
		float brace = wind * recover;
		float attack = unit((f + 2) / 3) * recover;
		if (role == Variant.LEAPER) {
			for (int i = 0; i < 8; i++) {
				float p = step + i * 2.34f;
				float s = i % 2 == 0 ? -1 : 1;
				// Keep adjacent knees apart even at the widest stride.
				legs[i].yRot += (float) Math.sin(p) * Math.min(1, state.walkAnimationSpeed) * .21f;
				legs[i].zRot += s * (.16f * (brace - attack) - .25f * state.walkAnimationSpeed * Math.max(0, (float) Math.cos(p)));
				legs[i].y += 2 * (brace - attack);
			}
			for (int s : SIDES) head.getChild("fang"+s).zRot += s*(.4f*brace - .71f*attack + .08f*breath);
			body.y += 3.9f * (brace - attack) - attack;
			body.xRot += .23f * (brace - attack) - .16f * attack;
			body.getChild("abdomen").xRot -= .55f * (brace - attack) + .05f * breath;
			return;
		}
		// Four short legs share the same track. Limit the inward sweep so the opposing
		// feet cannot pass through each other and expose coincident side faces.
		float stride = role == Variant.BOMBER ? Math.clamp(gait, -1f, 1f) * .26f : gait * .87f;
		for (int i = 0; i < legs.length; i++) legs[i].xRot += (i == 0 || i == 3 ? 1 : -1) * stride;
		if (role == Variant.BOMBER) {
			float bulge = state.fuse * (.23f + .31f * state.pulse()) + breath * .025f;
			var sac = body.getChild("sac");
			sac.xScale = sac.zScale = 1 + bulge;
			sac.yScale = 1 + bulge*.46f;
			head.y -= 2 * bulge;
			return;
		}
		var right = body.getChild("arm-1");
		var left = body.getChild("arm1");
		right.xRot -= gait * .34f;
		left.xRot += gait * .34f;
		body.yRot += gait * .08f;
		switch (role) {
			case MELEE -> {
				body.yRot += .81f * brace - 1.57f * attack;
				body.zRot += .17f * brace - .32f * attack;
				right.xRot -= 2.56f * brace - 1.81f * attack;
				right.zRot += .56f * brace - 1.13f * attack;
				right.getChild("scythe").xRot += .42f * brace - .5f * attack;
				left.xRot += .7f * brace;
				head.getChild("jaw").y += .16f * breath + 1.4f * brace;
			}
			case BRUTE -> {
				body.y += 1.6f * brace;
				body.xRot += .69f * attack - .21f * brace;
				head.xRot -= .44f * attack;
				head.getChild("jaw").y += .2f * breath + brace;
				right.y -= 3 * brace;
				left.y -= 2 * brace;
				right.xRot -= .6f * brace + .6f * attack;
				left.xRot -= .6f * brace + .6f * attack;
			}
			case RANGED -> {
				float draw = state.draw;
				head.getChild("jaw").y += .42f * breath + draw;
				body.yRot -= .48f * draw;
				right.xRot -= 1.3f * draw;
				right.yRot += .75f * draw;
				left.xRot -= 1.32f * draw;
				left.yRot += .82f * draw;
				for (int side : SIDES) {
					var bow = body.getChild("bow" + side);
					bow.zRot -= side * (.57f * draw + .04f * breath * (1-draw));
					bow.yRot -= side * 1.22f * draw;
					bow.z -= 4 * draw;
				}
				body.getChild("nock").visible = draw > .1f;
				body.getChild("nock").z += draw * 3;
			}
			case STALKER -> {
				float blink = state.clock < 0 ? 0 : 1 - unit(Math.abs(f) / 5);
				float cut = unit((f - role.action + 3) / 2) * recover;
				body.yScale = 1 - .35f * blink;
				body.yRot -= .5f * brace - cut;
				left.zRot -= brace - .8f * cut;
				left.xRot -= cut * 1.52f;
				right.zRot += .6f * brace;
				head.zRot += .34f * brace;
				head.getChild("jaw").y += 1.81f * brace + .27f * breath;
			}
			default -> throw new IllegalStateException();
		}
	}
}
