package dev.soulshift.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** Cooldowns in world game time, so client and server agree without counting. Index 0 and 1 are abilities, 2 is shifting. */
public record Timers(List<Timer> timers) {
	public static final int SHIFT = 2;
	public static final Timers NONE = new Timers(List.of(Timer.READY, Timer.READY, Timer.READY));
	public static final Codec<Timers> CODEC = Timer.CODEC.listOf(3, 3).xmap(Timers::new, Timers::timers);
	public static final StreamCodec<RegistryFriendlyByteBuf, Timers> STREAM_CODEC = Timer.STREAM_CODEC.apply(ByteBufCodecs.list(3)).map(Timers::new, Timers::timers);

	public record Timer(long readyAt, int length) {
		public static final Timer READY = new Timer(0L, 0);
		public static final Codec<Timer> CODEC = RecordCodecBuilder.create(
			i -> i.group(Codec.LONG.fieldOf("ready_at").forGetter(Timer::readyAt), Codec.INT.fieldOf("length").forGetter(Timer::length)).apply(i, Timer::new)
		);
		public static final StreamCodec<RegistryFriendlyByteBuf, Timer> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_LONG, Timer::readyAt, ByteBufCodecs.VAR_INT, Timer::length, Timer::new
		);
	}

	/** Ticks left, never more than the full length even when the world clock was changed. */
	public int remaining(final int slot, final long gameTime) {
		Timer timer = this.timers.get(slot);
		return (int)Math.clamp(timer.readyAt - gameTime, 0L, timer.length);
	}

	public int length(final int slot) {
		return this.timers.get(slot).length;
	}

	public Timers start(final int slot, final long gameTime, final int ticks) {
		List<Timer> copy = new ArrayList<>(this.timers);
		copy.set(slot, new Timer(gameTime + ticks, ticks));
		return new Timers(List.copyOf(copy));
	}
}
