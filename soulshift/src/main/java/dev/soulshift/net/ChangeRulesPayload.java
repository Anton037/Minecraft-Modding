package dev.soulshift.net;

import dev.soulshift.Config;
import dev.soulshift.Soulshift;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: asks for the rules of this world, or wants to change them. Answered with a {@link RulesPayload}. */
public record ChangeRulesPayload(Optional<Config> rules) implements CustomPacketPayload {
	public static final Type<ChangeRulesPayload> TYPE = new Type<>(Soulshift.id("change_rules"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ChangeRulesPayload> CODEC = StreamCodec.of((buf, payload) -> {
		buf.writeBoolean(payload.rules.isPresent());
		payload.rules.ifPresent(rules -> rules.write(buf));
	}, buf -> new ChangeRulesPayload(buf.readBoolean() ? Optional.of(Config.read(buf)) : Optional.empty()));

	@Override
	public Type<ChangeRulesPayload> type() {
		return TYPE;
	}
}
