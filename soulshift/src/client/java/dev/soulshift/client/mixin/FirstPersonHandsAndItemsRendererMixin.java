package dev.soulshift.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.soulshift.client.body.MobArm;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.entity.HumanoidArm;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
abstract class FirstPersonHandsAndItemsRendererMixin {
	@Inject(method = "submitPlayerHand", at = @At("HEAD"), cancellable = true)
	private void soulshift$mobArm(
		final PoseStack poseStack,
		final SubmitNodeCollector collector,
		final int light,
		final HumanoidArm arm,
		final PlayerRenderState playerState,
		final CallbackInfo ci
	) {
		if (MobArm.submit(poseStack, collector, light, arm)) {
			ci.cancel();
		}
	}
}
