package dev.soulshift.ability;

import dev.soulshift.form.Ability;
import dev.soulshift.net.BodyAnims;
import dev.soulshift.world.Tasks;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.LlamaSpit;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ShulkerBullet;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.projectile.hurtingprojectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.hurtingprojectile.Fireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.WindCharge;
import net.minecraft.world.entity.projectile.throwableitemprojectile.IceBall;
import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Everything that is shot, thrown or spat. All of it is marked, so it spares the player and their friends. */
public final class Projectiles {
	public static final Ability BONE_SHOT = new Ability("bone_shot", Items.BOW, 25, (p, m) -> arrow(p, m, null));
	public static final Ability ARROW_VOLLEY = new Ability("arrow_volley", Items.ARROW, 200, Projectiles::arrowVolley);
	public static final Ability FROST_SHOT = new Ability("frost_shot", Items.BLUE_ICE, 30, (p, m) -> arrow(p, m, new MobEffectInstance(MobEffects.SLOWNESS, 200, 1)));
	public static final Ability BOG_SHOT = new Ability("bog_shot", Items.RED_MUSHROOM, 35, (p, m) -> arrow(p, m, new MobEffectInstance(MobEffects.POISON, 100)));
	public static final Ability PARCHED_SHOT = new Ability("parched_shot", Items.DEAD_BUSH, 30, (p, m) -> arrow(p, m, new MobEffectInstance(MobEffects.WEAKNESS, 300)));
	public static final Ability CROSSBOW_BURST = new Ability("crossbow_burst", Items.CROSSBOW, 70, Projectiles::crossbowBurst);
	public static final Ability TRIDENT_THROW = new Ability("trident_throw", Items.TRIDENT, 80, Projectiles::tridentThrow);
	public static final Ability BLAZE_VOLLEY = new Ability("blaze_volley", Items.BLAZE_POWDER, 100, Projectiles::blazeVolley);
	public static final Ability GHAST_FIREBALL = new Ability("ghast_fireball", Items.FIRE_CHARGE, 60, Projectiles::ghastFireball);
	public static final Ability WITHER_SKULLS = new Ability("wither_skulls", Items.WITHER_SKELETON_SKULL, 100, Projectiles::witherSkulls);
	public static final Ability ICE_BALLS = new Ability("ice_balls", Items.ICE_BALL, 60, Projectiles::iceBalls);
	public static final Ability SNOWBALL_BARRAGE = new Ability("snowball_barrage", Items.SNOWBALL, 60, Projectiles::snowballBarrage);
	public static final Ability LLAMA_SPIT = new Ability("llama_spit", Items.HAY_BLOCK, 30, Projectiles::llamaSpit);
	public static final Ability WIND_BURST = new Ability("wind_burst", Items.WIND_CHARGE, 40, Projectiles::windBurst);
	public static final Ability SHULKER_BULLET = new Ability("shulker_bullet", Items.SHULKER_SHELL, 80, Projectiles::shulkerBullet);
	public static final Ability WITCH_BREW = new Ability("witch_brew", Items.SPLASH_POTION, 80, Projectiles::witchBrew);

	private Projectiles() {
	}

	/** Shoots from the eyes along the line of sight, turned sideways by {@code yaw} degrees. */
	private static <T extends Projectile> void shoot(final ServerPlayer player, final T shot, final double yaw, final double speed, final float spread) {
		Vec3 aim = player.getLookAngle().yRot((float)Math.toRadians(-yaw));
		place(player, shot, aim);
		shot.shoot(aim.x, aim.y, aim.z, (float)speed, spread);
		player.level().addFreshEntity(Summons.mark(shot));
	}

	/** Fireballs and skulls keep accelerating by themselves and get their direction when they are created. */
	private static void shootStraight(final ServerPlayer player, final AbstractHurtingProjectile shot) {
		place(player, shot, player.getLookAngle());
		player.level().addFreshEntity(Summons.mark(shot));
	}

	private static void place(final ServerPlayer player, final Projectile shot, final Vec3 aim) {
		Vec3 from = player.getEyePosition().add(aim.scale(0.3 + player.getBbWidth() * 0.5)).subtract(0.0, shot.getBbHeight() * 0.5 + 0.1, 0.0);
		shot.setOwner(player);
		shot.setPos(from.x, from.y, from.z);
	}

