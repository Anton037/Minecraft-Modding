package dev.soulshift.client;

import dev.soulshift.client.gui.HintToast;
import dev.soulshift.data.SoulData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

/** Tells new players what to do next. Whoever has a soul already knows. */
final class Hints {
	/** The book needs a moment to arrive after joining. */
	private static final int WELCOME_AFTER = 100;

	private Hints() {
	}

	static void tick(final LocalPlayer player) {
		if (player.tickCount == WELCOME_AFTER && SoulData.book(player).souls().isEmpty()) {
			show("welcome", Component.translatable("hint.soulshift.welcome.text"));
		}
	}

	static void firstSoul() {
		show("first_soul", Component.translatable("hint.soulshift.first_soul.text", Keys.BOOK.getTranslatedKeyMessage()));
	}

	private static void show(final String name, final Component text) {
		if (ClientOptions.get().hints) {
			Minecraft.getInstance().gui.toastManager().addToast(new HintToast(Component.translatable("hint.soulshift." + name), text));
		}
	}
}
