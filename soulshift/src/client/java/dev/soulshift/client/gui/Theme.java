package dev.soulshift.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.locale.Language;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;

/** Colours and small shapes shared by the Soul Book, the HUD and the toasts: soul light on dark sculk. */
final class Theme {
	static final int SOUL = 0xFF5FF5E8;
	static final int SOUL_DIM = 0xFF2A8F8C;
	static final int SOUL_DARK = 0xFF0F4448;
	static final int EDGE = 0xFF01080B;
	static final int PANEL_TOP = 0xF80A1D24;
	static final int PANEL_BOTTOM = 0xF8040C10;
	static final int WELL_TOP = 0xFF030A0D;
	static final int WELL_BOTTOM = 0xFF07161B;
	static final int CELL_TOP = 0xFF0C242B;
	static final int CELL_BOTTOM = 0xFF071519;
	static final int TEXT = 0xFFE2F7F5;
	static final int MUTED = 0xFF7FA5A6;
	static final int FAINT = 0xFF48686B;
	static final int GOOD = 0xFF7CE38B;
	static final int BAD = 0xFFFF7A7A;
	static final int MIXED = 0xFFF5C25F;
	static final int STAR = 0xFFFFD45E;

	private static final String[] STAR_SHAPE = {
		"...#...",
		"...#...",
		"#######",
		".#####.",
		"..###..",
		".##.##.",
		".#...#."
	};
	private static final String[] SOUL_SHAPE = {
		"....#....",
		"...##....",
		"...###...",
		"..#####..",
		".#######.",
		".#.###.#.",
		".#.###.#.",
		".#######.",
		"..##.##..",
		"...###..."
	};

	private static final String[] GUIDE_SHAPE = {
		".###.###.",
		"#...#...#",
		"#.#.#.#.#",
		"#...#...#",
		"#.#.#.#.#",
		"#...#...#",
		"####.####",
		"....#...."
	};
	private static final String[] GEAR_SHAPE = {
		"...###...",
		".#.###.#.",
		"..#####..",
		"###...###",
		"###...###",
		"###...###",
		"..#####..",
		".#.###.#.",
		"...###..."
	};

	private Theme() {
	}

	/** Dark plate with a thin soul line and bright corners. */
	static void panel(final GuiGraphicsExtractor g, final int x, final int y, final int w, final int h) {
		g.fill(x - 1, y + 1, x + w + 1, y + h - 1, EDGE);
		g.fill(x + 1, y - 1, x + w - 1, y + h + 1, EDGE);
		g.fill(x, y, x + w, y + h, EDGE);
		g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, PANEL_TOP, PANEL_BOTTOM);
		g.outline(x + 1, y + 1, w - 2, h - 2, SOUL_DARK);
		corners(g, x + 1, y + 1, w - 2, h - 2, 7, SOUL);
	}

	static void corners(final GuiGraphicsExtractor g, final int x, final int y, final int w, final int h, final int length, final int color) {
		int r = x + w;
		int b = y + h;
		g.fill(x, y, x + length, y + 1, color);
		g.fill(x, y, x + 1, y + length, color);
		g.fill(r - length, y, r, y + 1, color);
		g.fill(r - 1, y, r, y + length, color);
		g.fill(x, b - 1, x + length, b, color);
		g.fill(x, b - length, x + 1, b, color);
		g.fill(r - length, b - 1, r, b, color);
		g.fill(r - 1, b - length, r, b, color);
	}

	/** Sunken area. */
	static void well(final GuiGraphicsExtractor g, final int x, final int y, final int w, final int h) {
		g.fill(x, y, x + w, y + h, EDGE);
		g.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, WELL_TOP, WELL_BOTTOM);
	}

	/** Little glowing sculk veins that slowly breathe; always at the same places. */
	static void specks(final GuiGraphicsExtractor g, final int x, final int y, final int w, final int h, final int density, final float time) {
		int count = w * h / density;
		int seed = 0x5F3759DF;
		for (int i = 0; i < count; i++) {
			seed = seed * 1103515245 + 12345;
			int px = x + Math.floorMod(seed >> 8, Math.max(1, w - 2));
			seed = seed * 1103515245 + 12345;
			int py = y + Math.floorMod(seed >> 8, Math.max(1, h - 2));
			float light = 0.5F + 0.5F * (float)Math.sin(time * 0.05F + i * 2.4F);
			int color = ARGB.color((int)(18 + 46 * light), 0x2FB7B0);
			g.fill(px, py, px + 1, py + 1, color);
			if (i % 3 == 0) {
				g.fill(px + 1, py, px + 2, py + 2, color);
			}
		}
	}

	private static void shape(final GuiGraphicsExtractor g, final String[] rows, final int x, final int y, final int color) {
		for (int row = 0; row < rows.length; row++) {
			String line = rows[row];
			int start = -1;
			for (int col = 0; col <= line.length(); col++) {
				boolean on = col < line.length() && line.charAt(col) == '#';
				if (on && start < 0) {
					start = col;
				} else if (!on && start >= 0) {
					g.fill(x + start, y + row, x + col, y + row + 1, color);
					start = -1;
				}
			}
		}
	}

	/** 7 x 7 star. */
	static void star(final GuiGraphicsExtractor g, final int x, final int y, final int color) {
		shape(g, STAR_SHAPE, x, y, color);
	}

	/** 9 x 8 open book. */
	static void guide(final GuiGraphicsExtractor g, final int x, final int y, final int color) {
		shape(g, GUIDE_SHAPE, x, y, color);
	}

	/** 9 x 9 gear. */
	static void gear(final GuiGraphicsExtractor g, final int x, final int y, final int color) {
		shape(g, GEAR_SHAPE, x, y, color);
	}

	/** 9 x 10 flame with a face. */
	static void soul(final GuiGraphicsExtractor g, final int x, final int y, final int color) {
		shape(g, SOUL_SHAPE, x, y, color);
	}

	/** Three small diamonds, 5 pixels high and 19 wide. */
	static void pips(final GuiGraphicsExtractor g, final int x, final int y, final int filled) {
		for (int i = 0; i < 3; i++) {
			int px = x + i * 7;
			int color = i < filled ? SOUL : SOUL_DARK;
			g.fill(px + 2, y, px + 3, y + 5, color);
			g.fill(px + 1, y + 1, px + 4, y + 4, color);
			g.fill(px, y + 2, px + 5, y + 3, color);
		}
	}

	static void bar(final GuiGraphicsExtractor g, final int x, final int y, final int w, final int h, final float progress) {
		g.fill(x, y, x + w, y + h, EDGE);
		g.fill(x + 1, y + 1, x + w - 1, y + h - 1, SOUL_DARK);
		int filled = Math.round((w - 2) * Math.clamp(progress, 0.0F, 1.0F));
		g.fillGradient(x + 1, y + 1, x + 1 + filled, y + h - 1, SOUL, SOUL_DIM);
	}

	/** One line, shortened with dots when it does not fit. */
	static FormattedCharSequence fit(final Font font, final Component text, final int width) {
		if (font.width(text) <= width) {
			return text.getVisualOrderText();
		}

		FormattedText cut = font.substrByWidth(text, Math.max(0, width - font.width("...")));
		return Language.getInstance().getVisualOrder(FormattedText.composite(cut, FormattedText.of("...")));
	}

	static int mix(final int from, final int to, final float t) {
		return ARGB.srgbLerp(Math.clamp(t, 0.0F, 1.0F), from, to);
	}
}