	/** Does something a few times in a row. */
	private static void repeat(final ServerPlayer player, final int times, final int pause, final Consumer<ServerPlayer> shot) {
		shot.accept(player);
		Tasks.each(player, (times - 1) * pause, tick -> {
			if (tick % pause == 0) {
				shot.accept(player);
			}
		});
	}

	private static Arrow newArrow(final ServerPlayer player, final double damage) {
		Arrow arrow = new Arrow(player.level(), player, new ItemStack(Items.ARROW), null);
		arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
		arrow.setBaseDamage(damage);
		return arrow;
	}

	private static boolean arrow(final ServerPlayer player, final int mastery, final @Nullable MobEffectInstance effect) {
		Arrow arrow = newArrow(player, 2.0 + (mastery - 1) * 0.35);
		if (effect != null) {
			arrow.addEffect(new MobEffectInstance(effect));
		}

		shoot(player, arrow, 0.0, 2.6, 1.0F);
		BodyAnims.send(player, BodyAnims.SWING);
		Fx.sound(player, SoundEvents.SKELETON_SHOOT);
		return true;
	}

	private static boolean arrowVolley(final ServerPlayer player, final int mastery) {
		for (int i = -2 - (mastery - 1); i <= 2 + (mastery - 1); i++) {
			shoot(player, newArrow(player, 2.0), i * 6.0, 2.4, 1.0F);
		}

		BodyAnims.send(player, BodyAnims.SWING);
		Fx.sound(player, SoundEvents.SKELETON_SHOOT, 1.2F, 0.7F);
		return true;
	}

	private static boolean crossbowBurst(final ServerPlayer player, final int mastery) {
		repeat(player, 3, 4, p -> {
			Arrow bolt = Summons.burst(newArrow(p, 1.3 + (mastery - 1) * 0.2));
			bolt.setCritArrow(true);
			shoot(p, bolt, 0.0, 3.1, 1.5F);
			Fx.sound(p, SoundEvents.CROSSBOW_SHOOT);
		});
		BodyAnims.send(player, BodyAnims.SWING);
		return true;
	}

	private static boolean tridentThrow(final ServerPlayer player, final int mastery) {
		ThrownTrident trident = new ThrownTrident(player.level(), player, new ItemStack(Items.TRIDENT));
		trident.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
		shoot(player, trident, 0.0, 2.3 + mastery * 0.2, 0.5F);
		BodyAnims.send(player, BodyAnims.SWING);
		Fx.sound(player, SoundEvents.DROWNED_SHOOT);
		return true;
	}

	private static boolean blazeVolley(final ServerPlayer player, final int mastery) {
		repeat(player, 2 + mastery, 5, p -> {
			shootStraight(p, Summons.burst(new BlazeFireball(p.level(), p, scatter(p, 0.04))));
			Fx.on(p, ParticleTypes.LARGE_SMOKE, 4, 0.02);
			Fx.sound(p, SoundEvents.BLAZE_SHOOT);
		});
		return true;
	}

	private static boolean ghastFireball(final ServerPlayer player, final int mastery) {
		BodyAnims.send(player, BodyAnims.SHOOT);
		Fx.sound(player, SoundEvents.GHAST_WARN, 2.0F, 1.0F);
		Tasks.later(player, 10, p -> {
			shootStraight(p, new GhastFireball(p, 1.0F + (mastery - 1) * 0.5F));
			Fx.sound(p, SoundEvents.GHAST_SHOOT, 2.0F, 1.0F);
		});
		return true;
	}

	private static boolean witherSkulls(final ServerPlayer player, final int mastery) {
		repeat(player, 3, 5, p -> {
			shootStraight(p, new Skull(p, scatter(p, 0.03), mastery));
			Fx.sound(p, SoundEvents.WITHER_SHOOT, 0.8F, 1.0F);
		});
		return true;
	}

	private static Vec3 scatter(final ServerPlayer player, final double amount) {
		return player.getLookAngle().offsetRandom(player.getRandom(), (float)amount).normalize();
	}

	private static boolean iceBalls(final ServerPlayer player, final int mastery) {
		repeat(player, 2 + (mastery + 1) / 2, 4, p -> {
			shoot(p, Summons.burst(new FrostBall(p.level(), p)), 0.0, 1.8, 2.0F);
			Fx.sound(p, SoundEvents.FROSTBITE_THROW);
		});
		BodyAnims.send(player, BodyAnims.SWING);
		return true;
	}

