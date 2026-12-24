package dev.soulshift.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.soulshift.client.body.BodyRender;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
abstract class EntityRenderDispatcherMixin {
	@Inject(method = "extractEntity", at = @At("HEAD"), cancellable = true)
	private void soulshift$extractBody(final Entity entity, final float partialTicks, final CallbackInfoReturnable<EntityRenderState> cir) {
		EntityRenderState state = BodyRender.extract(entity, partialTicks);
		if (state != null) {
			cir.setReturnValue(state);
		}
	}

	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private void soulshift$cullBody(
		final Entity entity,
		final Frustum culler,
		final double camX,
		final double camY,
		final double camZ,
		final float partialTicks,
		final CallbackInfoReturnable<Boolean> cir
	) {
		Boolean visible = BodyRender.shouldRender(entity, culler, camX, camY, camZ, partialTicks);
		if (visible != null) {
			cir.setReturnValue(visible);
		}
	}

	@WrapOperation(
		method = "submit",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/entity/EntityRenderer;submit(Lnet/minecraft/client/renderer/entity/state/EntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V"
		)
	)
	private void soulshift$morph(
		final EntityRenderer<?, ?> renderer,
		final EntityRenderState state,
		final PoseStack poseStack,
		final SubmitNodeCollector collector,
		final CameraRenderState camera,
		final Operation<Void> original
	) {
		Float scale = state.getData(BodyRender.MORPH_SCALE);
		if (scale == null) {
			original.call(renderer, state, poseStack, collector, camera);
		} else {
			poseStack.pushPose();
			poseStack.scale(scale, scale, scale);
			original.call(renderer, state, poseStack, collector, camera);
			poseStack.popPose();
		}
	}
}
