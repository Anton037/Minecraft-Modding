package dev.soulshift.client.mixin;

import net.minecraft.world.entity.monster.Blaze;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Blaze.class)
public interface BlazeInvoker {
	@Invoker("setCharged")
	void soulshift$setCharged(boolean charged);
}
