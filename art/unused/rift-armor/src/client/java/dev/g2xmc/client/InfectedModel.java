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
	static final int INK = 0, SHELL = 1, STEEL = 2, BONE = 3, HIDE = 4, TENDON = 5, MUSCLE = 6, IVORY = 7,
			EMBER = 8, ICE = 9, ACID = 10, VIOLET = 11, GOLD = 12, HEART = 13, SHALE = 14, RUST = 15;
	static final int[] SIDES = {-1, 1};
	private final Variant role;
	private final ModelPart body, head, crown, mark;
	private final ModelPart[] legs;

	/** Boxes use a centre instead of a corner so paired parts mirror about the pivot. */
	record Skin(boolean glow) {
		Piece piece() { return new Piece(glow); }
	}

	static final class Piece {
		private final boolean glow;
		Piece(boolean glow) { this.glow = glow; }

		private final CubeListBuilder cubes = CubeListBuilder.create();

		Piece box(int ink, float x, float y, float z, float w, float h, float d) {
			if (glow && (ink < EMBER || ink > HEART)) return this;
			cubes.texOffs((ink % 4) * 64, (ink / 4) * 64).addBox(x-w/2, y-h/2, z-d/2, w, h, d);
			return this;
		}

		PartDefinition on(PartDefinition parent, String name, float x, float y, float z) {
			return on(parent, name, x, y, z, 0, 0, 0);
		}

		PartDefinition on(PartDefinition parent, String name, float x, float y, float z, float rx, float ry, float rz) {
			return parent.addOrReplaceChild(name, cubes, PartPose.offsetAndRotation(x, y, z, rx, ry, rz));
		}
	}

	InfectedModel(Variant role, boolean glow) {
		super(bake(role, new Skin(glow)));
		this.role = role;
		body = root().getChild("body");
		head = body.getChild("head");
		crown = head.getChild("crown");
		mark = body.getChild("mark");
		legs = new ModelPart[role == Variant.LEAPER ? 8 : role == Variant.BOMBER ? 4 : 2];
		for (int i = 0; i < legs.length; i++) legs[i] = root().getChild("leg" + i);
	}

	private static ModelPart bake(Variant role, Skin skin) {
		MeshDefinition mesh = new MeshDefinition();
		var root = mesh.getRoot();
		switch (role) {
			case MELEE, BRUTE -> blade(skin, root, role == Variant.BRUTE);
			case RANGED -> NecromorphSkeletonRenderer.archer(skin, root);
			case STALKER -> NecromorphEndermanRenderer.stalker(skin, root);
			case LEAPER -> NecromorphSpiderRenderer.leaper(skin, root);
			case BOMBER -> NecromorphCreeperRenderer.bomber(skin, root);
		}
		return LayerDefinition.create(mesh, 256, 256).bakeRoot();
	}

	static void insignia(Skin skin, PartDefinition body, float y, float z) {
		var crown = skin.piece().box(RUST, 0, -6, 0, 7, 2, 4).box(GOLD, 0, -6, -2, 2, 2, 1)
				.box(IVORY, 0, -8, 0, 1, 4, 1).on(body.getChild("head"), "crown", 0, 0, 0);
		for (int s : SIDES) {
			skin.piece().box(GOLD, 0, -2, 0, 2, 5, 2).box(IVORY, 0, -5, 0, 1, 3, 1)
					.on(crown, "tip" + s, s*3, -5, 0, -.28f, 0, s*.47f);
		}
		skin.piece().box(RUST, 0, 0, 0, 4, 4, 1).box(GOLD, 0, 0, -.6f, 3, 3, 1)
				.box(IVORY, 0, 0, -1, 1, 1, 1).on(body, "mark", 0, y, z, 0, 0, .785f);
	}

	static void stride(Skin skin, PartDefinition root, int length, int width, int shell) {
		for (int side : SIDES) {
			var leg = skin.piece().box(shell, 0, length*.29f, 0, width, length*.58f, width)
					.box(TENDON, 0, length*.58f, 0, width-.4f, 3, width-.4f)
					.box(INK, 0, length*.8f, .15f, width-.25f, length*.4f, width)
					.box(STEEL, 0, length-1, -.65f, width+.1f, 2, width+1.7f);
			if (side < 0 || width > 4) leg.box(BONE, 0, length*.55f, -width/2f, width-.55f, 3, 1.35f);
			leg.on(root, side < 0 ? "leg0" : "leg1", side*(width*.5f+(width == 2 ? .82f : .12f)), 24-length, 0);
		}
	}

	private static void blade(Skin skin, PartDefinition root, boolean heavy) {
		stride(skin, root, 11, heavy ? 6 : 4, heavy ? SHELL : HIDE);
		var torso = skin.piece().box(TENDON, 0, -5, 0, 7, 11, 5).box(SHELL, 0, -9, .55f, 9, 7, 6)
				.box(INK, 0, -1, 0, 8, 2, 5.5f).box(MUSCLE, 0, -7, -2.7f, 6, 7, 1)
				.box(HEART, 0, -7, -3.25f, 1, 5, .6f);
		if (heavy) torso.box(INK, 0, -10, 2, 14, 13, 8).box(STEEL, 0, -14, 3, 12, 7, 8)
				.box(RUST, 0, -17, 3, 10, 3, 7).box(SHELL, 0, -11, 7, 9, 10, 3);
		var b = torso.on(root, "body", 0, 13, 0, heavy ? .22f : .12f, 0, heavy ? 0 : .1f);
		for (int s : SIDES) {
			var ribs = skin.piece();
			for (int i=0; i<3; i++) ribs.box(heavy ? STEEL : BONE, 0, i*2, 0, 3.4f-i*.45f, 1.25f, 1.1f);
			ribs.on(b, "ribs"+s, s*2.7f, -9, -3.2f, 0, s*.1f, -s*.24f);
			if (heavy) {
				var arm = skin.piece().box(SHELL, 0, 6, 0, 6, 15, 6).box(INK, 0, 10, -.8f, 7, 8, 7)
						.box(RUST, 0, 8, -1, 7.3f, 1.8f, 7.4f).box(STEEL, 0, 13, -3, 6, 4, 4)
						.box(BONE, 0, 13, -5, 5, 2, 1).on(b, "arm"+s, s*8, -10, 0, -.34f, 0, -s*.15f);
				skin.piece().box(SHALE, 0, 0, 0, 8, 7, 10).box(STEEL, 0, -3, 0, 8.3f, 2, 10.2f)
						.box(RUST, 0, -5, .5f, 6, 2, 8).box(EMBER, 0, -.6f, -5.1f, 5, .9f, .7f)
						.box(BONE, 0, -7, 1, 3, 4, 4).box(IVORY, 0, -9, 1, 1.4f, 3, 2)
						.on(arm, "plate", 0, -.7f, 0, -.2f, 0, s*.5f);
			}
		}
		if (!heavy) {
			var right = skin.piece().box(MUSCLE, 0, 3, 0, 4.5f, 9, 5).box(BONE, 0, 0, -.2f, 5, 4, 5)
					.box(IVORY, 0, -2, 0, 2, 3, 2).on(b, "arm-1", -6, -11, 0, -.28f, .48f, .29f);
			skin.piece().box(TENDON, 0, 2, 0, 4, 7, 4).box(RUST, 0, 2, -2, 3, 5, 2)
					.box(BONE, 0, 6, -2, 2, 10, 4).box(IVORY, 0, 7, -4, 1.4f, 9, 1.5f)
					.box(BONE, 0, 12, -3, 1.4f, 4, 2).box(IVORY, 0, 14, -4, 1, 3, 1)
					.box(EMBER, 0, 4, -3.8f, 2.2f, 1, 1).on(right, "scythe", 0, 6, 0, -.52f, 0, .15f);
			skin.piece().box(HIDE, 0, 2, 0, 3.7f, 6, 4).box(TENDON, 0, 7, 0, 3, 6, 3)
					.box(BONE, -1, 11, -.6f, 1, 4, 1).box(BONE, 1, 11, -.6f, 1, 4, 1)
					.on(b, "arm1", 5.6f, -9, 0, -.55f, -.13f, -.18f);
		}
		var mask = skin.piece().box(heavy ? STEEL : HIDE, 0, -3.5f, 0, 7, 7, 6)
				.box(INK, 0, -3.7f, -3, 7, 2.7f, 1).box(EMBER, -.7f, -3.7f, -3.5f, 4.7f, .9f, .7f)
				.box(heavy ? RUST : BONE, 1, -5.7f, -3, 5.3f, 2.3f, 2)
				.box(heavy ? STEEL : BONE, 2.7f, -2, -3, 1.8f, 4, 1.8f)
				.on(b, "head", 0, heavy ? -11 : -12, heavy ? -4 : -1.6f, -.09f, 0, -.12f);
		skin.piece().box(TENDON, 0, 0, 0, 5, 2, 2).box(IVORY, -1.5f, -.5f, -1, 1, 2, 1)
				.box(BONE, .4f, -.5f, -1, 1, 1.6f, 1).on(mask, "jaw", 0, -.5f, -3);
		insignia(skin, b, -7, -4);
	}

	private static float unit(float x) {
		return Math.max(0, Math.min(1, x));
	}

	@Override
	public void setupAnim(NecromorphRenderer.State state) {
		super.setupAnim(state);
		crown.visible = mark.visible = state.elite;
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
				legs[i].yRot += (float) Math.sin(p) * state.walkAnimationSpeed * .35f;
				legs[i].zRot += s * (.16f * (brace - attack) - .25f * state.walkAnimationSpeed * Math.max(0, (float) Math.cos(p)));
				legs[i].y += 2 * (brace - attack);
			}
			body.y += 3.9f * (brace - attack) - attack;
			body.xRot += .23f * (brace - attack) - .16f * attack;
			body.getChild("abdomen").xRot -= .55f * (brace - attack) + .05f * breath;
			return;
		}
		for (int i = 0; i < legs.length; i++) legs[i].xRot += (i == 0 || i == 3 ? 1 : -1) * gait * .87f;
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
				body.getChild("rift").visible = brace > .1f;
			}
			default -> throw new IllegalStateException();
		}
	}
}