	private static boolean snowballBarrage(final ServerPlayer player, final int mastery) {
		repeat(player, 5 + mastery, 2, p -> {
			shoot(p, Summons.burst(new HardSnowball(p.level(), p)), 0.0, 1.6, 4.0F);
			Fx.sound(p, SoundEvents.SNOW_GOLEM_SHOOT, 0.7F, 1.0F);
		});
		return true;
	}

	private static boolean llamaSpit(final ServerPlayer player, final int mastery) {
		shoot(player, new Spit(player.level(), 4.0F + mastery - 1), 0.0, 1.6, 2.0F);
		Fx.sound(player, SoundEvents.LLAMA_SPIT);
		return true;
	}

	private static boolean windBurst(final ServerPlayer player, final int mastery) {
		Vec3 eye = player.getEyePosition();
		shoot(player, new WindCharge(player, player.level(), eye.x, eye.y, eye.z), 0.0, 1.5 + 0.2 * mastery, 0.5F);
		Fx.sound(player, SoundEvents.BREEZE_SHOOT);
		return true;
	}

	private static boolean shulkerBullet(final ServerPlayer player, final int mastery) {
		LivingEntity target = Targets.lookedOrNear(player, 20.0);
		if (target == null) {
			return false;
		}

		repeat(player, mastery == 3 ? 2 : 1, 8, p -> {
			if (target.isAlive() && target.level() == p.level()) {
				p.level().addFreshEntity(Summons.mark(new ShulkerBullet(p.level(), p, target, Direction.Axis.Y)));
				Fx.sound(p, SoundEvents.SHULKER_SHOOT, 2.0F, 1.0F);
			}
		});
		return true;
	}

	private static boolean witchBrew(final ServerPlayer player, final int mastery) {
		LivingEntity target = Targets.looked(player, 12.0);
		Holder<Potion> potion;
		if (target != null && !target.isInvertedHealAndHarm() && target.getHealth() >= 8.0F && !target.hasEffect(MobEffects.POISON)) {
			potion = Potions.POISON;
		} else if (target != null && target.isInvertedHealAndHarm()) {
			potion = Potions.HEALING;
		} else if (target != null && !target.hasEffect(MobEffects.SLOWNESS)) {
			potion = Potions.SLOWNESS;
		} else {
			potion = Potions.HARMING;
		}

		shoot(player, new Brew(player.level(), player, PotionContents.createItemStack(Items.SPLASH_POTION, potion), mastery), 0.0, 0.9, 1.0F);
		BodyAnims.send(player, BodyAnims.SWING);
		Fx.sound(player, SoundEvents.WITCH_THROW);
		return true;
	}

	/** Sets blocks on fire only when abilities may change blocks. */
	private static final class BlazeFireball extends SmallFireball {
		private BlazeFireball(final Level level, final LivingEntity owner, final Vec3 aim) {
			super(level, owner, aim);
		}

		@Override
		protected void onHitBlock(final BlockHitResult hit) {
			if (this.level() instanceof ServerLevel level && Fx.mayBreakBlocks(level)) {
				super.onHitBlock(hit);
			}
		}
	}

	private static final class GhastFireball extends Fireball {
		private final float power;

		private GhastFireball(final ServerPlayer owner, final float power) {
			super(EntityTypes.FIREBALL, owner, owner.getLookAngle(), owner.level());
			this.power = power;
		}

		@Override
		protected void onHitEntity(final EntityHitResult hit) {
			super.onHitEntity(hit);
			if (this.level() instanceof ServerLevel level) {
				hit.getEntity().hurtServer(level, this.damageSources().fireball(this, this.getOwner()), 6.0F);
			}
		}

		@Override
		protected void onHit(final HitResult hit) {
			super.onHit(hit);
			if (!this.level().isClientSide()) {
				if (this.getOwner() instanceof Player owner) {
					Blasts.explode(this, owner, this.position(), this.power, true);
				}

				this.discard();
			}
		}
	}

	private static final class Skull extends AbstractHurtingProjectile {
		private final int mastery;

		private Skull(final ServerPlayer owner, final Vec3 aim, final int mastery) {
			super(EntityTypes.WITHER_SKULL, owner, aim, owner.level());
			this.mastery = mastery;
		}

