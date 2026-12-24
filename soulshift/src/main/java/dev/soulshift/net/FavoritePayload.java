package dev.soulshift.net;

import dev.soulshift.Soulshift;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client to server: flip the favourite mark of a soul. */
public record FavoritePayload(Identifier form) implements CustomPacketPayload {
	public static final Type<FavoritePayload> TYPE = new Type<>(Soulshift.id("favorite"));
	public static final StreamCodec<RegistryFriendlyByteBuf, FavoritePayload> CODEC = StreamCodec.composite(
		Identifier.STREAM_CODEC, FavoritePayload::form, FavoritePayload::new
	);

	@Override
	public Type<FavoritePayload> type() {
		return TYPE;
	}
}
