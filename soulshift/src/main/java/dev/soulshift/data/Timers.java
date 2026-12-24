package dev.soulshift.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Cooldowns in world game time, so client and server agree without counting. Named after the ability they belong to, so a
 * long one does not block the abilities of other forms.
 */
public record Timers(Map<String, Timer> timers) {
	/** Changing form. No ability has this id. */
	public static final String SHIFT = "shift";
	public static final Timers NONE = new Timers(Map.of());
	public static final Codec<Timers> CODEC = Codec.unboundedMap(Codec.STRING, Timer.CODEC).xmap(Timers::new, Timers::timers);
	public static final StreamCodec<RegistryFriendlyByteBuf, Timers> STREAM_CODEC = ByteBufCodecs.<RegistryFriendlyByteBuf, String, Timer, Map<String, Timer>>map(
			HashMap::new, ByteBufCodecs.STRING_UTF8, Timer.STREAM_CODEC
		)
		.map(Timers::new, Timers::timers);

	public Timers {
		timers = Map.copyOf(timers);
	}

	public record Timer(long readyAt, int length) {
		private static final Timer READY = new Timer(0L, 0);
		public static final Codec<Timer> CODEC = RecordCodecBuilder.create(
			i -> i.group(Codec.LONG.fieldOf("ready_at").forGetter(Timer::readyAt), Codec.INT.fieldOf("length").forGetter(Timer::length)).apply(i, Timer::new)
		);
		public static final StreamCodec<RegistryFriendlyByteBuf, Timer> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_LONG, Timer::readyAt, ByteBufCodecs.VAR_INT, Timer::length, Timer::new
		);

		/** Never more than the full length even when the world clock was changed. */
		private int remaining(final long gameTime) {
			return (int)Math.clamp(this.readyAt - gameTime, 0L, this.length);
		}
	}

	/** Ticks left. */
	public int remaining(final String name, final long gameTime) {
		return this.timers.getOrDefault(name, Timer.READY).remaining(gameTime);
	}

	public int length(final String name) {
		return this.timers.getOrDefault(name, Timer.READY).length;
	}

	public Timers start(final String name, final long gameTime, final int ticks) {
		Map<String, Timer> copy = new HashMap<>(this.timers);
		copy.values().removeIf(timer -> timer.remaining(gameTime) == 0);
		copy.put(name, new Timer(gameTime + ticks, ticks));
		return new Timers(copy);
	}
}
