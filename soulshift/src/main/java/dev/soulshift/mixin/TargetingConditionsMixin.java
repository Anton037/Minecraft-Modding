package dev.soulshift.mixin;

import dev.soulshift.ability.Summons;
import dev.soulshift.world.Relations;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TargetingConditions.class)
abstract class TargetingConditionsMixin {
	@Inject(method = "test", at = @At("HEAD"), cancellable = true)
	private void soulshift$fooledByForm(final ServerLevel level, final @Nullable LivingEntity mob, final LivingEntity target, final CallbackInfoReturnable<Boolean> cir) {
		if (mob != null && (Relations.ignores(mob, target) || Summons.spares(mob, target))) {
			cir.setReturnValue(false);
		}
	}
}
