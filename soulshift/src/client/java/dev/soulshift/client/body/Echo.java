package dev.soulshift.client.body;

import dev.soulshift.data.SoulData;
import dev.soulshift.form.Trait;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;

/** Forms that hear their surroundings see the outline of living things nearby, also through walls. */
public final class Echo {
	public static final int COLOR = 0xFF5FF5E8;
	private static final double RANGE = 16.0;
	private static boolean listening;

	private Echo() {
	}

	public static void tick(final LocalPlayer player) {
		listening = !player.isSpectator() && SoulData.has(player, Trait.ECHOLOCATION);
	}

	public static boolean hears(final Entity entity) {
		LocalPlayer player = Minecraft.getInstance().player;
		return listening
			&& player != null
			&& entity != player
			&& entity instanceof LivingEntity living
			&& !(entity instanceof ArmorStand)
			&& living.isAlive()
			&& !living.isSpectator()
			&& entity.distanceToSqr(player) < RANGE * RANGE;
	}
}
