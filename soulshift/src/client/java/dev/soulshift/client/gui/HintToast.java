package dev.soulshift.client.gui;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** A tip for new players. As high as its text needs. */
public final class HintToast implements Toast {
	private static final double SHOW_MS = 9000.0;
	private static final int LINE = 10;

	private final Component title;
	private final List<FormattedCharSequence> lines;
	private Visibility wanted = Visibility.SHOW;

	public HintToast(final Component title, final Component text) {
		this.title = title;
		this.lines = Minecraft.getInstance().font.split(text, this.width() - 30);
	}

	@Override
	public int height() {
		return 22 + this.lines.size() * LINE;
	}

	@Override
	public Visibility getWantedVisibility() {
		return this.wanted;
	}

	@Override
	public void update(final ToastManager manager, final long fullyVisibleForMs) {
		this.wanted = fullyVisibleForMs >= SHOW_MS * manager.getNotificationDisplayTimeMultiplier() ? Visibility.HIDE : Visibility.SHOW;
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor g, final Font font, final long fullyVisibleForMs) {
		Theme.panel(g, 1, 1, this.width() - 2, this.height() - 2);
		Theme.soul(g, 8, 7, Theme.SOUL);
		g.text(font, Theme.fit(font, this.title, this.width() - 30), 23, 7, Theme.SOUL, false);
		int y = 18;
		for (FormattedCharSequence line : this.lines) {
			g.text(font, line, 23, y, Theme.TEXT, false);
			y += LINE;
		}
	}
}
