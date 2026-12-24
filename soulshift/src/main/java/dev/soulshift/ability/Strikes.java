package dev.soulshift.ability;

import dev.soulshift.form.Ability;
import dev.soulshift.net.BodyAnims;
import dev.soulshift.world.Tasks;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Bites, blows and grips against one creature or a few in front of the player. */
public final class Strikes {
	public static final Ability DEVOUR = new Ability("devour", Items.ROTTEN_FLESH, 120, Strikes::devour);
	public static final Ability VAMPIRE_BITE = new Ability("vampire_bite", Items.REDSTONE, 80, Strikes::vampireBite);
	public static final Ability LAST_STING = new Ability("last_sting", Items.HONEYCOMB, 200, Strikes::lastSting);
	public static final Ability MULE_KICK = new Ability("mule_kick", Items.IRON_HORSE_ARMOR, 80, Strikes::muleKick);
	public static final Ability SOUL_REAP = new Ability("soul_reap", Items.STONE_SWORD, 120, Strikes::soulReap);
	public static final Ability CLEAVE = new Ability("cleave", Items.GOLDEN_AXE, 100, Strikes::cleave);
	public static final Ability MAUL = new Ability("maul", Items.SALMON, 140, Strikes::maul);
	public static final Ability FROG_TONGUE = new Ability("frog_tongue", Items.SLIME_BALL, 60, Strikes::frogTongue);
	public static final Ability WEB_SHOT = new Ability("web_shot", Items.COBWEB, 160, Strikes::webShot);
	public static final Ability VENOM_SPIT = new Ability("venom_spit", Items.FERMENTED_SPIDER_EYE, 100, Strikes::venomSpit);
	public static final Ability HUNGER_WAVE = new Ability("hunger_wave", Items.SAND, 200, Strikes::hungerWave);
	public static final Ability SNATCH = new Ability("snatch", Items.SWEET_BERRIES, 600, Strikes::snatch);
	public static final Ability STATIC_SHOCK = new Ability("static_shock", Items.COPPER_INGOT, 160, Strikes::staticShock);
	public static final Ability ROOT_GRIP = new Ability("root_grip", Items.RESIN_CLUMP, 240, Strikes::rootGrip);
	public static final Ability THUNDER_CALL = new Ability("thunder_call", Items.NETHER_STAR, 600, Strikes::thunderCall);

	private static final double BITE_RANGE = 3.5;

	private Strikes() {
	}

	private static boolean devour(final ServerPlayer player, final int mastery) {
		LivingEntity target = Targets.lookedOrNear(player, BITE_RANGE);
		if (target == null) {
			return false;
		}

		if (Fx.hit(player, target, 5.0F + mastery - 1)) {
			player.getFoodData().eat(4, 0.5F);
			player.setHealth(Math.min(player.getMaxHealth(), player.getHealth() + 3.0F + mastery));
			Fx.on(player, ParticleTypes.DAMAGE_INDICATOR, 4, 0.1);
		}

		BodyAnims.send(player, BodyAnims.SWING);
		Fx.sound(player, SoundEvents.ZOMBIE_INFECT, 0.7F, 1.2F);
		return true;
	}

	private static boolean vampireBite(final ServerPlayer player, final int mastery) {
		LivingEntity target = Targets.lookedOrNear(player, BITE_RANGE);
		if (target == null) {
			return false;
		}

		if (Fx.hit(player, target, 3.0F + mastery - 1)) {
			player.heal(3.0F);
			player.getFoodData().eat(2, 0.3F);
			Fx.line(player.level(), ParticleTypes.DAMAGE_INDICATOR, target.getBoundingBox().getCenter(), player.getEyePosition(), 0.5);
		}

		Fx.sound(player, SoundEvents.BAT_HURT, 0.8F, 1.3F);
		return true;
	}

	/** Deadly for a real bee. */
	private static boolean lastSting(final ServerPlayer player, final int mastery) {
		LivingEntity target = Targets.lookedOrNear(player, BITE_RANGE);
		if (target == null) {
			return false;
		}

		Fx.hit(player, target, 7.0F + mastery - 1);
		Fx.effect(player, target, MobEffects.POISON, 200, 1);
		player.setHealth(Math.max(1.0F, player.getHealth() - 4.0F));
		Fx.on(player, ParticleTypes.FALLING_HONEY, 8, 0.0);
		Fx.sound(player, SoundEvents.BEE_STING);
		return true;
	}

	private static boolean muleKick(final ServerPlayer player, final int mastery) {
		Vec3 back = Vec3.directionFromRotation(0.0F, player.getYRot()).scale(-1.0);
		List<LivingEntity> behind = Targets.around(player, 2.5).stream()
			.filter(e -> e.position().subtract(player.position()).multiply(1.0, 0.0, 1.0).normalize().dot(back) > 0.3)
			.toList();
		if (behind.isEmpty()) {
			return false;
		}

		for (LivingEntity target : behind) {
			Fx.hit(player, target, 8.0F + mastery - 1);
			Fx.push(target, back.scale(1.5).add(0.0, 0.5, 0.0));
			Fx.on(target, ParticleTypes.CRIT, 12, 0.3);
		}

		Fx.sound(player, SoundEvents.DONKEY_ANGRY);
		return true;
	}

