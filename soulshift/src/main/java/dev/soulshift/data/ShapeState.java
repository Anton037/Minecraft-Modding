package dev.soulshift.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/** The form a player is wearing right now. Absent while human. Synced to everybody. */
public record ShapeState(Identifier form, CompoundTag look, int mastery) {
	public static final Codec<ShapeState> CODEC = RecordCodecBuilder.create(
		i -> i.group(
				Identifier.CODEC.fieldOf("form").forGetter(ShapeState::form),
				CompoundTag.CODEC.optionalFieldOf("look", new CompoundTag()).forGetter(ShapeState::look),
				Codec.INT.optionalFieldOf("mastery", 1).forGetter(ShapeState::mastery)
			)
			.apply(i, ShapeState::new)
	);
	public static final StreamCodec<RegistryFriendlyByteBuf, ShapeState> STREAM_CODEC = StreamCodec.composite(
		Identifier.STREAM_CODEC, ShapeState::form, ByteBufCodecs.TRUSTED_COMPOUND_TAG, ShapeState::look, ByteBufCodecs.VAR_INT, ShapeState::mastery, ShapeState::new
	);
}
