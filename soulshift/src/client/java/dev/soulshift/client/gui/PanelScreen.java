package dev.soulshift.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A page that opens from the Soul Book and leads back to it. */
abstract class PanelScreen extends Screen {
	static final int MARGIN = 6;
	static final int TITLE_HEIGHT = 20;
	static final int BUTTON = 18;

	private final Screen parent;
	protected int left;
	protected int top;
	protected int panelWidth;
	protected int panelHeight;
	protected int ticks;

	PanelScreen(final Screen parent, final Component title) {
		super(title);
		this.parent = parent;
	}

	@Override
	protected void init() {
		this.panelWidth = Math.min(this.width - 12, 432);
		this.panelHeight = Math.min(this.height - 12, 250);
		this.left = (this.width - this.panelWidth) / 2;
		this.top = (this.height - this.panelHeight) / 2;
	}

	protected int bottom() {
		return this.top + this.panelHeight - MARGIN;
	}

	@Override
	public void tick() {
		if (this.minecraft.player == null) {
			this.minecraft.gui.setScreen(null);
			return;
		}

		this.ticks++;
	}

	@Override
	public void extractBackground(final GuiGraphicsExtractor g) {
		super.extractBackground(g);
		float time = this.ticks + g.partialTicks();
		Theme.panel(g, this.left, this.top, this.panelWidth, this.panelHeight);
		Theme.specks(g, this.left + 3, this.top + 3, this.panelWidth - 6, this.panelHeight - 6, 420, time);
		Theme.soul(g, this.left + 8, this.top + 5, Theme.SOUL);
		g.text(this.font, this.title, this.left + 21, this.top + 7, Theme.SOUL);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public boolean isInGameUi() {
		return true;
	}
}
