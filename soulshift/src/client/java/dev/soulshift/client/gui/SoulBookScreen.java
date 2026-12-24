package dev.soulshift.client.gui;

import dev.soulshift.client.Keys;
import dev.soulshift.client.gui.SoulGrid.Entry;
import dev.soulshift.data.ShapeState;
import dev.soulshift.data.SoulBook;
import dev.soulshift.data.SoulData;
import dev.soulshift.data.Timers;
import dev.soulshift.form.Form;
import dev.soulshift.form.Forms;
import dev.soulshift.net.FavoritePayload;
import dev.soulshift.net.ShiftPayload;
import dev.soulshift.world.ModSounds;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;

/** Shows every collected soul and turns the player into one of them. */
public final class SoulBookScreen extends Screen implements SoulGrid.Owner {
	private enum Filter {
		ALL(new ItemStack(Items.ECHO_SHARD)),
		FAVORITES(ItemStack.EMPTY),
		MONSTERS(new ItemStack(Items.ZOMBIE_HEAD)),
		ANIMALS(new ItemStack(Items.WHEAT)),
		WATER(new ItemStack(Items.HEART_OF_THE_SEA)),
		OTHER(new ItemStack(Items.EMERALD));

		private final ItemStack icon;

		Filter(final ItemStack icon) {
			this.icon = icon;
		}

		private Component title() {
			return Component.translatable("screen.soulshift.filter." + this.name().toLowerCase(Locale.ROOT));
		}

		private boolean accepts(final Entry entry) {
			return switch (this) {
				case ALL -> true;
				case FAVORITES -> entry.soul() != null && entry.soul().favorite();
				default -> kindOf(entry.form().type()) == this;
			};
		}

		private static Filter kindOf(final EntityType<?> type) {
			MobCategory category = type.getCategory();
			return switch (category) {
				case MONSTER -> MONSTERS;
				case CREATURE, AMBIENT -> ANIMALS;
				case AXOLOTLS, UNDERGROUND_WATER_CREATURE, WATER_CREATURE, WATER_AMBIENT -> WATER;
				default -> OTHER;
			};
		}
	}

	private static final int MAX_WIDTH = 432;
	private static final int MAX_HEIGHT = 250;
	private static final int MARGIN = 6;
	private static final int TITLE_HEIGHT = 20;
	private static final int TAB = 20;
	private static final int BUTTON = 18;

	/** Remembered between openings. */
	private static Filter filter = Filter.ALL;
	private static boolean showLocked = true;

	private final List<Form> forms = allForms();
	private int left;
	private int top;
	private int panelWidth;
	private int panelHeight;
	private int leftWidth;
	private SoulGrid grid;
	private DetailPane detail;
	private EditBox search;
	private SoulButton shift;
	private SoulButton star;
	private @Nullable Identifier selected;
	private @Nullable Entry entry;
	private @Nullable SoulBook shownBook;
	private int ticks;
	private boolean opened;

	public SoulBookScreen() {
		super(Component.translatable("screen.soulshift.title"));
	}

	/** Every form there is: hand-made ones in catalog order, then the rest. */
	private static List<Form> allForms() {
		Set<Form> all = new LinkedHashSet<>(Forms.catalog().values());
		for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
			Form form = Forms.of(type);
			if (form != null) {
				all.add(form);
			}
		}

