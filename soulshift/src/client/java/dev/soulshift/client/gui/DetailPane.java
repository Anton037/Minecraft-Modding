package dev.soulshift.client.gui;

import dev.soulshift.client.gui.SoulGrid.Entry;
import dev.soulshift.client.Keys;
import dev.soulshift.data.SoulBook;
import dev.soulshift.form.Ability;
import dev.soulshift.form.Form;
import dev.soulshift.form.Trait;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import dev.soulshift.form.Change;
import dev.soulshift.data.SoulData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EntityType;
import org.jspecify.annotations.Nullable;

/** The page about one form on the right side of the Soul Book. Everything below the name scrolls. */
final class DetailPane {
	private static final Identifier HEART = Identifier.withDefaultNamespace("hud/heart/full");
	private static final Identifier ARMOR = Identifier.withDefaultNamespace("hud/armor_full");
	private static final String[] ROMAN = {"I", "II", "III"};
	private static final int LINE = 10;
	private static final int HEADER = 25;

	private final Font font;
	private int x;
	private int y;
	private int w;
	private int h;
	private int previewHeight;
	private float scroll;
	private int contentHeight;
	private @Nullable List<Component> tooltip;

	DetailPane(final Font font) {
		this.font = font;
	}

	void place(final int x, final int y, final int w, final int h) {
		this.x = x;
		this.y = y;
		this.w = w;
		this.h = h;
		this.previewHeight = Math.clamp(h * 38 / 100, 48, 92);
	}

	void toTop() {
		this.scroll = 0.0F;
	}

	int starX() {
		return this.x + this.w - 17;
	}

	int starY() {
		return this.y + 3;
	}

	private int bodyTop() {
		return this.y + this.previewHeight + HEADER;
	}

	private int bodyHeight() {
		return this.y + this.h - this.bodyTop();
	}

	private float maxScroll() {
		return Math.max(0, this.contentHeight - this.bodyHeight());
	}

	boolean contains(final double mx, final double my) {
		return mx >= this.x && mx < this.x + this.w && my >= this.y && my < this.y + this.h;
	}

	void scrollBy(final double amount) {
		this.scroll = Math.clamp(this.scroll - (float)amount * 14.0F, 0.0F, this.maxScroll());
	}

	void draw(final GuiGraphicsExtractor g, final @Nullable Entry entry, final @Nullable SoulPreview preview, final float time) {
		this.stage(g, time);
		if (entry == null) {
			this.paragraph(g, Component.translatable("screen.soulshift.empty"), this.bodyTop() - 14, Theme.MUTED);
			return;
		}

		if (preview != null) {
			float centerX = this.x + this.w / 2.0F;
			float centerY = this.y + this.previewHeight / 2.0F;
			float yaw = (float)Math.atan((centerX - g.mouseX()) / 50.0F) * SoulPreview.MAX_YAW / 1.571F;
			float pitch = (float)Math.atan((g.mouseY() - centerY) / 60.0F) * 18.0F;
			preview.draw(g, this.x + 4, this.y + 5, this.x + this.w - 4, this.y + this.previewHeight - 5, yaw, pitch, 0.9F, !entry.unlocked());
		}

		g.nextStratum();
		int center = this.x + this.w / 2;
		int nameY = this.y + this.previewHeight + 3;
		SoulBook.Soul soul = entry.soul();
		if (soul == null) {
			g.centeredText(this.font, Component.translatable("screen.soulshift.unknown"), center, nameY, Theme.MUTED);
			this.paragraph(g, Component.translatable("screen.soulshift.locked.hint"), nameY + 14, Theme.MUTED);
			return;
		}

		g.centeredText(this.font, Theme.fit(this.font, entry.form().name(), this.w - 4), center, nameY, Theme.TEXT);
		this.mastery(g, soul, nameY + 11);
		int top = this.bodyTop();
		int height = this.bodyHeight();
		this.tooltip = null;
		this.scroll = Math.clamp(this.scroll, 0.0F, this.maxScroll());
		g.fill(this.x, top - 1, this.x + this.w, top, Theme.SOUL_DARK);
		g.enableScissor(this.x, top, this.x + this.w, top + height);
		int start = top + 4 - Math.round(this.scroll);
		int end = this.body(g, entry.form(), soul.mastery(), start);
		g.disableScissor();
		this.contentHeight = end - start + 6;
		float max = this.maxScroll();
		if (max > 0.0F) {
			int size = Math.max(10, height * height / this.contentHeight);
			int barTop = top + Math.round((height - size) * this.scroll / max);
			g.fill(this.x + this.w - 2, top, this.x + this.w, top + height, 0xFF0B2227);
			g.fill(this.x + this.w - 2, barTop, this.x + this.w, barTop + size, Theme.SOUL_DIM);
			if (this.scroll < max) {
				g.fillGradient(this.x, top + height - 10, this.x + this.w - 2, top + height, 0x00050F13, 0xF0050F13);
			}
		}

		if (this.tooltip != null && g.mouseY() >= top && g.mouseY() < top + height) {
			List<FormattedCharSequence> lines = new ArrayList<>();
			for (Component part : this.tooltip) {
				lines.addAll(this.font.split(part, 170));
			}

			g.setTooltipForNextFrame(this.font, lines, g.mouseX(), g.mouseY());
		}
	}

