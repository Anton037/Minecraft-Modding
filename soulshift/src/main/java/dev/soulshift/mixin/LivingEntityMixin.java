package dev.soulshift.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.soulshift.data.SoulData;
import dev.soulshift.form.Trait;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class LivingEntityMixin {
	@Inject(method = "isInvertedHealAndHarm", at = @At("HEAD"), cancellable = true)
	private void soulshift$undead(final CallbackInfoReturnable<Boolean> cir) {
		this.soulshift$ifHas(Trait.UNDEAD, cir);
	}

	@Inject(method = "canBreatheUnderwater", at = @At("HEAD"), cancellable = true)
	private void soulshift$gills(final CallbackInfoReturnable<Boolean> cir) {
		this.soulshift$ifHas(Trait.WATER_BREATHING, cir);
		this.soulshift$ifHas(Trait.BREATHLESS, cir);
	}

	/** The only entity type the game asks for here is "freezing hurts extra". */
	@ModifyExpressionValue(method = "hurtServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;is(Lnet/minecraft/tags/TagKey;)Z"))
	private boolean soulshift$hatesCold(final boolean original) {
		return original || SoulData.has((LivingEntity)(Object)this, Trait.FROST_FRAIL);
	}

	@Inject(method = "isSensitiveToWater", at = @At("HEAD"), cancellable = true)
	private void soulshift$waterHurts(final CallbackInfoReturnable<Boolean> cir) {
		this.soulshift$ifHas(Trait.WATER_HURTS, cir);
	}

	@Inject(method = "canStandOnFluid", at = @At("HEAD"), cancellable = true)
	private void soulshift$lavaWalk(final FluidState fluid, final CallbackInfoReturnable<Boolean> cir) {
		if (fluid.is(FluidTags.LAVA)) {
			this.soulshift$ifHas(Trait.LAVA_WALK, cir);
		}
	}

	@Inject(method = "canFreeze", at = @At("HEAD"), cancellable = true)
	private void soulshift$noFreeze(final CallbackInfoReturnable<Boolean> cir) {
		if (SoulData.has((LivingEntity)(Object)this, Trait.FREEZE_IMMUNE)) {
			cir.setReturnValue(false);
		}
	}

	@Inject(method = "canBeAffected", at = @At("HEAD"), cancellable = true)
	private void soulshift$immunities(final MobEffectInstance effect, final CallbackInfoReturnable<Boolean> cir) {
		LivingEntity self = (LivingEntity)(Object)this;
		if (effect.is(MobEffects.POISON) && SoulData.has(self, Trait.POISON_IMMUNE)
			|| effect.is(MobEffects.WITHER) && SoulData.has(self, Trait.WITHER_IMMUNE)
			|| effect.is(MobEffects.HUNGER) && SoulData.has(self, Trait.IRON_STOMACH)
			|| effect.is(MobEffects.FREEZING) && SoulData.has(self, Trait.FREEZE_IMMUNE)) {
			cir.setReturnValue(false);
		}
	}

	@org.spongepowered.asm.mixin.Unique
	private void soulshift$ifHas(final Trait trait, final CallbackInfoReturnable<Boolean> cir) {
		if (SoulData.has((LivingEntity)(Object)this, trait)) {
			cir.setReturnValue(true);
		}
	}
}
