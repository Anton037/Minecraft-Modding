package dev.soulshift.net;

import dev.soulshift.Soulshift;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client to server: become this form, or human when empty. */
public record ShiftPayload(Optional<Identifier> form) implements CustomPacketPayload {
	public static final Type<ShiftPayload> TYPE = new Type<>(Soulshift.id("shift"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ShiftPayload> CODEC = StreamCodec.composite(
		ByteBufCodecs.optional(Identifier.STREAM_CODEC), ShiftPayload::form, ShiftPayload::new
	);

	@Override
	public Type<ShiftPayload> type() {
		return TYPE;
	}
}
