package dev.soulshift.world;

import dev.soulshift.Config;
import dev.soulshift.Soulshift;
import dev.soulshift.data.ShapeState;
import dev.soulshift.data.SoulBook;
import dev.soulshift.data.SoulData;
import dev.soulshift.data.Timers;
import dev.soulshift.form.Ability;
import dev.soulshift.form.Form;
import dev.soulshift.form.Forms;
import dev.soulshift.form.Trait;
import dev.soulshift.net.SoulGainedPayload;
import java.util.Comparator;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.TrailParticleOption;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** The only place that changes what a player is. Server side. */
public final class ShapeManager {
	private static final double PLAYER_HEALTH = 20.0;
	private static final float HEALTH_AFTER_BREAK = 6.0F;
	private static final int SOUL_COLOR = 0x5FF5E8;
	private static final float VANILLA_FLY_SPEED = 0.05F;
	private static final EntityDimensions HUMAN_CRAWLING = EntityDimensions.scalable(0.6F, 0.6F);
	private static final int ESCAPE_RANGE = 3;

	private ShapeManager() {
	}

	/** A player killed something: collect its soul. */
	static void collect(final ServerPlayer player, final LivingEntity victim) {
		Form form = Forms.of(victim.getType());
		if (form == null) {
			return;
		}

		ServerLevel level = player.level();
		SoulBook.Soul before = SoulData.book(player).get(form.id());
		SoulBook book = SoulData.book(player).withKill(form.id(), ShapeBody.lookOf(victim));
		player.setAttached(SoulData.BOOK, book);
		SoulBook.Soul soul = book.get(form.id());
		boolean first = before == null;
		boolean levelUp = !first && soul.mastery() > before.mastery();

		Vec3 from = victim.position().add(0.0, victim.getBbHeight() / 2.0, 0.0);
		level.sendParticles(ParticleTypes.SCULK_SOUL, from.x, from.y, from.z, first ? 8 : 2, 0.2, 0.3, 0.2, 0.02);
		level.sendParticles(new TrailParticleOption(player.getEyePosition().subtract(0.0, 0.4, 0.0), SOUL_COLOR, 18), from.x, from.y, from.z, first ? 30 : 8, 0.3, 0.4, 0.3, 0.0);
		if (first || levelUp) {
			sound(player, first ? ModSounds.SOUL_COLLECT : ModSounds.MASTERY, 0.8F);
			ServerPlayNetworking.send(player, new SoulGainedPayload(form.id(), first, soul.mastery()));
			ShapeState shape = SoulData.shape(player);
			if (levelUp && shape != null && shape.form().equals(form.id())) {
				player.setAttached(SoulData.SHAPE, new ShapeState(shape.form(), shape.look(), soul.mastery()));
				applyStats(player, form, soul.mastery());
			}
		}
	}

	/** Gives a soul without a kill. */
	public static void unlock(final ServerPlayer player, final Form form, final int kills) {
		SoulBook.Soul old = SoulData.book(player).get(form.id());
		CompoundTag look = old == null ? new CompoundTag() : old.look();
		player.setAttached(SoulData.BOOK, SoulData.book(player).with(form.id(), new SoulBook.Soul(kills, old != null && old.favorite(), look)));
	}

	public static void forgetAll(final ServerPlayer player) {
		unshift(player, false);
		player.setAttached(SoulData.BOOK, SoulBook.EMPTY);
	}

	/** A request from the player: checks the rules first and explains a refusal. */
	public static void requestShift(final ServerPlayer player, final @Nullable Identifier id) {
		if (!player.isAlive() || player.isSpectator()) {
			return;
		}

		int wait = SoulData.timers(player).remaining(Timers.SHIFT, player.level().getGameTime());
		if (id == null) {
			if (SoulData.shape(player) != null) {
				if (humanFits(player, player.position())) {
					unshift(player, true);
				} else {
					refuse(player, Component.translatable("message.soulshift.no_room_human"));
				}
			}

			return;
		}

		SoulBook.Soul soul = SoulData.book(player).get(id);
		Form form = soul == null ? null : Forms.get(id);
		if (form == null || soul == null) {
			refuse(player, Component.translatable("message.soulshift.locked"));
		} else if (wait > 0 && !player.isCreative()) {
			refuse(player, Component.translatable("message.soulshift.wait", (wait + 19) / 20));
		} else if (player.isPassenger() || player.isSleeping()) {
			refuse(player, Component.translatable("message.soulshift.busy"));
		} else {
			shift(player, form, soul.look(), soul.mastery());
		}
	}

