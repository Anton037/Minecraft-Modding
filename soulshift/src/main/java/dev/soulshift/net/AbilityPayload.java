package dev.soulshift.net;

import dev.soulshift.Soulshift;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: an ability key was pressed (0 or 1). */
public record AbilityPayload(int slot) implements CustomPacketPayload {
	public static final Type<AbilityPayload> TYPE = new Type<>(Soulshift.id("ability"));
	public static final StreamCodec<RegistryFriendlyByteBuf, AbilityPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, AbilityPayload::slot, AbilityPayload::new
	);

	@Override
	public Type<AbilityPayload> type() {
		return TYPE;
	}
}
