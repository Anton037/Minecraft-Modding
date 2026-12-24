package dev.soulshift.client.gui;

import dev.soulshift.data.SoulBook;
import dev.soulshift.form.Form;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

/** Scrollable grid of forms, each with a live mob inside. */
final class SoulGrid extends AbstractWidget {
	record Entry(Form form, SoulBook.@Nullable Soul soul) {
		boolean unlocked() {
			return this.soul != null;
		}

		Component label() {
			return this.unlocked() ? this.form.name() : Component.translatable("screen.soulshift.unknown");
		}
	}

	interface Owner {
		@Nullable Identifier selected();

		@Nullable Identifier worn();

		void select(Entry entry);

		void use(Entry entry);
	}

	private static final int GAP = 2;
	private static final int IDEAL_CELL = 38;
	private static final int SCROLLBAR = 4;
	/** Building a mob takes a moment, so a few per frame are enough. */
	private static final int NEW_PREVIEWS_PER_FRAME = 6;

	private final Owner owner;
	private final Map<Identifier, SoulPreview> previews = new HashMap<>();
	private final Map<Identifier, CompoundTag> looks = new HashMap<>();
	private final Set<Identifier> visible = new HashSet<>();
	private List<Entry> entries = List.of();
	private float scroll;
	private float target;
	private boolean draggingBar;

	SoulGrid(final int x, final int y, final int w, final int h, final Owner owner) {
		super(x, y, w, h, Component.translatable("screen.soulshift.grid"));
		this.owner = owner;
	}

	void show(final List<Entry> entries) {
		this.entries = entries;
		this.target = Math.clamp(this.target, 0.0F, this.maxScroll());
	}

	void place(final int x, final int y, final int w, final int h) {
		this.setX(x);
		this.setY(y);
		this.setSize(w, h);
		this.target = Math.clamp(this.target, 0.0F, this.maxScroll());
	}

	void toTop() {
		this.target = 0.0F;
		this.scroll = 0.0F;
	}

	void tickPreviews(final @Nullable Identifier selected) {
		for (Identifier id : this.visible) {
			SoulPreview preview = this.previews.get(id);
			if (preview != null) {
				preview.tick();
			}
		}

		if (selected != null && !this.visible.contains(selected) && this.previews.get(selected) instanceof SoulPreview preview) {
			preview.tick();
		}
	}

	SoulPreview preview(final Entry entry) {
		Identifier id = entry.form().id();
		CompoundTag look = entry.soul() == null ? new CompoundTag() : entry.soul().look();
		if (!look.equals(this.looks.get(id))) {
			this.looks.put(id, look);
			this.previews.put(id, new SoulPreview(entry.form(), look));
		}

		return this.previews.get(id);
	}

	private boolean isReady(final Entry entry) {
		return this.previews.containsKey(entry.form().id());
	}

	private int columns() {
		return Math.max(2, (this.width - SCROLLBAR - 4 + GAP) / (IDEAL_CELL + GAP));
	}

	private int cellWidth() {
		return (this.width - SCROLLBAR - 4 - (this.columns() - 1) * GAP) / this.columns();
	}

	private int cellHeight() {
		return this.cellWidth() + 6;
	}

	private int contentHeight() {
		int rows = (this.entries.size() + this.columns() - 1) / this.columns();
		return rows * (this.cellHeight() + GAP) - GAP + 4;
	}

	private float maxScroll() {
		return Math.max(0, this.contentHeight() - this.height);
	}

	private int cellX(final int index) {
		return this.getX() + 2 + index % this.columns() * (this.cellWidth() + GAP);
	}

	private int cellY(final int index) {
		return this.getY() + 2 + index / this.columns() * (this.cellHeight() + GAP) - Math.round(this.scroll);
	}