	private static void refuse(final ServerPlayer player, final Component reason) {
		player.sendOverlayMessage(reason.copy().withStyle(ChatFormatting.RED));
	}

	/** Changes the player into a form, whatever they were before. Returns false when it does not fit here. */
	public static boolean shift(final ServerPlayer player, final Form form, final CompoundTag look, final int mastery) {
		ShapeState state = new ShapeState(form.id(), look, mastery);
		LivingEntity body = ShapeBody.create(state, player.level());
		if (body == null) {
			refuse(player, Component.translatable("message.soulshift.broken"));
			return false;
		}

		EntityDimensions size = ShapeBody.dimensions(form, body, Pose.STANDING);
		if (!player.level().noCollision(player, size.makeBoundingBox(player.position()).deflate(1.0E-4))) {
			refuse(player, Component.translatable("message.soulshift.no_room", form.name()));
			return false;
		}

		float healthShare = player.getHealth() / player.getMaxHealth();
		boolean flying = player.getAbilities().flying;
		clear(player);
		player.setAttached(SoulData.SHAPE, state);
		player.setAttached(SoulData.BOOK, SoulData.book(player).withLast(form.id()));
		player.refreshDimensions();
		applyStats(player, form, mastery);
		player.setHealth(Math.max(1.0F, healthShare * player.getMaxHealth()));
		player.stopUsingItem();
		player.resetFallDistance();
		if (flying && form.has(Trait.FLIGHT)) {
			// From one flying form to the next without falling out of the sky.
			player.getAbilities().mayfly = true;
			player.getAbilities().flying = true;
			player.getAbilities().setFlyingSpeed(form.flySpeed());
			player.onUpdateAbilities();
		}

		startTimer(player, Timers.SHIFT, Config.get().shiftCooldownSeconds * 20);
		burst(player, ModSounds.SHIFT);
		Relations.calmDown(player);
		return true;
	}

	/** The world turns the player into another form. They learn it that way, if they did not know it. Returns false when it does not fit here. */
	static boolean transform(final ServerPlayer player, final Form into, final CompoundTag look) {
		SoulBook.Soul known = SoulData.book(player).get(into.id());
		CompoundTag wanted = known != null && look.isEmpty() ? known.look() : look;
		LivingEntity body = ShapeBody.create(into, wanted, player.level());
		if (body == null
			|| !player.level().noCollision(player, ShapeBody.dimensions(into, body, Pose.STANDING).makeBoundingBox(player.position()).deflate(1.0E-4))
			|| !shift(player, into, wanted, known == null ? 1 : known.mastery())) {
			return false;
		}

		if (known == null) {
			player.setAttached(SoulData.BOOK, SoulData.book(player).withKill(into.id(), wanted));
			sound(player, ModSounds.SOUL_COLLECT, 0.8F);
			ServerPlayNetworking.send(player, new SoulGainedPayload(into.id(), true, 1));
		}

		return true;
	}

	/** Same form, new look. The Soul Book remembers it. */
	static void restyle(final ServerPlayer player, final CompoundTag look) {
		ShapeState shape = SoulData.shape(player);
		if (shape == null) {
			return;
		}

		player.setAttached(SoulData.SHAPE, new ShapeState(shape.form(), look, shape.mastery()));
		SoulBook.Soul soul = SoulData.book(player).get(shape.form());
		if (soul != null) {
			player.setAttached(SoulData.BOOK, SoulData.book(player).with(shape.form(), new SoulBook.Soul(soul.kills(), soul.favorite(), look)));
		}

		burst(player, ModSounds.SHIFT);
	}

