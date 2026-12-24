package dev.soulshift.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.soulshift.Soulshift;
import dev.soulshift.client.gui.SoulBookScreen;
import dev.soulshift.data.SoulData;
import dev.soulshift.net.AbilityPayload;
import dev.soulshift.net.ShiftPayload;
import java.util.Optional;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.Identifier;

public final class Keys {
	private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Soulshift.id("soulshift"));
	/** Opens the Soul Book; with Shift it switches between human and the last form. */
	public static final KeyMapping BOOK = new KeyMapping("key.soulshift.book", InputConstants.KEY_V, CATEGORY);
	private static final KeyMapping[] ABILITIES = {
		new KeyMapping("key.soulshift.ability_1", InputConstants.KEY_B, CATEGORY), new KeyMapping("key.soulshift.ability_2", InputConstants.KEY_N, CATEGORY)
	};

	private Keys() {
	}

	static void init() {
		KeyMappingHelper.registerKeyMapping(BOOK);
		for (KeyMapping key : ABILITIES) {
			KeyMappingHelper.registerKeyMapping(key);
		}

		ClientTickEvents.END_CLIENT_TICK.register(Keys::tick);
	}

	public static KeyMapping ability(final int slot) {
		return ABILITIES[slot];
	}

	/** Name of an ability key, short enough for the HUD. */
	public static String shortName(final int slot) {
		String name = ABILITIES[slot].getTranslatedKeyMessage().getString();
		return name.length() <= 3 ? name : name.substring(0, 3);
	}

	private static void tick(final Minecraft minecraft) {
		LocalPlayer player = minecraft.player;
		if (player == null || !ClientPlayNetworking.canSend(ShiftPayload.TYPE)) {
			return;
		}

		while (BOOK.consumeClick()) {
			if (player.isSpectator()) {
				continue;
			}

			if (minecraft.hasShiftDown()) {
				toggle(minecraft, player);
			} else {
				minecraft.gui.setScreen(new SoulBookScreen());
			}
		}

		for (int slot = 0; slot < ABILITIES.length; slot++) {
			while (ABILITIES[slot].consumeClick()) {
				if (SoulData.shape(player) != null) {
					ClientPlayNetworking.send(new AbilityPayload(slot));
				}
			}
		}
	}

	private static void toggle(final Minecraft minecraft, final LocalPlayer player) {
		Optional<Identifier> last = SoulData.book(player).lastForm();
		if (SoulData.shape(player) != null) {
			ClientPlayNetworking.send(new ShiftPayload(Optional.empty()));
		} else if (last.isPresent()) {
			ClientPlayNetworking.send(new ShiftPayload(last));
		} else {
			minecraft.gui.setScreen(new SoulBookScreen());
		}
	}
}
