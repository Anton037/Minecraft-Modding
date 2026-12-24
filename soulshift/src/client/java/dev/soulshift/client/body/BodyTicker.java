package dev.soulshift.client.body;

import dev.soulshift.Soulshift;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/** Runs the real mob's own tick, so wings, tentacles, squish and the like move exactly as in the game. */
final class BodyTicker {
	/** Types whose tick failed once. They only get the walk animation from then on. */
	private static final Set<EntityType<?>> BROKEN = new HashSet<>();

	private BodyTicker() {
	}

	static Set<EntityType<?>> failures() {
		return BROKEN;
	}

	static void tick(final LivingEntity body) {
		body.tickCount++;
		if (!BROKEN.contains(body.getType())) {
			try {
				Quiet.run(body::tick);
				return;
			} catch (RuntimeException | LinkageError e) {
				BROKEN.add(body.getType());
				Soulshift.LOG.warn("The body of {} cannot be ticked; it will be animated in a simpler way", EntityType.getKey(body.getType()), e);
			}
		}

		body.calculateEntityAnimation(false);
	}
}
