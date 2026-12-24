package dev.soulshift.client;

import dev.soulshift.Soulshift;
import dev.soulshift.client.body.BodyView;
import dev.soulshift.client.body.Echo;
import dev.soulshift.client.gui.SettingsScreen;
import dev.soulshift.client.gui.SoulHud;
import dev.soulshift.client.gui.SoulToast;
import dev.soulshift.data.SoulBook;
import dev.soulshift.data.SoulData;
import dev.soulshift.form.Form;
import dev.soulshift.form.Forms;
import dev.soulshift.net.BodyAnimPayload;
import dev.soulshift.net.RulesPayload;
import dev.soulshift.net.SoulGainedPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

public final class SoulshiftClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientOptions.load();
		Keys.init();
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Soulshift.id("abilities"), SoulHud::draw);
		ClientTickEvents.END_LEVEL_TICK.register(level -> {
			BodyView.tickAll(level);
			LocalPlayer player = Minecraft.getInstance().player;
			if (player != null) {
				Echo.tick(player);
				SoulHud.tick(player);
				Hints.tick(player);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(BodyAnimPayload.TYPE, (payload, context) -> {
			if (context.player().level().getEntity(payload.player()) instanceof Player player) {
				BodyView.of(player).play(player, payload.anim());
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(RulesPayload.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof SettingsScreen settings) {
				settings.receive(payload);
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(SoulGainedPayload.TYPE, (payload, context) -> {
			Form form = Forms.get(payload.form());
			if (form != null) {
				SoulBook.Soul soul = SoulData.book(context.player()).get(payload.form());
				context.client().gui.toastManager().addToast(new SoulToast(payload, form, soul == null ? new CompoundTag() : soul.look()));
				if (payload.first() && SoulData.book(context.player()).souls().size() <= 1) {
					Hints.firstSoul();
				}
			}
		});
	}
}
