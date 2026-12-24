package dev.soulshift.mixin;

import dev.soulshift.data.SoulData;
import dev.soulshift.form.Trait;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.PowderSnowBlock;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PowderSnowBlock.class)
abstract class PowderSnowBlockMixin {
	@Inject(method = "canEntityWalkOnPowderSnow", at = @At("HEAD"), cancellable = true)
	private static void soulshift$lightFeet(final Entity entity, final CallbackInfoReturnable<Boolean> cir) {
		if (SoulData.has(entity, Trait.SNOW_WALKER)) {
			cir.setReturnValue(true);
		}
	}
}
