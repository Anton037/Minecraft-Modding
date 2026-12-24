package dev.soulshift.ability;

import dev.soulshift.form.Ability;
import dev.soulshift.net.BodyAnims;
import dev.soulshift.world.Tasks;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Leaps, charges, dashes and teleports. */
public final class Movement {
	public static final Ability BLINK = new Ability("blink", Items.ENDER_PEARL, 60, Movement::blink);
	public static final Ability SWAP = new Ability("swap", Items.ENDER_EYE, 200, Movement::swap);
	public static final Ability SKIP = new Ability("skip", Items.CHORUS_FRUIT, 60, Movement::skip);
	public static final Ability PHASE_DASH = new Ability("phase_dash", Items.IRON_SWORD, 80, Movement::phaseDash);
	public static final Ability POUNCE = new Ability("pounce", Items.RABBIT_HIDE, 80, Movement::pounce);
	public static final Ability HIGH_LEAP = new Ability("high_leap", Items.RABBIT_FOOT, 60, Movement::highLeap);
	public static final Ability FROG_LEAP = new Ability("frog_leap", Items.LILY_PAD, 60, Movement::frogLeap);
	public static final Ability GOAT_RAM = new Ability("goat_ram", Items.GOAT_HORN, 120, Movement::goatRam);
	public static final Ability GORE = new Ability("gore", Items.PORKCHOP, 120, Movement::gore);
	public static final Ability GALLOP = new Ability("gallop", Items.GOLDEN_HORSE_ARMOR, 240, Movement::gallop);
	public static final Ability CAMEL_DASH = new Ability("camel_dash", Items.CACTUS, 60, Movement::camelDash);
	public static final Ability NAUTILUS_DASH = new Ability("nautilus_dash", Items.NAUTILUS_SHELL, 50, Movement::nautilusDash);
	public static final Ability DART = new Ability("dart", Items.KELP, 40, Movement::dart);
	public static final Ability DOLPHIN_LEAP = new Ability("dolphin_leap", Items.HEART_OF_THE_SEA, 60, Movement::dolphinLeap);
	public static final Ability RIPTIDE = new Ability("riptide", Items.PRISMARINE_CRYSTALS, 120, Movement::riptide);
	public static final Ability PHANTOM_DIVE = new Ability("phantom_dive", Items.PHANTOM_MEMBRANE, 100, Movement::phantomDive);
	public static final Ability DRAGON_RUSH = new Ability("dragon_rush", Items.DRAGON_HEAD, 240, Movement::dragonRush);
	public static final Ability WIND_LEAP = new Ability("wind_leap", Items.BREEZE_ROD, 80, Movement::windLeap);
	public static final Ability FLUTTER = new Ability("flutter", Items.FEATHER, 80, Movement::flutter);
	public static final Ability SLIME_SLAM = new Ability("slime_slam", Items.SLIME_BLOCK, 120, (p, m) -> bodySlam(p, m, false));
	public static final Ability MAGMA_SLAM = new Ability("magma_slam", Items.MAGMA_BLOCK, 120, (p, m) -> bodySlam(p, m, true));
	public static final Ability LAVA_STRIDE = new Ability("lava_stride", Items.WARPED_FUNGUS, 400, Movement::lavaStride);

	private static final double BLINK_RANGE = 24.0;
	private static final double PHASE_RANGE = 8.0;

	private Movement() {
	}

	// Teleports

	private static boolean blink(final ServerPlayer player, final int mastery) {
		BlockHitResult hit = Targets.sight(player, BLINK_RANGE + 8.0 * mastery);
		if (Targets.missed(hit)) {
			return false;
		}

		Vec3 normal = hit.getDirection().getUnitVec3();
		double out = player.getBbWidth() * 0.5 + 0.05;
		Vec3 wish = hit.getLocation().add(normal.x * out, normal.y < 0.0 ? -player.getBbHeight() - 0.05 : 0.0, normal.z * out);
		return teleport(player, Targets.freeSpot(player, wish));
	}

