package dev.soulshift.ability;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.soulshift.Soulshift;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * Helpers called by an ability. They fight for their owner, never against them, and vanish in smoke when their time is up
 * or they are beaten, without loot, experience or a soul. The bond is saved, so nothing stays behind after a restart.
 */
public final class Summons {
	/** Marks projectiles, fangs and the like that were made by an ability. */
	private static final String ABILITY_TAG = "soulshift.ability";
	/** Marks quick shots in a row that should all count, although a creature is normally protected for a moment after a hit. */
	private static final String BURST_TAG = "soulshift.burst";
	private static final double LEASH = 10.0;
	/** "Copy on death" also covers a zombie that turns into another kind. */
	private static final AttachmentType<Bond> BOND = AttachmentRegistry.create(Soulshift.id("bond"), b -> b.persistent(Bond.CODEC).copyOnDeath());
	private static final List<Mob> ACTIVE = new ArrayList<>();

	private record Bond(UUID owner, long until) {
		private static final Codec<Bond> CODEC = RecordCodecBuilder.create(
			i -> i.group(UUIDUtil.CODEC.fieldOf("owner").forGetter(Bond::owner), Codec.LONG.fieldOf("until").forGetter(Bond::until)).apply(i, Bond::new)
		);
	}

	private Summons() {
	}

	public static void init() {
		ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
			if (entity instanceof Mob mob && mob.hasAttached(BOND)) {
				ACTIVE.add(mob);
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> ACTIVE.clear());
		ServerTickEvents.END_SERVER_TICK.register(server -> ACTIVE.removeIf(Summons::tick));
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((victim, source, amount) -> {
			if (isFriendlyFire(victim, source)) {
				return false;
			}

			if (source.getDirectEntity() != null && source.getDirectEntity().entityTags().contains(BURST_TAG)) {
				Fx.expose(victim);
			}

			return true;
		});
		ServerLivingEntityEvents.ALLOW_DEATH.register((victim, source, amount) -> {
			if (victim.hasAttached(BOND)) {
				vanish(victim);
				return false;
			}

			return true;
		});
	}

	/** Lets the projectile or other helper entity spare its owner's friends. */
	static <T extends Entity> T mark(final T entity) {
		entity.addTag(ABILITY_TAG);
		return entity;
	}

	static <T extends Entity> T burst(final T entity) {
		entity.addTag(BURST_TAG);
		return entity;
	}

	static boolean ownedBy(final Entity entity, final Player player) {
		Bond bond = entity.getAttached(BOND);
		return bond != null && bond.owner.equals(player.getUUID());
	}

	static boolean isSummon(final Entity entity) {
		return entity.hasAttached(BOND);
	}

	/** Whether this summoned mob must leave the target alone. */
	public static boolean spares(final Entity mob, final LivingEntity target) {
		Bond bond = mob.getAttached(BOND);
		if (bond == null) {
			return false;
		}

		if (target.getUUID().equals(bond.owner)) {
			return true;
		}

		ServerPlayer owner = owner(mob, bond);
		return owner != null && !Targets.canHit(owner, target);
	}

	private static boolean isFriendlyFire(final LivingEntity victim, final DamageSource source) {
		Entity attacker = source.getEntity();
		if (attacker != null && spares(attacker, victim) || attacker instanceof Player player && ownedBy(victim, player)) {
			return true;
		}

		return source.getDirectEntity() instanceof TraceableEntity shot
			&& source.getDirectEntity().entityTags().contains(ABILITY_TAG)
			&& shot.getOwner() instanceof Player owner
			&& !Targets.canHit(owner, victim);
	}

	/** Calls up to {@code count} mobs to free places around the player. Returns how many came. */
	static <T extends Mob> int call(
		final ServerPlayer player, final EntityType<T> type, final int count, final int seconds, final @Nullable LivingEntity target, final Consumer<T> setup
	) {
		ServerLevel level = player.level();
		int called = 0;
		for (int attempt = 0; attempt < count * 8 && called < count; attempt++) {
			double angle = player.getRandom().nextDouble() * Math.PI * 2.0;
			double distance = 1.5 + player.getRandom().nextDouble() * 2.0;
			Vec3 wish = player.position().add(Math.cos(angle) * distance, 0.0, Math.sin(angle) * distance);
			T mob = type.create(level, EntitySpawnReason.MOB_SUMMONED);
			if (mob == null) {
				return called;
			}

			for (int up = 0; up <= 2; up++) {
				Vec3 spot = wish.add(0.0, up, 0.0);
				if (level.hasChunkAt(BlockPos.containing(spot)) && level.noCollision(mob, type.getDimensions().makeBoundingBox(spot))) {
					mob.snapTo(spot.x, spot.y, spot.z, player.getYRot(), 0.0F);
					setup.accept(mob);
					mob.skipDropExperience();
					mob.setAttached(BOND, new Bond(player.getUUID(), level.getGameTime() + seconds * 20L));
					if (target != null) {
						mob.setTarget(target);
					}

					if (level.addFreshEntity(mob)) {
						Fx.on(mob, ParticleTypes.SCULK_SOUL, 8, 0.02);
						called++;
					}

					break;
				}
			}
		}

		return called;
	}

	/** Returns true when the mob is gone. */
	private static boolean tick(final Mob mob) {
		Bond bond = mob.getAttached(BOND);
		if (mob.isRemoved() || bond == null) {
			return true;
		}

		if (mob.level().getGameTime() >= bond.until) {
			vanish(mob);
			return true;
		}

		if (mob.tickCount % 20 == 0) {
			guard(mob, bond);
		}

		return false;
	}

	/** Helps the owner in a fight, otherwise stays close to them. */
	private static void guard(final Mob mob, final Bond bond) {
		ServerPlayer owner = owner(mob, bond);
		LivingEntity target = mob.getTarget();
		if (target != null && (!target.isAlive() || spares(mob, target))) {
			mob.setTarget(null);
			target = null;
		}

		if (owner == null || owner.level() != mob.level() || target != null) {
			return;
		}

		if (Targets.canHit(owner, owner.getLastHurtMob())) {
			mob.setTarget(owner.getLastHurtMob());
		} else if (Targets.canHit(owner, owner.getLastHurtByMob())) {
			mob.setTarget(owner.getLastHurtByMob());
		} else if (mob.distanceToSqr(owner) > LEASH * LEASH) {
			mob.getNavigation().moveTo(owner, 1.2);
		}
	}

	private static @Nullable ServerPlayer owner(final Entity mob, final Bond bond) {
		return mob.level() instanceof ServerLevel level ? level.getServer().getPlayerList().getPlayer(bond.owner) : null;
	}

	private static void vanish(final LivingEntity mob) {
		Fx.on(mob, ParticleTypes.POOF, 12, 0.03);
		mob.discard();
	}
}
