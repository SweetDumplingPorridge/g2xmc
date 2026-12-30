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
}