	private static boolean teleport(final ServerPlayer player, final @Nullable Vec3 spot) {
		if (spot == null) {
			return false;
		}

		player.stopRiding();
		Fx.on(player, ParticleTypes.PORTAL, 40, 0.4);
		Fx.sound(player, SoundEvents.ENDERMAN_TELEPORT);
		player.teleportTo(spot.x, spot.y, spot.z);
		player.resetFallDistance();
		Fx.on(player, ParticleTypes.REVERSE_PORTAL, 40, 0.1);
		Fx.sound(player, SoundEvents.ENDERMAN_TELEPORT);
		return true;
	}

	private static boolean swap(final ServerPlayer player, final int mastery) {
		LivingEntity target = Targets.looked(player, 16.0 + 4.0 * mastery);
		if (target == null || target.isPassenger() || target.isVehicle() || target.getMaxHealth() >= 100.0F) {
			return false;
		}

		Vec3 mine = player.position();
		Vec3 theirs = target.position();
		if (!Targets.fits(player, player, theirs) || !Targets.fits(player, target, mine)) {
			return false;
		}

		target.teleportTo(mine.x, mine.y, mine.z);
		target.resetFallDistance();
		Fx.on(target, ParticleTypes.REVERSE_PORTAL, 30, 0.1);
		return teleport(player, theirs);
	}

	private static boolean skip(final ServerPlayer player, final int mastery) {
		player.stopRiding();
		for (int i = 0; i < 16; i++) {
			double x = player.getX() + (player.getRandom().nextDouble() - 0.5) * 16.0;
			double y = Math.max(player.level().getMinY(), player.getY() + (player.getRandom().nextDouble() - 0.5) * 6.0);
			double z = player.getZ() + (player.getRandom().nextDouble() - 0.5) * 16.0;
			Vec3 before = player.position();
			if (player.randomTeleport(x, y, z, true, state -> false)) {
				player.resetFallDistance();
				player.level().playSound(null, before.x, before.y, before.z, SoundEvents.ENDERMAN_TELEPORT, player.getSoundSource(), 0.7F, 1.4F);
				Fx.sound(player, SoundEvents.ENDERMITE_AMBIENT, 1.0F, 1.0F);
				for (LivingEntity target : Targets.around(player, 8.0)) {
					Blasts.loseTrack(target, player);
				}

				return true;
			}
		}

		return false;
	}

	/** Through walls: goes to the farthest free spot along the line of sight. */
	private static boolean phaseDash(final ServerPlayer player, final int mastery) {
		Vec3 look = player.getLookAngle();
		for (double far = PHASE_RANGE + mastery; far >= 1.5; far -= 0.5) {
			Vec3 spot = player.position().add(look.scale(far));
			if (Targets.fits(player, player, spot)) {
				player.stopRiding();
				Vec3 from = player.getBoundingBox().getCenter();
				player.teleportTo(spot.x, spot.y, spot.z);
				player.resetFallDistance();
				Vec3 to = player.getBoundingBox().getCenter();
				Fx.line(player.level(), ParticleTypes.ENCHANTED_HIT, from, to, 0.4);
				Fx.sound(player, SoundEvents.VEX_CHARGE);
				BodyAnims.send(player, BodyAnims.SWING);
				for (LivingEntity target : Targets.around(player, far + 1.0)) {
					if (target.getBoundingBox().inflate(0.5).clip(from, to).isPresent()) {
						Fx.hit(player, target, 5.0F + mastery - 1);
					}
				}

				return true;
			}
		}

		return false;
	}

	// Leaps and charges

