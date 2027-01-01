package dev.g2xmc.client;

import dev.g2xmc.net.MotionCuePayload;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import net.minecraft.world.phys.Vec3;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/** Snapshot combat cues on the client timeline, independently of render FPS. */
public final class MotionView {
	private static final Map<Integer, MotionView> VIEWS = new HashMap<>();
	private String weapon = "";
	record Vine(Vec3 center, long start, int ticks) {}
	private final List<Vine> garden = new ArrayList<>(3);

	static List<Vine> vines(int id, long now) {
		var view = VIEWS.get(id);
		if (view == null || view.garden.isEmpty()) return List.of();
		view.garden.removeIf(v -> now < v.start || now >= v.start + v.ticks);
		return view.garden;
	}
	private Pulse fire, reload, roll, slide, vault, intro, melee, sight, guardRelease, draw, cleaveEnd;
	private int impact;
	private boolean linked;

	// Every return to a held weapon uses the same visual entry, including timed
	// recoveries. A later action may supersede it, never a periodic HUD snapshot.
	private void enterWeapon(long start, int duration, boolean skip) {
		draw = skip || weapon.isEmpty() ? null : new Pulse(start, Math.max(1, duration));
	}

	private void cancelAttack() {
		melee = cleaveEnd = guardRelease = null;
		strike = "";
	}
	private Vec3 vaultPrevious, vaultCurrent;
	private String strike = "";
	private int combo;
	private boolean emptyReload, leftShot, aimed;
	private float sightFrom;
	private boolean casting, spinning;
	private long spinStart;
	private String scene = "";
	private int sceneTicks;
	private float dashYaw;

	private record Pulse(long start, int ticks) {
		float progress(double now) {
			return (float) Math.clamp((now - start) / ticks, 0, 1);
		}
	}

	public record Frame(String weapon, float kick, float reload, float roll, float slide, float vault,
			boolean spinning, float spin, float dashYaw, float intro, float guardPhase, float aim, float rack,
			float reloadProgress, String strike, float swing, int combo, boolean linked, float draw, float cleaveEnd, boolean leftShot, String scene, float age, int sceneTicks, ClientAim.Frame muzzle) {
		public boolean cleaving() { return MotionCuePayload.CLEAVE.equals(scene) || cleaveEnd < 1; }
		public float overhead() {
			if (cleaveEnd < 1) return 0;
			return ease(castPhase() / .4f) * (1 - ease((castPhase() - .86f) / .14f));
		}
		public float drawBlade() {
			return linked || strike.isEmpty() ? 0 : 1 - ease(swing / .30f);
		}
		public float pump() {
			if (!"shotgun".equals(weapon) || kick <= 0) return 0;
			return (float) Math.sin(Math.PI * Math.clamp((1 - Math.sqrt(kick) - .2) / .8, 0, 1));
		}
		public boolean plant() { return MotionCuePayload.PLANT.equals(strike); }
		public float windup() {
			if (linked) return 0;
			float t = Math.clamp(swing / .30f, 0f, 1f);
			return t * t * (3 - 2 * t) * (1 - cut());
		}
		public boolean kata() { return MotionCuePayload.GUN_KATA.equals(strike); }
		public float extension() {
			float out = Math.clamp((swing - .26f) / .19f, 0f, 1f);
			float reset = Math.clamp((swing - .59f) / .41f, 0f, 1f);
			return out * out * (3 - 2 * out) * (1 - reset * reset * (3 - 2 * reset));
		}
		public float discharge() {
			return (float) Math.sin(Math.PI * Math.clamp((swing - .45) / .22, 0, 1));
		}
		public boolean jab() { return MotionCuePayload.JAB.equals(strike); }
		public boolean elbow() { return MotionCuePayload.ELBOW.equals(strike); }
		public boolean escape() { return MotionCuePayload.RES_ESCAPE.equals(scene); }
		public boolean rocket() { return MotionCuePayload.RES_ROCKET.equals(scene); }
		public float castPhase() { return Math.clamp(age / Math.max(1, sceneTicks), 0f, 1f); }
		public boolean guard() { return MotionCuePayload.GUARD.equals(scene); }
		public boolean counter() { return guardPhase < 1; }
		private static float ease(float t) {
			t = Math.clamp(t, 0f, 1f);
			return t * t * (3 - 2 * t);
		}
		// Finish a full turn before either arm lowers. Apply yaw to the avatar only.
		public float counterTurn() { return 360 * ease((guardPhase - .08f) / .67f); }
		public float stow() { return ease((guardPhase - .75f) / .25f); }
		public float bladeReach() { return ease(guardPhase / .20f) * (1 - stow()); }
		public String offhandModel() {
			if (guard() || counter()) return "guard";
			return paired() ? heldModel() : "";
		}
		public float cut() {
			float t = Math.clamp((swing - .30f) / .30f, 0f, 1f);
			return t * t * (3 - 2 * t);
		}
		public float weight() { return (float) Math.sin(Math.PI * swing); }
		public float direction() { return combo == 1 ? -1 : 1; }
		public boolean photo() { return MotionCuePayload.PHOTO_POSE.equals(scene); }
		public boolean finishing() { return MotionCuePayload.TEN_FINISH.equals(scene); }
		public boolean boosted() { return MotionCuePayload.TEN_BOOST.equals(scene); }
		public boolean sweep() { return MotionCuePayload.TEN_SWEEP.equals(scene); }
		public boolean suit() { return MotionCuePayload.EXO.equals(scene); }
		public boolean laser() { return anchored(scene); }
		public float turn() { return age * 42; }
		public float power() {
			float phase = Math.clamp(age / Math.max(1, sceneTicks), 0f, 1f);
			return switch (scene) {
				case MotionCuePayload.CHARGE -> phase;
				case MotionCuePayload.RECOVER -> 1 - phase;
				default -> 1;
			};
		}
		public float rightKick() { return leftShot && weapon.equals("revolve") ? 0 : kick; }
		public float leftKick() { return leftShot ? kick : 0; }
		public boolean paired() { return suit() || sweep() || finishing() || weapon.equals("revolve") || strike.equals(MotionCuePayload.GUN_KATA); }
		public String heldModel() {
			if (vault < 1 || jab() || plant()) return "";
			if (guard()) return "";
			if (counter() || cleaving()) return "sword";
			if (suit()) return "exosuit";
			if (weapon.equals("light_pistol_open") && rack > 0 && reloadProgress > .91f) return "light_pistol";
			if (sweep() || finishing()) return "revolve";
			if (laser() || photo()) return "";
			return switch (strike) {
				case MotionCuePayload.SWORD, MotionCuePayload.TRIDENT, MotionCuePayload.MELEE -> strike;
				case MotionCuePayload.GUN_KATA -> "revolve";
				default -> weapon;
			};
		}
	}

