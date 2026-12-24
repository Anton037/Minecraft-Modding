package dev.soulshift.client.gui;

import dev.soulshift.Config;
import dev.soulshift.client.ClientOptions;
import dev.soulshift.net.ChangeRulesPayload;
import dev.soulshift.net.RulesPayload;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.jspecify.annotations.Nullable;

/** What the player sees, and the rules of the world for whoever may change them. */
public final class SettingsScreen extends PanelScreen {
	private static final int ROW = 20;
	private static final int VALUE_WIDTH = 64;
	private static final int STEP_WIDTH = 16;

	private interface Flag {
		boolean get(Config rules);
	}

	private record Row(String name, int y, @Nullable Supplier<Component> value) {
	}

	/** Buttons whose text or state follows the settings. */
	private record Live(SoulButton button, @Nullable Supplier<Component> label, BooleanSupplier active) {
	}

	private static boolean worldTab;

	private final List<Row> rows = new ArrayList<>();
	private final List<Live> live = new ArrayList<>();
	private @Nullable Config rules;
	private boolean editable;
	private int rowY;

	public SettingsScreen(final Screen parent) {
		super(parent, Component.translatable("settings.soulshift.title"));
		if (ClientPlayNetworking.canSend(ChangeRulesPayload.TYPE)) {
			ClientPlayNetworking.send(new ChangeRulesPayload(Optional.empty()));
		}
	}

	/** The server told us its rules. */
	public void receive(final RulesPayload payload) {
		this.rules = payload.rules();
		this.editable = payload.editable();
		this.update();
	}

	public void openTab(final boolean world) {
		worldTab = world;
		this.rebuildWidgets();
	}

	@Override
	protected void init() {
		super.init();
		this.rows.clear();
		this.live.clear();
		int x = this.left + MARGIN;
		int inner = this.panelWidth - MARGIN * 2;
		int half = (inner - 4) / 2;
		int y = this.top + TITLE_HEIGHT;
		this.addRenderableWidget(new SoulButton(x, y, half, BUTTON, Component.translatable("settings.soulshift.display"), null, () -> !worldTab, () -> this.openTab(false)));
		this.addRenderableWidget(new SoulButton(x + inner - half, y, half, BUTTON, Component.translatable("settings.soulshift.world"), null, () -> worldTab, () -> this.openTab(true)));
		this.rowY = y + BUTTON + 4;
		if (worldTab) {
			this.rule("soulBreak", c -> c.soulBreak, c -> c.soulBreak = !c.soulBreak);
			this.number("soulBreakCooldownSeconds", c -> c.soulBreakCooldownSeconds, (c, up) -> c.soulBreakCooldownSeconds += up ? 10 : -10);
			this.number("shiftCooldownSeconds", c -> c.shiftCooldownSeconds, (c, up) -> c.shiftCooldownSeconds += up ? 1 : -1);
			this.rule("sunburn", c -> c.sunburn, c -> c.sunburn = !c.sunburn);
			this.rule("transformations", c -> c.transformations, c -> c.transformations = !c.transformations);
			this.rule("mobsRespectForms", c -> c.mobsRespectForms, c -> c.mobsRespectForms = !c.mobsRespectForms);
			this.rule("flightCostsFood", c -> c.flightCostsFood, c -> c.flightCostsFood = !c.flightCostsFood);
			this.rule("abilitiesBreakBlocks", c -> c.abilitiesBreakBlocks, c -> c.abilitiesBreakBlocks = !c.abilitiesBreakBlocks);
		} else {
			this.option("abilityBar", () -> ClientOptions.get().abilityBar, () -> ClientOptions.get().abilityBar ^= true);
			this.option("abilityNames", () -> ClientOptions.get().abilityNames, () -> ClientOptions.get().abilityNames ^= true);
			this.option("hints", () -> ClientOptions.get().hints, () -> ClientOptions.get().hints ^= true);
		}

		int third = (inner - 8) / 3;
		int bottomY = this.bottom() - BUTTON;
		this.addRenderableWidget(new SoulButton(x, bottomY, third, BUTTON, Component.translatable("settings.soulshift.keys"), null, () -> false,
			() -> this.minecraft.gui.setScreen(new KeyBindsScreen(this, this.minecraft.options))));
		this.live(new SoulButton(x + third + 4, bottomY, third, BUTTON, Component.translatable("settings.soulshift.reset"), null, () -> false, this::resetTab), null, () -> !worldTab || this.mayEdit());
		this.addRenderableWidget(new SoulButton(x + inner - third, bottomY, third, BUTTON, Component.translatable("gui.done"), null, () -> false, this::onClose));
		this.update();
	}

