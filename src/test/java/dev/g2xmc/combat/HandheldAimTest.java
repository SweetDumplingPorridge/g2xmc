package dev.g2xmc.combat;

import dev.g2xmc.attachment.AttachmentSlot;
import dev.g2xmc.attachment.Attachments;
import dev.g2xmc.attachment.WeaponAttachments;
import dev.g2xmc.data.GameplayData;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HandheldAimTest {
	private static final Vec3 FORWARD = new Vec3(0,0,1);
	private static double angle(Vec3 a, Vec3 b) {
		return Math.toDegrees(Math.acos(Math.clamp(a.dot(b), -1, 1)));
	}

	@Test void allWeaponsMatchTheThreeTurnBenchmarks() {
		String[] ids = {"light_pistol","pistol_heavy","smg","camera","revolve","ar","shotgun","lmg","rf"};
		int[][] ticks = {{2,3,5},{2,3,5},{2,3,6},{2,3,6},{3,4,8},{4,5,9},{4,5,9},{6,8,14},{7,9,15}};
		for (int i = 0; i < ids.length; i++) {
			int e = GameplayData.weapon(ids[i]).mc().ergonomics();
			for (int k = 0; k < 3; k++) {
				double theta = Math.toRadians(new int[]{60,90,180}[k]);
				Vec3 goal = new Vec3(Math.sin(theta),0,Math.cos(theta));
				Vec3 dir = FORWARD;
				for (int t = 1; t <= 20; t++) {
					double before = angle(dir, goal);
					dir = HandheldAim.step(dir, goal, e);
					assertEquals(1, dir.lengthSqr(), 1e-9);
					assertTrue(angle(dir, goal) <= before + .00001);
					assertEquals(t >= ticks[i][k], angle(dir, goal) <= 1, ids[i] + " tick " + t);
					if (i == 8 && k == 1 && t == 1) assertEquals(13.832, angle(FORWARD,dir),.01);
				}
				assertEquals(goal, dir);
			}
		}
	}

	@Test void seamVerticalAndDiagonalHaveOneSharedAngularBudget() {
		Vec3 a = Vec3.directionFromRotation(0,179), b = Vec3.directionFromRotation(0,-179);
		assertTrue(angle(HandheldAim.step(a,b,31),b)<1);
		Vec3 up = new Vec3(0,1,0), diagonal = new Vec3(1,1,0).normalize();
		assertEquals(13.832,angle(up,HandheldAim.step(up,up.reverse(),31)),.01);
		assertEquals(13.832,angle(FORWARD,HandheldAim.step(FORWARD,diagonal,31)),.01);
		assertEquals(up,HandheldAim.step(up,up,0));
	}

	@Test void mountsAddOnceBeforeTheClampAndCannotCrossModels() {
		var empty = WeaponAttachments.EMPTY;
		var extended = empty.with(AttachmentSlot.MAG,Attachments.original(58));
		var stock = extended.with(AttachmentSlot.BUTT,Attachments.original(57));
		assertEquals(65,HandheldAim.ergonomics("ar",empty,false));
		assertEquals(55,HandheldAim.ergonomics("ar",extended,false));
		assertEquals(65,HandheldAim.ergonomics("ar",stock,false));
		assertEquals(31,HandheldAim.ergonomics("rf",stock,false));
		assertEquals(100,HandheldAim.ergonomics("light_pistol",empty.with(AttachmentSlot.MAG,Attachments.original(23)),false));
		var quiet = stock.with(AttachmentSlot.MUZZLE,Attachments.original(64));
		assertEquals(59,HandheldAim.ergonomics("ar",quiet,false));
		assertEquals(65,HandheldAim.ergonomics("ar",quiet,true));
	}

	@Test void projectionUsesVerticalFovAndNeverMirrorsBehindTheViewer() {
		assertEquals(420, HandheldAim.project(1,0,10,800,400,90).x(), 1e-4);
		assertEquals(160, HandheldAim.project(0,-2,10,800,400,90).y(), 1e-4);
		assertTrue(HandheldAim.project(1,0,10,800,400,30).x() > 460);
		for (double depth : new double[]{0, .00001, -5}) {
			var edge = HandheldAim.project(-1,0,depth,800,400,70);
			assertTrue(edge.outside() && edge.x() == 8 && edge.y() == 200);
			assertTrue(HandheldAim.project(0,0,depth,800,400,70).outside());
		}
	}

	@Test void renderSamplingDoesNotChangeAnyLogicTick() {
		for (int fps : new int[]{30,60,144}) {
			var current = FORWARD;
			var target = new Vec3(1,0,0);
			for (int tick=0; tick<11; tick++) {
				var next = HandheldAim.step(current,target,31);
				for (int frame=0; frame<fps; frame++) {
					double phase = frame * 20.0 / fps - tick;
					if (phase < 0 || phase >= 1) continue;
					var sample = current.lerp(next,phase).normalize();
					assertTrue(angle(sample,target) <= angle(current,target) + .00001);
				}
				assertEquals(tick >= 8, angle(next,target) <= 1);
				current = next;
			}
			assertEquals(target,current);
		}
	}

	@Test void lateShotsAndMissingCorrectionsDoNotRewindOrSkipTurns() {
		var eye = new Vec3(12,2,10);
		var goal = eye.add(-20,0,0);
		var start = HandheldAim.advance(null,eye,0,false,"rf",eye.add(0,0,20),31);
		var settled = HandheldAim.advance(null,eye,90,false,"rf",goal,31);
		var local = start;
		var history = new java.util.ArrayList<HandheldAim.Axes>();
		for (int tick=0; tick<14; tick++) {
			history.add(local);
			// Early server catch-up, then missing reports and echoes delayed by four ticks.
			var reply = tick == 0 ? settled : tick < 4 || tick == 6 ? null : history.get(tick-4);
			var next = HandheldAim.advance(local,eye,90,false,"rf",goal,31,reply);
			assertTrue(angle(local.right(),next.right()) <= HandheldAim.degreesPerTick(31)+1e-5);
			assertTrue(angle(next.right(),settled.right()) <= angle(local.right(),settled.right())+1e-5);
			local = next;
		}
		assertEquals(settled,local);
	}
}