		return List.copyOf(all);
	}

	private LocalPlayer player() {
		return this.minecraft.player;
	}

	@Override
	protected void init() {
		this.panelWidth = Math.min(this.width - 12, MAX_WIDTH);
		this.panelHeight = Math.min(this.height - 12, MAX_HEIGHT);
		this.left = (this.width - this.panelWidth) / 2;
		this.top = (this.height - this.panelHeight) / 2;
		int detailWidth = Math.clamp(this.panelWidth * 41 / 100, 128, 176);
		this.leftWidth = this.panelWidth - detailWidth - MARGIN * 3;
		int x = this.left + MARGIN;
		int y = this.top + TITLE_HEIGHT;
		int bottom = this.top + this.panelHeight - MARGIN;
		boolean narrow = this.leftWidth < 7 * TAB + 60;

		int menuX = this.left + 21 + this.font.width(this.title) + 7;
		Component guideTitle = Component.translatable("guide.soulshift.title");
		SoulButton guide = new SoulButton(menuX, this.top + 3, 15, 15, guideTitle, (g, ix, iy, lit) ->
			Theme.guide(g, ix + 4, iy + 4, lit ? Theme.SOUL : Theme.MUTED), () -> false, () -> this.minecraft.gui.setScreen(new GuideScreen(this)));
		guide.setTooltip(Tooltip.create(guideTitle));
		this.addRenderableWidget(guide);
		Component settingsTitle = Component.translatable("settings.soulshift.title");
		SoulButton settings = new SoulButton(menuX + 17, this.top + 3, 15, 15, settingsTitle, (g, ix, iy, lit) ->
			Theme.gear(g, ix + 4, iy + 4, lit ? Theme.SOUL : Theme.MUTED), () -> false, () -> this.minecraft.gui.setScreen(new SettingsScreen(this)));
		settings.setTooltip(Tooltip.create(settingsTitle));
		this.addRenderableWidget(settings);

		int tab = narrow ? Math.min(TAB, this.leftWidth / 7) : TAB;
		int tabX = x;
		for (Filter kind : Filter.values()) {
			SoulButton.Icon icon = kind == Filter.FAVORITES
				? (g, ix, iy, lit) -> Theme.star(g, ix + 5, iy + 4, lit ? Theme.STAR : 0xFF8A7434)
				: SoulButton.item(kind.icon);
			SoulButton button = new SoulButton(tabX, y, tab - 1, TAB - 1, kind.title(), icon, () -> filter == kind, () -> {
				filter = kind;
				this.grid.toTop();
				this.refresh();
			});
			button.setTooltip(Tooltip.create(kind.title()));
			this.addRenderableWidget(button);
			tabX += tab;
		}

		Component lockedTitle = Component.translatable("screen.soulshift.show_locked");
		SoulButton locked = new SoulButton(tabX, y, tab - 1, TAB - 1, lockedTitle, (g, ix, iy, lit) -> {
			g.centeredText(this.font, "?", ix + 8, iy + 4, lit ? Theme.SOUL : Theme.FAINT);
		}, () -> showLocked, () -> {
			showLocked = !showLocked;
			this.refresh();
		});
		locked.setTooltip(Tooltip.create(lockedTitle));
		this.addRenderableWidget(locked);

		String query = this.search == null ? "" : this.search.getValue();
		int searchX = narrow ? x : tabX + tab + 3;
		int searchY = narrow ? y + TAB + 1 : y;
		int searchWidth = narrow ? this.leftWidth : x + this.leftWidth - searchX;
		this.search = new EditBox(this.font, searchX + 5, searchY + 6, searchWidth - 8, 10, Component.translatable("screen.soulshift.search"));
		this.search.setBordered(false);
		this.search.setMaxLength(40);
		this.search.setTextColor(Theme.TEXT);
		this.search.setHint(Component.translatable("screen.soulshift.search").withColor(Theme.FAINT));
		this.search.setValue(query);
		this.search.setResponder(text -> {
			this.grid.toTop();
			this.refresh();
		});
		this.addRenderableWidget(this.search);

		int gridY = searchY + TAB + 2;
		if (this.grid == null) {
			this.grid = new SoulGrid(x, gridY, this.leftWidth, bottom - gridY, this);
			this.detail = new DetailPane(this.font);
		} else {
			this.grid.place(x, gridY, this.leftWidth, bottom - gridY);
		}

		this.addRenderableWidget(this.grid);
		int detailX = x + this.leftWidth + MARGIN;
		this.detail.place(detailX, y, detailWidth, bottom - BUTTON - 3 - y);
		this.shift = this.addRenderableWidget(
			new SoulButton(detailX, bottom - BUTTON, detailWidth, BUTTON, Component.translatable("screen.soulshift.shift"), null, () -> false, this::pressShift)
		);
		Component starTitle = Component.translatable("screen.soulshift.favorite");
		this.star = this.addRenderableWidget(
			new SoulButton(this.detail.starX(), this.detail.starY(), 14, 14, starTitle, (g, ix, iy, lit) ->
				Theme.star(g, ix + 5, iy + 4, this.isFavorite() ? Theme.STAR : lit ? Theme.MUTED : Theme.FAINT), () -> false, this::pressStar)
		);
		this.star.setTooltip(Tooltip.create(starTitle));

		if (this.selected == null) {
			ShapeState shape = SoulData.shape(this.player());
			this.selected = shape != null ? shape.form() : SoulData.book(this.player()).lastForm().orElse(null);
		}

		this.refresh();
		if (!this.opened && this.grid.isEmpty() && filter != Filter.ALL) {
			// The tab that was open last time may have nothing to show in this world.
			filter = Filter.ALL;
			this.refresh();
		}

		this.grid.revealSelected();
		if (!this.opened) {
			this.opened = true;
			this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(ModSounds.BOOK_OPEN), 1.0F, 0.8F));
		}
	}

	@Override
	protected void setInitialFocus() {
		this.setInitialFocus(this.grid);
	}

	/** Rebuilds the list after a change of the book, the filter or the search. */
	private void refresh() {
		SoulBook book = SoulData.book(this.player());
		this.shownBook = book;
		String query = this.search.getValue().strip().toLowerCase(Locale.ROOT);
		List<Entry> entries = new ArrayList<>();
		for (Form form : this.forms) {
			Entry candidate = new Entry(form, book.get(form.id()));
			boolean wanted = candidate.unlocked() ? form.name().getString().toLowerCase(Locale.ROOT).contains(query) : showLocked && query.isEmpty();
			if (wanted && filter.accepts(candidate)) {
				entries.add(candidate);
			}
		}

		entries.sort(Comparator.comparingInt(e -> e.soul() == null ? 2 : e.soul().favorite() ? 0 : 1));
		this.grid.show(entries);
		if (this.selected == null && !entries.isEmpty()) {
			this.selected = entries.getFirst().form().id();
		}

		Form form = this.selected == null ? null : Forms.get(this.selected);
		this.entry = form == null ? null : new Entry(form, book.get(form.id()));
		this.updateButtons();
	}

	private boolean isFavorite() {
		return this.entry != null && this.entry.soul() != null && this.entry.soul().favorite();
	}

	private int waitTicks() {
		LocalPlayer player = this.player();
		return player.isCreative() ? 0 : SoulData.timers(player).remaining(Timers.SHIFT, player.level().getGameTime());
	}

	private void updateButtons() {
		boolean unlocked = this.entry != null && this.entry.unlocked();
		this.star.setVisible(unlocked);
		this.star.active = unlocked;
		if (unlocked && this.entry.form().id().equals(this.worn())) {
			this.shift.active = true;
			this.shift.setMessage(Component.translatable("screen.soulshift.unshift"));
			return;
		}

		int wait = this.waitTicks();
		this.shift.active = unlocked && wait == 0;
		this.shift.setMessage(
			!unlocked
				? Component.translatable("screen.soulshift.locked")
				: wait > 0 ? Component.translatable("screen.soulshift.wait", (wait + 19) / 20) : Component.translatable("screen.soulshift.shift")
		);
	}

	private void pressShift() {
		if (this.entry != null) {
			this.use(this.entry);
		}
	}

	private void pressStar() {
		if (this.entry != null && this.entry.unlocked()) {
			ClientPlayNetworking.send(new FavoritePayload(this.entry.form().id()));
		}
	}

	@Override
	public @Nullable Identifier selected() {
		return this.selected;
	}

	@Override
	public @Nullable Identifier worn() {
		ShapeState shape = SoulData.shape(this.player());
		return shape == null ? null : shape.form();
	}

	@Override
	public void select(final Entry entry) {
		if (!entry.form().id().equals(this.selected)) {
			this.detail.toTop();
		}

		this.selected = entry.form().id();
		this.entry = entry;
		this.updateButtons();
	}

	/** Opens the page of a form and scrolls to it. */
	public void choose(final Identifier form) {
		this.selected = form;
		this.detail.toTop();
		this.refresh();
		this.grid.revealSelected();
	}

	/** Shifts into the form, or back when it is already worn. */
	@Override
	public void use(final Entry entry) {
		boolean worn = entry.form().id().equals(this.worn());
		if (entry.unlocked() && (worn || this.waitTicks() == 0)) {
			ClientPlayNetworking.send(new ShiftPayload(worn ? Optional.empty() : Optional.of(entry.form().id())));
			this.onClose();
		}
	}

	@Override
	public void tick() {
		if (this.player() == null) {
			this.onClose();
			return;
		}

		this.ticks++;
		if (SoulData.book(this.player()) != this.shownBook) {
			this.refresh();
		}

		this.updateButtons();
		this.grid.tickPreviews(this.selected);
	}

	@Override
	public void extractBackground(final GuiGraphicsExtractor g) {
		super.extractBackground(g);
		float time = this.ticks + g.partialTicks();
		Theme.panel(g, this.left, this.top, this.panelWidth, this.panelHeight);
		Theme.specks(g, this.left + 3, this.top + 3, this.panelWidth - 6, this.panelHeight - 6, 420, time);
		Theme.soul(g, this.left + 8, this.top + 5, Theme.mix(Theme.SOUL_DIM, Theme.SOUL, 0.5F + 0.5F * (float)Math.sin(time * 0.08F)));
		g.text(this.font, this.title, this.left + 21, this.top + 7, Theme.SOUL);

		int owned = 0;
		for (Form form : this.forms) {
			if (SoulData.book(this.player()).has(form.id())) {
				owned++;
			}
		}

		String count = owned + " / " + this.forms.size();
		int right = this.left + this.panelWidth - 8;
		g.text(this.font, count, right - this.font.width(count), this.top + 7, Theme.MUTED, false);
		int barWidth = Math.min(90, this.panelWidth / 4);
		Theme.bar(g, right - this.font.width(count) - 6 - barWidth, this.top + 8, barWidth, 6, (float)owned / this.forms.size());
		Theme.well(g, this.search.getX() - 5, this.search.getY() - 6, this.search.getWidth() + 8, TAB - 1);
		if (this.search.isFocused()) {
			g.outline(this.search.getX() - 5, this.search.getY() - 6, this.search.getWidth() + 8, TAB - 1, Theme.SOUL_DIM);
		}
	}

	@Override
	public void extractRenderState(final GuiGraphicsExtractor g) {
		SoulPreview preview = this.entry == null ? null : this.grid.preview(this.entry);
		this.detail.draw(g, this.entry, preview, this.ticks + g.partialTicks());
		g.nextStratum();
		super.extractRenderState(g);
	}

	@Override
	public boolean mouseScrolled(final double x, final double y, final double scrollX, final double scrollY) {
		if (this.detail.contains(x, y)) {
			this.detail.scrollBy(scrollY);
			return true;
		}

		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(final KeyEvent event) {
		if (!this.search.isFocused() && Keys.BOOK.matches(event)) {
			this.onClose();
			return true;
		}

		return super.keyPressed(event);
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
