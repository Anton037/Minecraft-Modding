package dev.soulshift.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntityRenderer.class)
public interface LivingEntityRendererInvoker<S extends LivingEntityRenderState> {
	@Invoker("setupRotations")
	void soulshift$setupRotations(S state, PoseStack poseStack, float bodyRot, float entityScale);

	@Invoker("scale")
	void soulshift$scale(S state, PoseStack poseStack);
}
