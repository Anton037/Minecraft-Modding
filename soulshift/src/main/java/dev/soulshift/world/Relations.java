package dev.soulshift.world;

import dev.soulshift.Config;
import dev.soulshift.data.SoulData;
import dev.soulshift.form.Form;
import dev.soulshift.form.Trait;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** How mobs react to a player who looks like a mob. */
public final class Relations {
	private static final double SIGHT = 16.0;
	private static final double FEAR = 8.0;

	private Relations() {
	}

	/** Whether this mob is fooled by the player's form and leaves them alone. */
	public static boolean ignores(final LivingEntity mob, final LivingEntity target) {
		if (!Config.get().mobsRespectForms || !(target instanceof Player player) || !(mob instanceof Enemy)) {
			return false;
		}

		Form form = SoulData.form(player);
		if (form == null || mob.getLastHurtByMob() == player || mob instanceof EnderDragon || mob instanceof WitherBoss || mob instanceof Warden) {
			return false;
		}

		if (mob.getType() == form.type()) {
			return true;
		}

		// Villagers and golems are prey for monsters, so looking like one is no disguise.
		return form.has(Trait.MONSTER_KIN) || isAnimal(form);
	}

	private static boolean isAnimal(final Form form) {
		return form.type().getCategory() != MobCategory.MONSTER && form.type().getCategory() != MobCategory.MISC;
	}

	/** Lets nearby mobs forget a player who just changed into something they do not hunt. */
	static void calmDown(final ServerPlayer player) {
		for (Mob mob : player.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(32.0), m -> m.getTarget() == player)) {
			if (ignores(mob, player)) {
				mob.setTarget(null);
			}
		}
	}

	/** Called now and then for every shifted player. */
	static void react(final ServerLevel level, final ServerPlayer player, final Form form) {
		if (!Config.get().mobsRespectForms || player.isSpectator()) {
			return;
		}

		for (PathfinderMob mob : level.getEntitiesOfClass(PathfinderMob.class, player.getBoundingBox().inflate(SIGHT), LivingEntity::isAlive)) {
			if (hunts(mob, player, form)) {
				if (mob.getTarget() == null && !player.isCreative() && mob.hasLineOfSight(player)) {
					mob.setTarget(player);
				}
			} else if (fears(mob, form) && mob.distanceToSqr(player) < FEAR * FEAR) {
				if (mob.getTarget() == player) {
					mob.setTarget(null);
				}

				Vec3 away = DefaultRandomPos.getPosAway(mob, 12, 6, player.position());
				if (away != null) {
					mob.getNavigation().moveTo(away.x, away.y, away.z, mob instanceof AbstractVillager ? 0.8 : 1.3);
				}
			}
		}
	}

	private static boolean hunts(final PathfinderMob mob, final Player player, final Form form) {
		return switch (mob) {
			case IronGolem golem -> form.has(Trait.HUNTED_BY_GOLEMS) && !golem.isPlayerCreated();
			case SnowGolem golem -> form.has(Trait.HUNTED_BY_GOLEMS);
			case Wolf wolf -> form.has(Trait.HUNTED_BY_WOLVES) && !wolf.isTame();
			case Fox fox -> form.has(Trait.HUNTED_BY_FOXES);
			default -> false;
		};
	}

	private static boolean fears(final PathfinderMob mob, final Form form) {
		return switch (mob) {
			case Creeper creeper -> form.has(Trait.SCARES_CREEPERS);
			case Spider spider -> form.has(Trait.SCARES_SPIDERS);
			case AbstractSkeleton skeleton -> form.has(Trait.SCARES_SKELETONS);
			case AbstractVillager villager -> form.has(Trait.FEARED_BY_VILLAGERS);
			default -> false;
		};
	}
}
