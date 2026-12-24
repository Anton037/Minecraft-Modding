package dev.soulshift.client.gui;

import dev.soulshift.form.Form;
import dev.soulshift.net.SoulGainedPayload;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.ToastManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** Announces a new form, or a new mastery level of an old one. */
public final class SoulToast implements Toast {
	private static final double SHOW_MS = 4500.0;
	private static final String[] ROMAN = {"I", "II", "III"};

	private final SoulGainedPayload gained;
	private final Form form;
	private final SoulPreview preview;
	private Visibility wanted = Visibility.SHOW;

	public SoulToast(final SoulGainedPayload gained, final Form form, final CompoundTag look) {
		this.gained = gained;
		this.form = form;
		this.preview = new SoulPreview(form, look);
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
		int w = this.width();
		int h = this.height();
		g.fill(1, 0, w - 1, h, Theme.EDGE);
		g.fill(0, 1, w, h - 1, Theme.EDGE);
		g.fillGradient(1, 1, w - 1, h - 1, 0xFF0E2F36, 0xFF050F13);
		Theme.specks(g, 32, 2, w - 34, h - 4, 160, fullyVisibleForMs / 50.0F);
		g.outline(1, 1, w - 2, h - 2, Theme.SOUL_DARK);
		Theme.corners(g, 1, 1, w - 2, h - 2, 5, Theme.SOUL);
		Theme.well(g, 4, 4, 26, 24);
		// previews ignore the moved canvas of a toast, so hand them screen coordinates
		int x = Math.round(g.pose().m20());
		int y = Math.round(g.pose().m21());
		this.preview.draw(g, x + 5, y + 5, x + 29, y + 27, SoulPreview.REST_YAW, 0.0F, 0.95F, false);
		Component title = this.gained.first()
			? Component.translatable("toast.soulshift.new")
			: Component.translatable("toast.soulshift.mastery", ROMAN[Math.clamp(this.gained.mastery(), 1, 3) - 1]);
		g.text(font, Theme.fit(font, title, w - 60), 35, 7, Theme.SOUL, false);
		g.text(font, Theme.fit(font, this.form.name(), w - 41), 35, 18, Theme.TEXT, false);
		if (!this.gained.first()) {
			Theme.pips(g, w - 25, 8, this.gained.mastery());
		} else {
			Theme.soul(g, w - 15, 5, Theme.SOUL_DIM);
		}
	}
}
