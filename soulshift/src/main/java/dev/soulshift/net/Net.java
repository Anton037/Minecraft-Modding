package dev.soulshift.net;

import dev.soulshift.data.SoulBook;
import dev.soulshift.data.SoulData;
import dev.soulshift.world.ShapeManager;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public final class Net {
	private Net() {
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(ShiftPayload.TYPE, ShiftPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(AbilityPayload.TYPE, AbilityPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(FavoritePayload.TYPE, FavoritePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SoulGainedPayload.TYPE, SoulGainedPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(BodyAnimPayload.TYPE, BodyAnimPayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(ShiftPayload.TYPE, (payload, context) -> ShapeManager.requestShift(context.player(), payload.form().orElse(null)));
		ServerPlayNetworking.registerGlobalReceiver(AbilityPayload.TYPE, (payload, context) -> ShapeManager.useAbility(context.player(), payload.slot()));
		ServerPlayNetworking.registerGlobalReceiver(FavoritePayload.TYPE, (payload, context) -> {
			SoulBook book = SoulData.book(context.player());
			SoulBook.Soul soul = book.get(payload.form());
			if (soul != null) {
				context.player().setAttached(SoulData.BOOK, book.with(payload.form(), new SoulBook.Soul(soul.kills(), !soul.favorite(), soul.look())));
			}
		});
	}
}
