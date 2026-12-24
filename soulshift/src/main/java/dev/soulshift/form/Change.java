package dev.soulshift.form;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/**
 * Something the world does to a form, as it does to the real mob.
 *
 * @param into what it turns into; the form's own type means it only gets a new look
 */
public record Change(Cause cause, EntityType<? extends LivingEntity> into) {
	public enum Cause {
		/** Too long with the head under water. */
		WATER,
		/** Too long in powder snow. */
		POWDER_SNOW,
		LIGHTNING,
		/** Killed by a zombie. */
		ZOMBIE_BITE,
		/** Killed in a place where piglins cannot live. */
		ZOMBIFICATION;

		public String key() {
			return "change.soulshift." + this.name().toLowerCase(Locale.ROOT);
		}

		public Component title() {
			return Component.translatable(this.key());
		}

		public Component description() {
			return Component.translatable(this.key() + ".desc");
		}
	}
}
