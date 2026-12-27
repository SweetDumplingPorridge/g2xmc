package dev.g2xmc.client;

import dev.g2xmc.G2xmc;
import dev.g2xmc.entity.NecromorphMob;
import dev.g2xmc.entity.Variant;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.LivingEntityEmissiveLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;

/** Model parts are baked once per renderer. No world reads in the submission pass. */
class NecromorphRenderer<T extends Mob> extends MobRenderer<T, NecromorphRenderer.State, InfectedModel> {
	private static final Identifier SKIN = G2xmc.id("textures/entity/rift.png");
	private static final Identifier LIGHT = G2xmc.id("textures/entity/rift_glow.png");
	private static final Identifier ELITE = G2xmc.id("elite/scale");

	static final class State extends LivingEntityRenderState {
		boolean elite;
		float clock, draw, fuse;

		float pulse() {
			return .5f + .5f * (float) Math.sin(fuse * (8 + 32 * fuse));
		}
	}

	NecromorphRenderer(EntityRendererProvider.Context context, Variant role, float shadow) {
		super(context, new InfectedModel(role, false), shadow);
		// Keep only luminous cubes in the second pass, including on dense waves.
		addLayer(new LivingEntityEmissiveLayer<>(this, state -> LIGHT, (state, age) -> 1f,
				new InfectedModel(role, true), RenderTypes::eyes, false));
	}

	@Override
	public Identifier getTextureLocation(State state) {
		return SKIN;
	}

	@Override
	public State createRenderState() {
		return new State();
	}

	@Override
	public void extractRenderState(T mob, State state, float partial) {
		super.extractRenderState(mob, state, partial);
		var scale = mob.getAttribute(Attributes.SCALE);
		state.elite = scale != null && (scale.getModifier(ELITE) != null || scale.getBaseValue() >= 1.25);
		long start = mob instanceof NecromorphMob.Striker body ? body.strikeStart() : -1;
		state.clock = start < 0 ? -1 : Math.max(0, mob.level().getGameTime() - start + partial);
		state.draw = Math.min(1, mob.getTicksUsingItem(partial) / Variant.RANGED.windup);
		state.fuse = mob instanceof Creeper creeper ? creeper.getSwelling(partial) : 0;
	}
}