	/** Dark stage with soul light rising from the floor. */
	private void stage(final GuiGraphicsExtractor g, final float time) {
		int bottom = this.y + this.previewHeight;
		g.fill(this.x, this.y, this.x + this.w, bottom, Theme.EDGE);
		g.fillGradient(this.x + 1, this.y + 1, this.x + this.w - 1, bottom - 1, 0xFF030A0E, 0xFF0E3C42);
		Theme.specks(g, this.x + 2, this.y + 2, this.w - 4, this.previewHeight - 4, 130, time);
		for (int i = 0; i < 14; i++) {
			float life = (time * (0.006F + i % 4 * 0.0016F) + i * 0.37F) % 1.0F;
			int px = this.x + 4 + Math.floorMod(i * 53 + (int)(3.0 * Math.sin(time * 0.06F + i)), this.w - 8);
			int py = bottom - 3 - (int)(life * (this.previewHeight - 8));
			int color = ARGB.color((int)(170 * (1.0F - life)), 0x5FF5E8);
			g.fill(px, py, px + 1, py + 2, color);
		}
	}

	private void mastery(final GuiGraphicsExtractor g, final SoulBook.Soul soul, final int top) {
		int goal = soul.nextGoal();
		Component text = goal == 0
			? Component.translatable("screen.soulshift.mastery.max", soul.kills())
			: Component.translatable("screen.soulshift.mastery.next", soul.kills(), goal, ROMAN[soul.mastery()]);
		FormattedCharSequence line = Theme.fit(this.font, text, this.w - 28);
		int width = 19 + 5 + this.font.width(line);
		int left = this.x + (this.w - width) / 2;
		Theme.pips(g, left, top + 2, soul.mastery());
		g.text(this.font, line, left + 24, top, Theme.MUTED, false);
	}

	private int body(final GuiGraphicsExtractor g, final Form form, final int mastery, int top) {
		top = this.stats(g, form, mastery, top);
		List<Ability> abilities = form.abilities();
		if (!abilities.isEmpty()) {
			top = this.heading(g, Component.translatable("screen.soulshift.abilities"), Theme.SOUL, top);
			for (int i = 0; i < abilities.size(); i++) {
				top = this.ability(g, abilities.get(i), i, mastery, top);
			}
		}

		top = this.traits(g, form, Trait.Kind.GOOD, "screen.soulshift.strengths", "+", Theme.GOOD, top);
		top = this.traits(g, form, Trait.Kind.MIXED, "screen.soulshift.mixed", "~", Theme.MIXED, top);
		top = this.traits(g, form, Trait.Kind.BAD, "screen.soulshift.weaknesses", "-", Theme.BAD, top);
		return this.changes(g, form, top);
	}

