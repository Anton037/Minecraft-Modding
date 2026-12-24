package dev.soulshift.ability;

import dev.soulshift.data.SoulData;
import dev.soulshift.data.ShapeState;
import dev.soulshift.form.Ability;
import dev.soulshift.net.BodyAnims;
import dev.soulshift.world.Tasks;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Explosions, shock waves and clouds around the player. */
public final class Blasts {
	private static final int FUSE = 30;

	public static final Ability CREEPER_BLAST = new Ability("creeper_blast", Items.TNT, 600, Blasts::creeperBlast);
	public static final Ability SULFUR_BURST = new Ability("sulfur_burst", Items.SULFUR, 240, Blasts::sulfurBurst);
	public static final Ability GROUND_SLAM = new Ability("ground_slam", Items.IRON_BLOCK, 200, Blasts::groundSlam);
	public static final Ability GIANT_STOMP = new Ability("giant_stomp", Items.LEATHER_BOOTS, 240, Blasts::giantStomp);
	public static final Ability RAVAGER_ROAR = new Ability("ravager_roar", Items.SADDLE, 240, Blasts::ravagerRoar);
	public static final Ability PUFF_UP = new Ability("puff_up", Items.PUFFERFISH, 200, Blasts::puffUp);
	public static final Ability INK_CLOUD = new Ability("ink_cloud", Items.INK_SAC, 160, Blasts::inkCloud);
	public static final Ability GLOW_FLASH = new Ability("glow_flash", Items.GLOW_INK_SAC, 200, Blasts::glowFlash);
	public static final Ability PANDA_SNEEZE = new Ability("panda_sneeze", Items.BAMBOO, 160, Blasts::pandaSneeze);

	private Blasts() {
	}

	/** An explosion made by an ability: spares friends, and blocks when the rules say so. */
	static void explode(final Entity source, final Player owner, final Vec3 at, final float power, final boolean fire) {
		ServerLevel level = (ServerLevel)source.level();
		boolean breaks = Fx.mayBreakBlocks(level);
		level.explode(
			source,
			level.damageSources().explosion(source, owner),
			new ExplosionDamageCalculator() {
				@Override
				public boolean shouldDamageEntity(final Explosion explosion, final Entity entity) {
					return entity instanceof LivingEntity ? Targets.canHit(owner, entity) : breaks;
				}

				@Override
				public float getKnockbackMultiplier(final Entity entity) {
					return entity == owner || !(entity instanceof LivingEntity) || Targets.canHit(owner, entity) ? 1.0F : 0.0F;
				}
			},
			at.x, at.y, at.z, power, fire && breaks,
			breaks ? Level.ExplosionInteraction.MOB : Level.ExplosionInteraction.NONE
		);
	}

	private static boolean creeperBlast(final ServerPlayer player, final int mastery) {
		BodyAnims.send(player, BodyAnims.SWELL);
		Fx.sound(player, SoundEvents.CREEPER_PRIMED, 1.0F, 0.5F);
		Tasks.later(player, FUSE, p -> {
			ShapeState shape = SoulData.shape(p);
			boolean charged = shape != null && shape.look().getBooleanOr("powered", false);
			explode(p, p, p.position().add(0.0, p.getBbHeight() * 0.5, 0.0), (3.0F + (mastery - 1) * 0.5F) * (charged ? 1.6F : 1.0F), false);
			// The blast tears the creeper apart, but not quite.
			p.setHealth(Math.min(p.getHealth(), Math.max(2.0F, p.getMaxHealth() * 0.2F)));
		});
		return true;
	}

