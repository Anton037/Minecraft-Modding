package dev.soulshift.mixin;

import dev.soulshift.data.SoulData;
import dev.soulshift.form.Trait;
import dev.soulshift.world.Metamorphosis;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class EntityMixin {
	@Inject(method = "fireImmune", at = @At("HEAD"), cancellable = true)
	private void soulshift$fireImmune(final CallbackInfoReturnable<Boolean> cir) {
		if (SoulData.has((Entity)(Object)this, Trait.FIRE_IMMUNE)) {
			cir.setReturnValue(true);
		}
	}

	@Inject(method = "thunderHit", at = @At("HEAD"), cancellable = true)
	private void soulshift$struck(final ServerLevel level, final LightningBolt bolt, final CallbackInfo ci) {
		if ((Object)this instanceof ServerPlayer player && Metamorphosis.struck(player, bolt)) {
			ci.cancel();
		}
	}
}
