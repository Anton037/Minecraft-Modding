package dev.soulshift.client.body;

import dev.soulshift.client.mixin.BlazeInvoker;
import dev.soulshift.client.mixin.CreeperAccessor;
import dev.soulshift.client.mixin.EndermanAccessor;
import dev.soulshift.client.mixin.ShulkerInvoker;
import dev.soulshift.client.mixin.SpellcasterIllagerAccessor;
import dev.soulshift.net.BodyAnims;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.armadillo.Armadillo;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.camel.Camel;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.fish.Pufferfish;
import net.minecraft.world.entity.animal.fox.Fox;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.goat.Goat;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.nautilus.AbstractNautilus;
import net.minecraft.world.entity.animal.polarbear.PolarBear;
import net.minecraft.world.entity.animal.rabbit.Rabbit;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Ravager;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.Zoglin;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.creaking.Creaking;
import net.minecraft.world.entity.monster.hoglin.Hoglin;
import net.minecraft.world.entity.monster.illager.SpellcasterIllager;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;

/** The moods and moves which the game drives from the server side of a mob: here they follow the player and {@link BodyAnims}. */
final class BodyPose {
	private static final byte EVENT_ATTACK = 4;
	private static final byte EVENT_RABBIT_JUMP = 1;
	private static final byte EVENT_RAM_START = 58;
	private static final byte EVENT_RAM_END = 59;
	private static final byte EVENT_SONIC_BOOM = 62;
	/** Also pushes nearby players on the client, so it must never reach a body. */
	private static final byte EVENT_RAVAGER_ROAR = 69;
	private static final int SHULKER_OPEN = 30;
	private static final int SHAKE_TICKS = 25;
	private static final int SHULKER_WIDE_OPEN = 100;

	private int anim;
	private int left;
	private boolean hidden;
	private Pose heldPose = Pose.STANDING;
	private int poseLeft;
	private boolean wasOnGround = true;
	private int shaking;

	void reset() {
		this.anim = 0;
		this.left = 0;
		this.hidden = false;
		this.heldPose = Pose.STANDING;
		this.poseLeft = 0;
		this.wasOnGround = true;
		this.shaking = 0;
	}

	void play(final LivingEntity mob, final int id) {
		if (id < 1000) {
			if (id != EVENT_RAVAGER_ROAR || !(mob instanceof Ravager)) {
				mob.handleEntityEvent((byte)id);
			}

			return;
		}

		switch (id) {
			case BodyAnims.SWELL -> this.start(id, 30);
			case BodyAnims.CAST -> this.start(id, 40);
			case BodyAnims.SONIC_BOOM -> {
				if (mob instanceof Warden) {
					mob.handleEntityEvent(EVENT_SONIC_BOOM);
				}
			}
			case BodyAnims.ROAR -> {
				if (mob instanceof Warden) {
					this.hold(Pose.ROARING, 84);
				} else {
					this.swing(mob);
				}
			}
			case BodyAnims.HIDE -> this.hidden = true;
			case BodyAnims.UNHIDE -> this.hidden = false;
			case BodyAnims.SHOOT -> {
				this.start(id, 20);
				if (mob instanceof Breeze) {
					this.hold(Pose.SHOOTING, 20);
				}
			}
			case BodyAnims.CHARGE -> {
				this.start(id, 20);
				if (mob instanceof Goat) {
					mob.handleEntityEvent(EVENT_RAM_START);
				} else if (mob instanceof Breeze) {
					this.hold(Pose.LONG_JUMPING, 20);
				} else {
					this.swing(mob);
				}
			}
			case BodyAnims.SWING -> this.swing(mob);
			case BodyAnims.SHAKE -> this.shaking = SHAKE_TICKS;
			default -> {
			}
		}
	}

	/** The mob's own attack animation. Arms of humanoid mobs follow the player's swing anyway. */
	void swing(final LivingEntity mob) {
		switch (mob) {
			case IronGolem _, Ravager _, Hoglin _, Zoglin _, Warden _, Creaking _ -> Quiet.run(() -> mob.handleEntityEvent(EVENT_ATTACK));
			case Frog _ -> this.hold(Pose.USING_TONGUE, 10);
			case AbstractHorse horse when !(horse instanceof Camel) -> horse.setStanding(12);
			default -> {
			}
		}
	}

	private void start(final int id, final int ticks) {
		this.anim = id;
		this.left = ticks;
	}

	private void hold(final Pose pose, final int ticks) {
		this.heldPose = pose;
		this.poseLeft = ticks;
	}

	private boolean playing(final int id) {
		return this.anim == id && this.left > 0;
	}

