package dev.soulshift.mixin;

import dev.soulshift.data.SoulData;
import dev.soulshift.form.Trait;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Wither heals undead forms. */
@Mixin(targets = "net.minecraft.world.effect.WitherMobEffect")
abstract class WitherMobEffectMixin {
	@Inject(method = "applyEffectTick", at = @At("HEAD"), cancellable = true)
	private void soulshift$undead(final ServerLevel level, final LivingEntity mob, final int amplification, final CallbackInfoReturnable<Boolean> cir) {
		if (SoulData.has(mob, Trait.UNDEAD)) {
			mob.heal(1.0F);
			cir.setReturnValue(true);
		}
	}
}
