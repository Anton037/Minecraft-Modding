package dev.soulshift.world;

import dev.soulshift.Soulshift;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public final class ModSounds {
	/** A new soul flies into the player. */
	public static final SoundEvent SOUL_COLLECT = register("soul_collect");
	/** Human to mob. */
	public static final SoundEvent SHIFT = register("shift");
	/** Back to human. */
	public static final SoundEvent UNSHIFT = register("unshift");
	/** A form shatters. */
	public static final SoundEvent SOUL_BREAK = register("soul_break");
	/** Mastery level gained. */
	public static final SoundEvent MASTERY = register("mastery");
	/** Soul Book opened. */
	public static final SoundEvent BOOK_OPEN = register("book_open");

	private ModSounds() {
	}

	private static SoundEvent register(final String name) {
		Identifier id = Soulshift.id(name);
		return Registry.register(BuiltInRegistries.SOUND_EVENT, id, SoundEvent.createVariableRangeEvent(id));
	}

	public static void init() {
	}
}