	private static boolean soulReap(final ServerPlayer player, final int mastery) {
		List<LivingEntity> targets = Targets.inFront(player, 3.5, 0.2);
		if (targets.isEmpty()) {
			return false;
		}

		for (LivingEntity target : targets) {
			Fx.hit(player, target, 6.0F + mastery - 1);
			Fx.effect(player, target, MobEffects.WITHER, 200, 1);
			Fx.on(target, ParticleTypes.SOUL, 8, 0.05);
		}

		sweep(player);
		return true;
	}

	private static boolean cleave(final ServerPlayer player, final int mastery) {
		List<LivingEntity> targets = Targets.inFront(player, 3.0, 0.2);
		if (targets.isEmpty()) {
			return false;
		}

		for (LivingEntity target : targets) {
			Fx.hit(player, target, 10.0F + mastery - 1);
			Fx.knock(player, target, 0.7, 0.2);
		}

		sweep(player);
		return true;
	}

	private static void sweep(final ServerPlayer player) {
		Vec3 front = player.getEyePosition().add(player.getLookAngle().scale(1.6));
		player.level().sendParticles(ParticleTypes.SWEEP_ATTACK, front.x, front.y - 0.4, front.z, 3, 0.6, 0.1, 0.6, 0.0);
		BodyAnims.send(player, BodyAnims.SWING);
		Fx.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.7F);
	}

	private static boolean maul(final ServerPlayer player, final int mastery) {
		LivingEntity target = Targets.lookedOrNear(player, BITE_RANGE);
		if (target == null) {
			return false;
		}

		Fx.sound(player, SoundEvents.POLAR_BEAR_WARNING);
		Tasks.each(player, 24, tick -> {
			if (tick % 8 == 0 && target.isAlive() && target.level() == player.level() && target.distanceTo(player) < 5.0F) {
				// Three quick blows; the short protection after a hit would swallow the later ones.
				Fx.expose(target);
				Fx.hit(player, target, 4.0F + (mastery - 1) * 0.5F);
				Fx.on(target, ParticleTypes.DAMAGE_INDICATOR, 3, 0.1);
				BodyAnims.send(player, BodyAnims.SWING);
				Fx.sound(player, SoundEvents.PLAYER_ATTACK_SWEEP, 0.8F, 0.8F);
			}
		});
		return true;
	}

	private static boolean frogTongue(final ServerPlayer player, final int mastery) {
		LivingEntity target = Targets.looked(player, 9.0 + mastery);
		if (target == null) {
			return false;
		}

		Vec3 pull = player.getEyePosition().subtract(target.position());
		Fx.line(player.level(), ParticleTypes.DAMAGE_INDICATOR, player.getEyePosition(), target.getBoundingBox().getCenter(), 0.5);
		Fx.push(target, pull.normalize().scale(Math.min(1.8, 0.4 + pull.length() * 0.18)).add(0.0, 0.25, 0.0));
		if (Fx.hit(player, target, 4.0F + mastery - 1) && !target.isAlive()) {
			player.getFoodData().eat(4, 0.5F);
			Fx.sound(player, SoundEvents.FROG_EAT);
		}

		Fx.sound(player, SoundEvents.FROG_TONGUE);
		return true;
	}

	private static boolean webShot(final ServerPlayer player, final int mastery) {
		LivingEntity target = Targets.looked(player, 14.0);
		if (target == null) {
			return false;
		}

		Fx.line(player.level(), ParticleTypes.ITEM_COBWEB, player.getEyePosition(), target.getBoundingBox().getCenter(), 0.4);
		Fx.on(target, ParticleTypes.ITEM_COBWEB, 40, 0.05);
		Fx.effect(player, target, MobEffects.SLOWNESS, 60 + 20 * mastery, 4);
		Fx.effect(player, target, MobEffects.WEAKNESS, 60 + 20 * mastery, 0);
		target.setDeltaMovement(Vec3.ZERO);
		target.syncVelocity = true;
		Fx.sound(player, SoundEvents.SPIDER_AMBIENT, 1.0F, 1.5F);
		return true;
	}

	private static boolean venomSpit(final ServerPlayer player, final int mastery) {
		LivingEntity target = Targets.looked(player, 10.0);
		if (target == null) {
			return false;
		}

		Fx.line(player.level(), ParticleTypes.SPIT, player.getEyePosition(), target.getBoundingBox().getCenter(), 0.6);
		Fx.magic(player, target, 2.0F);
		Fx.effect(player, target, MobEffects.POISON, 100 + 40 * mastery, 1);
		Fx.sound(player, SoundEvents.LLAMA_SPIT, 0.8F, 1.6F);
		return true;
	}

	private static boolean hungerWave(final ServerPlayer player, final int mastery) {
		for (LivingEntity target : Targets.inFront(player, 6.0, 0.5)) {
			Fx.magic(player, target, 3.0F + mastery - 1);
			Fx.effect(player, target, MobEffects.HUNGER, 300, 1);
			Fx.effect(player, target, MobEffects.SLOWNESS, 80, 1);
			Fx.knock(player, target, 0.6, 0.15);
		}

		Vec3 look = player.getLookAngle();
		for (int far = 1; far <= 6; far++) {
			Vec3 at = player.getEyePosition().add(look.scale(far));
			double wide = far * 0.25;
			player.level().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SAND.defaultBlockState()), at.x, at.y - 0.3, at.z, 14, wide, wide * 0.6, wide, 0.15);
		}

		Fx.sound(player, SoundEvents.HUSK_AMBIENT, 1.0F, 0.6F);
		return true;
	}

	/** Steals what a mob holds in its hand. Villagers only show their goods, and what a mob would never drop is not real either. */
	private static boolean snatch(final ServerPlayer player, final int mastery) {
		if (!(Targets.looked(player, 5.0) instanceof Mob target) || Summons.isSummon(target) || target instanceof AbstractVillager) {
			return false;
		}

		ItemStack loot = target.getItemBySlot(EquipmentSlot.MAINHAND);
		if (loot.isEmpty() || target.getDropChances().byEquipment(EquipmentSlot.MAINHAND) <= 0.0F) {
			return false;
		}

		target.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		Fx.give(player, loot.copy());
		Fx.on(target, ParticleTypes.POOF, 6, 0.03);
		BodyAnims.send(player, BodyAnims.SWING);
		Fx.sound(player, SoundEvents.FOX_BITE);
		return true;
	}

	/** Jumps from one creature to the next. */
	private static boolean staticShock(final ServerPlayer player, final int mastery) {
		LivingEntity next = Targets.lookedOrNear(player, 8.0);
		if (next == null) {
			return false;
		}

		List<LivingEntity> near = new ArrayList<>(Targets.around(player, 14.0));
		Vec3 from = player.getBoundingBox().getCenter();
		float damage = 6.0F + mastery - 1;
		for (int jump = 0; jump < 2 + mastery && next != null; jump++) {
			LivingEntity target = next;
			Vec3 to = target.getBoundingBox().getCenter();
			Fx.line(player.level(), ParticleTypes.ELECTRIC_SPARK, from, to, 0.25);
			Fx.magic(player, target, damage);
			Fx.effect(player, target, MobEffects.SLOWNESS, 40, 1);
			damage = Math.max(2.0F, damage - 1.5F);
			from = to;
			near.remove(target);
			next = near.stream().filter(e -> e.distanceTo(target) < 5.0F).min(Comparator.comparingDouble(target::distanceToSqr)).orElse(null);
		}

		Fx.sound(player, SoundEvents.COPPER_GOLEM_SPIN);
		Fx.sound(player, SoundEvents.FIRECHARGE_USE, 0.5F, 1.8F);
		return true;
	}

	private static boolean rootGrip(final ServerPlayer player, final int mastery) {
		LivingEntity target = Targets.looked(player, 14.0);
		if (target == null) {
			return false;
		}

		Fx.effect(player, target, MobEffects.SLOWNESS, 60 + 20 * mastery, 6);
		Fx.effect(player, target, MobEffects.DARKNESS, 80, 0);
		target.setDeltaMovement(Vec3.ZERO);
		target.syncVelocity = true;
		Fx.magic(player, target, 4.0F + mastery - 1);
		target.level().playSound(null, target.blockPosition(), SoundEvents.CREAKING_FREEZE, player.getSoundSource(), 1.0F, 0.8F);
		player.level().sendParticles(
			new BlockParticleOption(ParticleTypes.BLOCK, Blocks.PALE_OAK_WOOD.defaultBlockState()), target.getX(), target.getY() + 0.3, target.getZ(), 40, 0.4, 0.4, 0.4, 0.1
		);
		BodyAnims.send(player, 4);
		Fx.sound(player, SoundEvents.CREAKING_ATTACK);
		return true;
	}

	private static boolean thunderCall(final ServerPlayer player, final int mastery) {
		LivingEntity target = Targets.looked(player, 24.0);
		LightningBolt bolt = target == null ? null : EntityTypes.LIGHTNING_BOLT.create(player.level(), EntitySpawnReason.TRIGGERED);
		if (bolt == null) {
			return false;
		}

		// Only for show: a real bolt would start fires and hit the player's friends.
		bolt.setVisualOnly(true);
		bolt.snapTo(target.position());
		player.level().addFreshEntity(bolt);
		for (LivingEntity victim : player.level().getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(2.0), e -> Targets.canHit(player, e))) {
			Fx.magic(player, victim, 8.0F + 2.0F * (mastery - 1));
			victim.igniteForSeconds(4.0F);
		}

		Fx.sound(player, SoundEvents.SKELETON_HORSE_AMBIENT, 1.0F, 0.7F);
		return true;
	}
}
