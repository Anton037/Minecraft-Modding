package dev.soulshift.test;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.InputConstants;
import dev.soulshift.client.gui.SettingsScreen;
import dev.soulshift.client.gui.HintToast;
import dev.soulshift.client.gui.GuideScreen;
import dev.soulshift.Config;
import dev.soulshift.client.Keys;
import dev.soulshift.client.body.BodyRender;
import dev.soulshift.client.body.BodyView;
import dev.soulshift.client.gui.SoulBookScreen;
import dev.soulshift.data.ShapeState;
import dev.soulshift.data.SoulData;
import dev.soulshift.data.Timers;
import dev.soulshift.form.Form;
import dev.soulshift.form.Forms;
import dev.soulshift.net.BodyAnims;
import dev.soulshift.net.RulesPayload;
import dev.soulshift.net.SoulGainedPayload;
import dev.soulshift.world.ShapeManager;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.client.CameraType;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.monster.Creeper;

/** Drives the real client: takes the screenshots to look at and proves that every form can be shown. */
@SuppressWarnings("UnstableApiUsage")
public final class SoulshiftClientTests implements FabricClientGameTest {
	private static final int WIDTH = 1280;
	private static final int HEIGHT = 720;

	private ClientGameTestContext context;
	private TestSingleplayerContext world;

