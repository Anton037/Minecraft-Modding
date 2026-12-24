package dev.soulshift.form;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;

/**
 * An active power, triggered with the ability keys and run on the server.
 *
 * @param id       short name, used for translation keys
 * @param icon     vanilla item drawn as the icon in the HUD and the Soul Book
 * @param cooldown base cooldown in ticks, shortened by mastery
 * @param action   what happens; returns false when it could not be used (no cooldown is started then)
 */
public record Ability(String id, Item icon, int cooldown, Action action) {
	@FunctionalInterface
	public interface Action {
		/** @param mastery 1 to 3 */
		boolean use(ServerPlayer player, int mastery);
	}

	public Component title() {
		return Component.translatable("ability.soulshift." + this.id);
	}

	public Component description() {
		return Component.translatable("ability.soulshift." + this.id + ".desc");
	}

	public int cooldownFor(final int mastery) {
		return Math.max(1, Math.round(this.cooldown * (1.0F - 0.15F * (mastery - 1))));
	}
}
