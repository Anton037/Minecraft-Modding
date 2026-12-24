package dev.soulshift.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.soulshift.client.body.BodyRender;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.extract.LevelExtractor;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelExtractor.class)
abstract class LevelExtractorMixin {
	/** Hands, held items and screen effects are tied to the player's own render state. */
	@WrapOperation(
		method = "extractPlayerState",
		at = @At(
			value = "INVOKE",
			target = "Lnet/minecraft/client/renderer/extract/LevelExtractor;extractEntity(Lnet/minecraft/world/entity/Entity;F)Lnet/minecraft/client/renderer/entity/state/EntityRenderState;"
		)
	)
	private EntityRenderState soulshift$keepHands(final LevelExtractor self, final Entity entity, final float partialTicks, final Operation<EntityRenderState> original) {
		BodyRender.setHumanOnly(true);
		try {
			return original.call(self, entity, partialTicks);
		} finally {
			BodyRender.setHumanOnly(false);
		}
	}
}