	/** Back to human. */
	public static void unshift(final ServerPlayer player, final boolean effects) {
		if (SoulData.shape(player) == null) {
			return;
		}

		float healthShare = player.getHealth() / player.getMaxHealth();
		clear(player);
		player.setHealth(Math.max(1.0F, healthShare * player.getMaxHealth()));
		if (effects) {
			startTimer(player, Timers.SHIFT, Config.get().shiftCooldownSeconds * 20);
			burst(player, ModSounds.UNSHIFT);
		}
	}

	/** Whether a human could at least crawl here. Small forms get into places where nobody else fits. */
	private static boolean humanFits(final ServerPlayer player, final Vec3 spot) {
		return player.level().noCollision(player, HUMAN_CRAWLING.scale(player.getScale()).makeBoundingBox(spot).deflate(1.0E-4));
	}

	/** Pulls a player whose form just broke out of a gap that is too small for a human. */
	private static void squeezeOut(final ServerPlayer player) {
		Vec3 here = player.position();
		if (humanFits(player, here)) {
			return;
		}

		BlockPos.betweenClosedStream(player.blockPosition().offset(-ESCAPE_RANGE, -ESCAPE_RANGE, -ESCAPE_RANGE), player.blockPosition().offset(ESCAPE_RANGE, ESCAPE_RANGE, ESCAPE_RANGE))
			.flatMap(pos -> Stream.of(Vec3.atBottomCenterOf(pos), Vec3.atBottomCenterOf(pos).add(0.0, 0.5, 0.0)))
			.filter(spot -> humanFits(player, spot))
			.min(Comparator.comparingDouble(here::distanceToSqr))
			.ifPresent(spot -> player.teleportTo(spot.x, spot.y, spot.z));
	}

