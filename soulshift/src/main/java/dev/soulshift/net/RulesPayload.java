package dev.soulshift.net;

import dev.soulshift.Config;
import dev.soulshift.Soulshift;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: the rules of this world, for the settings menu. */
public record RulesPayload(Config rules, boolean editable) implements CustomPacketPayload {
	public static final Type<RulesPayload> TYPE = new Type<>(Soulshift.id("rules"));
	public static final StreamCodec<RegistryFriendlyByteBuf, RulesPayload> CODEC = StreamCodec.of((buf, payload) -> {
		payload.rules.write(buf);
		buf.writeBoolean(payload.editable);
	}, buf -> new RulesPayload(Config.read(buf), buf.readBoolean()));

	@Override
	public Type<RulesPayload> type() {
		return TYPE;
	}
}
