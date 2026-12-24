package dev.soulshift.ability;

import dev.soulshift.Config;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

/** Small building blocks shared by all abilities: sounds, particles, pushes, damage. */
final class Fx {
	private Fx() {
	}

	static void sound(final ServerPlayer player, final SoundEvent sound, final float volume, final float pitch) {
		player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch * (0.95F + player.getRandom().nextFloat() * 0.1F));
	}

	static void sound(final ServerPlayer player, final SoundEvent sound) {
		sound(player, sound, 1.0F, 1.0F);
	}

	static void sound(final ServerPlayer player, final Holder<SoundEvent> sound) {
		sound(player, sound.value());
	}

	/** Voices that come in several breeds are optional in the game's data. */
	static void sound(final ServerPlayer player, final Optional<Holder<SoundEvent>> sound, final float volume, final float pitch) {
		sound.ifPresent(present -> sound(player, present.value(), volume, pitch));
	}

	/** Particles in and around a creature. */
	static void on(final Entity entity, final ParticleOptions particle, final int count, final double speed) {
		double width = entity.getBbWidth() * 0.5;
		double height = entity.getBbHeight() * 0.3;
		((ServerLevel)entity.level()).sendParticles(particle, entity.getX(), entity.getY(0.5), entity.getZ(), count, width, height, width, speed);
	}

	static void line(final ServerLevel level, final ParticleOptions particle, final Vec3 from, final Vec3 to, final double step) {
		Vec3 way = to.subtract(from);
		int points = Math.min(64, (int)(way.length() / step));
		for (int i = 1; i <= points; i++) {
			Vec3 at = from.add(way.scale((double)i / points));
			level.sendParticles(particle, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
		}
	}

	/** A circle on the ground around the player. */
	static void ring(final ServerPlayer player, final ParticleOptions particle, final double radius) {
		int points = (int)(radius * 10.0);
		for (int i = 0; i < points; i++) {
			double angle = Math.PI * 2.0 * i / points;
			player.level().sendParticles(particle, player.getX() + Math.cos(angle) * radius, player.getY() + 0.2, player.getZ() + Math.sin(angle) * radius, 1, 0.1, 0.05, 0.1, 0.02);
		}
	}

	/** Sets the player's own movement. The client is told right away. Nobody leaps while sitting on something. */
	static void launch(final ServerPlayer player, final Vec3 movement) {
		player.stopRiding();
		player.setDeltaMovement(movement);
		player.syncVelocity = true;
		player.resetFallDistance();
	}

	/** Pushes something away from the player. */
	static void knock(final ServerPlayer player, final LivingEntity target, final double away, final double up) {
		Vec3 direction = target.position().subtract(player.position()).multiply(1.0, 0.0, 1.0);
		direction = direction.lengthSqr() < 1.0E-4 ? player.getLookAngle().multiply(1.0, 0.0, 1.0) : direction;
		push(target, direction.normalize().scale(away).add(0.0, up, 0.0));
	}

	static void push(final LivingEntity target, final Vec3 movement) {
		double held = 1.0 - target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
		if (held > 0.0) {
			target.addDeltaMovement(movement.scale(held));
			target.syncVelocity = true;
		}
	}

	/** A bite, blow or kick. Counts as a melee attack, so strike traits apply. */
	static boolean hit(final ServerPlayer player, final LivingEntity target, final float damage) {
		return target.hurtServer(player.level(), player.damageSources().playerAttack(player), damage);
	}

	/** Damage from a distance that ignores armour. */
	static boolean magic(final ServerPlayer player, final LivingEntity target, final float damage) {
		return target.hurtServer(player.level(), player.damageSources().indirectMagic(player, player), damage);
	}

	/** Lets the next hit count in full, although the target was hit a moment ago. */
	static void expose(final LivingEntity target) {
		target.damageCooldownTime = 0;
	}

	static void effect(final ServerPlayer player, final LivingEntity target, final Holder<MobEffect> effect, final int ticks, final int amplifier) {
		target.addEffect(new MobEffectInstance(effect, ticks, amplifier), player);
	}

	/** Puts an item into the inventory, or on the ground when it is full. */
	static void give(final ServerPlayer player, final ItemStack stack) {
		if (!player.getInventory().add(stack) && !stack.isEmpty()) {
			player.spawnAtLocation(player.level(), stack);
		}
	}

	/** Whether abilities may change blocks here. */
	static boolean mayBreakBlocks(final ServerLevel level) {
		return Config.get().abilitiesBreakBlocks && level.getGameRules().get(GameRules.MOB_GRIEFING);
	}
}