	@Override
	public void runTest(final ClientGameTestContext context) {
		this.context = context;
		context.getInput().resizeWindow(WIDTH, HEIGHT);
		context.runOnClient(client -> client.options.guiScale().set(2));
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			this.world = singleplayer;
			singleplayer.getConnection().waitForChunksRender();
			for (String command : List.of(
				"gamemode creative @a", "time set 5000", "effect give @a minecraft:fire_resistance infinite 0 true",
				"fill -6 -60 -14 6 -57 -10 minecraft:glass", "fill -5 -60 -13 5 -57 -11 minecraft:water", "tp @a 0 -60 0 0 0"
			)) {
				this.command(command);
			}

			this.book();
			this.menus();
			this.input();
			this.hud();
			this.context.runOnClient(client -> client.options.particles().set(ParticleStatus.MINIMAL));
			this.bodies();
			this.others();
			this.everyForm();
		}
	}

	private void command(final String command) {
		this.world.getServer().runCommand(command);
	}

	private void settle(final int ticks) {
		this.world.getConnection().waitForServerboundPackets();
		this.context.waitTicks(1);
		this.world.getConnection().waitForClientboundPackets();
		this.context.waitTicks(ticks);
	}

	private void shot(final String name) {
		this.context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(WIDTH, HEIGHT));
	}

	private void shift(final String form) {
		this.command("soulshift shift @p " + form);
		this.settle(12);
	}

	private void camera(final CameraType type) {
		this.context.runOnClient(client -> client.options.setCameraType(type));
	}

	private void anim(final int id) {
		this.world.getServer().runOnServer(server -> BodyAnims.send(player(server.getPlayerList().getPlayers()), id));
	}

	private static ServerPlayer player(final List<ServerPlayer> players) {
		return players.getFirst();
	}

	private void openBook() {
		this.context.getInput().pressKey(Keys.BOOK);
		this.context.waitForScreen(SoulBookScreen.class);
		this.context.waitTicks(25);
	}

	private void closeScreen() {
		this.context.setScreen(() -> null);
		this.context.waitTicks(2);
	}

	private void book() {
		this.command("soulshift unlock @p minecraft:zombie 3");
		this.command("soulshift unlock @p minecraft:cod 1");
		this.settle(3);
		this.openBook();
		this.shot("book_locked");
		this.closeScreen();

		this.world.getServer().runOnServer(server -> {
			for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
				Form form = Forms.of(type);
				if (form != null) {
					ShapeManager.unlock(player(server.getPlayerList().getPlayers()), form, 6);
				}
			}
		});
		this.command("soulshift unlock @p minecraft:zombie 3");
		this.command("soulshift unlock @p minecraft:creeper 15");
		this.settle(3);
		this.openBook();
		this.shot("book_all");
		int pages = 7;
		for (int page = 1; page <= pages; page++) {
			this.context.getInput().setCursorPos(400, 450);
			this.context.getInput().scroll(-4.0);
			this.context.waitTicks(20);
			this.shot("book_page_" + page);
		}

		for (String form : List.of("ender_dragon", "ghast", "cod", "bat", "zombie")) {
			this.selectInBook(form);
			this.shot("book_detail_" + form);
		}

		this.context.getInput().setCursorPos(1000, 520);
		this.context.getInput().scroll(-40.0);
		this.context.waitTicks(3);
		this.shot("book_detail_zombie_changes");

		this.context.runOnClient(client -> client.options.guiScale().set(4));
		this.context.runOnClient(client -> client.resizeGui());
		this.context.waitTicks(10);
		this.shot("book_scale4");
		this.context.runOnClient(client -> client.options.guiScale().set(3));
		this.context.runOnClient(client -> client.resizeGui());
		this.context.waitTicks(10);
		this.shot("book_scale3");
		this.context.runOnClient(client -> client.options.guiScale().set(2));
		this.context.runOnClient(client -> client.resizeGui());
		this.context.getInput().resizeWindow(640, 480);
		this.context.waitTicks(10);
		this.context.takeScreenshot(TestScreenshotOptions.of("book_smallest").disableCounterPrefix());
		this.context.getInput().resizeWindow(WIDTH, HEIGHT);
		this.closeScreen();
	}

	/** The guide and the settings, and one rule that is changed with the mouse. */
	private void menus() {
		this.shift("minecraft:zombie");
		this.openBook();
		for (GuideScreen.Page page : GuideScreen.Page.values()) {
			this.context.runOnClient(client -> {
				GuideScreen guide = new GuideScreen(client.gui.screen() instanceof SoulBookScreen book ? book : null);
				client.gui.setScreen(guide);
				guide.open(page);
			});
			this.context.waitTicks(5);
			this.shot("guide_" + page.name().toLowerCase(java.util.Locale.ROOT));
		}

		this.context.runOnClient(client -> {
			SettingsScreen settings = new SettingsScreen(null);
			client.gui.setScreen(settings);
			settings.openTab(false);
		});
		this.settle(5);
		this.shot("settings_display");
		this.context.runOnClient(client -> ((SettingsScreen)client.gui.screen()).openTab(true));
		this.settle(5);
		this.shot("settings_world");
		boolean before = this.world.getServer().computeOnServer(server -> Config.get().sunburn);
		int[] spot = this.context.computeOnClient(client -> {
			// the second switch: Soul Break, then sunburn
			var button = client.gui.screen().children().stream().filter(AbstractWidget.class::isInstance).map(AbstractWidget.class::cast)
				.filter(widget -> widget.getMessage().equals(Component.translatable("options.on")) || widget.getMessage().equals(Component.translatable("options.off")))
				.skip(1).findFirst().orElseThrow();
			return new int[]{(button.getX() + button.getWidth() / 2) * 2, (button.getY() + button.getHeight() / 2) * 2};
		});
		this.context.getInput().setCursorPos(spot[0], spot[1]);
		this.context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		this.settle(5);
		this.shot("settings_changed");
		if (this.world.getServer().computeOnServer(server -> Config.get().sunburn) == before) {
			throw new AssertionError("The settings menu did not change the rule");
		}

		this.context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		this.settle(5);
		if (this.world.getServer().computeOnServer(server -> Config.get().sunburn) != before) {
			throw new AssertionError("The settings menu did not change the rule back");
		}

		this.context.getInput().resizeWindow(640, 480);
		this.context.waitTicks(10);
		this.context.takeScreenshot(TestScreenshotOptions.of("settings_smallest").disableCounterPrefix());
		this.context.runOnClient(client -> ((SettingsScreen)client.gui.screen()).receive(new RulesPayload(new Config(), false)));
		this.context.waitTicks(3);
		this.context.takeScreenshot(TestScreenshotOptions.of("settings_read_only").disableCounterPrefix());
		this.context.runOnClient(client -> client.gui.setScreen(new GuideScreen(null)));
		this.context.waitTicks(10);
		this.context.takeScreenshot(TestScreenshotOptions.of("guide_smallest").disableCounterPrefix());
		this.context.getInput().resizeWindow(WIDTH, HEIGHT);
		this.closeScreen();
		this.shift("minecraft:skeleton");
		this.shot("hud_ability_names");
		this.context.runOnClient(client -> client.gui.toastManager().addToast(new HintToast(Component.translatable("hint.soulshift.first_soul"), Component.translatable("hint.soulshift.first_soul.text", Keys.BOOK.getTranslatedKeyMessage()))));
		this.settle(30);
		this.shot("hint");
		this.command("soulshift human @p");
		this.settle(70);
	}

	private void selectInBook(final String path) {
		this.context.runOnClient(client -> ((SoulBookScreen)client.gui.screen()).choose(Identifier.withDefaultNamespace(path)));
		this.context.waitTicks(10);
	}

	/** Uses the mod only through keys and mouse, as a player does. Positions are pixels in the 1280 x 720 window. */
	private void input() {
		TestInput input = this.context.getInput();
		this.openBook();
		input.setCursorPos(600, 170);
		input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		input.typeChars("creep");
		this.context.waitTicks(3);
		this.shot("book_search");
		input.setCursorPos(267, 247);
		input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		this.settle(5);
		this.expectForm("creeper", "double click");
		this.context.waitForScreen(null);

		this.context.waitTicks(70);
		input.holdShift();
		input.pressKey(Keys.BOOK);
		this.context.waitTicks(1);
		input.releaseShift();
		this.settle(5);
		this.expectForm(null, "Shift+V in a form");
		this.context.waitTicks(70);
		input.holdShift();
		input.pressKey(Keys.BOOK);
		this.context.waitTicks(1);
		input.releaseShift();
		this.settle(5);
		this.expectForm("creeper", "Shift+V as a human");

		this.context.waitTicks(70);
		this.openBook();
		this.selectInBook("creeper");
		input.setCursorPos(1040, 170);
		input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		this.settle(3);
		boolean favorite = this.world.getServer().computeOnServer(
			server -> SoulData.book(player(server.getPlayerList().getPlayers())).souls().get(Identifier.withDefaultNamespace("creeper")).favorite()
		);
		if (!favorite) {
			throw new AssertionError("The star did not make a favourite");
		}

		input.setCursorPos(278, 169);
		input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		this.context.waitTicks(5);
		this.shot("book_favorites_current");
		input.setCursorPos(883, 580);
		input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		this.settle(5);
		this.expectForm(null, "Become human");
		this.closeScreen();
	}

	private void expectForm(final String path, final String action) {
		String worn = this.world.getServer().computeOnServer(server -> {
			Form form = SoulData.form(player(server.getPlayerList().getPlayers()));
			return form == null ? null : form.id().getPath();
		});
		if (!Objects.equals(worn, path)) {
			throw new AssertionError(action + ": expected form " + path + " but it is " + worn);
		}
	}

	private void hud() {
		this.shift("minecraft:zombie");
		this.context.waitTicks(5);
		this.context.getInput().pressKey(Keys.ability(0));
		this.settle(3);
		this.world.getServer().runOnServer(server -> {
			ServerPlayer player = player(server.getPlayerList().getPlayers());
			long now = player.level().getGameTime();
			player.setAttached(SoulData.TIMERS, SoulData.timers(player).start("devour", now, 200).start(Timers.SHIFT, now, 1200));
		});
		this.settle(60);
		this.shot("hud_first_person_zombie_arm");
		this.camera(CameraType.THIRD_PERSON_BACK);
		this.context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		this.context.waitTicks(3);
		this.shot("hud_third_person_swing");
		this.camera(CameraType.FIRST_PERSON);
		this.context.setScreen(() -> null);
		this.command("time set 18000");
		this.command("gamemode survival @a");
		for (String form : List.of("zombie", "horse", "cod", "ender_dragon")) {
			this.shift("minecraft:" + form);
			this.context.runOnClient(client -> client.gui.setScreen(new InventoryScreen(client.player)));
			this.context.waitTicks(3);
			this.shot("inventory_" + form);
			this.closeScreen();
		}

		this.command("time set 5000");
		this.command("gamemode creative @a");
		this.shift("minecraft:zombie");
		this.command("item replace entity @a weapon.offhand with shield");
		this.context.runOnClient(client -> {
			client.options.mainHand().set(HumanoidArm.LEFT);
			client.options.broadcastOptions();
		});
		this.settle(10);
		this.shot("hud_left_handed");
		this.context.runOnClient(client -> {
			client.options.mainHand().set(HumanoidArm.RIGHT);
			client.options.broadcastOptions();
		});
		this.command("clear @a");
		this.world.getServer().runOnServer(server -> {
			ServerPlayer player = player(server.getPlayerList().getPlayers());
			ServerPlayNetworking.send(player, new SoulGainedPayload(Identifier.withDefaultNamespace("zombie"), true, 1));
			ServerPlayNetworking.send(player, new SoulGainedPayload(Identifier.withDefaultNamespace("creeper"), false, 2));
		});
		this.settle(30);
		this.shot("toasts");
		for (String form : List.of("skeleton", "wolf", "iron_golem", "enderman", "vindicator", "horse", "spider", "chicken")) {
			this.shift("minecraft:" + form);
			this.shot("arm_" + form);
		}
	}

	private void bodies() {
		this.camera(CameraType.THIRD_PERSON_FRONT);
		this.context.getInput().lookAt(25.0F, -14.0F);
		for (String form : List.of("zombie", "creeper", "enderman", "spider", "chicken", "iron_golem", "horse", "slime", "ghast", "ender_dragon", "vindicator", "wolf")) {
			this.shift("minecraft:" + form);
			this.shot("body_" + form);
		}

		this.shift("minecraft:creeper");
		this.anim(BodyAnims.SWELL);
		float swell = 0.0F;
		for (int tick = 0; tick < 25; tick++) {
			this.context.waitTicks(1);
			float now = this.context.computeOnClient(client -> BodyView.of(client.player).body(client.player) instanceof Creeper creeper ? creeper.getSwelling(1.0F) : 0.0F);
			if (now > 0.6F && swell <= 0.6F) {
				this.shot("anim_creeper_swell");
			}

			swell = Math.max(swell, now);
		}

		if (swell <= 0.6F) {
			throw new AssertionError("The creeper only swelled to " + swell);
		}
		this.shift("minecraft:zombie");
		this.anim(BodyAnims.SHAKE);
		this.settle(3);
		if (!this.context.computeOnClient(client -> BodyView.of(client.player).body(client.player).isFullyFrozen())) {
			throw new AssertionError("A zombie that is about to turn does not shiver");
		}

		this.settle(40);
		if (this.context.computeOnClient(client -> BodyView.of(client.player).body(client.player).isFullyFrozen())) {
			throw new AssertionError("The zombie never stops shivering");
		}

		this.shift("minecraft:evoker");
		this.anim(BodyAnims.CAST);
		this.settle(8);
		this.shot("anim_evoker_cast");
		this.shift("minecraft:armadillo");
		this.anim(BodyAnims.HIDE);
		this.settle(25);
		this.shot("anim_armadillo_hide");
		this.anim(BodyAnims.UNHIDE);

		this.command("tp @a 0 -54 6 25 -14");
		this.settle(2);
		this.context.runOnClient(client -> {
			client.player.getAbilities().flying = true;
			client.player.onUpdateAbilities();
		});
		for (String form : List.of("bat", "parrot", "phantom")) {
			this.shift("minecraft:" + form);
			this.shot("fly_" + form);
		}

		this.command("effect give @a minecraft:night_vision infinite 0 true");
		this.command("tp @a 0 -59 -12 25 -14");
		for (String form : List.of("cod", "squid", "dolphin")) {
			this.shift("minecraft:" + form);
			this.context.waitTicks(20);
			this.shot("water_" + form);
		}

		this.context.runOnClient(client -> client.player.getAbilities().flying = false);
		this.context.getInput().holdKeyFor(options -> options.keySprint, 2);
		this.shift("minecraft:zombie");
		this.context.getInput().holdKey(options -> options.keyUp);
		this.context.getInput().holdKey(options -> options.keySprint);
		this.context.waitTicks(12);
		this.shot("water_zombie_swims");
		this.context.getInput().releaseKey(options -> options.keyUp);
		this.context.getInput().releaseKey(options -> options.keySprint);
		this.command("effect clear @a minecraft:night_vision");
		this.command("tp @a 0 -60 0 0 0");
	}

	/** Another shifted player with a name, echolocation, armor, and the steps of a morph. */
	private void others() {
		this.camera(CameraType.FIRST_PERSON);
		this.command("tp @a 0 -60 0 0 5");
		this.context.runOnClient(client -> {
			int x = -3;
			for (String form : List.of("zombie", "chicken", "enderman")) {
				RemotePlayer other = new RemotePlayer(client.level, new GameProfile(UUID.randomUUID(), "Other_" + form));
				other.setId(90000 + x);
				other.snapTo(x, -60.0, 7.0, 180.0F, 0.0F);
				other.setAttached(SoulData.SHAPE, new ShapeState(Identifier.withDefaultNamespace(form), new CompoundTag(), 1));
				client.level.addEntity(other);
				x += 3;
			}
		});
		this.context.waitTicks(12);
		this.shot("other_players");
		this.context.runOnClient(client -> {
			for (int x = -3; x <= 3; x += 3) {
				client.level.removeEntity(90000 + x, Entity.RemovalReason.DISCARDED);
			}
		});

		this.command("fill -4 -60 5 4 -57 5 stone");
		for (String mob : List.of("cow", "creeper", "villager")) {
			this.command("summon " + mob + " " + (mob.length() - 5) * 2 + " -60 8 {NoAI:1b}");
		}

		this.shift("minecraft:bat");
		this.context.waitTicks(10);
		this.shot("echolocation");
		this.command("kill @e[type=!player]");
		this.command("fill -4 -60 5 4 -57 5 air");

		this.camera(CameraType.THIRD_PERSON_FRONT);
		this.context.getInput().lookAt(25.0F, -14.0F);
		this.command("item replace entity @a armor.head with golden_helmet");
		this.command("item replace entity @a armor.chest with diamond_chestplate");
		this.command("item replace entity @a weapon.mainhand with diamond_sword");
		this.command("item replace entity @a weapon.offhand with shield");
		for (String form : List.of("zombie", "skeleton", "fox")) {
			this.shift("minecraft:" + form);
			this.shot("armed_" + form);
		}

		this.camera(CameraType.FIRST_PERSON);
		this.shot("armed_first_person");
		this.camera(CameraType.THIRD_PERSON_FRONT);
		this.command("clear @a");
		this.command("soulshift human @p");
		this.settle(12);
		this.command("soulshift shift @p minecraft:creeper");
		this.context.waitFor(client -> SoulData.form(client.player) != null);
		for (int step = 0; step < 5; step++) {
			this.shot("morph_" + step);
			this.context.waitTicks(2);
		}
	}

	/** Renders every form for some frames and fails if one of them had to be given up. */
	private void everyForm() {
		this.camera(CameraType.THIRD_PERSON_FRONT);
		this.context.getInput().lookAt(25.0F, -14.0F);
		List<String> missing = new ArrayList<>();
		for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
			Form form = Forms.of(type);
			if (form == null) {
				continue;
			}

			this.command("soulshift shift @p " + form.id());
			this.settle(11);
			boolean shown = this.context.computeOnClient(client -> SoulData.form(client.player) == form);
			if (!shown) {
				missing.add(form.id() + " was not worn");
			}

			this.context.takeScreenshot(TestScreenshotOptions.of("form_" + form.id().getPath()).disableCounterPrefix().withSize(320, 240));
		}

		this.command("soulshift human @p");
		this.settle(12);
		this.shot("human_again");
		this.context.computeOnClient(client -> BodyRender.failures()).forEach(type -> missing.add(EntityType.getKey(type) + " failed to render or tick"));
		if (!missing.isEmpty()) {
			throw new AssertionError("Forms with problems: " + missing);
		}
	}
}
