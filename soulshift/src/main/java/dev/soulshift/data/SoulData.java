package dev.soulshift.data;

import dev.soulshift.Soulshift;
import dev.soulshift.form.Form;
import dev.soulshift.form.Forms;
import dev.soulshift.form.Trait;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

/** Access to everything Soulshift stores on a player. Works on both sides. */
public final class SoulData {
	private static final int BOOK_SYNC_LIMIT = 1 << 20;
	public static final AttachmentType<SoulBook> BOOK = AttachmentRegistry.create(
		Soulshift.id("soul_book"),
		b -> b.persistent(SoulBook.CODEC).copyOnDeath().syncWith(SoulBook.STREAM_CODEC, AttachmentSyncPredicate.targetOnly(), BOOK_SYNC_LIMIT)
	);
	public static final AttachmentType<ShapeState> SHAPE = AttachmentRegistry.create(
		Soulshift.id("shape"), b -> b.persistent(ShapeState.CODEC).syncWith(ShapeState.STREAM_CODEC, AttachmentSyncPredicate.all())
	);
	public static final AttachmentType<Timers> TIMERS = AttachmentRegistry.create(
		Soulshift.id("timers"), b -> b.persistent(Timers.CODEC).copyOnDeath().syncWith(Timers.STREAM_CODEC, AttachmentSyncPredicate.targetOnly())
	);

	private SoulData() {
	}

	/** Forces registration. */
	public static void init() {
	}

	public static SoulBook book(final Player player) {
		return player.getAttachedOrElse(BOOK, SoulBook.EMPTY);
	}

	public static Timers timers(final Player player) {
		return player.getAttachedOrElse(TIMERS, Timers.NONE);
	}

	/** The worn shape, or null while human. */
	public static @Nullable ShapeState shape(final Player player) {
		return player.getAttached(SHAPE);
	}

	/** The worn form, or null while human. */
	public static @Nullable Form form(final Player player) {
		ShapeState shape = shape(player);
		return shape == null ? null : Forms.get(shape.form());
	}

	/** True when the entity is a player wearing a form with this trait. */
	public static boolean has(final @Nullable Entity entity, final Trait trait) {
		if (!(entity instanceof Player player)) {
			return false;
		}

		Form form = form(player);
		return form != null && form.has(trait);
	}
}
