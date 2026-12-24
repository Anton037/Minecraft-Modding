package dev.soulshift.client.gui;

import java.util.function.BooleanSupplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/** Flat button in the style of the Soul Book. Shows text, or an icon if it has one. */
final class SoulButton extends AbstractButton {
	interface Icon {
		void draw(GuiGraphicsExtractor g, int x, int y, boolean lit);
	}

	private final Runnable action;
	private final @Nullable Icon icon;
	private final BooleanSupplier selected;

	SoulButton(final int x, final int y, final int w, final int h, final Component label, final @Nullable Icon icon, final BooleanSupplier selected, final Runnable action) {
		super(x, y, w, h, label);
		this.icon = icon;
		this.selected = selected;
		this.action = action;
	}

	/** Draws an item in the middle of a 16 pixel box, darker while not lit. */
	static Icon item(final ItemStack stack) {
		return (g, x, y, lit) -> {
			g.fakeItem(stack, x, y);
			if (!lit) {
				g.nextStratum();
				g.fill(x - 1, y - 1, x + 17, y + 17, 0x70071519);
			}
		};
	}

	@Override
	public void onPress(final InputWithModifiers input) {
		this.action.run();
	}

	@Override
	protected void extractContents(final GuiGraphicsExtractor g) {
		int x = this.getX();
		int y = this.getY();
		int w = this.getWidth();
		int h = this.getHeight();
		boolean on = this.selected.getAsBoolean();
		boolean lit = this.active && (this.isHighlighted() || on);
		g.fill(x, y, x + w, y + h, Theme.EDGE);
		if (this.icon != null) {
			g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, on ? 0xFF14464B : Theme.CELL_TOP, on ? 0xFF0B2A2F : Theme.CELL_BOTTOM);
			this.icon.draw(g, x + (w - 16) / 2, y + (h - 16) / 2, lit);
			g.nextStratum();
			if (on) {
				g.fill(x + 1, y + h - 2, x + w - 1, y + h - 1, Theme.SOUL);
			}

			if (this.isHighlighted()) {
				g.outline(x, y, w, h, Theme.SOUL);
			}

			return;
		}

		if (!this.active) {
			g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF0A1B20, 0xFF081418);
		} else if (lit) {
			g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF8CFFF6, 0xFF38B9B3);
		} else {
			g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF1C7378, 0xFF0F474C);
			g.fill(x + 1, y + 1, x + w - 1, y + 2, 0xFF3FB4B0);
		}

		if (this.isFocused()) {
			g.outline(x - 1, y - 1, w + 2, h + 2, 0xFFFFFFFF);
		}

		Font font = Minecraft.getInstance().font;
		int color = !this.active ? Theme.FAINT : lit ? 0xFF032226 : Theme.TEXT;
		var text = Theme.fit(font, this.getMessage(), w - 6);
		g.text(font, text, x + (w - font.width(text)) / 2, y + (h - 8) / 2, color, this.active && !lit);
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		this.defaultButtonNarrationText(output);
	}
}