	/** Watches for creatures the player runs into and hits each of them once. */
	private static void ramming(final ServerPlayer player, final int ticks, final double reach, final Consumer<LivingEntity> hit) {
		Set<LivingEntity> done = new HashSet<>();
		Tasks.each(player, ticks, tick -> {
			for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(reach), e -> Targets.canHit(player, e))) {
				if (done.add(target)) {
					hit.accept(target);
				}
			}
		});
	}

	private static Vec3 flatLook(final ServerPlayer player) {
		return Vec3.directionFromRotation(0.0F, player.getYRot());
	}

	/** A jump forward along the line of sight, never into the ground. */
	private static void leap(final ServerPlayer player, final double forward, final double up) {
		Vec3 look = player.getLookAngle();
		Fx.launch(player, new Vec3(look.x * forward, Math.max(look.y * forward * 0.6, 0.0) + up, look.z * forward));
	}

	private static boolean pounce(final ServerPlayer player, final int mastery) {
		leap(player, 1.2, 0.4);
		Fx.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.7F, 1.3F);
		Fx.on(player, ParticleTypes.CLOUD, 6, 0.05);
		boolean[] caught = new boolean[1];
		ramming(player, 16, 0.5, target -> {
			if (!caught[0]) {
				caught[0] = true;
				Fx.hit(player, target, 5.0F + mastery - 1);
				Fx.effect(player, target, MobEffects.SLOWNESS, 40, 2);
				BodyAnims.send(player, BodyAnims.SWING);
			}
		});
		return true;
	}

	private static boolean highLeap(final ServerPlayer player, final int mastery) {
		leap(player, 0.9, 0.85 + 0.05 * mastery);
		BodyAnims.send(player, 1);
		Fx.effect(player, player, MobEffects.SLOW_FALLING, 40, 0);
		Fx.on(player, ParticleTypes.CLOUD, 8, 0.05);
		Fx.sound(player, SoundEvents.RABBIT_JUMP, 1.0F, 0.8F);
		return true;
	}

	private static boolean frogLeap(final ServerPlayer player, final int mastery) {
		leap(player, 1.3 + 0.1 * mastery, 0.6);
		Fx.effect(player, player, MobEffects.JUMP_BOOST, 60, 1);
		Fx.sound(player, SoundEvents.FROG_LONG_JUMP);
		return true;
	}

	private static boolean goatRam(final ServerPlayer player, final int mastery) {
		return charge(player, 7.0F + mastery - 1, 2.2, 0.4, SoundEvents.GOAT_PREPARE_RAM, SoundEvents.GOAT_RAM_IMPACT);
	}

	private static boolean gore(final ServerPlayer player, final int mastery) {
		BodyAnims.send(player, 4);
		return charge(player, 6.0F + mastery - 1, 0.6, 0.9, SoundEvents.HOGLIN_ANGRY, SoundEvents.HOGLIN_ATTACK);
	}

	/** Head down and forward, until something is in the way. */
	private static boolean charge(
		final ServerPlayer player,
		final float damage,
		final double away,
		final double up,
		final SoundEvent start,
		final SoundEvent impact
	) {
		BodyAnims.send(player, BodyAnims.CHARGE);
		Fx.sound(player, start);
		boolean[] stopped = new boolean[1];
		Vec3 direction = flatLook(player);
		Tasks.each(player, 16, tick -> {
			if (!stopped[0] && tick % 2 == 1) {
				Fx.launch(player, new Vec3(direction.x * 0.75, Math.min(player.getDeltaMovement().y, 0.0), direction.z * 0.75));
				Fx.on(player, ParticleTypes.POOF, 1, 0.01);
			}
		});
		ramming(player, 18, 0.5, target -> {
			if (!stopped[0]) {
				stopped[0] = true;
				Fx.hit(player, target, damage);
				Fx.push(target, direction.scale(away).add(0.0, up, 0.0));
				Fx.sound(player, impact);
				Fx.launch(player, Vec3.ZERO);
			}
		});
		return true;
	}

	private static boolean gallop(final ServerPlayer player, final int mastery) {
		Fx.effect(player, player, MobEffects.SPEED, 60 + 20 * mastery, 3);
		Fx.effect(player, player, MobEffects.JUMP_BOOST, 60 + 20 * mastery, 1);
		Fx.sound(player, SoundEvents.HORSE_GALLOP, 1.0F, 1.0F);
		Tasks.each(player, 60 + 20 * mastery, tick -> {
			if (tick % 8 == 0 && player.onGround() && player.isSprinting()) {
				Fx.sound(player, SoundEvents.HORSE_GALLOP, 0.6F, 1.0F);
				player.level().sendParticles(ParticleTypes.POOF, player.getX(), player.getY(), player.getZ(), 3, 0.3, 0.0, 0.3, 0.01);
			}
		});
		return true;
	}

	private static boolean camelDash(final ServerPlayer player, final int mastery) {
		if (!player.onGround()) {
			return false;
		}

		Fx.launch(player, flatLook(player).scale(2.0 + 0.2 * mastery).add(0.0, 0.45, 0.0));
		Fx.sound(player, SoundEvents.CAMEL_DASH);
		ramming(player, 12, 0.4, target -> Fx.knock(player, target, 1.0, 0.3));
		return true;
	}

	private static boolean nautilusDash(final ServerPlayer player, final int mastery) {
		boolean water = player.isInWater();
		Fx.launch(player, water ? player.getLookAngle().scale(1.8 + 0.2 * mastery) : flatLook(player).scale(0.7).add(0.0, 0.3, 0.0));
		Fx.sound(player, water ? SoundEvents.NAUTILUS_DASH : SoundEvents.NAUTILUS_DASH_ON_LAND);
		trail(player, water ? ParticleTypes.BUBBLE : ParticleTypes.SPLASH, 12);
		ramming(player, 14, 0.4, target -> {
			Fx.hit(player, target, 5.0F + mastery - 1);
			Fx.knock(player, target, 0.8, 0.2);
		});
		return true;
	}

	/** A burst of speed in water, a sad hop on land. */
	private static boolean dart(final ServerPlayer player, final int mastery) {
		if (player.isInWater()) {
			Fx.launch(player, player.getLookAngle().scale(1.4 + 0.2 * mastery));
			Fx.sound(player, SoundEvents.DOLPHIN_SWIM, 1.0F, 1.5F);
			trail(player, ParticleTypes.BUBBLE, 10);
			for (LivingEntity target : Targets.around(player, 12.0)) {
				Blasts.loseTrack(target, player);
			}

			return true;
		}

		if (!player.onGround()) {
			return false;
		}

		double angle = player.getRandom().nextDouble() * Math.PI * 2.0;
		Vec3 flop = flatLook(player).scale(0.5).add(Math.cos(angle) * 0.15, 0.5, Math.sin(angle) * 0.15);
		Fx.launch(player, flop);
		Fx.sound(player, SoundEvents.TROPICAL_FISH_FLOP);
		return true;
	}

	private static boolean dolphinLeap(final ServerPlayer player, final int mastery) {
		if (!player.isInWater()) {
			return false;
		}

		Fx.launch(player, player.getLookAngle().scale(1.9 + 0.2 * mastery).add(0.0, 0.25, 0.0));
		Fx.sound(player, SoundEvents.DOLPHIN_JUMP);
		trail(player, ParticleTypes.SPLASH, 12);
		return true;
	}

	private static boolean riptide(final ServerPlayer player, final int mastery) {
		if (!player.isInWaterOrRain()) {
			return false;
		}

		Fx.launch(player, player.getLookAngle().scale(2.2 + 0.2 * mastery));
		Fx.sound(player, SoundEvents.TRIDENT_RIPTIDE_1);
		trail(player, ParticleTypes.SPLASH, 16);
		ramming(player, 18, 0.5, target -> Fx.hit(player, target, 7.0F + mastery - 1));
		return true;
	}

	private static boolean phantomDive(final ServerPlayer player, final int mastery) {
		Fx.launch(player, player.getLookAngle().scale(1.8));
		Fx.sound(player, SoundEvents.PHANTOM_SWOOP);
		trail(player, ParticleTypes.CLOUD, 14);
		ramming(player, 20, 0.7, target -> {
			Fx.hit(player, target, 7.0F + mastery - 1);
			Fx.sound(player, SoundEvents.PHANTOM_BITE);
			BodyAnims.send(player, BodyAnims.SWING);
		});
		return true;
	}

	private static boolean dragonRush(final ServerPlayer player, final int mastery) {
		Fx.sound(player, SoundEvents.ENDER_DRAGON_GROWL, 2.0F, 1.0F);
		Vec3 direction = player.getLookAngle();
		Tasks.each(player, 20, tick -> {
			if (tick % 2 == 1) {
				Fx.launch(player, direction.scale(1.5));
			}

			if (tick % 6 == 0) {
				Fx.sound(player, SoundEvents.ENDER_DRAGON_FLAP, 2.0F, 1.0F);
			}
		});
		ramming(player, 24, 1.0, target -> {
			Fx.hit(player, target, 10.0F + mastery - 1);
			Fx.knock(player, target, 1.5, 0.7);
		});
		return true;
	}

	private static boolean windLeap(final ServerPlayer player, final int mastery) {
		for (LivingEntity target : Targets.around(player, 3.0)) {
			Fx.knock(player, target, 0.9, 0.5);
		}

		leap(player, 1.4, 0.9 + 0.1 * mastery);
		player.level().sendParticles(ParticleTypes.GUST_EMITTER_SMALL, player.getX(), player.getY() + 0.3, player.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
		Fx.sound(player, SoundEvents.BREEZE_JUMP);
		return true;
	}

	private static boolean flutter(final ServerPlayer player, final int mastery) {
		Fx.launch(player, player.getDeltaMovement().multiply(1.0, 0.0, 1.0).add(flatLook(player).scale(0.4)).add(0.0, 0.75 + 0.05 * mastery, 0.0));
		Fx.on(player, ParticleTypes.CLOUD, 10, 0.03);
		Fx.sound(player, SoundEvents.PARROT_FLY, 1.0F, 0.8F);
		return true;
	}

	/** Jumps up and crashes down on whatever is below. */
	private static boolean bodySlam(final ServerPlayer player, final int mastery, final boolean burning) {
		if (!player.onGround()) {
			return false;
		}

		leap(player, 0.7, 1.0);
		Fx.sound(player, burning ? SoundEvents.MAGMA_CUBE_JUMP : SoundEvents.SLIME_JUMP, 1.0F, 0.7F);
		double[] last = {player.getY()};
		boolean[] state = new boolean[2]; // falling, landed
		Tasks.each(player, 80, tick -> {
			double y = player.getY();
			boolean stopped = state[0] && y >= last[0] - 0.01;
			state[0] |= y < last[0] - 0.05;
			last[0] = y;
			if (!state[1] && tick > 5 && (stopped || player.onGround())) {
				state[1] = true;
				Blasts.shockWave(player, 3.5, 6.0F + mastery - 1, 0.5);
				Fx.sound(player, burning ? SoundEvents.MAGMA_CUBE_SQUISH : SoundEvents.SLIME_SQUISH, 1.2F, 0.6F);
				if (burning) {
					Fx.on(player, ParticleTypes.LAVA, 20, 0.2);
					Targets.around(player, 3.5).forEach(target -> target.igniteForSeconds(5.0F));
				}
			}
		});
		return true;
	}

	private static boolean lavaStride(final ServerPlayer player, final int mastery) {
		for (LivingEntity friend : Targets.friends(player, 6.0)) {
			Fx.effect(player, friend, MobEffects.FIRE_RESISTANCE, 200 + 100 * mastery, 0);
		}

		boolean onLava = player.isInLava() || player.level().getFluidState(player.getOnPos()).is(FluidTags.LAVA);
		Fx.effect(player, player, MobEffects.SPEED, 160, onLava ? 3 : 1);
		Fx.on(player, ParticleTypes.FLAME, 20, 0.05);
		Fx.sound(player, SoundEvents.STRIDER_HAPPY);
		return true;
	}

	private static void trail(final ServerPlayer player, final ParticleOptions particle, final int ticks) {
		Tasks.each(player, ticks, tick -> Fx.on(player, particle, 4, 0.05));
	}
}
