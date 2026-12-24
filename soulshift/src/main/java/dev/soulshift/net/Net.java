package dev.soulshift.net;

import dev.soulshift.data.SoulBook;
import dev.soulshift.data.SoulData;
import dev.soulshift.world.ShapeManager;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

public final class Net {
	private static final int SHIFT_REQUEST_PAUSE = 4;
	/** When each player last asked to shift, because every try builds a whole mob. Used by the server thread only. */
	private static final Map<ServerPlayer, Integer> LAST_REQUEST = new WeakHashMap<>();

	private Net() {
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(ShiftPayload.TYPE, ShiftPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(AbilityPayload.TYPE, AbilityPayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(FavoritePayload.TYPE, FavoritePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(SoulGainedPayload.TYPE, SoulGainedPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(BodyAnimPayload.TYPE, BodyAnimPayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(ShiftPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			Integer last = LAST_REQUEST.get(player);
			if (last == null || Math.abs(player.tickCount - last) >= SHIFT_REQUEST_PAUSE) {
				LAST_REQUEST.put(player, player.tickCount);
				ShapeManager.requestShift(player, payload.form().orElse(null));
			}
		});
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
