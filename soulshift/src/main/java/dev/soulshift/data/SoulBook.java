package dev.soulshift.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/** Every soul a player has collected. Immutable; saved with the player and synced to that player only. */
public record SoulBook(Map<Identifier, Soul> souls, Optional<Identifier> lastForm) {
	private static final String CHARGED = "powered";
	public static final SoulBook EMPTY = new SoulBook(Map.of(), Optional.empty());
	public static final Codec<SoulBook> CODEC = RecordCodecBuilder.create(
		i -> i.group(
				Codec.unboundedMap(Identifier.CODEC, Soul.CODEC).fieldOf("souls").forGetter(SoulBook::souls),
				Identifier.CODEC.optionalFieldOf("last_form").forGetter(SoulBook::lastForm)
			)
			.apply(i, SoulBook::new)
	);
	public static final StreamCodec<RegistryFriendlyByteBuf, SoulBook> STREAM_CODEC = StreamCodec.composite(
		ByteBufCodecs.map(HashMap::new, Identifier.STREAM_CODEC, Soul.STREAM_CODEC),
		SoulBook::souls,
		ByteBufCodecs.optional(Identifier.STREAM_CODEC),
		SoulBook::lastForm,
		SoulBook::new
	);

	public SoulBook {
		souls = Map.copyOf(souls);
	}

	/** @param look the variant data of the last mob of this kind that was killed */
	public record Soul(int kills, boolean favorite, CompoundTag look) {
		public static final int MASTERY_2 = 5;
		public static final int MASTERY_3 = 15;
		public static final Codec<Soul> CODEC = RecordCodecBuilder.create(
			i -> i.group(
					Codec.INT.fieldOf("kills").forGetter(Soul::kills),
					Codec.BOOL.optionalFieldOf("favorite", false).forGetter(Soul::favorite),
					CompoundTag.CODEC.optionalFieldOf("look", new CompoundTag()).forGetter(Soul::look)
				)
				.apply(i, Soul::new)
		);
		public static final StreamCodec<RegistryFriendlyByteBuf, Soul> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, Soul::kills, ByteBufCodecs.BOOL, Soul::favorite, ByteBufCodecs.TRUSTED_COMPOUND_TAG, Soul::look, Soul::new
		);

		/** 1 to 3. */
		public int mastery() {
			return this.kills >= MASTERY_3 ? 3 : this.kills >= MASTERY_2 ? 2 : 1;
		}

		/** Kills needed for the next level, or 0 at the top. */
		public int nextGoal() {
			return this.kills >= MASTERY_3 ? 0 : this.kills >= MASTERY_2 ? MASTERY_3 : MASTERY_2;
		}
	}

	public @Nullable Soul get(final Identifier form) {
		return this.souls.get(form);
	}

	public boolean has(final Identifier form) {
		return this.souls.containsKey(form);
	}

	public SoulBook with(final Identifier form, final Soul soul) {
		Map<Identifier, Soul> copy = new HashMap<>(this.souls);
		copy.put(form, soul);
		return new SoulBook(copy, this.lastForm);
	}

	public SoulBook withKill(final Identifier form, final CompoundTag look) {
		Soul old = this.get(form);
		if (old == null) {
			return this.with(form, new Soul(1, false, look));
		}

		// A charged creeper is far too rare to be replaced by the next normal one.
		boolean keep = old.look.getBooleanOr(CHARGED, false);
		return this.with(form, new Soul(old.kills + 1, old.favorite, keep ? old.look : look));
	}

	public SoulBook withLast(final Identifier form) {
		return new SoulBook(this.souls, Optional.of(form));
	}
}