	private int indexAt(final double mouseX, final double mouseY) {
		if (!this.isMouseOver(mouseX, mouseY)) {
			return -1;
		}

		int column = (int)Math.floor((mouseX - this.getX() - 2) / (this.cellWidth() + GAP));
		int row = (int)Math.floor((mouseY - this.getY() - 2 + Math.round(this.scroll)) / (this.cellHeight() + GAP));
		int index = row * this.columns() + column;
		return column < 0 || column >= this.columns() || row < 0 || index >= this.entries.size() ? -1 : index;
	}

	private int selectedIndex() {
		Identifier selected = this.owner.selected();
		for (int i = 0; i < this.entries.size(); i++) {
			if (this.entries.get(i).form().id().equals(selected)) {
				return i;
			}
		}

		return -1;
	}

	@Override
	protected void extractWidgetRenderState(final GuiGraphicsExtractor g) {
		this.scroll += (this.target - this.scroll) * 0.35F;
		if (Math.abs(this.target - this.scroll) < 0.5F) {
			this.scroll = this.target;
		}

		int x = this.getX();
		int y = this.getY();
		Font font = Minecraft.getInstance().font;
		Theme.well(g, x, y, this.width, this.height);
		this.visible.clear();
		int hovered = this.draggingBar ? -1 : this.indexAt(g.mouseX(), g.mouseY());
		g.enableScissor(x + 1, y + 1, x + this.width - 1, y + this.height - 1);
		int budget = NEW_PREVIEWS_PER_FRAME;
		for (int i = 0; i < this.entries.size(); i++) {
			int cy = this.cellY(i);
			if (cy + this.cellHeight() <= y || cy >= y + this.height) {
				continue;
			}

			Entry entry = this.entries.get(i);
			SoulPreview preview = null;
			if (this.isReady(entry) || budget-- > 0) {
				preview = this.preview(entry);
				this.visible.add(entry.form().id());
			}

			this.cell(g, entry, preview, this.cellX(i), cy, i == hovered);
		}

		g.disableScissor();
		if (this.entries.isEmpty()) {
			int line = y + this.height / 2 - 9;
			for (FormattedCharSequence text : font.split(Component.translatable("screen.soulshift.nothing"), this.width - 20)) {
				g.centeredText(font, text, x + this.width / 2, line, Theme.MUTED);
				line += 10;
			}
		}

		this.scrollbar(g);
		if (this.isFocused()) {
			g.outline(x, y, this.width, this.height, Theme.SOUL_DIM);
		}

		if (hovered >= 0) {
			g.setTooltipForNextFrame(font, this.entries.get(hovered).label(), g.mouseX(), g.mouseY());
			this.handleCursor(g);
		}
	}

	private void cell(final GuiGraphicsExtractor g, final Entry entry, final @Nullable SoulPreview preview, final int x, final int y, final boolean hovered) {
		int w = this.cellWidth();
		int h = this.cellHeight();
		Identifier id = entry.form().id();
		boolean selected = id.equals(this.owner.selected());
		boolean worn = id.equals(this.owner.worn());
		if (!entry.unlocked()) {
			g.fillGradient(x, y, x + w, y + h, hovered || selected ? 0xFF0B2025 : 0xFF061317, 0xFF040C0F);
		} else if (worn) {
			g.fillGradient(x, y, x + w, y + h, 0xFF14484D, 0xFF0A2529);
		} else {
			g.fillGradient(x, y, x + w, y + h, hovered || selected ? 0xFF143840 : Theme.CELL_TOP, hovered || selected ? 0xFF0B2228 : Theme.CELL_BOTTOM);
		}

		if (preview != null) {
			preview.draw(g, x + 2, y + 3, x + w - 2, y + h - 10, SoulPreview.REST_YAW, 0.0F, hovered && entry.unlocked() ? 1.0F : 0.92F, !entry.unlocked());
		}

		g.nextStratum();
		if (entry.soul() != null) {
			Theme.pips(g, x + (w - 19) / 2, y + h - 7, entry.soul().mastery());
			if (entry.soul().favorite()) {
				Theme.star(g, x + w - 9, y + 2, Theme.STAR);
			}
		} else {
			Font font = Minecraft.getInstance().font;
			g.centeredText(font, "???", x + w / 2, y + h - 9, Theme.FAINT);
		}

		if (worn) {
			Theme.soul(g, x + 2, y + 2, Theme.SOUL);
		}

		if (selected) {
			g.outline(x, y, w, h, Theme.SOUL);
		} else if (hovered || worn) {
			g.outline(x, y, w, h, Theme.SOUL_DIM);
		}
	}

