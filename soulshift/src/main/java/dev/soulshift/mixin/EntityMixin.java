package dev.soulshift.mixin;

import dev.soulshift.data.SoulData;
import dev.soulshift.form.Trait;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class EntityMixin {
	@Inject(method = "fireImmune", at = @At("HEAD"), cancellable = true)
	private void soulshift$fireImmune(final CallbackInfoReturnable<Boolean> cir) {
		if (SoulData.has((Entity)(Object)this, Trait.FIRE_IMMUNE)) {
			cir.setReturnValue(true);
		}
	}
}
