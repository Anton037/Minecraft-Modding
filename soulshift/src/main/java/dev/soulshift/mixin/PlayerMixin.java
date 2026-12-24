package dev.soulshift.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.soulshift.data.ShapeState;
import dev.soulshift.data.SoulData;
import dev.soulshift.form.Trait;
import dev.soulshift.world.ShapeBody;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
abstract class PlayerMixin extends LivingEntity implements ShapeBody.Holder {
	@Unique
	private static final double GLIDE_FACTOR = 0.6;
	@Unique
	private @Nullable ShapeState soulshift$bodyShape;
	@Unique
	private @Nullable LivingEntity soulshift$body;
	/** The body the hitbox was last made for. The renderer may notice a new shape before the next tick does. */
	@Unique
	private @Nullable LivingEntity soulshift$sizedFor;
	@Unique
	private int soulshift$nextVoice = 200;

	protected PlayerMixin(final EntityType<? extends LivingEntity> type, final Level level) {
		super(type, level);
	}

	@Override
	public @Nullable LivingEntity soulshift$body() {
		ShapeState shape = SoulData.shape((Player)(Object)this);
		if (shape == null) {
			this.soulshift$body = null;
			this.soulshift$bodyShape = null;
		} else if (!sameLooks(shape, this.soulshift$bodyShape) || this.soulshift$body != null && this.soulshift$body.level() != this.level()) {
			this.soulshift$bodyShape = shape;
			this.soulshift$body = ShapeBody.create(shape, this.level());
		}

		return this.soulshift$body;
	}

	@Unique
	private static boolean sameLooks(final ShapeState a, final @Nullable ShapeState b) {
		return b != null && a.form().equals(b.form()) && a.look().equals(b.look());
	}

	@Inject(method = "tick", at = @At("HEAD"))
	private void soulshift$followShape(final CallbackInfo ci) {
		LivingEntity now = this.soulshift$body();
		if (this.soulshift$sizedFor != now) {
			this.soulshift$sizedFor = now;
			this.refreshDimensions();
		}

		if (now instanceof Mob mob && !this.level().isClientSide() && !this.isSpectator() && --this.soulshift$nextVoice <= 0) {
			this.soulshift$nextVoice = 240 + this.random.nextInt(480);
			SoundEvent voice = ((MobAccessor)mob).soulshift$getAmbientSound();
			if (voice != null && !this.isDiscrete()) {
				this.level().playSound(null, this.getX(), this.getY(), this.getZ(), voice, this.getSoundSource(), 0.7F, mob.getVoicePitch());
			}
		}
	}

	@Inject(method = "aiStep", at = @At("TAIL"))
	private void soulshift$glide(final CallbackInfo ci) {
		Vec3 movement = this.getDeltaMovement();
		if (!this.onGround() && movement.y < 0.0 && !this.isInLiquid() && !this.isShiftKeyDown() && SoulData.has(this, Trait.GLIDE)) {
			this.setDeltaMovement(movement.multiply(1.0, GLIDE_FACTOR, 1.0));
			this.resetFallDistance();
		}
	}

	@Inject(method = "onClimbable", at = @At("RETURN"), cancellable = true)
	private void soulshift$climb(final CallbackInfoReturnable<Boolean> cir) {
		if (!cir.getReturnValueZ() && this.horizontalCollision && !this.isSpectator() && SoulData.has(this, Trait.CLIMB)) {
			cir.setReturnValue(true);
		}
	}

	@Inject(method = "makeStuckInBlock", at = @At("HEAD"), cancellable = true)
	private void soulshift$webs(final BlockState state, final Vec3 speed, final CallbackInfo ci) {
		if (state.is(Blocks.COBWEB) && SoulData.has(this, Trait.WEB_WALKER)) {
			ci.cancel();
		}
	}

	@Inject(method = "getHurtSound", at = @At("HEAD"), cancellable = true)
	private void soulshift$hurtSound(final DamageSource source, final CallbackInfoReturnable<SoundEvent> cir) {
		if (this.soulshift$body() instanceof LivingEntityAccessor body) {
			SoundEvent sound = body.soulshift$getHurtSound(source);
			if (sound != null) {
				cir.setReturnValue(sound);
			}
		}
	}

	@Inject(method = "getDeathSound", at = @At("HEAD"), cancellable = true)
	private void soulshift$deathSound(final CallbackInfoReturnable<SoundEvent> cir) {
		if (this.soulshift$body() instanceof LivingEntityAccessor body) {
			SoundEvent sound = body.soulshift$getDeathSound();
			if (sound != null) {
				cir.setReturnValue(sound);
			}
		}
	}

	/** Villagers killed by a zombie form may rise again, as after the bite of a real one. */
	@ModifyReturnValue(method = "killedEntity", at = @At("RETURN"))
	private boolean soulshift$infect(final boolean original, final ServerLevel level, final LivingEntity victim, final DamageSource source) {
		return victim instanceof Villager && this.soulshift$body() instanceof Zombie zombie ? zombie.killedEntity(level, victim, source) && original : original;
	}
}