	private static boolean anchored(String scene) {
		return MotionCuePayload.CHARGE.equals(scene) || MotionCuePayload.BEAM.equals(scene)
				|| MotionCuePayload.RECOVER.equals(scene);
	}

	public static boolean rooted() {
		var player = Minecraft.getInstance().player;
		var view = player == null ? null : VIEWS.get(player.getId());
		return view != null && ClientCombat.isActive() && anchored(view.scene);
	}

	public static boolean skillCamera() {
		var player = Minecraft.getInstance().player;
		if (player == null || !ClientCombat.isActive() || !player.isAlive() || player.isSpectator()) return false;
		var view = VIEWS.get(player.getId());
		return view != null && (view.casting || progress(view.guardRelease, player.level().getGameTime()) < 1
				|| progress(view.cleaveEnd, player.level().getGameTime()) < 1);
	}

	public static void accept(MotionCuePayload cue) {
		var level = Minecraft.getInstance().level;
		if (!cue.active() || level == null) {
			forget(cue.entityId());
			return;
		}
		MotionView view = VIEWS.computeIfAbsent(cue.entityId(), id -> new MotionView());
		if (!view.weapon.equals(cue.weapon())) {
			view.fire = view.reload = null;
			view.leftShot = false;
		}
		view.weapon = cue.weapon();
		long now = level.getGameTime();
		Pulse action = new Pulse(now, Math.max(1, cue.ticks()));
		// The counter is visual recovery only. Let the next accepted action take over.
		if (view.guardRelease != null && switch (cue.action()) {
			case MotionCuePayload.AIM_IN, MotionCuePayload.AIM_OUT, MotionCuePayload.STOP -> false;
			default -> true;
		}) view.guardRelease = null;
		switch (cue.action()) {
			case MotionCuePayload.DRAW -> {
				view.cancelAttack();
				view.fire = view.reload = null;
				view.enterWeapon(now, cue.ticks(), cue.ticks() == 0);
			}
			case MotionCuePayload.FIRE, MotionCuePayload.HIGH_SPEED_PHOTO -> {
				view.cancelAttack();
				view.draw = null;
				view.reload = null;
				view.fire = new Pulse(now, "shotgun".equals(view.weapon) ? 12 : 6);
				var shot = ClientAim.consumeShot(cue.entityId());
				view.leftShot = "revolve".equals(view.weapon) && (shot != null ? !shot.nextLeft() : !view.leftShot);
				boolean ultimate = MotionCuePayload.HIGH_SPEED_PHOTO.equals(cue.action());
				if (!MotionCuePayload.EXO.equals(view.scene) && (ultimate || "camera".equals(view.weapon)) && level.getEntity(cue.entityId()) instanceof Player player) {
					CameraFlash.fire(player, ultimate, shot);
				}
			}
			case MotionCuePayload.VINES -> {
				if (view.garden.size() == 3) view.garden.removeFirst();
				view.garden.add(new Vine(cue.center(), now, cue.ticks()));
			}
			case MotionCuePayload.WITHER -> view.garden.clear();
			case MotionCuePayload.CLEAVE, MotionCuePayload.RES_ESCAPE, MotionCuePayload.RES_ROCKET,
					MotionCuePayload.GUARD, MotionCuePayload.CAST, MotionCuePayload.PHOTO_POSE, MotionCuePayload.WIND, MotionCuePayload.TEN_INTRO, MotionCuePayload.CAST_END,
					MotionCuePayload.TEN_SWEEP, MotionCuePayload.TEN_FINISH, MotionCuePayload.TEN_BOOST,
					MotionCuePayload.CHARGE, MotionCuePayload.BEAM,
					MotionCuePayload.RECOVER, MotionCuePayload.EXO -> {
				view.cancelAttack();
				boolean end = MotionCuePayload.CAST_END.equals(cue.action());
				boolean boost = MotionCuePayload.TEN_BOOST.equals(cue.action());
				view.enterWeapon(now + (end ? cue.ticks() : 0), 6, !end && !boost);
				if (end && MotionCuePayload.CLEAVE.equals(view.scene) && cue.ticks() > 0)
					view.cleaveEnd = action;
				boolean startBeam = MotionCuePayload.BEAM.equals(cue.action()) && !cue.action().equals(view.scene);
				if (MotionCuePayload.GUARD.equals(view.scene) && MotionCuePayload.CAST_END.equals(cue.action())
						&& cue.ticks() > 0) view.guardRelease = action;
				view.scene = cue.action();
				if (startBeam && level.getEntity(cue.entityId()) instanceof Player player) {
					Minecraft.getInstance().getSoundManager().play(new BeamSound(player, view));
				}
				view.sceneTicks = cue.ticks();
				view.casting = !cue.action().equals(MotionCuePayload.CAST_END)
						&& !cue.action().equals(MotionCuePayload.TEN_BOOST);
				view.spinning = cue.action().equals(MotionCuePayload.WIND);
				view.spinStart = now;
				view.dashYaw = cue.yaw();
				view.intro = cue.action().equals(MotionCuePayload.TEN_INTRO) ? action : null;
			}
			case MotionCuePayload.STOP -> view.roll = view.slide = null;
			case MotionCuePayload.AIM_IN, MotionCuePayload.AIM_OUT -> {
				view.sightFrom = view.aimAt(now);
				view.aimed = MotionCuePayload.AIM_IN.equals(cue.action());
				view.sight = action;
			}
			case MotionCuePayload.RELOAD, MotionCuePayload.EMPTY_RELOAD -> {
				view.cancelAttack();
				view.draw = null;
				view.emptyReload = MotionCuePayload.EMPTY_RELOAD.equals(cue.action());
				view.reload = action;
			}
			case MotionCuePayload.PLANT, MotionCuePayload.JAB, MotionCuePayload.ELBOW, MotionCuePayload.SWORD,
					MotionCuePayload.TRIDENT, MotionCuePayload.MELEE, MotionCuePayload.GUN_KATA -> {
				view.linked = cue.linked();
				view.cleaveEnd = null;
				view.combo = cue.linked() ? (view.combo + 1) % (cue.action().equals(MotionCuePayload.JAB) ? 2 : 3) : 0;
				view.impact = cue.impact();
				view.enterWeapon(now + cue.ticks(), 5, false);
				view.melee = action;
				view.strike = cue.action();
			}
			case MotionCuePayload.VAULT -> {
				view.cancelAttack();
				view.enterWeapon(now + cue.ticks(), 5, false);
				view.vault = cue.ticks() > 0 ? action : null;
				var player = Minecraft.getInstance().player;
				if (player != null && player.getId() == cue.entityId()) {
					view.vaultPrevious = view.vaultCurrent = player.position();
				}
			}
			case MotionCuePayload.ROLL -> { view.roll = action; view.slide = null; }
			case MotionCuePayload.SLIDE -> { view.slide = action; view.roll = null; }
		}
	}

