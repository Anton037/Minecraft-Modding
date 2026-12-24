package dev.soulshift.client.mixin;

import dev.soulshift.client.body.BodyView;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The third person camera steps back for large bodies, or it would sit inside them. */
@Mixin(Camera.class)
abstract class CameraMixin {
	@Shadow
	private @Nullable Entity entity;

	@ModifyArg(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
	private float soulshift$stepBack(final float distance) {
		if (this.entity instanceof Player player) {
			LivingEntity body = BodyView.of(player).body(player);
			if (body != null) {
				float size = Math.max(body.getBbHeight(), body.getBbWidth() * 1.1F);
				return distance * Math.clamp(size / 1.9F, 0.7F, 3.5F);
			}
		}

		return distance;
	}
}
