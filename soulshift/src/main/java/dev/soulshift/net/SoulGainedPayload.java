package dev.soulshift.net;

import dev.soulshift.Soulshift;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server to client: show a toast for a new form or a new mastery level. */
public record SoulGainedPayload(Identifier form, boolean first, int mastery) implements CustomPacketPayload {
	public static final Type<SoulGainedPayload> TYPE = new Type<>(Soulshift.id("soul_gained"));
	public static final StreamCodec<RegistryFriendlyByteBuf, SoulGainedPayload> CODEC = StreamCodec.composite(
		Identifier.STREAM_CODEC, SoulGainedPayload::form, ByteBufCodecs.BOOL, SoulGainedPayload::first, ByteBufCodecs.VAR_INT, SoulGainedPayload::mastery, SoulGainedPayload::new
	);

	@Override
	public Type<SoulGainedPayload> type() {
		return TYPE;
	}
}