	private static float progress(Pulse pulse, double time) {
		return pulse == null ? 1 : pulse.progress(time);
	}

	private float aimAt(double time) {
		float p = progress(sight, time);
		return sightFrom + ((aimed ? 1 : 0) - sightFrom) * p * p * (3 - 2 * p);
	}

	// Vanilla snaps the local player's old position to each position packet. Sample
	// accepted movement once per tick so camera and model share a smooth render path.
	static void sampleVault(Minecraft client) {
		if (client.player == null || client.level == null) return;
		var view = VIEWS.get(client.player.getId());
		if (view == null || view.vault == null) return;
		var pos = client.player.position();
		if (!ClientCombat.isActive() || view.vault.progress(client.level.getGameTime()) >= 1
				|| view.vaultCurrent == null || pos.distanceToSqr(view.vaultCurrent) > 2.25) {
			view.vault = null;
			return;
		}
		view.vaultPrevious = view.vaultCurrent;
		view.vaultCurrent = pos;
	}

	public static Vec3 vaultOffset(net.minecraft.world.entity.Entity entity, float partial) {
		if (entity == null || entity != Minecraft.getInstance().player || !ClientCombat.isActive()) return Vec3.ZERO;
		var view = VIEWS.get(entity.getId());
		if (view == null || view.vault == null || view.vaultCurrent == null) return Vec3.ZERO;
		var offset = view.vaultPrevious.lerp(view.vaultCurrent, partial).subtract(entity.getPosition(partial));
		return offset.lengthSqr() > 2.25 ? Vec3.ZERO : offset;
	}

