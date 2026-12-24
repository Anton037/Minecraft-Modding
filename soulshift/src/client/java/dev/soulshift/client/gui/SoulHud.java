package dev.soulshift.client.gui;

import dev.soulshift.client.ClientOptions;
import dev.soulshift.client.Keys;
import dev.soulshift.data.SoulData;
import dev.soulshift.data.Timers;
import dev.soulshift.form.Ability;
import dev.soulshift.form.Form;
import java.util.List;
import net.minecraft.client.AttackIndicatorStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Ability slots beside the hotbar, and the countdown after a form was shattered. */
public final class SoulHud {
	private static final int SLOT = 22;
	private static final int GAP = 2;
	private static final int HALF_HOTBAR = 91;
	private static final int OFFHAND_WIDTH = 29;
	private static final int INDICATOR_WIDTH = 26;
	/** Shorter waits are the normal pause between two shifts and need no display. */
	private static final int LOCK_MIN_TICKS = 200;
	private static final int FLASH_TICKS = 8;
	private static final int NAME_TICKS = 120;
	private static @Nullable Form lastForm;
	private static int names;
	private static final int[] FLASH = new int[2];
	private static final boolean[] COOLING = new boolean[2];

	private SoulHud() {
	}

	public static void tick(final LocalPlayer player) {
		Form form = SoulData.form(player);
		names = form != lastForm ? NAME_TICKS : Math.max(0, names - 1);
		lastForm = form;
		Timers timers = SoulData.timers(player);
		for (int slot = 0; slot < 2; slot++) {
			boolean cooling = form != null && slot < form.abilities().size() && timers.remaining(form.abilities().get(slot).id(), player.level().getGameTime()) > 0;
			FLASH[slot] = COOLING[slot] && !cooling ? FLASH_TICKS : Math.max(0, FLASH[slot] - 1);
			COOLING[slot] = cooling;
		}
	}

	public static void draw(final GuiGraphicsExtractor g) {
		Minecraft minecraft = Minecraft.getInstance();
		LocalPlayer player = minecraft.player;
		if (player == null || player.isSpectator() || minecraft.gui.hud.isHidden() || minecraft.getCameraEntity() != player) {
			return;
		}

		Form form = SoulData.form(player);
		Timers timers = SoulData.timers(player);
		long now = player.level().getGameTime();
		int locked = timers.length(Timers.SHIFT) >= LOCK_MIN_TICKS ? timers.remaining(Timers.SHIFT, now) : 0;
		List<Ability> abilities = form == null || !ClientOptions.get().abilityBar ? List.of() : form.abilities();
		int slots = abilities.size() + (locked > 0 ? 1 : 0);
		if (slots == 0) {
			return;
		}

		int width = slots * SLOT + (slots - 1) * GAP;
		int x = g.guiWidth() / 2 + HALF_HOTBAR + 6;
		boolean leftHanded = player.getMainArm() == HumanoidArm.LEFT;
		if (leftHanded && !player.getOffhandItem().isEmpty()) {
			x += OFFHAND_WIDTH;
		} else if (!leftHanded && minecraft.options.attackIndicator().get() == AttackIndicatorStatus.HOTBAR) {
			x += INDICATOR_WIDTH;
		}

		int y = g.guiHeight() - SLOT;
		if (x + width > g.guiWidth() - 1) {
			// no room beside the hotbar: sit in the corner above it
			x = g.guiWidth() - width - 2;
			y -= SLOT + 14;
		}

		if (names > 0 && ClientOptions.get().abilityNames) {
			names(g, minecraft.font, x, y - 12, abilities);
		}

		for (int slot = 0; slot < abilities.size(); slot++) {
			Ability ability = abilities.get(slot);
			slot(g, minecraft.font, x, y, new ItemStack(ability.icon()), Keys.shortName(slot), timers.remaining(ability.id(), now), timers.length(ability.id()), FLASH[slot]);
			x += SLOT + GAP;
		}

		if (locked > 0) {
			slot(g, minecraft.font, x, y, null, null, locked, timers.length(Timers.SHIFT), 0);
		}
	}

	/** Which key does what, for a few seconds after a shift. */
	private static void names(final GuiGraphicsExtractor g, final Font font, final int x, final int bottom, final List<Ability> abilities) {
		float alpha = Math.clamp((names - g.partialTicks()) / 15.0F, 0.0F, 1.0F);
		// the game draws text that is almost invisible at full strength
		if (alpha < 0.1F) {
			return;
		}

		int y = bottom - abilities.size() * 12;
		for (int slot = 0; slot < abilities.size(); slot++) {
			Component text = Component.translatable("guide.soulshift.abilities.entry", Keys.ability(slot).getTranslatedKeyMessage(), abilities.get(slot).title());
			int width = font.width(text) + 6;
			int left = Math.min(x, g.guiWidth() - width - 2);
			g.fill(left, y, left + width, y + 11, ARGB.color((int)(0xC0 * alpha), 0x020A0D));
			g.text(font, text, left + 3, y + 2, ARGB.color((int)(255 * alpha), Theme.TEXT), false);
			y += 12;
		}
	}

	private static void slot(
		final GuiGraphicsExtractor g,
		final Font font,
		final int x,
		final int y,
		final @Nullable ItemStack icon,
		final @Nullable String key,
		final int left,
		final int length,
		final int flash
	) {
		g.fill(x, y, x + SLOT, y + SLOT, 0xC0020A0D);
		g.fillGradient(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0xB0113A40, 0xB0071A1E);
		if (icon != null) {
			g.fakeItem(icon, x + 3, y + 3);
		} else {
			Theme.soul(g, x + 6, y + 3, 0xFF5C9A9D);
		}

		g.nextStratum();
		if (left > 0) {
			float share = (left - g.partialTicks()) / Math.max(1, length);
			int covered = Math.round((SLOT - 2) * Math.clamp(share, 0.0F, 1.0F));
			g.fill(x + 1, y + SLOT - 1 - covered, x + SLOT - 1, y + SLOT - 1, 0xB4010608);
			if (covered > 0 && covered < SLOT - 2) {
				g.fill(x + 1, y + SLOT - 1 - covered, x + SLOT - 1, y + SLOT - covered, Theme.SOUL_DIM);
			}

			int seconds = (left + 19) / 20;
			String text = seconds >= 60 ? seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60 : Integer.toString(seconds);
			g.centeredText(font, text, x + SLOT / 2, icon == null ? y + 13 : y + 7, 0xFFFFFFFF);
		}

		int border = icon == null ? 0xFFB4545C : left > 0 ? Theme.SOUL_DARK : Theme.SOUL_DIM;
		g.outline(x, y, SLOT, SLOT, flash > 0 ? Theme.mix(border, 0xFFFFFFFF, (float)flash / FLASH_TICKS) : border);
		if (key != null) {
			int width = font.width(key) + 3;
			int top = y - 9;
			int from = x + (SLOT - width) / 2;
			g.fill(from, top, from + width, y, 0xC0020A0D);
			g.text(font, key, from + 2, top + 1, left > 0 ? Theme.MUTED : Theme.SOUL, false);
		}
	}
}
