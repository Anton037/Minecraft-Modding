package dev.soulshift.ability;

import dev.soulshift.data.SoulData;
import dev.soulshift.form.Ability;
import dev.soulshift.form.Form;
import dev.soulshift.net.BodyAnims;
import dev.soulshift.world.Tasks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.PowerParticleOption;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.animal.wolf.WolfSoundVariants;
import net.minecraft.world.entity.monster.Silverfish;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Magic, rays, curses and called helpers. */
public final class Spells {
	public static final Ability EVOKER_FANGS = new Ability("evoker_fangs", Items.POINTED_DRIPSTONE, 100, Spells::evokerFangs);
	public static final Ability SUMMON_VEXES = new Ability("summon_vexes", Items.TOTEM_OF_UNDYING, 900, Spells::summonVexes);
	public static final Ability MIRROR_IMAGE = new Ability("mirror_image", Items.GLASS_PANE, 500, Spells::mirrorImage);
	public static final Ability BLINDING_CURSE = new Ability("blinding_curse", Items.SPYGLASS, 200, Spells::blindingCurse);
	public static final Ability HORDE = new Ability("horde", Items.ZOMBIE_HEAD, 900, Spells::horde);
	public static final Ability SWARM = new Ability("swarm", Items.INFESTED_STONE, 600, Spells::swarm);
	public static final Ability CALL_GOLEM = new Ability("call_golem", Items.BELL, 2400, Spells::callGolem);
	public static final Ability WOLF_HOWL = new Ability("wolf_howl", Items.BONE, 500, Spells::wolfHowl);
	public static final Ability GUARDIAN_BEAM = new Ability("guardian_beam", Items.PRISMARINE_SHARD, 120, (p, m) -> beam(p, m, 8.0F));
	public static final Ability ELDER_BEAM = new Ability("elder_beam", Items.SPONGE, 120, (p, m) -> beam(p, m, 11.0F));
	public static final Ability ELDER_CURSE = new Ability("elder_curse", Items.PRISMARINE_BRICKS, 900, Spells::elderCurse);
	public static final Ability SONIC_BOOM = new Ability("sonic_boom", Items.SCULK_SHRIEKER, 400, Spells::sonicBoom);
	public static final Ability ECHO_PULSE = new Ability("echo_pulse", Items.ECHO_SHARD, 300, Spells::echoPulse);
	public static final Ability DRAGON_BREATH = new Ability("dragon_breath", Items.DRAGON_BREATH, 300, Spells::dragonBreath);
	public static final Ability WITHER_NOVA = new Ability("wither_nova", Items.WITHER_ROSE, 500, Spells::witherNova);

	private static final int SONIC_BOOM_DELAY = 34;

	private Spells() {
	}

	private static boolean evokerFangs(final ServerPlayer player, final int mastery) {
		double angle = Math.toRadians(player.getYRot() + 90.0F);
		int placed = 0;
		if (player.getXRot() > 50.0F) {
			// Looking at the own feet: two circles around the caster.
			for (int i = 0; i < 5; i++) {
				placed += fang(player, angle + i * Math.PI * 0.4, 1.5, 0);
			}

			for (int i = 0; i < 8; i++) {
				placed += fang(player, angle + i * Math.PI * 0.25 + 1.25, 2.5, 3);
			}
		} else {
			for (int i = 0; i < 12 + 2 * mastery; i++) {
				placed += fang(player, angle, 1.25 * (i + 1), i);
			}
		}

		if (placed == 0) {
			return false;
		}

		BodyAnims.send(player, BodyAnims.CAST);
		Fx.sound(player, SoundEvents.EVOKER_PREPARE_ATTACK);
		return true;
	}