	private void scrollbar(final GuiGraphicsExtractor g) {
		float max = this.maxScroll();
		if (max > 0.0F) {
			int track = this.height - 4;
			int size = Math.max(14, track * this.height / this.contentHeight());
			int top = this.getY() + 2 + Math.round((track - size) * this.scroll / max);
			int left = this.getRight() - SCROLLBAR;
			g.fill(left, this.getY() + 2, left + 2, this.getBottom() - 2, 0xFF0B2227);
			g.fill(left, top, left + 2, top + size, this.draggingBar ? Theme.SOUL : Theme.SOUL_DIM);
		}
	}

	private void scrollToMouse(final double mouseY) {
		this.target = Math.clamp((float)((mouseY - this.getY() - 8.0) / (this.height - 16.0)) * this.maxScroll(), 0.0F, this.maxScroll());
		this.scroll = this.target;
	}

	@Override
	public void onClick(final MouseButtonEvent event, final boolean doubleClick) {
		if (event.x() >= this.getRight() - SCROLLBAR - 2 && this.maxScroll() > 0.0F) {
			this.draggingBar = true;
			this.scrollToMouse(event.y());
			return;
		}

		int index = this.indexAt(event.x(), event.y());
		if (index >= 0) {
			Entry entry = this.entries.get(index);
			boolean again = entry.form().id().equals(this.owner.selected());
			this.owner.select(entry);
			super.playDownSound(Minecraft.getInstance().getSoundManager());
			if (doubleClick && again) {
				this.owner.use(entry);
			}
		}
	}

	/** Only a click on a cell makes a sound. */
	@Override
	public void playDownSound(final SoundManager soundManager) {
	}

	@Override
	protected void onDrag(final MouseButtonEvent event, final double dx, final double dy) {
		if (this.draggingBar) {
			this.scrollToMouse(event.y());
		}
	}

	@Override
	public void onRelease(final MouseButtonEvent event) {
		this.draggingBar = false;
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		this.target = Math.clamp(this.target - (float)scrollY * (this.cellHeight() + GAP) * 0.75F, 0.0F, this.maxScroll());
		return true;
	}

	boolean isEmpty() {
		return this.entries.isEmpty();
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (this.entries.isEmpty()) {
			return false;
		}

		int index = this.selectedIndex();
		if (event.isSelection() && index >= 0) {
			this.owner.use(this.entries.get(index));
			return true;
		}

		int step = event.isLeft() ? -1 : event.isRight() ? 1 : event.isUp() ? -this.columns() : event.isDown() ? this.columns() : 0;
		if (step == 0) {
			return false;
		}

		int next = index < 0 ? 0 : index + step;
		if (next >= 0 && next < this.entries.size()) {
			this.owner.select(this.entries.get(next));
			this.reveal(next);
			this.setMessage(Component.translatable("screen.soulshift.grid.narration", this.entries.get(next).label(), next + 1, this.entries.size()));
		}

		return true;
	}

	private void reveal(final int index) {
		int top = index / this.columns() * (this.cellHeight() + GAP);
		this.target = Math.clamp(this.target, Math.max(0.0F, top + this.cellHeight() + 4.0F - this.height), top);
	}

	void revealSelected() {
		int index = this.selectedIndex();
		if (index >= 0) {
			this.reveal(index);
			this.target = Math.clamp(this.target, 0.0F, this.maxScroll());
			this.scroll = this.target;
		}
	}

	@Override
	protected void updateWidgetNarration(final NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, this.createNarrationMessage());
		output.add(NarratedElementType.USAGE, Component.translatable("screen.soulshift.grid.usage"));
	}
}