	private static boolean sulfurBurst(final ServerPlayer player, final int mastery) {
		for (LivingEntity target : Targets.around(player, 4.0)) {
			Fx.magic(player, target, 4.0F + mastery - 1);
			Fx.effect(player, target, MobEffects.POISON, 80, 0);
			Fx.effect(player, target, MobEffects.NAUSEA, 120, 0);
			Fx.knock(player, target, 0.6, 0.3);
		}

		Fx.launch(player, player.getDeltaMovement().multiply(1.0, 0.0, 1.0).add(0.0, 1.0, 0.0));
		dust(player, Blocks.SULFUR.defaultBlockState(), 60, 1.5);
		player.level().sendParticles(ParticleTypes.EXPLOSION, player.getX(), player.getY(0.5), player.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
		Fx.sound(player, SoundEvents.SULFUR_CUBE_EJECT, 1.0F, 0.8F);
		Fx.sound(player, SoundEvents.FIRE_EXTINGUISH, 0.6F, 0.7F);
		return true;
	}

	private static boolean groundSlam(final ServerPlayer player, final int mastery) {
		if (!player.onGround()) {
			return false;
		}

		BodyAnims.send(player, 4);
		shockWave(player, 4.0, 8.0F + mastery - 1, 0.7);
		Fx.sound(player, SoundEvents.IRON_GOLEM_ATTACK, 1.0F, 0.7F);
		return true;
	}

	private static boolean giantStomp(final ServerPlayer player, final int mastery) {
		if (!player.onGround()) {
			return false;
		}

		shockWave(player, 7.0, 10.0F + mastery - 1, 0.9);
		return true;
	}

	/** Hits everything on the ground nearby and throws it into the air. */
	static void shockWave(final ServerPlayer player, final double radius, final float damage, final double up) {
		for (LivingEntity target : Targets.around(player, radius)) {
			if (Math.abs(target.getY() - player.getY()) < 3.0) {
				Fx.hit(player, target, damage);
				Fx.knock(player, target, 0.4, up);
			}
		}

		BlockState ground = player.level().getBlockState(player.getBlockPosBelowThatAffectsMyMovement());
		if (!ground.isAir()) {
			Fx.ring(player, new BlockParticleOption(ParticleTypes.DUST_PILLAR, ground), radius * 0.4);
			Fx.ring(player, new BlockParticleOption(ParticleTypes.DUST_PILLAR, ground), radius * 0.9);
		}

		Fx.sound(player, SoundEvents.MACE_SMASH_GROUND_HEAVY, 0.9F, 0.8F);
	}

	private static boolean ravagerRoar(final ServerPlayer player, final int mastery) {
		BodyAnims.send(player, BodyAnims.ROAR);
		Fx.sound(player, SoundEvents.RAVAGER_ROAR, 1.5F, 1.0F);
		Tasks.later(player, 10, p -> {
			for (LivingEntity target : Targets.around(p, 5.0)) {
				Fx.hit(p, target, 6.0F + mastery - 1);
				Fx.knock(p, target, 1.4, 0.35);
				Fx.effect(p, target, MobEffects.WEAKNESS, 100, 0);
			}

			Fx.ring(p, ParticleTypes.POOF, 2.0);
			Fx.ring(p, ParticleTypes.POOF, 4.0);
		});
		return true;
	}

	private static boolean puffUp(final ServerPlayer player, final int mastery) {
		Fx.sound(player, SoundEvents.PUFFER_FISH_BLOW_UP);
		for (LivingEntity target : Targets.around(player, 2.5)) {
			Fx.magic(player, target, 3.0F + mastery - 1);
			Fx.effect(player, target, MobEffects.POISON, 120, 1);
			Fx.knock(player, target, 0.8, 0.2);
		}

		Fx.effect(player, player, MobEffects.RESISTANCE, 100, 1);
		Fx.on(player, ParticleTypes.CRIT, 40, 0.5);
		Tasks.later(player, 100, p -> Fx.sound(p, SoundEvents.PUFFER_FISH_BLOW_OUT));
		return true;
	}

	private static boolean inkCloud(final ServerPlayer player, final int mastery) {
		for (LivingEntity target : Targets.around(player, 5.0)) {
			Fx.effect(player, target, MobEffects.BLINDNESS, 80 + 20 * mastery, 0);
			Fx.effect(player, target, MobEffects.SLOWNESS, 80, 0);
			loseTrack(target, player);
		}

		BodyAnims.send(player, 19);
		Fx.on(player, ParticleTypes.SQUID_INK, 60, 0.15);
		Fx.sound(player, SoundEvents.SQUID_SQUIRT);
		if (player.isInWater()) {
			Fx.launch(player, player.getLookAngle().scale(1.4));
		}

		return true;
	}

	private static boolean glowFlash(final ServerPlayer player, final int mastery) {
		for (LivingEntity target : Targets.around(player, 8.0)) {
			Fx.effect(player, target, MobEffects.GLOWING, 300, 0);
			Fx.effect(player, target, MobEffects.WEAKNESS, 80 + 40 * mastery, 0);
		}

		Fx.on(player, ParticleTypes.GLOW_SQUID_INK, 60, 0.2);
		Fx.sound(player, SoundEvents.GLOW_SQUID_SQUIRT);
		Fx.effect(player, player, MobEffects.NIGHT_VISION, 600, 0);
		if (player.isInWater()) {
			Fx.launch(player, player.getLookAngle().scale(1.2));
		}

		return true;
	}

	private static boolean pandaSneeze(final ServerPlayer player, final int mastery) {
		Fx.sound(player, SoundEvents.PANDA_PRE_SNEEZE);
		Tasks.later(player, 15, p -> {
			Vec3 mouth = p.getEyePosition().add(p.getLookAngle().scale(p.getBbWidth() * 0.6));
			p.level().sendParticles(ParticleTypes.SNEEZE, mouth.x, mouth.y, mouth.z, 20, 0.2, 0.1, 0.2, 0.1);
			Fx.sound(p, SoundEvents.PANDA_SNEEZE, 1.5F, 0.8F);
			for (LivingEntity target : Targets.inFront(p, 5.0, 0.5)) {
				Fx.hit(p, target, 4.0F + mastery - 1);
				Fx.knock(p, target, 1.6, 0.4);
			}

			if (p.getRandom().nextInt(5) == 0) {
				p.spawnAtLocation(p.level(), Items.SLIME_BALL);
			}
		});
		return true;
	}

	static void loseTrack(final LivingEntity hunter, final ServerPlayer player) {
		if (hunter instanceof Mob mob && mob.getTarget() == player) {
			mob.setTarget(null);
			mob.setLastHurtByMob(null);
		}
	}

	static void dust(final ServerPlayer player, final BlockState block, final int count, final double spread) {
		player.level().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, block), player.getX(), player.getY(0.4), player.getZ(), count, spread, 0.6, spread, 0.1);
	}
}
