package dev.soulshift.world;

import dev.soulshift.Config;
import dev.soulshift.data.ShapeState;
import dev.soulshift.data.SoulData;
import dev.soulshift.form.Change;
import dev.soulshift.form.Form;
import dev.soulshift.form.Forms;
import dev.soulshift.net.BodyAnims;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.monster.zombie.Zombie;
import org.jspecify.annotations.Nullable;

/** Forms change like the real mobs do: a zombie drowns into a drowned, lightning turns a pig into a piglin, and so on. */
public final class Metamorphosis {
	/** How long the real mobs hold out before they start to shake, and how long they shake. */
	private static final int WATER_ONSET = 600;
	private static final int SNOW_ONSET = 140;
	private static final int TURNING = 300;
	private static final String VILLAGER_DATA = "VillagerData";

	private static final Map<ServerPlayer, Progress> RUNNING = new WeakHashMap<>();
	/** A bolt strikes several times. Only the first time counts for somebody it changed. */
	private static final Map<ServerPlayer, UUID> LAST_BOLT = new WeakHashMap<>();

	private static final class Progress {
		private final Form form;
		private final Change change;
		private int age;

		private Progress(final Form form, final Change change) {
			this.form = form;
			this.change = change;
		}
	}

	private Metamorphosis() {
	}

	static void clear() {
		RUNNING.clear();
		LAST_BOLT.clear();
	}

	/** Slow changes: the longer the player stays in water or powder snow, the closer they get. Leaving stops it. */
	static void tick(final ServerPlayer player, final Form form) {
		Change change = Config.get().transformations && !player.isSpectator() ? exposure(player, form) : null;
		if (change == null) {
			RUNNING.remove(player);
			return;
		}

		Progress progress = RUNNING.get(player);
		if (progress == null || progress.form != form || progress.change != change) {
			progress = new Progress(form, change);
			RUNNING.put(player, progress);
		}

		int onset = change.cause() == Change.Cause.WATER ? WATER_ONSET : SNOW_ONSET;
		int left = onset + TURNING - ++progress.age;
		if (left > TURNING) {
			return;
		}

		if (left <= 0) {
			if (turn(player, change, new CompoundTag())) {
				RUNNING.remove(player);
			} else {
				progress.age -= 20;
			}
		} else if (left % 20 == 0) {
			BodyAnims.send(player, BodyAnims.SHAKE);
			player.sendOverlayMessage(Component.translatable("message.soulshift.turning", change.into().getDescription(), left / 20).withStyle(ChatFormatting.AQUA));
			if (left == TURNING) {
				player.level().playSound(null, player.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.PLAYERS, 0.6F, 0.7F);
			}
		}
	}

	private static @Nullable Change exposure(final ServerPlayer player, final Form form) {
		Change water = form.change(Change.Cause.WATER);
		if (water != null && player.isEyeInFluid(FluidTags.WATER)) {
			return water;
		}

		return player.isInPowderSnow ? form.change(Change.Cause.POWDER_SNOW) : null;
	}

	/** Returns true when the bolt did its work and must not hurt the player. */
	public static boolean struck(final ServerPlayer player, final LightningBolt bolt) {
		if (bolt.getUUID().equals(LAST_BOLT.get(player))) {
			return true;
		}

		ShapeState shape = SoulData.shape(player);
		Form form = SoulData.form(player);
		Change change = form == null || !Config.get().transformations || player.isSpectator() ? null : form.change(Change.Cause.LIGHTNING);
		if (change == null || shape == null) {
			return false;
		}

		if (change.into() == form.type()) {
			CompoundTag look = charged(form.type(), shape.look());
			if (look == null) {
				return false;
			}

			ShapeManager.restyle(player, look);
			LAST_BOLT.put(player, bolt.getUUID());
			// A creeper is charged and hurt.
			return form.type() != EntityTypes.CREEPER;
		}

		if (player.level().getDifficulty() == Difficulty.PEACEFUL || !turn(player, change, new CompoundTag())) {
			return false;
		}

		LAST_BOLT.put(player, bolt.getUUID());
		return true;
	}

	/** The look after a bolt, or null when it stays the same. */
	private static @Nullable CompoundTag charged(final EntityType<?> type, final CompoundTag before) {
		CompoundTag look = before.copy();
		if (type == EntityTypes.CREEPER) {
			look.putBoolean("powered", true);
		} else if (type == EntityTypes.MOOSHROOM) {
			look.putString("Type", before.getStringOr("Type", "red").equals("red") ? "brown" : "red");
		} else if (type == EntityTypes.COPPER_GOLEM) {
			switch (before.getStringOr("weather_state", "unaffected")) {
				case "oxidized" -> look.putString("weather_state", "weathered");
				case "weathered" -> look.putString("weather_state", "exposed");
				case "exposed" -> look.putString("weather_state", "unaffected");
				default -> {
				}
			}
		}

		return look.equals(before) ? null : look;
	}

	/** Some forms do not break from a deadly blow, but rise again as something else. Returns false if this one does not. */
	static boolean rise(final ServerPlayer player, final DamageSource source) {
		Form form = SoulData.form(player);
		ShapeState shape = SoulData.shape(player);
		if (form == null || shape == null || !Config.get().transformations) {
			return false;
		}

		Difficulty difficulty = player.level().getDifficulty();
		Change change = null;
		if (source.getEntity() instanceof Zombie && (difficulty == Difficulty.NORMAL || difficulty == Difficulty.HARD)) {
			change = form.change(Change.Cause.ZOMBIE_BITE);
		}

		if (change == null && difficulty != Difficulty.PEACEFUL && player.level().environmentAttributes().getValue(EnvironmentAttributes.PIGLINS_ZOMBIFY, player.position())) {
			change = form.change(Change.Cause.ZOMBIFICATION);
		}

		CompoundTag look = new CompoundTag();
		Tag job = shape.look().get(VILLAGER_DATA);
		if (job != null) {
			look.put(VILLAGER_DATA, job.copy());
		}

		if (change == null || !turn(player, change, look)) {
			return false;
		}

		player.setHealth(player.getMaxHealth() * 0.5F);
		player.clearFire();
		player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 40, 3, false, false, true));
		return true;
	}

	private static boolean turn(final ServerPlayer player, final Change change, final CompoundTag look) {
		Form into = Forms.of(change.into());
		if (into == null || !ShapeManager.transform(player, into, look)) {
			return false;
		}

		player.sendOverlayMessage(Component.translatable("message.soulshift.turned", into.name()).withStyle(ChatFormatting.AQUA));
		return true;
	}
}