	private int heading(final GuiGraphicsExtractor g, final Component text, final int color, final int top) {
		g.text(this.font, text, this.x + 4, top + 2, color, false);
		int from = this.x + 8 + this.font.width(text);
		g.fill(from, top + 6, this.x + this.w - 6, top + 7, ARGB.color(90, color));
		return top + 13;
	}

	private int stats(final GuiGraphicsExtractor g, final Form form, final int mastery, final int top) {
		int bonus = mastery - 1;
		int half = (this.w - 6) / 2;
		double hearts = (form.health() + bonus * 2.0 - 20.0) / 2.0;
		this.stat(g, this.x + 3, top, half - 1, HEART, null, number(hearts, ""), hearts, "health");
		this.stat(g, this.x + 3 + half, top, half - 1, null, new ItemStack(Items.IRON_SWORD), number(form.damage() + bonus, ""), form.damage() + bonus, "damage");
		this.stat(g, this.x + 3, top + 13, half - 1, null, new ItemStack(Items.RABBIT_FOOT), number(form.speed() * 100.0, "%"), form.speed(), "speed");
		this.stat(g, this.x + 3 + half, top + 13, half - 1, ARMOR, null, number(form.armor(), ""), form.armor(), "armor");
		return top + 28;
	}

	private void stat(
		final GuiGraphicsExtractor g,
		final int left,
		final int top,
		final int width,
		final @Nullable Identifier sprite,
		final @Nullable ItemStack item,
		final String value,
		final double amount,
		final String name
	) {
		g.fill(left, top, left + width, top + 12, 0xFF081A1F);
		if (sprite != null) {
			g.blitSprite(GuiPipeline.TEXTURED, sprite, left + 2, top + 2, 9, 9);
		} else if (item != null) {
			g.pose().pushMatrix();
			g.pose().translate(left + 1.5F, top + 1.0F);
			g.pose().scale(0.625F, 0.625F);
			g.fakeItem(item, 0, 0);
			g.pose().popMatrix();
		}

		int color = amount > 0.0 ? Theme.GOOD : amount < 0.0 ? Theme.BAD : Theme.MUTED;
		g.text(this.font, value, left + 14, top + 2, color, false);
		this.hover(
			g, left, top, width, 12, Component.translatable("screen.soulshift.stat." + name), Component.translatable("screen.soulshift.stat." + name + ".desc", value)
		);
	}

	private static String number(final double amount, final String unit) {
		double rounded = Math.round(amount * 10.0) / 10.0;
		String text = rounded == Math.rint(rounded) ? Long.toString(Math.round(rounded)) : String.format(Locale.ROOT, "%.1f", rounded);
		return (rounded > 0.0 ? "+" : rounded == 0.0 ? "±" : "") + text + unit;
	}

	private int ability(final GuiGraphicsExtractor g, final Ability ability, final int slot, final int mastery, final int top) {
		int left = this.x + 4;
		List<FormattedCharSequence> lines = this.font.split(ability.description(), this.w - 12);
		int height = 20 + lines.size() * LINE;
		g.fill(this.x + 3, top, this.x + this.w - 4, top + height, 0xFF081A1F);
		g.fill(this.x + 3, top, this.x + 4, top + height, Theme.SOUL_DIM);
		g.fakeItem(new ItemStack(ability.icon()), left + 2, top + 1);
		MutableComponent info = Component.translatable("screen.soulshift.cooldown", seconds(ability.cooldownFor(mastery)));
		info.append(" · ").append(Keys.ability(slot).getTranslatedKeyMessage());
		int textWidth = this.w - 30;
		g.text(this.font, Theme.fit(this.font, ability.title(), textWidth), left + 21, top + 1, Theme.TEXT, false);
		g.text(this.font, Theme.fit(this.font, info, textWidth), left + 21, top + 10, Theme.SOUL_DIM, false);
		int line = top + 20;
		for (FormattedCharSequence text : lines) {
			g.text(this.font, text, left + 3, line, Theme.MUTED, false);
			line += LINE;
		}

		return top + height + 3;
	}