	private boolean mayEdit() {
		return this.rules != null && this.editable;
	}

	private void live(final SoulButton button, final @Nullable Supplier<Component> label, final BooleanSupplier active) {
		this.live.add(new Live(this.addRenderableWidget(button), label, active));
	}

	private void update() {
		for (Live each : this.live) {
			each.button.active = each.active.getAsBoolean();
			if (each.label != null) {
				each.button.setMessage(each.label.get());
			}
		}
	}

	private int valueX() {
		return this.left + this.panelWidth - MARGIN - VALUE_WIDTH;
	}

	private void toggle(final String name, final Supplier<Component> value, final BooleanSupplier on, final BooleanSupplier active, final Runnable press) {
		SoulButton button = new SoulButton(this.valueX(), this.rowY, VALUE_WIDTH, BUTTON, value.get(), null, on, press);
		button.setTooltip(Tooltip.create(Component.translatable("settings.soulshift." + name + ".desc")));
		this.live(button, value, active);
		this.rows.add(new Row(name, this.rowY, null));
		this.rowY += ROW;
	}

	private static Component onOff(final boolean on) {
		return Component.translatable(on ? "options.on" : "options.off");
	}

	private void option(final String name, final BooleanSupplier on, final Runnable flip) {
		this.toggle(name, () -> onOff(on.getAsBoolean()), on, () -> true, () -> {
			flip.run();
			ClientOptions.save();
			this.update();
		});
	}

	private void rule(final String name, final Flag flag, final Consumer<Config> flip) {
		this.toggle(name, () -> this.rules == null ? Component.literal("...") : onOff(flag.get(this.rules)), () -> this.rules != null && flag.get(this.rules), this::mayEdit, () -> this.change(flip));
	}

	private interface Step {
		void go(Config rules, boolean up);
	}

	private void number(final String name, final ToIntFunction<Config> value, final Step step) {
		Tooltip tooltip = Tooltip.create(Component.translatable("settings.soulshift." + name + ".desc"));
		for (boolean up : new boolean[]{false, true}) {
			SoulButton button = new SoulButton(up ? this.valueX() + VALUE_WIDTH - STEP_WIDTH : this.valueX(), this.rowY, STEP_WIDTH, BUTTON, Component.literal(up ? "+" : "-"), null, () -> false,
				() -> this.change(c -> step.go(c, up)));
			button.setTooltip(tooltip);
			this.live(button, null, this::mayEdit);
		}

		this.rows.add(new Row(name, this.rowY, () -> this.rules == null ? Component.literal("...") : Component.translatable("screen.soulshift.cooldown", value.applyAsInt(this.rules))));
		this.rowY += ROW;
	}

	private void change(final Consumer<Config> edit) {
		if (this.mayEdit()) {
			Config changed = this.rules.copy();
			edit.accept(changed);
			this.send(changed);
		}
	}

	/** Shown at once; the server's answer has the last word. */
	private void send(final Config changed) {
		this.rules = changed.clamped();
		ClientPlayNetworking.send(new ChangeRulesPayload(Optional.of(this.rules)));
		this.update();
	}

	private void resetTab() {
		if (!worldTab) {
			ClientOptions.reset();
			this.update();
		} else if (this.mayEdit()) {
			this.send(new Config());
		}
	}

	@Override
	public void extractBackground(final GuiGraphicsExtractor g) {
		super.extractBackground(g);
		int x = this.left + MARGIN;
		for (Row row : this.rows) {
			Theme.well(g, x, row.y, this.panelWidth - MARGIN * 2 - VALUE_WIDTH - 3, BUTTON);
			Component label = Component.translatable("settings.soulshift." + row.name);
			g.text(this.font, Theme.fit(this.font, label, this.panelWidth - MARGIN * 2 - VALUE_WIDTH - 15), x + 6, row.y + 5, Theme.TEXT, false);
			if (row.value != null) {
				g.centeredText(this.font, row.value.get(), this.valueX() + VALUE_WIDTH / 2, row.y + 5, Theme.TEXT);
			}
		}

		if (worldTab && this.rules != null && !this.editable) {
			// Beside the title, because small windows have no room below the rows.
			int titleEnd = this.left + 21 + this.font.width(this.title) + 8;
			int right = this.left + this.panelWidth - 8;
			FormattedCharSequence note = Theme.fit(this.font, Component.translatable("settings.soulshift.read_only"), right - titleEnd);
			g.text(this.font, note, right - this.font.width(note), this.top + 7, Theme.MIXED, false);
		}
	}
}
