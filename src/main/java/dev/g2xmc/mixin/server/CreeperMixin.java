package dev.g2xmc.mixin.server;

import java.util.Optional;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import dev.g2xmc.entity.NecromorphCreeper;
import dev.g2xmc.noise.NoiseBus;
import dev.g2xmc.noise.NoiseEvent;
import dev.g2xmc.noise.NoiseKind;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.Creeper;

/**
 * Emits the fuse explosion of a necromorph creeper as a noise event (S5-2, D96).
 *
 * <h2>The gap this closes</h2>
 * S5-1 (D94) wired two explosions to {@link NoiseBus}: the danger-zone slam and the
 * BOMBER death of {@code NecromorphEntity}. A <em>converted</em> creeper is neither:
 * {@code NecromorphVariants.typeFor(CREEPER)} returns
 * {@code G2Entities.NECROMORPH_CREEPER}, i.e. a {@link NecromorphCreeper}, which
 * detonates through vanilla's fuse and never through {@code NecromorphEntity#die}.
 * So the loudest thing on the map was the one thing the noise framework could not
 * see — D94's DEFERRED list said so explicitly.
 *
 * <h2>Why a mixin and not Fabric API</h2>
 * 26.2 has no explosion callback in Fabric API, and {@code Creeper} exposes no
 * hook: the fuse is advanced inside {@code Creeper#tick} and the detonation is the
 * private {@code explodeCreeper()}. Confirmed against the resolved 26.2 jar with
 * {@code javap}: {@code private void explodeCreeper()} — descriptor {@code ()V} —
 * called from exactly one place, {@code Creeper#tick} at the point where
 * {@code swell >= maxSwell}, and its body is a no-op unless
 * {@code level() instanceof ServerLevel}. There is one such method, so the
 * injection point is unambiguous; {@code defaultRequire: 1} in
 * {@code g2xmc.common.mixins.json} makes a missing target fail loudly instead of
 * silently dropping the noise.
 *
 * <h2>Why {@code HEAD} and not {@code ServerLevel#explode}</h2>
 * {@code ServerLevel#explode} is public and would have worked, but it is a funnel
 * every explosion in the game passes through: hooking it would mean filtering every
 * blast in the world to find one entity type, and any filter that is wrong by one
 * {@code instanceof} silently attributes unrelated explosions to a creeper. This
 * mixin runs inside the entity's own detonation instead, where the answer to "whose
 * explosion is this?" is {@code this} and needs no filter at all. {@code HEAD} also
 * runs before {@code dead = true} and {@code discard()}, so the entity is still a
 * normal level member when {@link NoiseBus#emit} enumerates it.
 *
 * <h2>Scope</h2>
 * Vanilla creepers are untouched: the {@link NecromorphCreeper} test runs first, so
 * a plain {@code Creeper} returns immediately (pinned by
 * {@code NoiseGameTest#aVanillaCreeperFuseEmitsNoG2Noise}). The {@link ServerLevel}
 * test keeps the injection inert on the physical client, where {@code Creeper#tick}
 * runs on a {@code ClientLevel} — in single-player the logical server shares the JVM
 * but not the level, so the noise is emitted exactly once, by the authoritative side.
 * That is why this config is the <b>common</b> one rather than the server-only one
 * (the same reasoning {@code FoodDataMixin} and {@code InventoryMixin} record).
 *
 * <p>No {@code @Shadow}: the injection reads only public API
 * ({@code level()}, {@code position()}, {@code getUUID()}) and a flag on our own
 * entity class, so there is nothing about vanilla's fields for this hook to break
 * when 26.2 internals move.
 */
@Mixin(Creeper.class)
public abstract class CreeperMixin {
	/**
	 * Emits one EXPLOSION event for a necromorph creeper's fuse detonation.
	 *
	 * <p>Attribution: the source is the creeper's own UUID and the position is
	 * {@code position()} — the same values {@code explodeCreeper} is about to hand
	 * to {@code Level#explode}. The kind and the loudness anchor are shared with the
	 * other two emitters ({@link NoiseEvent#EXPLOSION_BASE_LOUDNESS}, weight 2.5 →
	 * 20 blocks), so the three cannot drift apart.
	 *
	 * <p>"Once per explosion" is claimed, not assumed:
	 * {@link NecromorphCreeper#claimFuseNoise()} returns {@code false} on a second
	 * call. The fuse path reaches this point once by construction (the entity is
	 * discarded on the way out), but a test cannot prove "by construction" — it can
	 * prove a flag.
	 */
	@Inject(method = "explodeCreeper", at = @At("HEAD"))
	private void g2$emitFuseNoise(CallbackInfo ci) {
		// The merged instance is a Creeper; the mixin class itself is not one.
		Creeper self = (Creeper) (Object) this;
		// The whole point of the hook: a vanilla creeper must stay silent in G2 terms.
		if (!(self instanceof NecromorphCreeper creeper)) {
			return;
		}
		// Creeper#tick runs on both physical sides; only the logical server emits.
		if (!(creeper.level() instanceof ServerLevel level)) {
			return;
		}
		if (!creeper.claimFuseNoise()) {
			return;
		}
		NoiseBus.emit(level, NoiseEvent.of(level, NoiseKind.EXPLOSION, creeper.position(),
				Optional.of(creeper.getUUID()), NoiseEvent.EXPLOSION_BASE_LOUDNESS,
				NoiseEvent.MAX_MULTIPLIER));
	}
}
