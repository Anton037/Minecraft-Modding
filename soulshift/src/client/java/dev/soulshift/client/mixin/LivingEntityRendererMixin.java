package dev.soulshift.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.soulshift.client.body.BodyRender;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {
	/** Upright mobs lie flat when the player swims, like the player model does. */
	@Inject(method = "setupRotations", at = @At("TAIL"))
	private void soulshift$swim(final LivingEntityRenderState state, final PoseStack poseStack, final float bodyRot, final float entityScale, final CallbackInfo ci) {
		Float lying = state.getData(BodyRender.PRONE);
		if (lying != null) {
			float pitch = state.isInWater ? -90.0F - state.xRot : -90.0F;
			poseStack.rotateDegrees(Axis.XP, lying * pitch);
			poseStack.translate(0.0F, -0.55F * state.boundingBoxHeight * lying, 0.3F * lying);
		}
	}

	/** Mobs that are not collected yet show only as a dark shape. */
	@ModifyExpressionValue(
		method = "submit",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;getModelTint(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)I"
		)
	)
	private int soulshift$darken(final int tint, @Local(argsOnly = true) final LivingEntityRenderState state) {
		return state.getData(BodyRender.SILHOUETTE) == null ? tint : BodyRender.SILHOUETTE_TINT;
	}

	@ModifyExpressionValue(
		method = "submit",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;shouldRenderLayers(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;)Z"
		)
	)
	private boolean soulshift$plain(final boolean layers, @Local(argsOnly = true) final LivingEntityRenderState state) {
		return layers && state.getData(BodyRender.SILHOUETTE) == null;
	}
}
