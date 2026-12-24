package dev.soulshift.client.gui;

import dev.soulshift.client.Keys;
import dev.soulshift.data.SoulBook;
import dev.soulshift.data.SoulData;
import dev.soulshift.form.Ability;
import dev.soulshift.form.Change;
import dev.soulshift.form.Form;
import dev.soulshift.form.Forms;
import dev.soulshift.form.Trait;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EntityType;

/** Explains the mod inside the game. Keys, traits and transformations come from the mod itself, so they are always right. */
public final class GuideScreen extends PanelScreen {
	public enum Page {
		START, FORMS, ABILITIES, CHANGES, DANGERS, MOBS, TRAITS;

		private String key() {
			return "guide.soulshift." + this.name().toLowerCase(Locale.ROOT);
		}
	}

	private record Line(FormattedCharSequence text, int indent, int color, int gap) {
	}

	private static final int LINE = 10;
	/** Remembered between openings. */
	private static Page page = Page.START;

	private final List<Line> lines = new ArrayList<>();
	private int textX;
	private int textWidth;
	private int contentHeight;
	private float scroll;

	public GuideScreen(final Screen parent) {
		super(parent, Component.translatable("guide.soulshift.title"));
	}

	@Override
	protected void init() {
		super.init();
		int tabs = Math.clamp(this.panelWidth * 27 / 100, 94, 112);
		int y = this.top + TITLE_HEIGHT;
		for (Page each : Page.values()) {
			this.addRenderableWidget(new SoulButton(this.left + MARGIN, y, tabs, BUTTON, Component.translatable(each.key()), null, () -> page == each, () -> this.open(each)));
			y += BUTTON + 2;
		}

		this.addRenderableWidget(new SoulButton(this.left + MARGIN, this.bottom() - BUTTON, tabs, BUTTON, Component.translatable("gui.back"), null, () -> false, this::onClose));
		this.textX = this.left + MARGIN * 2 + tabs;
		this.textWidth = this.left + this.panelWidth - MARGIN - this.textX;
		this.open(page);
	}

	public void open(final Page next) {
		page = next;
		this.scroll = 0.0F;
		this.lines.clear();
		this.add(Component.translatable(next.key()), 0, Theme.SOUL, 0);
		switch (next) {
			case START -> this.paragraphs(4, Keys.BOOK.getTranslatedKeyMessage(), Keys.ability(0).getTranslatedKeyMessage(), Keys.ability(1).getTranslatedKeyMessage());
			case FORMS -> this.paragraphs(4);
			case ABILITIES -> this.abilities();
			case CHANGES -> this.changes();
			case DANGERS -> this.paragraphs(4);
			case MOBS -> this.paragraphs(3);
			case TRAITS -> this.traits();
		}

		this.contentHeight = this.lines.stream().mapToInt(line -> LINE + line.gap).sum() + 8;
	}

	private void add(final Component text, final int indent, final int color, final int gap) {
		int before = gap;
		for (FormattedCharSequence line : this.font.split(text, this.textWidth - 16 - indent)) {
			this.lines.add(new Line(line, indent, color, before));
			before = 0;
		}
	}

	private void paragraphs(final int count, final Object... args) {
		for (int i = 1; i <= count; i++) {
			this.add(Component.translatable(page.key() + "." + i, args), 0, Theme.TEXT, 5);
		}
	}

	private void abilities() {
		this.paragraphs(3, Keys.ability(0).getTranslatedKeyMessage(), Keys.ability(1).getTranslatedKeyMessage());
		Form form = SoulData.form(this.minecraft.player);
		if (form == null || form.abilities().isEmpty()) {
			return;
		}

		this.add(Component.translatable("guide.soulshift.abilities.yours", form.name()), 0, Theme.SOUL, 8);
		for (int slot = 0; slot < form.abilities().size(); slot++) {
			Ability ability = form.abilities().get(slot);
			this.add(Component.translatable("guide.soulshift.abilities.entry", Keys.ability(slot).getTranslatedKeyMessage(), ability.title()), 0, Theme.GOOD, 4);
			this.add(ability.description(), 8, Theme.MUTED, 0);
		}
	}

	/** Shows what the player has found out so far, and how much is left. */
	private void changes() {
		this.paragraphs(2);
		SoulBook book = SoulData.book(this.minecraft.player);
		for (Change.Cause cause : Change.Cause.values()) {
			this.add(cause.title(), 0, Theme.SOUL, 8);
			this.add(cause.description(), 0, Theme.MUTED, 0);
			int hidden = 0;
			for (Form form : Forms.catalog().values()) {
				Change change = form.change(cause);
				if (change == null) {
					continue;
				}

				if (!book.has(form.id())) {
					hidden++;
					continue;
				}

				Component into = change.into() == form.type()
					? Component.translatable("screen.soulshift.change.look")
					: book.has(EntityType.getKey(change.into())) ? change.into().getDescription() : Component.translatable("screen.soulshift.unknown");
				this.add(Component.translatable("guide.soulshift.changes.entry", form.name(), into), 8, Theme.TEXT, 1);
			}

			if (hidden > 0) {
				this.add(Component.translatable("guide.soulshift.changes.hidden", hidden), 8, Theme.FAINT, 1);
			}
		}
	}

	private void traits() {
		this.paragraphs(1);
		for (Trait.Kind kind : Trait.Kind.values()) {
			int color = switch (kind) {
				case GOOD -> Theme.GOOD;
				case MIXED -> Theme.MIXED;
				case BAD -> Theme.BAD;
			};
			for (Trait trait : Trait.values()) {
				if (trait.kind == kind) {
					this.add(trait.title(), 0, color, 5);
					this.add(trait.description(), 8, Theme.MUTED, 0);
				}
			}
		}
	}

	private int viewTop() {
		return this.top + TITLE_HEIGHT;
	}

	private int viewHeight() {
		return this.bottom() - this.viewTop();
	}

	private float maxScroll() {
		return Math.max(0, this.contentHeight - this.viewHeight());
	}

	private void scrollBy(final float pixels) {
		this.scroll = Math.clamp(this.scroll + pixels, 0.0F, this.maxScroll());
	}

	@Override
	public void extractBackground(final GuiGraphicsExtractor g) {
		super.extractBackground(g);
		int y = this.viewTop();
		int height = this.viewHeight();
		Theme.well(g, this.textX, y, this.textWidth, height);
		g.enableScissor(this.textX + 1, y + 1, this.textX + this.textWidth - 1, y + height - 1);
		int lineY = y + 5 - Math.round(this.scroll);
		for (Line line : this.lines) {
			lineY += line.gap;
			if (lineY > y - LINE && lineY < y + height) {
				g.text(this.font, line.text, this.textX + 7 + line.indent, lineY, line.color, false);
			}

			lineY += LINE;
		}

		g.disableScissor();
		float max = this.maxScroll();
		if (max > 0.0F) {
			int size = Math.max(12, height * height / this.contentHeight);
			int barTop = y + Math.round((height - size) * this.scroll / max);
			g.fill(this.textX + this.textWidth - 4, barTop + 1, this.textX + this.textWidth - 2, barTop + size - 1, Theme.SOUL_DIM);
		}
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		this.scrollBy((float)scrollY * -20.0F);
		return true;
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_PAGEDOWN) {
			this.scrollBy(this.viewHeight() - 20);
			return true;
		} else if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_PAGEUP) {
			this.scrollBy(20 - this.viewHeight());
			return true;
		}

		return super.keyPressed(event);
	}
}