	public static Frame frame(int id, float partial) {
		var client = Minecraft.getInstance();
		if (client.level == null) return null;
		var view = VIEWS.get(id);
		if (client.player != null && client.player.getId() == id) {
			if (!ClientCombat.isActive()) return null;
			if (view == null) view = VIEWS.computeIfAbsent(id, key -> new MotionView());
			var weapon = ClientCombat.weaponVisual(ClientCombat.activeSlot());
			view.weapon = weapon == null ? "" : weapon.getPath();
			if ("light_pistol".equals(view.weapon) && ClientCombat.magazines(ClientCombat.activeSlot()) == 0) {
				view.weapon = "light_pistol_open";
			}
		}
		if (view == null) return null;
		double time = client.level.getGameTime() + (double) partial;
		float kick = 1 - progress(view.fire, time);
		float r = progress(view.reload, time);
		float reload = (float) Math.sin(Math.PI * Math.min(1, r / (view.emptyReload ? .83f : 1f)));
		float rack = view.emptyReload && !"camera".equals(view.weapon) && !"revolve".equals(view.weapon)
				? Math.clamp(Math.min((r - .67f) / .13f, (1 - r) / .085f), 0f, 1f) : 0;
		float swing = progress(view.melee, time);
		if (swing < 1) {
			float age = Math.max(0, (float)(time - view.melee.start()));
			// Align the contact pose with the actual server impact for both entries.
			float lead = view.linked ? .29f : 0;
			swing = age < view.impact ? lead + (.45f - lead) * age / view.impact
					: .45f + .55f * (age - view.impact) / Math.max(1, view.melee.ticks() - view.impact);
		}
		float draw = view.draw == null || time < view.draw.start() ? 0 : 1 - Frame.ease(progress(view.draw, time));
		float slide = progress(view.slide, time);
		return new Frame(view.weapon, kick * kick, reload, progress(view.roll, time),
				Math.min(1, Math.min(slide, 1 - slide) * 6), progress(view.vault, time), view.spinning,
				view.spinning ? (float) ((time - view.spinStart) * 120) : 0,
				view.dashYaw, progress(view.intro, time), progress(view.guardRelease, time), view.aimAt(time) * (1 - reload),
				rack, r, swing < 1 ? view.strike : "", swing, view.combo, view.linked, draw, progress(view.cleaveEnd, time), view.leftShot,
				view.scene, (float) (time - view.spinStart), view.sceneTicks,
				view.casting || MotionCuePayload.EXO.equals(view.scene) || MotionCuePayload.TEN_BOOST.equals(view.scene)
						|| swing < 1 ? null : ClientAim.frame(id, view.weapon, partial));
	}

	// A single positional loop follows the authoritative beam phase. Losing the
	// entity, its tracking snapshot or the level also terminates the loop.
	private static final class BeamSound extends AbstractTickableSoundInstance {
		private final Player player;
		private final MotionView owner;

		BeamSound(Player player, MotionView owner) {
			super(dev.g2xmc.combat.WeaponSounds.Skill.BEAM.event(), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
			this.player = player;
			this.owner = owner;
			looping = true;
			volume = .65f;
			tick();
		}

		@Override
		public void tick() {
			if (!player.isAlive() || player.isRemoved() || VIEWS.get(player.getId()) != owner
					|| !MotionCuePayload.BEAM.equals(owner.scene)) {
				stop();
				return;
			}
			x = player.getX();
			y = player.getEyeY();
			z = player.getZ();
		}
	}

	public static void forget(int id) { VIEWS.remove(id); ClientAim.forget(id); }
	public static void clear() { VIEWS.clear(); ClientAim.clear(); }
}
