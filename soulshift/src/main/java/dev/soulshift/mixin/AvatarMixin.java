package dev.soulshift.mixin;

import dev.soulshift.world.ShapeBody;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Avatar.class)
abstract class AvatarMixin {
	@Inject(method = "getDefaultDimensions", at = @At("HEAD"), cancellable = true)
	private void soulshift$bodySize(final Pose pose, final CallbackInfoReturnable<EntityDimensions> cir) {
		if ((Object)this instanceof Player player) {
			EntityDimensions size = ShapeBody.dimensions(player, pose);
			if (size != null) {
				cir.setReturnValue(size);
			}
		}
	}
}