	/** Returns 1 when there was ground for the fangs. */
	private static int fang(final ServerPlayer player, final double angle, final double distance, final int delay) {
		ServerLevel level = player.level();
		double x = player.getX() + Math.cos(angle) * distance;
		double z = player.getZ() + Math.sin(angle) * distance;
		BlockPos pos = BlockPos.containing(x, player.getY() + 1.0, z);
		if (!level.hasChunkAt(pos)) {
			return 0;
		}

		for (int down = 0; down < 5; down++, pos = pos.below()) {
			if (level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP) && !level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP)) {
				double top = Math.max(0.0, level.getBlockState(pos).getCollisionShape(level, pos).max(Direction.Axis.Y));
				level.addFreshEntity(Summons.mark(new EvokerFangs(level, x, pos.getY() + (Double.isFinite(top) ? top : 0.0), z, (float)angle, delay, player)));
				return 1;
			}
		}

		return 0;
	}

	private static boolean summonVexes(final ServerPlayer player, final int mastery) {
		int called = Summons.call(player, EntityTypes.VEX, 2 + mastery, 25, Targets.looked(player, 24.0), vex -> {
			vex.setBoundOrigin(player.blockPosition());
			arm(vex, new ItemStack(Items.IRON_SWORD));
		});
		if (called == 0) {
			return false;
		}

		BodyAnims.send(player, BodyAnims.CAST);
		Fx.sound(player, SoundEvents.EVOKER_PREPARE_SUMMON);
		return true;
	}

	private static void arm(final Mob mob, final ItemStack weapon) {
		mob.setItemSlot(EquipmentSlot.MAINHAND, weapon);
		mob.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
	}

	/** Vanishes and leaves copies behind that burst when touched. */
	private static boolean mirrorImage(final ServerPlayer player, final int mastery) {
		Summons.call(player, EntityTypes.ILLUSIONER, 2 + mastery, 8, null, copy -> {
			copy.setNoAi(true);
			copy.setHealth(1.0F);
			copy.setYHeadRot(player.getYHeadRot());
			arm(copy, new ItemStack(Items.BOW));
		});
		Fx.effect(player, player, MobEffects.INVISIBILITY, 160, 0);
		for (LivingEntity hunter : Targets.around(player, 24.0)) {
			Blasts.loseTrack(hunter, player);
		}

		Fx.on(player, ParticleTypes.CLOUD, 30, 0.05);
		Fx.sound(player, SoundEvents.ILLUSIONER_MIRROR_MOVE);
		return true;
	}

	private static boolean blindingCurse(final ServerPlayer player, final int mastery) {
		LivingEntity target = Targets.looked(player, 20.0);
		if (target == null) {
			return false;
		}

		Fx.effect(player, target, MobEffects.BLINDNESS, 120 + 40 * mastery, 0);
		Fx.effect(player, target, MobEffects.SLOWNESS, 120, 1);
		Blasts.loseTrack(target, player);
		Fx.line(player.level(), ParticleTypes.WITCH, player.getEyePosition(), target.getEyePosition(), 0.5);
		Fx.on(target, ParticleTypes.SMOKE, 20, 0.02);
		BodyAnims.send(player, BodyAnims.CAST);
		Fx.sound(player, SoundEvents.ILLUSIONER_CAST_SPELL);
		return true;
	}

	/** Calls the player's own kind. */
	private static boolean horde(final ServerPlayer player, final int mastery) {
		Form form = SoulData.form(player);
		LivingEntity target = Targets.looked(player, 24.0);
		if (form == null || Summons.call(player, hordeOf(form.type()), 2 + mastery, 30, target, mob -> {
			if (mob.getType() == EntityTypes.ZOMBIFIED_PIGLIN) {
				arm(mob, new ItemStack(Items.GOLDEN_SWORD));
			}
		}) == 0) {
			return false;
		}

		Fx.sound(player, form.type() == EntityTypes.ZOMBIFIED_PIGLIN ? SoundEvents.ZOMBIFIED_PIGLIN_ANGRY : SoundEvents.ZOMBIE_AMBIENT, 1.8F, 0.6F);
		return true;
	}

	private static EntityType<? extends Mob> hordeOf(final EntityType<?> kind) {
		if (kind == EntityTypes.HUSK) {
			return EntityTypes.HUSK;
		} else if (kind == EntityTypes.ZOMBIE_VILLAGER) {
			return EntityTypes.ZOMBIE_VILLAGER;
		} else if (kind == EntityTypes.ZOMBIFIED_PIGLIN) {
			return EntityTypes.ZOMBIFIED_PIGLIN;
		} else {
			return EntityTypes.ZOMBIE;
		}
	}

	private static boolean swarm(final ServerPlayer player, final int mastery) {
		if (Summons.call(player, EntityTypes.SILVERFISH, 3 + mastery, 20, Targets.looked(player, 16.0), Spells::keepOutOfWalls) == 0) {
			return false;
		}

		Fx.sound(player, SoundEvents.SILVERFISH_AMBIENT, 1.5F, 0.8F);
		return true;
	}

	/** Wild silverfish crawl into stone and wake others in there. Called ones would be left behind that way. */
	private static void keepOutOfWalls(final Silverfish mob) {
		mob.getGoalSelector().removeAllGoals(goal -> goal.getClass().getEnclosingClass() == Silverfish.class);
	}

	private static boolean callGolem(final ServerPlayer player, final int mastery) {
		if (Summons.call(player, EntityTypes.IRON_GOLEM, 1, 20 + 5 * mastery, Targets.looked(player, 24.0), golem -> golem.setPlayerCreated(true)) == 0) {
			return false;
		}

		Fx.sound(player, SoundEvents.BELL_BLOCK, 2.0F, 1.0F);
		return true;
	}

	private static boolean wolfHowl(final ServerPlayer player, final int mastery) {
		LivingEntity target = Targets.looked(player, 24.0);
		for (LivingEntity friend : Targets.friends(player, 24.0)) {
			Fx.effect(player, friend, MobEffects.STRENGTH, 160 + 40 * mastery, 0);
			Fx.effect(player, friend, MobEffects.SPEED, 160 + 40 * mastery, 0);
			if (target != null && friend instanceof Wolf wolf && !wolf.isOrderedToSit()) {
				wolf.setTarget(target);
			}
		}

		if (target != null) {
			Fx.effect(player, target, MobEffects.GLOWING, 200, 0);
		}

		Fx.ring(player, ParticleTypes.NOTE, 1.5);
		Fx.sound(player, SoundEvents.WOLF_SOUNDS.get(WolfSoundVariants.SoundSet.CLASSIC).adultSounds().whineSound(), 2.0F, 0.5F);
		return true;
	}

	/** Keeps looking at one creature; the damage comes at the end, unless it gets out of sight. */
	private static boolean beam(final ServerPlayer player, final int mastery, final float damage) {
		LivingEntity target = Targets.looked(player, 18.0);
		if (target == null) {
			return false;
		}

		int charge = 45 - 5 * mastery;
		boolean[] broken = new boolean[1];
		Fx.sound(player, SoundEvents.GUARDIAN_ATTACK);
		Tasks.each(player, charge, tick -> {
			if (broken[0]) {
				return;
			}

			if (!Targets.canHit(player, target) || target.level() != player.level() || target.distanceTo(player) > 22.0F || !player.hasLineOfSight(target)) {
				broken[0] = true;
				return;
			}

			if (tick % 2 == 0) {
				Fx.line(player.level(), tick * 2 < charge ? ParticleTypes.GLOW : ParticleTypes.ELECTRIC_SPARK, player.getEyePosition(), target.getBoundingBox().getCenter(), 0.5);
			}

			if (tick == charge) {
				Fx.magic(player, target, damage + 1.5F * (mastery - 1));
				Fx.on(target, ParticleTypes.ELECTRIC_SPARK, 20, 0.2);
			}
		});
		return true;
	}

	private static boolean elderCurse(final ServerPlayer player, final int mastery) {
		List<LivingEntity> targets = Targets.around(player, 20.0);
		if (targets.isEmpty()) {
			return false;
		}

		for (LivingEntity target : targets) {
			Fx.effect(player, target, MobEffects.MINING_FATIGUE, 1200, 2);
			Fx.effect(player, target, MobEffects.WEAKNESS, 300, mastery == 3 ? 1 : 0);
			Fx.effect(player, target, MobEffects.SLOWNESS, 200, 0);
			if (target instanceof ServerPlayer victim) {
				victim.connection.send(new ClientboundGameEventPacket(ClientboundGameEventPacket.GUARDIAN_ELDER_EFFECT, 1.0F));
			}
		}

		Fx.sound(player, SoundEvents.ELDER_GUARDIAN_CURSE);
		return true;
	}

	private static boolean sonicBoom(final ServerPlayer player, final int mastery) {
		BodyAnims.send(player, BodyAnims.SONIC_BOOM);
		Fx.sound(player, SoundEvents.WARDEN_SONIC_CHARGE, 3.0F, 1.0F);
		Tasks.later(player, SONIC_BOOM_DELAY, p -> {
			Vec3 from = p.getEyePosition();
			Vec3 look = p.getLookAngle();
			double range = 15.0 + 2.0 * mastery;
			Vec3 to = from.add(look.scale(range));
			for (int i = 1; i < range; i++) {
				Vec3 at = from.add(look.scale(i));
				p.level().sendParticles(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
			}

			for (LivingEntity target : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range), e -> Targets.canHit(p, e))) {
				if (target.getBoundingBox().inflate(0.6).clip(from, to).isPresent()
					&& target.hurtServer(p.level(), p.damageSources().sonicBoom(p), 10.0F + 2.0F * (mastery - 1))) {
					Fx.push(target, new Vec3(look.x * 2.0, look.y * 0.5 + 0.2, look.z * 2.0));
				}
			}

			Fx.sound(p, SoundEvents.WARDEN_SONIC_BOOM, 3.0F, 1.0F);
		});
		return true;
	}

	/** Marks everything alive nearby, also behind walls. */
	private static boolean echoPulse(final ServerPlayer player, final int mastery) {
		double radius = 24.0 + 4.0 * mastery;
		List<LivingEntity> found = player.level()
			.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius), e -> Targets.canHit(player, e) && e.distanceTo(player) <= radius);
		for (LivingEntity target : found) {
			Fx.effect(player, target, MobEffects.GLOWING, 160 + 40 * mastery, 0);
		}

		Fx.ring(player, ParticleTypes.SCULK_CHARGE_POP, 1.5);
		Fx.ring(player, ParticleTypes.SCULK_CHARGE_POP, 3.0);
		Fx.sound(player, SoundEvents.WARDEN_TENDRIL_CLICKS, 2.0F, 1.0F);
		return true;
	}

	private static boolean dragonBreath(final ServerPlayer player, final int mastery) {
		Fx.sound(player, SoundEvents.ENDER_DRAGON_GROWL, 2.0F, 1.2F);
		int duration = 40 + 10 * mastery;
		Tasks.each(player, duration, tick -> {
			Vec3 mouth = player.getEyePosition().add(player.getLookAngle().scale(player.getBbWidth() * 0.4));
			Vec3 look = player.getLookAngle();
			for (int i = 0; i < 6; i++) {
				double far = 1.0 + player.getRandom().nextDouble() * 9.0;
				Vec3 at = mouth.add(look.scale(far));
				double wide = far * 0.14;
				player.level()
					.sendParticles(PowerParticleOption.create(ParticleTypes.DRAGON_BREATH, 1.0F), at.x, at.y, at.z, 2, wide, wide, wide, 0.02);
			}

			if (tick % 10 == 0) {
				Fx.sound(player, SoundEvents.ENDER_DRAGON_SHOOT, 0.6F, 0.8F);
				for (LivingEntity target : Targets.inFront(player, 10.0, 0.85)) {
					Fx.magic(player, target, 4.0F + mastery - 1);
				}
			}
		});
		return true;
	}

	private static boolean witherNova(final ServerPlayer player, final int mastery) {
		Fx.sound(player, SoundEvents.WITHER_AMBIENT, 2.0F, 0.6F);
		Fx.effect(player, player, MobEffects.RESISTANCE, 40, 2);
		Tasks.later(player, 30, p -> {
			for (LivingEntity target : Targets.around(p, 6.0)) {
				Fx.magic(p, target, 9.0F + mastery - 1);
				Fx.effect(p, target, MobEffects.WITHER, 200, 1);
				Fx.knock(p, target, 1.0, 0.4);
				p.heal(2.0F);
			}

			Fx.ring(p, ParticleTypes.SOUL_FIRE_FLAME, 3.0);
			Fx.ring(p, ParticleTypes.LARGE_SMOKE, 6.0);
			p.level().sendParticles(ParticleTypes.EXPLOSION, p.getX(), p.getY(0.5), p.getZ(), 4, 1.5, 0.8, 1.5, 0.0);
			Fx.sound(p, SoundEvents.WITHER_SHOOT, 1.5F, 0.5F);
		});
		return true;
	}
}
