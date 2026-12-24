package dev.soulshift.client.mixin;

import dev.soulshift.client.body.Quiet;
import net.minecraft.client.multiplayer.ClientLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hidden bodies must not be heard or leave particles. */
@Mixin(ClientLevel.class)
abstract class ClientLevelMixin {
	@Inject(
		method = {"playSeededSound*", "playLocalSound*", "playSound(DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FFZJ)V", "doAddParticle", "levelEvent", "globalLevelEvent"},
		at = @At("HEAD"),
		cancellable = true
	)
	private void soulshift$quiet(final CallbackInfo ci) {
		if (Quiet.isOn()) {
			ci.cancel();
		}
	}
}
