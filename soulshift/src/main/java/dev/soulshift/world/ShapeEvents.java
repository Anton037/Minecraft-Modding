package dev.soulshift.world;

import dev.soulshift.Config;
import dev.soulshift.data.SoulData;
import dev.soulshift.form.Form;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.cubemob.AbstractCubeMob;
import net.minecraft.world.entity.player.Player;

/** Connects the game's events to the rules. */
public final class ShapeEvents {
	private ShapeEvents() {
	}

	public static void init() {
		ServerTickEvents.END_SERVER_TICK.register(server -> {
			for (ServerPlayer player : server.getPlayerList().getPlayers()) {
				Form form = SoulData.form(player);
				if (form != null && player.isAlive()) {
					TraitTicker.tick(player, form);
					Metamorphosis.tick(player, form);
				}
			}

			Tasks.tick(server);
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
			Tasks.clear();
			Metamorphosis.clear();
		});

		ServerLivingEntityEvents.AFTER_DEATH.register((victim, source) -> {
			LivingEntity killer = source.getEntity() instanceof LivingEntity living ? living : victim.getKillCredit();
			if (killer instanceof ServerPlayer player && player != victim && !(victim instanceof Player)) {
				ShapeManager.collect(player, victim);
			}
		});
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
			if (!(entity instanceof ServerPlayer player)) {
				return true;
			}

			// Slimes hurt by touch, without ever choosing a target.
			if (source.is(DamageTypes.MOB_ATTACK) && source.getEntity() instanceof AbstractCubeMob cube && Relations.ignores(cube, player)) {
				return false;
			}

			Form form = SoulData.form(player);
			return form == null || source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !TraitTicker.shrugsOff(form, player, source);
		});
		ServerLivingEntityEvents.AFTER_DAMAGE.register((victim, source, base, taken, blocked) -> {
			if (blocked || taken <= 0.0F || source.getDirectEntity() != source.getEntity() || source.is(DamageTypes.THORNS)) {
				return;
			}

			boolean weapon = source.is(DamageTypes.PLAYER_ATTACK) || source.is(DamageTypes.MOB_ATTACK) || source.is(DamageTypes.MOB_ATTACK_NO_AGGRO);
			if (!weapon) {
				return;
			}

			if (source.getEntity() instanceof ServerPlayer attacker) {
				Form form = SoulData.form(attacker);
				if (form != null) {
					TraitTicker.strike(attacker, form, victim);
				}
			}

			if (victim instanceof ServerPlayer player && source.getEntity() instanceof LivingEntity attacker && attacker != player) {
				Form form = SoulData.form(player);
				if (form != null) {
					TraitTicker.retaliate(player, form, attacker);
				}
			}
		});

		ServerPlayerEvents.ALLOW_DEATH.register(
			(player, source, amount) -> source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
				|| !Metamorphosis.rise(player, source) && (!Config.get().soulBreak || !ShapeManager.breakForm(player))
		);
		ServerPlayerEvents.JOIN.register(ShapeManager::restore);
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
			if (alive) {
				float health = oldPlayer.getHealth();
				ShapeManager.restore(newPlayer);
				newPlayer.setHealth(health);
			}
		});
	}
}