	/** The form takes the deadly blow. Returns false if there was no form to break. */
	static boolean breakForm(final ServerPlayer player) {
		Form form = SoulData.form(player);
		if (form == null) {
			return false;
		}

		boolean burning = player.isOnFire() || player.isInLava();
		clear(player);
		squeezeOut(player);
		player.setHealth(HEALTH_AFTER_BREAK);
		player.clearFire();
		player.setAirSupply(player.getMaxAirSupply());
		player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 3, false, false, true));
		// Whoever flew or swam in lava until now gets a fair chance to land somewhere safe.
		if (!player.onGround() && !player.isInWater()) {
			player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 400, 0, false, false, true));
		}

		if (burning || form.has(Trait.FIRE_IMMUNE)) {
			player.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 300, 0, false, false, true));
		}

		startTimer(player, Timers.SHIFT, Config.get().soulBreakCooldownSeconds * 20);
		burst(player, ModSounds.SOUL_BREAK);
		player.level().sendParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 1.0, player.getZ(), 40, 0.4, 0.6, 0.4, 0.12);
		player.sendOverlayMessage(Component.translatable("message.soulshift.broke", form.name()).withStyle(ChatFormatting.AQUA));
		return true;
	}

	/** Removes every trace of the current form. */
	private static void clear(final ServerPlayer player) {
		Form old = SoulData.form(player);
		player.removeAttached(SoulData.SHAPE);
		player.refreshDimensions();
		for (Holder<Attribute> attribute : BuiltInRegistries.ATTRIBUTE.listElements().toList()) {
			AttributeInstance instance = player.getAttribute(attribute);
			if (instance != null) {
				for (AttributeModifier modifier : instance.getModifiers()) {
					if (modifier.id().getNamespace().equals(Soulshift.ID)) {
						instance.removeModifier(modifier.id());
					}
				}
			}
		}

		// A form that no longer exists may have been able to fly.
		if (old == null || old.has(Trait.FLIGHT)) {
			player.getAbilities().setFlyingSpeed(VANILLA_FLY_SPEED);
			player.gameMode.getGameModeForPlayer().updatePlayerAbilities(player.getAbilities());
			player.onUpdateAbilities();
		}

		if (old != null && old.has(Trait.NIGHT_VISION)) {
			MobEffectInstance vision = player.getEffect(MobEffects.NIGHT_VISION);
			if (vision != null && vision.isAmbient() && !vision.showIcon()) {
				player.removeEffect(MobEffects.NIGHT_VISION);
			}
		}

		if (player.getHealth() > player.getMaxHealth()) {
			player.setHealth(player.getMaxHealth());
		}
	}

	/** Attribute changes of a form. Stored with the player so health survives a relog. */
	static void applyStats(final ServerPlayer player, final Form form, final int mastery) {
		int bonus = mastery - 1;
		modify(player, Attributes.MAX_HEALTH, "health", form.health() + bonus * 2.0 - PLAYER_HEALTH, AttributeModifier.Operation.ADD_VALUE);
		modify(player, Attributes.ATTACK_DAMAGE, "damage", form.damage() + bonus, AttributeModifier.Operation.ADD_VALUE);
		modify(player, Attributes.MOVEMENT_SPEED, "speed", form.speed(), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		modify(player, Attributes.ARMOR, "armor", form.armor(), AttributeModifier.Operation.ADD_VALUE);
		int index = 0;
		for (Form.Stat stat : form.stats()) {
			modify(player, stat.attribute(), "stat_" + index++, stat.amount(), stat.operation());
		}

		if (form.has(Trait.BOUNCY)) {
			modify(player, Attributes.BOUNCINESS, "bounce", 0.8, AttributeModifier.Operation.ADD_VALUE);
		}
	}

	private static void modify(
		final ServerPlayer player, final Holder<Attribute> attribute, final String name, final double amount, final AttributeModifier.Operation operation
	) {
		AttributeInstance instance = player.getAttribute(attribute);
		if (instance != null) {
			Identifier id = Soulshift.id(name);
			instance.removeModifier(id);
			if (amount != 0.0) {
				instance.addPermanentModifier(new AttributeModifier(id, amount, operation));
			}
		}
	}

	/** After login, respawn or a dimension change. */
	static void restore(final ServerPlayer player) {
		ShapeState shape = SoulData.shape(player);
		if (shape != null) {
			Form form = Forms.get(shape.form());
			if (form == null || ShapeBody.of(player) == null) {
				clear(player);
			} else {
				applyStats(player, form, shape.mastery());
				player.refreshDimensions();
			}
		}
	}

	/** An ability key was pressed. */
	public static void useAbility(final ServerPlayer player, final int slot) {
		Form form = SoulData.form(player);
		ShapeState shape = SoulData.shape(player);
		if (form == null || shape == null || slot < 0 || slot >= form.abilities().size() || !player.isAlive() || player.isSpectator()) {
			return;
		}

		long now = player.level().getGameTime();
		Ability ability = form.abilities().get(slot);
		if (SoulData.timers(player).remaining(ability.id(), now) > 0 || player.isSleeping()) {
			return;
		}

		if (ability.action().use(player, shape.mastery())) {
			startTimer(player, ability.id(), player.isCreative() ? Math.min(10, ability.cooldown()) : ability.cooldownFor(shape.mastery()));
		}
	}

	static void startTimer(final ServerPlayer player, final String name, final int ticks) {
		player.setAttached(SoulData.TIMERS, SoulData.timers(player).start(name, player.level().getGameTime(), ticks));
	}

	private static void burst(final ServerPlayer player, final SoundEvent sound) {
		double width = player.getBbWidth() * 0.5;
		double height = player.getBbHeight() * 0.5;
		ServerLevel level = player.level();
		int count = (int)Math.clamp(14.0 + width * height * 30.0, 14.0, 60.0);
		level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY() + height, player.getZ(), count, width, height * 0.6, width, 0.03);
		level.sendParticles(ParticleTypes.POOF, player.getX(), player.getY() + height, player.getZ(), count / 8, width, height * 0.6, width, 0.02);
		sound(player, sound, 1.0F);
	}

	private static void sound(final ServerPlayer player, final SoundEvent sound, final float volume) {
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, 0.95F + player.getRandom().nextFloat() * 0.1F);
	}
}