		@Override
		protected void onHitEntity(final EntityHitResult hit) {
			super.onHitEntity(hit);
			if (this.level() instanceof ServerLevel level && this.getOwner() instanceof LivingEntity owner) {
				boolean hurt = hit.getEntity().hurtServer(level, this.damageSources().mobProjectile(this, owner), 6.0F + this.mastery);
				if (hurt && hit.getEntity() instanceof LivingEntity target) {
					target.addEffect(new MobEffectInstance(MobEffects.WITHER, 160, 1), owner);
					if (!target.isAlive()) {
						owner.heal(3.0F);
					}
				}
			}
		}

		@Override
		protected void onHit(final HitResult hit) {
			super.onHit(hit);
			if (!this.level().isClientSide()) {
				if (this.getOwner() instanceof Player owner) {
					Blasts.explode(this, owner, this.position(), 1.0F, false);
				}

				this.discard();
			}
		}

		@Override
		protected boolean shouldBurn() {
			return false;
		}
	}

	private static final class FrostBall extends IceBall {
		private FrostBall(final Level level, final LivingEntity owner) {
			super(level, owner, new ItemStack(Items.ICE_BALL));
		}

		@Override
		protected void onHitEntity(final EntityHitResult hit) {
			super.onHitEntity(hit);
			if (this.getOwner() instanceof Player owner && Targets.canHit(owner, hit.getEntity()) && hit.getEntity() instanceof LivingEntity target) {
				target.addEffect(new MobEffectInstance(MobEffects.FREEZING, 80), owner);
				target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), owner);
			}
		}
	}

	/** A snowball that actually hurts. */
	private static final class HardSnowball extends Snowball {
		private HardSnowball(final Level level, final LivingEntity owner) {
			super(level, owner, new ItemStack(Items.SNOWBALL));
		}

		@Override
		protected int getDamage(final EntityHitResult hit) {
			return Math.max(2, super.getDamage(hit));
		}

		@Override
		protected void onHitEntity(final EntityHitResult hit) {
			super.onHitEntity(hit);
			if (this.getOwner() instanceof Player owner && Targets.canHit(owner, hit.getEntity()) && hit.getEntity() instanceof LivingEntity target) {
				target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 40), owner);
			}
		}
	}

	private static final class Spit extends LlamaSpit {
		private final float damage;

		private Spit(final Level level, final float damage) {
			super(EntityTypes.LLAMA_SPIT, level);
			this.damage = damage;
		}

		@Override
		protected void onHitEntity(final EntityHitResult hit) {
			if (this.level() instanceof ServerLevel level && this.getOwner() instanceof LivingEntity owner) {
				hit.getEntity().hurtServer(level, this.damageSources().spit(this, owner), this.damage);
			}
		}
	}

	/** Splashes only those it was meant for. */
	private static final class Brew extends ThrownSplashPotion {
		private final int mastery;

		private Brew(final Level level, final LivingEntity owner, final ItemStack potion, final int mastery) {
			super(level, owner, potion);
			this.mastery = mastery;
		}

		@Override
		public void onHitAsPotion(final ServerLevel level, final ItemStack potion, final HitResult hit) {
			if (!(this.getOwner() instanceof Player owner)) {
				return;
			}

			List<LivingEntity> targets = level.getEntitiesOfClass(
				LivingEntity.class, this.getBoundingBox().inflate(4.0, 2.0, 4.0), e -> e.isAffectedByPotions() && Targets.canHit(owner, e)
			);
			for (LivingEntity target : targets) {
				double strength = 1.0 - Math.min(1.0, Math.sqrt(target.getBoundingBox().distanceToSqr(this.position())) / 4.0);
				for (MobEffectInstance effect : potion.getOrDefault(DataComponents.POTION_CONTENTS, PotionContents.EMPTY).getAllEffects()) {
					Holder<MobEffect> kind = effect.getEffect();
					if (kind.value().isInstantaneous()) {
						kind.value().applyInstantaneousEffect(level, this, owner, target, this.mastery == 3 ? 1 : 0, strength);
					} else {
						target.addEffect(new MobEffectInstance(kind, (int)(strength * (120 + 40 * this.mastery)) + 20, effect.getAmplifier()), owner);
					}
				}
			}
		}
	}
}