	/** Runs before the mob's tick. */
	void before(final Player player, final LivingEntity mob, final boolean aggressive) {
		boolean still = player.getX() == player.xo && player.getZ() == player.zo;
		boolean rest = player.isShiftKeyDown() && still && player.onGround();
		Pose pose = this.poseLeft > 0 ? this.heldPose : Pose.STANDING;
		if (mob.getPose() != pose) {
			mob.setPose(pose);
		}

		switch (mob) {
			case Creeper creeper -> creeper.setSwellDir(this.playing(BodyAnims.SWELL) && ((CreeperAccessor)creeper).soulshift$getSwell() < 28 ? 1 : -1);
			case SpellcasterIllager caster ->
				caster.getEntityData().set(SpellcasterIllagerAccessor.soulshift$spellId(), (byte)(this.playing(BodyAnims.CAST) ? 1 : 0));
			case Ghast ghast -> ghast.setCharging(this.playing(BodyAnims.SHOOT));
			case Blaze blaze -> ((BlazeInvoker)blaze).soulshift$setCharged(this.playing(BodyAnims.SHOOT));
			case Vex vex -> vex.setIsCharging(aggressive || this.playing(BodyAnims.CHARGE));
			case Shulker shulker ->
				((ShulkerInvoker)shulker).soulshift$setRawPeekAmount(this.hidden ? 0 : aggressive || this.playing(BodyAnims.SHOOT) ? SHULKER_WIDE_OPEN : SHULKER_OPEN);
			case Armadillo armadillo -> armadillo(armadillo, this.hidden);
			case Axolotl axolotl -> axolotl.setPlayingDead(this.hidden);
			case Pufferfish puffer -> puffer.setPuffState(this.hidden ? 2 : aggressive ? 1 : 0);
			case Enderman enderman -> {
				enderman.getEntityData().set(EndermanAccessor.soulshift$creepy(), aggressive);
				enderman.setCarriedBlock(player.getMainHandItem().getItem() instanceof BlockItem item ? item.getBlock().defaultBlockState() : null);
			}
			case PolarBear bear -> bear.setStanding(aggressive);
			case AbstractNautilus nautilus -> nautilus.setDashing(this.playing(BodyAnims.CHARGE));
			case TamableAnimal pet -> pet.setInSittingPose(rest);
			case Fox fox -> fox.setSitting(rest);
			case Bat bat -> bat.setResting(hangs(player));
			case Camel camel -> camel.setDashing(this.playing(BodyAnims.CHARGE));
			case Rabbit rabbit -> {
				if (player.onGround() && !still && player.tickCount % 11 == 0) {
					rabbit.handleEntityEvent(EVENT_RABBIT_JUMP);
				}
			}
			case Frog _ -> {
				if (this.poseLeft == 0 && !player.onGround() && this.wasOnGround && !player.isInWater()) {
					this.hold(Pose.LONG_JUMPING, 40);
				} else if (this.heldPose == Pose.LONG_JUMPING && player.onGround()) {
					this.poseLeft = Math.min(this.poseLeft, 1);
				}
			}
			default -> {
			}
		}

		this.wasOnGround = player.onGround();
	}

	/** Runs after the mob's tick. */
	void after(final LivingEntity mob) {
		this.shaking = Math.max(0, this.shaking - 1);
		if (this.poseLeft > 0) {
			this.poseLeft--;
		}

		if (this.left > 0 && --this.left == 0 && this.anim == BodyAnims.CHARGE && mob instanceof Goat) {
			mob.handleEntityEvent(EVENT_RAM_END);
		}
	}

	/** Mobs that are about to turn into something else shiver, like frozen ones. */
	boolean shaking() {
		return this.shaking > 0;
	}

	private static void armadillo(final Armadillo armadillo, final boolean hidden) {
		Armadillo.ArmadilloState state = armadillo.getState();
		Armadillo.ArmadilloState wanted = state;
		if (hidden && state == Armadillo.ArmadilloState.IDLE) {
			wanted = Armadillo.ArmadilloState.ROLLING;
		} else if (hidden && armadillo.shouldSwitchToScaredState()) {
			wanted = Armadillo.ArmadilloState.SCARED;
		} else if (!hidden && state != Armadillo.ArmadilloState.IDLE) {
			wanted = Armadillo.ArmadilloState.IDLE;
		}

		if (wanted != state) {
			armadillo.switchToState(wanted);
		}
	}

	/** A sneaking bat right below a block hangs from it. */
	private static boolean hangs(final Player player) {
		return player.isShiftKeyDown()
			&& player.level().getBlockState(BlockPos.containing(player.getX(), player.getBoundingBox().maxY + 0.3, player.getZ())).isSolidRender();
	}
}
