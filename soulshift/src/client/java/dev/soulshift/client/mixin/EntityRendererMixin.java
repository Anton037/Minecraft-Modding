package dev.soulshift.client.mixin;

import dev.soulshift.client.body.Echo;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
abstract class EntityRendererMixin {
	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void soulshift$echo(final Entity entity, final EntityRenderState state, final float partialTicks, final CallbackInfo ci) {
		if (state.outlineColor == EntityRenderState.NO_OUTLINE && Echo.hears(entity)) {
			state.outlineColor = Echo.COLOR;
		}
	}
}
