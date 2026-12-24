package dev.soulshift.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.soulshift.client.Keys;
import dev.soulshift.client.gui.SoulBookScreen;
import dev.soulshift.data.SoulData;
import dev.soulshift.form.Form;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Plays the mod like a person would, with a real client that moves for real. */
@SuppressWarnings("UnstableApiUsage")
public final class SoulshiftPlayTests implements FabricClientGameTest {
	private final List<String> problems = new ArrayList<>();
	private ClientGameTestContext context;
	private TestSingleplayerContext world;

	@Override
	public void runTest(final ClientGameTestContext context) {
		this.context = context;
		context.getInput().resizeWindow(1280, 720);
		context.runOnClient(client -> client.options.guiScale().set(2));
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			this.world = singleplayer;
			singleplayer.getConnection().waitForChunksRender();
			this.command("time set 5000");
			this.command("gamerule spawn_mobs false");
			this.command("gamemode survival @a");
			this.command("difficulty normal");
			this.firstSoul();
			this.movement();
			this.flight();
			this.breaking();
		}

		if (!this.problems.isEmpty()) {
			throw new AssertionError(String.join("; ", this.problems));
		}
	}

	private void check(final boolean ok, final String what) {
		System.out.println("PLAY " + (ok ? "ok   " : "FAIL ") + what);
		if (!ok) {
			this.problems.add(what);
		}
	}

	private void command(final String command) {
		this.world.getServer().runCommand(command);
	}

	private <T> T ask(final Function<ServerPlayer, T> question) {
		return this.world.getServer().computeOnServer(server -> question.apply(server.getPlayerList().getPlayers().getFirst()));
	}

	private void settle(final int ticks) {
		this.world.getConnection().waitForServerboundPackets();
		this.context.waitTicks(1);
		this.world.getConnection().waitForClientboundPackets();
		this.context.waitTicks(ticks);
	}

	private void shot(final String name) {
		this.context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1280, 720));
	}

	private void firstSoul() {
		this.command("tp @a 0 -60 0 0 10");
		this.command("item replace entity @a weapon.mainhand with diamond_sword");
		this.command("summon zombie 0 -60 2 {NoAI:1b,Health:3f}");
		this.settle(20);
		this.context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
		this.settle(12);
		this.shot("play_1_first_soul");
		Identifier zombie = Identifier.withDefaultNamespace("zombie");
		this.check(this.ask(player -> SoulData.book(player).has(zombie)), "killing a zombie with the sword gives its soul");
		this.context.getInput().pressKey(Keys.BOOK);
		this.context.waitForScreen(SoulBookScreen.class);
		this.context.waitTicks(20);
		this.shot("play_2_book");
		this.context.runOnClient(client -> ((SoulBookScreen)client.gui.screen()).choose(zombie));
		this.context.getInput().pressKey(InputConstants.KEY_RETURN);
		this.settle(5);
		Form form = this.ask(SoulData::form);
		this.check(form != null && form.id().equals(zombie), "Enter in the Soul Book shifts into the chosen form");
		this.context.setScreen(() -> null);
		this.context.waitTicks(30);
		this.check(this.ask(ServerPlayer::isOnFire), "the zombie form burns in the sun");
		this.shot("play_3_burning");
		this.command("time set 18000");
		this.command("effect give @a fire_resistance 30 0 true");
		this.command("damage @p 8 minecraft:generic");
		this.settle(5);
		float hurt = this.ask(ServerPlayer::getHealth);
		this.command("effect give @a poison 6 3");
		this.settle(80);
		float healed = this.ask(ServerPlayer::getHealth);
		this.check(healed > hurt, "poison heals the zombie form (" + hurt + " to " + healed + ")");
		this.command("time set 5000");
	}

	private void become(final String form) {
		this.command("effect clear @a");
		this.command("soulshift human @p");
		this.command("tp @a 0 -60 0 0 0");
		this.settle(5);
		this.command("soulshift shift @p minecraft:" + form);
		this.command("effect give @a fire_resistance 60 0 true");
		this.settle(10);
		this.world.getServer().runOnServer(server -> server.getPlayerList().getPlayers().forEach(player -> player.setHealth(player.getMaxHealth())));
		this.settle(5);
	}

	/** Presses an ability key and watches how far the player really gets, seen by the server. */
	private void moves(final String form, final int slot, final double forward, final double up) {
		this.become(form);
		Vec3 start = this.ask(ServerPlayer::position);
		this.context.getInput().pressKey(Keys.ability(slot));
		double highest = 0.0;
		double farthest = 0.0;
		for (int i = 0; i < 40; i++) {
			this.context.waitTicks(1);
			Vec3 now = this.ask(ServerPlayer::position);
			highest = Math.max(highest, now.y - start.y);
			farthest = Math.max(farthest, now.subtract(start).horizontalDistance());
		}

		this.check(
			highest >= up && farthest >= forward,
			String.format(Locale.ROOT, "%s ability %d: %.1f blocks far, %.1f high (wanted %.1f, %.1f)", form, slot + 1, farthest, highest, forward, up)
		);
	}

	private void movement() {
		this.moves("spider", 0, 4.0, 0.5);
		this.moves("rabbit", 0, 3.0, 3.0);
		this.moves("frog", 1, 5.0, 1.5);
		this.moves("goat", 0, 4.0, 0.0);
		this.moves("camel", 0, 5.0, 0.8);
		this.moves("breeze", 1, 4.0, 3.0);
		this.moves("chicken", 0, 1.0, 2.0);
		this.moves("slime", 0, 2.0, 2.0);
		this.moves("ravager", 1, 4.0, 0.0);
		this.moves("cod", 0, 0.5, 0.3);

		this.command("setblock 0 -60 14 minecraft:stone");
		this.command("fill -3 -60 14 3 -56 14 minecraft:stone");
		this.moves("enderman", 0, 10.0, 0.0);
		this.command("fill -3 -60 14 3 -56 14 minecraft:air");
		this.command("fill -3 -60 4 3 -56 4 minecraft:stone");
		this.moves("vex", 0, 6.0, 0.0);
		this.command("fill -3 -60 4 3 -56 4 minecraft:air");

		this.command("summon pig 0 -60 3 {NoAI:1b}");
		this.become("creeper");
		this.context.getInput().pressKey(Keys.ability(0));
		this.settle(50);
		this.check(this.ask(player -> player.level().getEntitiesOfClass(net.minecraft.world.entity.animal.pig.Pig.class, player.getBoundingBox().inflate(6.0)).isEmpty()), "the creeper blast kills a pig three blocks away");
		this.check(this.ask(player -> player.isAlive() && SoulData.form(player) != null && player.getHealth() <= 5.0F), "the creeper survives with little health");
		this.shot("play_4_creeper_crater");
		this.command("fill -8 -60 -8 8 -58 8 minecraft:air");
		this.command("fill -8 -64 -8 8 -61 8 minecraft:grass_block");

		// a wall to climb
		this.command("fill -3 -60 2 3 -52 2 minecraft:stone");
		this.become("spider");
		this.context.getInput().holdKeyFor(options -> options.keyUp, 50);
		double height = this.ask(player -> player.getY() + 60.0);
		this.check(height > 4.0, String.format(Locale.ROOT, "the spider form climbs walls (%.1f blocks)", height));
		this.command("fill -3 -60 2 3 -52 2 minecraft:air");
	}

	private void flight() {
		for (String form : List.of("bat", "blaze", "ender_dragon")) {
			this.become(form);
			this.context.getInput().holdKeyFor(options -> options.keyJump, 1);
			this.context.waitTicks(2);
			this.context.getInput().holdKeyFor(options -> options.keyJump, 1);
			this.context.waitTicks(1);
			this.context.getInput().holdKeyFor(options -> options.keyJump, 30);
			this.settle(20);
			double height = this.ask(player -> player.getY() + 60.0);
			this.check(this.ask(player -> player.getAbilities().flying) && height > 2.0, String.format(Locale.ROOT, "the %s form flies (%.1f blocks up)", form, height));
		}

		this.command("soulshift shift @p minecraft:parrot");
		this.settle(15);
		this.check(this.ask(player -> player.getAbilities().flying), "changing from one flying form to another keeps flying");
	}

	private void breaking() {
		this.become("ghast");
		this.command("tp @a 0 -19 0");
		this.settle(2);
		this.command("damage @p 1000 minecraft:generic");
		this.settle(3);
		this.shot("play_5_soul_break");
		this.context.waitTicks(300);
		this.settle(3);
		this.check(this.ask(player -> player.isAlive() && SoulData.shape(player) == null), "a form that breaks 40 blocks up does not kill the human");
		this.context.getInput().pressKey(Keys.BOOK);
		this.context.waitTicks(20);
		this.shot("play_6_locked_out");
		this.context.setScreen(() -> null);
	}
}
