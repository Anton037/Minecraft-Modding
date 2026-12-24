package dev.soulshift.client.body;

import dev.soulshift.client.mixin.EntityInvoker;
import dev.soulshift.client.mixin.ShulkerInvoker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.fish.Pufferfish;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.phys.Vec3;

/** Keeps the mobs shown in the interface alive. */
public final class Previews {
	private Previews() {
	}

	public static void prepare(final LivingEntity mob) {
		LocalPlayer player = Minecraft.getInstance().player;
		if (player != null) {
			mob.setPos(player.position());
		}

		mob.setOldPosAndRot();
		if (mob instanceof EnderDragon dragon) {
			dragon.setNoAi(false);
			dragon.flightHistory.record(dragon.getY(), 0.0F);
		}

		if (mob instanceof Shulker shulker) {
			((ShulkerInvoker)shulker).soulshift$setRawPeekAmount(35);
		}

		if (mob instanceof Pufferfish fish) {
			// round is how everyone knows it
			fish.setPuffState(Pufferfish.STATE_FULL);
		}

		mob.tickCount = 20;
	}

	/** One tick of idle life: grounded mobs stand, the others hover. */
	public static void tick(final LivingEntity mob) {
		mob.setOldPosAndRot();
		mob.setOnGround(!((EntityInvoker)mob).soulshift$fliesFreely());
		mob.setDeltaMovement(Vec3.ZERO);
		Vec3 position = mob.position();
		BodyTicker.tick(mob);
		mob.setPos(position);
		mob.setYRot(0.0F);
		mob.setXRot(0.0F);
		mob.setOldPosAndRot();
		mob.yBodyRot = mob.yBodyRotO = 0.0F;
		mob.yHeadRot = mob.yHeadRotO = 0.0F;
	}
}
