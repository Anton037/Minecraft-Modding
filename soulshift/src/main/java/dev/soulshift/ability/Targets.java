package dev.soulshift.ability;

import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Finds who and where an ability may hit. */
final class Targets {
	/** How far beside a creature you may aim and still mean it. */
	private static final double AIM_MARGIN = 0.4;

	private Targets() {
	}

	/** Abilities never touch the player, their team, pets, mounts and summons, or players who cannot be fought. */
	static boolean canHit(final Player player, final @Nullable Entity entity) {
		if (!(entity instanceof LivingEntity target) || target == player || !target.canBeSeenAsEnemy() || target instanceof ArmorStand) {
			return false;
		}

		return !isFriend(player, target) && !player.isPartOfSameEntityGraph(target) && (!(target instanceof Player other) || player.canHarmPlayer(other));
	}

	/** The player, their team, pets and summons. */
	static boolean isFriend(final Player player, final LivingEntity other) {
		return player.isAlliedTo(other) || other instanceof OwnableEntity pet && pet.getRootOwner() == player || Summons.ownedBy(other, player);
	}

	/** The creature the player looks at, not through walls. */
	static @Nullable LivingEntity looked(final ServerPlayer player, final double range) {
		Vec3 eye = player.getEyePosition();
		Vec3 end = sight(player, range).getLocation();
		LivingEntity best = null;
		double nearest = Double.MAX_VALUE;
		for (LivingEntity entity : player.level().getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1.0), e -> canHit(player, e))) {
			AABB box = entity.getBoundingBox().inflate(AIM_MARGIN);
			double distance = box.contains(eye) ? 0.0 : box.clip(eye, end).map(eye::distanceToSqr).orElse(Double.MAX_VALUE);
			if (distance < nearest) {
				nearest = distance;
				best = entity;
			}
		}

		return best;
	}

	/** The creature the player looks at, or else the nearest one in front of them. */
	static @Nullable LivingEntity lookedOrNear(final ServerPlayer player, final double range) {
		LivingEntity looked = looked(player, range);
		return looked != null ? looked : inFront(player, range, 0.8).stream().min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
	}

	/** What the line of sight hits first, looking only at blocks. */
	static BlockHitResult sight(final ServerPlayer player, final double range) {
		Vec3 eye = player.getEyePosition();
		return player.level().clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
	}

	static List<LivingEntity> around(final ServerPlayer player, final double radius) {
		return player.level()
			.getEntitiesOfClass(
				LivingEntity.class,
				player.getBoundingBox().inflate(radius),
				e -> canHit(player, e) && gap(player, e) <= radius && player.hasLineOfSight(e)
			);
	}

	/** Everything around that lies in the direction of view. {@code cone}: 1 = straight ahead only, 0 = the whole half in front. */
	static List<LivingEntity> inFront(final ServerPlayer player, final double range, final double cone) {
		Vec3 look = player.getLookAngle();
		return around(player, range).stream()
			.filter(e -> player.getBoundingBox().intersects(e.getBoundingBox()) || e.getBoundingBox().getCenter().subtract(player.getEyePosition()).normalize().dot(look) >= cone)
			.toList();
	}

	/** The player and their friends nearby. */
	static List<LivingEntity> friends(final ServerPlayer player, final double radius) {
		return player.level()
			.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(radius), e -> e.isAlive() && (e == player || isFriend(player, e)));
	}

	private static double gap(final Entity a, final Entity b) {
		return Math.sqrt(a.getBoundingBox().distanceToSqr(b.getBoundingBox()));
	}

	/** A place at or close to the given one where the player fits, or null. */
	static @Nullable Vec3 freeSpot(final ServerPlayer player, final Vec3 wish) {
		for (double up : new double[] {0.0, 0.5, 1.0, 1.5, 2.0, -0.5, -1.0}) {
			Vec3 spot = wish.add(0.0, up, 0.0);
			if (fits(player, player, spot)) {
				return spot;
			}
		}

		return null;
	}

	static boolean fits(final ServerPlayer player, final LivingEntity who, final Vec3 spot) {
		ServerLevel level = player.level();
		EntityDimensions size = who.getDimensions(Pose.STANDING);
		AABB box = size.makeBoundingBox(spot);
		return level.hasChunkAt(BlockPos.containing(spot))
			&& spot.y > level.getMinY()
			&& level.getWorldBorder().isWithinBounds(box)
			&& level.noCollision(who, box.deflate(1.0E-4))
			&& !level.containsAnyLiquid(box);
	}

	static boolean missed(final HitResult hit) {
		return hit.getType() == HitResult.Type.MISS;
	}
}