	private static String seconds(final int ticks) {
		double seconds = Math.round(ticks / 2.0) / 10.0;
		return seconds == Math.rint(seconds) ? Long.toString(Math.round(seconds)) : String.format(Locale.ROOT, "%.1f", seconds);
	}

	private int traits(final GuiGraphicsExtractor g, final Form form, final Trait.Kind kind, final String title, final String mark, final int color, int top) {
		List<Trait> traits = form.traits().stream().filter(trait -> trait.kind == kind).sorted().toList();
		if (traits.isEmpty()) {
			return top;
		}

		top = this.heading(g, Component.translatable(title), color, top);
		for (Trait trait : traits) {
			List<FormattedCharSequence> lines = this.font.split(trait.title(), this.w - 20);
			int height = lines.size() * LINE + 1;
			boolean hovered = this.hover(g, this.x + 3, top, this.w - 7, height, trait.title().copy().withColor(color), trait.description());
			if (hovered) {
				g.fill(this.x + 3, top, this.x + this.w - 4, top + height, 0xFF0F2F35);
			}

			g.text(this.font, mark, this.x + 6, top + 1, color, false);
			for (FormattedCharSequence text : lines) {
				g.text(this.font, text, this.x + 15, top + 1, hovered ? 0xFFFFFFFF : Theme.TEXT, false);
				top += LINE;
			}

			top++;
		}

		return top + 2;
	}

	/** What the world can turn this form into. Souls the player does not have stay a riddle. */
	private int changes(final GuiGraphicsExtractor g, final Form form, int top) {
		if (form.changes().isEmpty()) {
			return top;
		}

		top = this.heading(g, Component.translatable("screen.soulshift.changes"), Theme.SOUL, top);
		LocalPlayer player = Minecraft.getInstance().player;
		for (Change change : form.changes()) {
			Component into = change.into() == form.type()
				? Component.translatable("screen.soulshift.change.look")
				: player != null && SoulData.book(player).has(EntityType.getKey(change.into())) ? change.into().getDescription() : Component.translatable("screen.soulshift.unknown");
			List<FormattedCharSequence> lines = this.font.split(Component.translatable("screen.soulshift.change", change.cause().title(), into), this.w - 20);
			boolean hovered = this.hover(g, this.x + 3, top, this.w - 7, lines.size() * LINE + 1, change.cause().title().copy().withColor(Theme.SOUL), change.cause().description());
			g.text(this.font, ">", this.x + 6, top + 1, Theme.SOUL, false);
			for (FormattedCharSequence text : lines) {
				g.text(this.font, text, this.x + 15, top + 1, hovered ? 0xFFFFFFFF : Theme.TEXT, false);
				top += LINE;
			}

			top++;
		}

		return top + 2;
	}

	private boolean hover(final GuiGraphicsExtractor g, final int left, final int top, final int width, final int height, final Component title, final Component description) {
		int mx = g.mouseX();
		int my = g.mouseY();
		boolean inside = mx >= left && mx < left + width && my >= top && my < top + height && my >= this.bodyTop() && my < this.y + this.h;
		if (inside) {
			this.tooltip = List.of(title, description.copy().withColor(0xFFA9C6C7));
		}

		return inside;
	}

	private void paragraph(final GuiGraphicsExtractor g, final Component text, int top, final int color) {
		for (FormattedCharSequence line : this.font.split(text, this.w - 10)) {
			g.centeredText(this.font, line, this.x + this.w / 2, top, color);
			top += LINE;
		}
	}
}
