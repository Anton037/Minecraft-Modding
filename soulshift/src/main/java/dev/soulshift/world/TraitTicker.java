package dev.soulshift.world;

import dev.soulshift.Config;
import dev.soulshift.Soulshift;
import dev.soulshift.data.SoulData;
import dev.soulshift.form.Form;
import dev.soulshift.form.Trait;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

/** Server side behaviour of traits that need a clock or react to a fight. */
final class TraitTicker {
	private static final String DODGE = "dodge";
	private static final int DODGE_PAUSE = 40;
	private static final int VISION_TICKS = 400;

	/** Walking speed that swimming forms get in water, relative to a human. Combined with water movement efficiency this is about twice as fast as a swimming human. */
	private static final double SWIM_SPEED = 1.4;
	private static final Identifier SWIM = Soulshift.id("swim");

	private TraitTicker() {
	}

	static void tick(final ServerPlayer player, final Form form) {
		ServerLevel level = player.level();
		if (player.isSpectator()) {
			return;
		}

		if (form.has(Trait.FLIGHT)) {
			fly(player, form);
		}

		if (form.has(Trait.SWIFT_SWIMMER)) {
			swim(player, form);
		}

		if (form.has(Trait.GLIDE) || form.has(Trait.NO_FALL_DAMAGE) || form.has(Trait.CLIMB) && player.horizontalCollision) {
			player.resetFallDistance();
		}

		if (form.has(Trait.NIGHT_VISION) && player.tickCount % 80 == 0) {
			player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, VISION_TICKS, 0, true, false, false));
		}

		if (form.has(Trait.BLIND) && player.tickCount % 40 == 0) {
			player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, true, false, false));
		}

		if (form.has(Trait.GRAZER) && player.tickCount % 40 == 0) {
			graze(level, player);
		}

		if (player.tickCount % 20 == 0) {
			Relations.react(level, player, form);
		}

		if (!player.getAbilities().invulnerable) {
			suffer(level, player, form);
		}
	}

	/** The game derives swimming speed from walking speed, so a fish that is slow on land needs a push in water. */
	private static void swim(final ServerPlayer player, final Form form) {
		AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
		if (speed != null && player.isInWater() != speed.hasModifier(SWIM)) {
			if (player.isInWater()) {
				speed.addTransientModifier(new AttributeModifier(SWIM, SWIM_SPEED / (1.0 + form.speed()) - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			} else {
				speed.removeModifier(SWIM);
			}
		}
	}

	private static void fly(final ServerPlayer player, final Form form) {
		Abilities abilities = player.getAbilities();
		if (!abilities.mayfly || abilities.getFlyingSpeed() != form.flySpeed()) {
			abilities.mayfly = true;
			abilities.setFlyingSpeed(form.flySpeed());
			player.onUpdateAbilities();
		}

		if (abilities.flying && !player.isCreative() && Config.get().flightCostsFood) {
			player.causeFoodExhaustion(0.012F);
			if (player.getFoodData().getFoodLevel() <= 2) {
				abilities.flying = false;
				player.onUpdateAbilities();
			}
		}
	}

	private static void graze(final ServerLevel level, final ServerPlayer player) {
		BlockPos below = player.getBlockPosBelowThatAffectsMyMovement();
		if (player.isShiftKeyDown() && player.getFoodData().needsFood() && level.getBlockState(below).is(Blocks.GRASS_BLOCK) && player.mayBuild() && player.mayInteract(level, below)) {
			level.levelEvent(2001, below, Block.getId(Blocks.GRASS_BLOCK.defaultBlockState()));
			if (level.getGameRules().get(GameRules.MOB_GRIEFING)) {
				level.setBlockAndUpdate(below, Blocks.DIRT.defaultBlockState());
			}

			player.getFoodData().eat(3, 0.4F);
		}
	}

	private static void suffer(final ServerLevel level, final ServerPlayer player, final Form form) {
		if (form.has(Trait.SUNBURN) && Config.get().sunburn && player.tickCount % 10 == 0 && inSunlight(level, player)) {
			ItemStack helmet = player.getItemBySlot(EquipmentSlot.HEAD);
			if (helmet.isEmpty()) {
				player.igniteForSeconds(4.0F);
			} else if (helmet.isDamageableItem() && player.getRandom().nextInt(6) == 0) {
				helmet.hurtAndBreak(1, player, EquipmentSlot.HEAD);
			}
		}

		if (form.has(Trait.DRIES_OUT)) {
			boolean holdsBreath = !form.has(Trait.WATER_BREATHING) && player.isEyeInFluid(FluidTags.WATER);
			if (player.isInWaterOrRain() && !holdsBreath) {
				player.setAirSupply(Math.min(player.getAirSupply() + 4, player.getMaxAirSupply()));
			} else if (!holdsBreath) {
				// The game refills 4 per tick on land, so take that back as well.
				int loss = player.getAirSupply() < player.getMaxAirSupply() ? 4 : 0;
				int interval = Math.max(1, form.landSeconds() * 20 / player.getMaxAirSupply());
				player.setAirSupply(player.getAirSupply() - loss - (player.tickCount % interval == 0 ? 1 : 0));
				if (player.getAirSupply() <= -20) {
					player.setAirSupply(0);
					player.hurtServer(level, player.damageSources().dryOut(), 1.0F);
				}
			}
		}

		if (form.has(Trait.MELTS) && player.tickCount % 20 == 0 && level.environmentAttributes().getValue(EnvironmentAttributes.SNOW_GOLEM_MELTS, player.position())) {
			player.hurtServer(level, player.damageSources().onFire(), 1.0F);
		}
	}

	private static boolean inSunlight(final ServerLevel level, final ServerPlayer player) {
		BlockPos head = BlockPos.containing(player.getX(), player.getEyeY(), player.getZ());
		return level.environmentAttributes().getValue(EnvironmentAttributes.MONSTERS_BURN, player.position())
			&& level.getBrightness(LightLayer.SKY, head) > 11
			&& level.canSeeSky(head)
			&& !player.isInWaterOrRain()
			&& !player.isInPowderSnow;
	}

	/** Whether the form shrugs this damage off completely. */
	static boolean shrugsOff(final Form form, final ServerPlayer player, final DamageSource source) {
		if (source.is(DamageTypeTags.IS_FALL)) {
			return form.has(Trait.NO_FALL_DAMAGE) || form.has(Trait.GLIDE) || form.has(Trait.BOUNCY);
		}

		if (source.is(DamageTypeTags.IS_FIRE)) {
			return form.has(Trait.FIRE_IMMUNE);
		}

		if (source.is(DamageTypeTags.IS_PROJECTILE) && form.has(Trait.PROJECTILE_WARD)) {
			// Arrows and tridents bounce off by themselves and stay with their owner.
			if (source.getDirectEntity() instanceof Projectile projectile && !(projectile instanceof AbstractArrow)) {
				Vec3 back = projectile.getDeltaMovement().scale(-0.6);
				projectile.setDeltaMovement(back);
				projectile.setOwner(player);
			}

			player.level().playSound(null, player.blockPosition(), SoundEvents.BREEZE_DEFLECT, SoundSource.PLAYERS, 1.0F, 1.0F);
			return true;
		}

		return source.is(DamageTypeTags.IS_PROJECTILE) && form.has(Trait.BLINK_DODGE) && dodge(player);
	}

	/** Teleports out of the way of a projectile, like an enderman. Needs a moment before it works again. */
	private static boolean dodge(final ServerPlayer player) {
		if (player.getAbilities().invulnerable || player.isPassenger() || SoulData.timers(player).remaining(DODGE, player.level().getGameTime()) > 0) {
			return false;
		}

		Vec3 before = player.position();
		for (int i = 0; i < 16; i++) {
			double x = before.x + (player.getRandom().nextDouble() - 0.5) * 16.0;
			double y = before.y + player.getRandom().nextInt(9) - 4;
			double z = before.z + (player.getRandom().nextDouble() - 0.5) * 16.0;
			if (player.randomTeleport(x, y, z, true, state -> state.is(Blocks.WATER) || state.is(Blocks.LAVA))) {
				player.resetFallDistance();
				player.level().playSound(null, before.x, before.y, before.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
				ShapeManager.startTimer(player, DODGE, DODGE_PAUSE);
				return true;
			}
		}

		return false;
	}

	/** The shifted player hit something with a melee attack. */
	static void strike(final ServerPlayer player, final Form form, final LivingEntity target) {
		if (form.has(Trait.VENOM_STRIKE)) {
			target.addEffect(new MobEffectInstance(MobEffects.POISON, 100), player);
		}

		if (form.has(Trait.WITHER_STRIKE)) {
			target.addEffect(new MobEffectInstance(MobEffects.WITHER, 120), player);
		}

		if (form.has(Trait.HUNGER_STRIKE)) {
			target.addEffect(new MobEffectInstance(MobEffects.HUNGER, 140), player);
			player.getFoodData().eat(1, 0.1F);
		}

		if (form.has(Trait.CHILL_STRIKE)) {
			target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 100, 1), player);
		}

		if (form.has(Trait.FIRE_STRIKE)) {
			target.igniteForSeconds(4.0F);
		}

		if (form.has(Trait.LAUNCH_STRIKE)) {
			target.addDeltaMovement(new Vec3(0.0, 0.45, 0.0));
			target.syncVelocity = true;
		}
	}

	/** Something hit the shifted player in melee. */
	static void retaliate(final ServerPlayer player, final Form form, final LivingEntity attacker) {
		if (form.has(Trait.THORNS) || form.has(Trait.VENOM_THORNS)) {
			attacker.hurtServer(player.level(), player.damageSources().thorns(player), 2.0F);
			if (form.has(Trait.VENOM_THORNS)) {
				attacker.addEffect(new MobEffectInstance(MobEffects.POISON, 100), player);
			}

			player.level().sendParticles(ParticleTypes.CRIT, attacker.getX(), attacker.getY(0.5), attacker.getZ(), 6, 0.2, 0.2, 0.2, 0.1);
		}
	}
}
