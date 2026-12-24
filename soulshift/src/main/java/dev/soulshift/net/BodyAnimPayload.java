package dev.soulshift.net;

import dev.soulshift.Soulshift;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: play an animation from {@link BodyAnims} on the body of a shifted player. */
public record BodyAnimPayload(int player, int anim) implements CustomPacketPayload {
	public static final Type<BodyAnimPayload> TYPE = new Type<>(Soulshift.id("body_anim"));
	public static final StreamCodec<RegistryFriendlyByteBuf, BodyAnimPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.VAR_INT, BodyAnimPayload::player, ByteBufCodecs.VAR_INT, BodyAnimPayload::anim, BodyAnimPayload::new
	);

	@Override
	public Type<BodyAnimPayload> type() {
		return TYPE;
	}
}
