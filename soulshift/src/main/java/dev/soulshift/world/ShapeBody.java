package dev.soulshift.world;

import dev.soulshift.Soulshift;
import dev.soulshift.data.ShapeState;
import dev.soulshift.data.SoulData;
import dev.soulshift.form.Form;
import dev.soulshift.form.Forms;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import org.jspecify.annotations.Nullable;

/**
 * The hidden mob behind a shifted player. It is never added to the world: it only lends its size, voice and looks.
 * Each side keeps its own one per player.
 */
public final class ShapeBody {
	/** Save keys that make one mob look different from another of the same type. */
	private static final List<String> LOOK_KEYS = List.of(
		"variant", "sound_variant", "Variant", "Color", "Sheared", "sheared", "Type", "type", "CollarColor", "MainGene", "HiddenGene", "RabbitType",
		"VillagerData", "weather_state", "Strength", "powered"
	);
	private static final int CUBE_SIZE = 1;
	/** Entities normally get an id when they enter the world, which a body never does. Reading a missing id throws. */
	private static final int NO_ID = -1;

	private ShapeBody() {
	}

	/** Implemented by every player. */
	public interface Holder {
		@Nullable LivingEntity soulshift$body();
	}

	/** The hidden mob of a shifted player, or null while human. */
	public static @Nullable LivingEntity of(final Player player) {
		return ((Holder)player).soulshift$body();
	}

	public static @Nullable LivingEntity create(final ShapeState shape, final Level level) {
		Form form = Forms.get(shape.form());
		return form == null ? null : create(form, shape.look(), level);
	}

	/** Builds a mob with the given look. Also used for the previews in the Soul Book. */
	public static @Nullable LivingEntity create(final Form form, final CompoundTag look, final Level level) {
		try {
			LivingEntity body = form.type().create(level, EntitySpawnReason.LOAD);
			if (body == null) {
				return null;
			}

			body.setId(NO_ID);
			CompoundTag tag = look.copy();
			tag.putInt("Size", CUBE_SIZE);
			try (ProblemReporter.ScopedCollector problems = new ProblemReporter.ScopedCollector(Soulshift.LOG)) {
				TagValueOutput defaults = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
				body.saveWithoutId(defaults);
				CompoundTag full = defaults.buildResult();
				full.merge(tag);
				body.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), full));
			}

			body.setSilent(true);
			body.noPhysics = true;
			if (body instanceof Mob mob) {
				mob.setNoAi(true);
			}

			return body;
		} catch (RuntimeException e) {
			Soulshift.LOG.warn("Could not create a body for {}", form.id(), e);
			return null;
		}
	}

	/** Copies the variant data (colour, breed, profession, ...) of a mob. */
	public static CompoundTag lookOf(final LivingEntity entity) {
		TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, entity.level().registryAccess());
		entity.saveWithoutId(output);
		CompoundTag full = output.buildResult();
		CompoundTag look = new CompoundTag();
		for (String key : LOOK_KEYS) {
			Tag value = full.get(key);
			if (value != null) {
				look.put(key, value.copy());
			}
		}

		return look;
	}

	/** Hitbox of a shifted player in the given pose, or null to keep the normal one. */
	public static @Nullable EntityDimensions dimensions(final Player player, final Pose pose) {
		LivingEntity body = of(player);
		Form form = SoulData.form(player);
		return body == null || form == null || pose == Pose.SLEEPING || pose == Pose.DYING ? null : dimensions(form, body, pose);
	}

	public static EntityDimensions dimensions(final Form form, final LivingEntity body, final Pose pose) {
		EntityDimensions full = body.getDimensions(Pose.STANDING);
		float width = Math.clamp(full.width(), 0.2F, form.maxWidth());
		float height = Math.clamp(full.height(), 0.2F, form.maxHeight());
		float eyes = Math.min(full.eyeHeight(), height * 0.95F);
		float squash = switch (pose) {
			case CROUCHING -> 0.85F;
			case SWIMMING, FALL_FLYING, SPIN_ATTACK -> Math.min(1.0F, Math.max(width, 0.6F) / height);
			default -> 1.0F;
		};
		return EntityDimensions.scalable(width, height * squash).withEyeHeight(Math.max(eyes * squash, 0.15F));
	}
}
