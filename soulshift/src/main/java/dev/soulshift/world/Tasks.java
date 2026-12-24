package dev.soulshift.world;

import dev.soulshift.data.ShapeState;
import dev.soulshift.data.SoulData;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Delayed and repeated steps of abilities. A task is dropped when the player dies, leaves or changes form. */
public final class Tasks {
	private static final List<Task> ACTIVE = new ArrayList<>();
	private static final List<Task> ADDED = new ArrayList<>();

	private Tasks() {
	}

	private static final class Task {
		private final ServerPlayer player;
		private final Identifier form;
		private final int duration;
		private final IntConsumer step;
		private int age;

		private Task(final ServerPlayer player, final Identifier form, final int duration, final IntConsumer step) {
			this.player = player;
			this.form = form;
			this.duration = duration;
			this.step = step;
		}
	}

	/** Runs once after a delay. */
	public static void later(final ServerPlayer player, final int delay, final Consumer<ServerPlayer> action) {
		each(player, delay, tick -> {
			if (tick == delay) {
				action.accept(player);
			}
		});
	}

	/** Runs every tick, with the tick number from 1 to {@code duration}. */
	public static void each(final ServerPlayer player, final int duration, final IntConsumer step) {
		ShapeState shape = SoulData.shape(player);
		if (shape != null) {
			ADDED.add(new Task(player, shape.form(), duration, step));
		}
	}

	public static void clear() {
		ACTIVE.clear();
		ADDED.clear();
	}

	static void tick(final MinecraftServer server) {
		ACTIVE.addAll(ADDED);
		ADDED.clear();
		ACTIVE.removeIf(task -> {
			ShapeState shape = SoulData.shape(task.player);
			if (task.player.isRemoved() || !task.player.isAlive() || shape == null || !shape.form().equals(task.form)) {
				return true;
			}

			task.step.accept(++task.age);
			return task.age >= task.duration;
		});
	}
}
