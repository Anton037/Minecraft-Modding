package dev.soulshift.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.soulshift.client.body.BodyRender;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The player in the inventory. */
@Mixin(EntityPortraitWidget.class)
abstract class EntityPortraitWidgetMixin {
	private static final String FOLLOW_MOUSE =
		"extractEntityInInventoryFollowsMouse(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIIFFFLnet/minecraft/client/renderer/entity/state/EntityRenderState;)V";

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private static void soulshift$portrait(final Entity entity, final CallbackInfoReturnable<EntityRenderState> cir) {
		EntityRenderState state = BodyRender.portrait(entity);
		if (state != null) {
			cir.setReturnValue(state);
		}
	}

	@ModifyVariable(method = FOLLOW_MOUSE, at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private static float soulshift$fit(final float size, @Local(argsOnly = true) final EntityRenderState state) {
		Float fit = state.getData(BodyRender.PORTRAIT_FIT);
		return fit == null ? size : size * fit;
	}
}
