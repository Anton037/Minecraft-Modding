package dev.soulshift.client.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.soulshift.Soulshift;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The game zooms with walking speed. That is meant for sprinting and potions, not for the natural pace of a form. */
@Mixin(AbstractClientPlayer.class)
abstract class AbstractClientPlayerMixin {
	@ModifyExpressionValue(
		method = "getFieldOfViewModifier",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;getAttributeValue(Lnet/minecraft/core/Holder;)D")
	)
	private double soulshift$ignoreFormSpeed(final double speed) {
		AttributeInstance attribute = ((AbstractClientPlayer)(Object)this).getAttribute(Attributes.MOVEMENT_SPEED);
		double natural = speed;
		if (attribute != null) {
			for (AttributeModifier modifier : attribute.getModifiers()) {
				if (modifier.id().getNamespace().equals(Soulshift.ID) && modifier.amount() > -1.0) {
					natural /= 1.0 + modifier.amount();
				}
			}
		}

		return natural;
	}
}
