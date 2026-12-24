package dev.soulshift.client.body;

import com.google.common.collect.MapMaker;
import dev.soulshift.world.ShapeBody;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** What this client knows about the visible body of one player: which mob it is, how far the morph is, and what it is doing. */
public final class BodyView {
	private static final Map<Player, BodyView> VIEWS = new MapMaker().weakKeys().makeMap();
	/** The old shape shrinks for the first part of the morph, then the new one pops up. */
	static final float SHRINK_TICKS = 3.0F;
	static final float MORPH_TICKS = 9.0F;
	private static final int AGGRESSIVE_TICKS = 40;

	private @Nullable LivingEntity body;
	private @Nullable LivingEntity previous;
	private boolean seen;
	private int morph = Integer.MAX_VALUE;
	private final Map<EquipmentSlot, ItemStack> ownItems = new EnumMap<>(EquipmentSlot.class);
	private final BodyPose pose = new BodyPose();
	private boolean wasSwinging;
	private int aggressive;

	private BodyView() {
	}

	public static BodyView of(final Player player) {
		return VIEWS.computeIfAbsent(player, p -> new BodyView());
	}

	public static void tickAll(final ClientLevel level) {
		for (AbstractClientPlayer player : level.players()) {
			of(player).tick(player);
		}
	}

	/** The mob to show, or null for the normal player model. */
	public @Nullable LivingEntity body(final Player player) {
		if (player.isSpectator()) {
			return null;
		}

		this.refresh(player);
		return this.body;
	}

	/** Shape before the running morph, or null if that was the human. */
	@Nullable LivingEntity previous() {
		return this.previous;
	}

	/** Ticks since the shape changed. */
	float morphAge(final float partialTicks) {
		return this.morph == Integer.MAX_VALUE ? MORPH_TICKS : this.morph + partialTicks;
	}

	boolean isMorphing() {
		return this.morph < MORPH_TICKS;
	}

	public void play(final Player player, final int anim) {
		LivingEntity mob = this.body(player);
		if (mob != null) {
			this.pose.play(mob, anim);
		}
	}

	private void refresh(final Player player) {
		LivingEntity now = ShapeBody.of(player);
		if (now == this.body) {
			this.seen = true;
			return;
		}

		if (this.seen) {
			this.previous = this.body;
			this.morph = 0;
		}

		this.seen = true;
		this.body = now;
		this.aggressive = 0;
		this.pose.reset();
		this.ownItems.clear();
		if (now != null) {
			for (EquipmentSlot slot : EquipmentSlot.values()) {
				this.ownItems.put(slot, now.getItemBySlot(slot).copy());
			}

			if (now instanceof EnderDragon dragon) {
				// without its mind it would hold its wings still
				dragon.setNoAi(false);
			}
		}
	}

	private void tick(final AbstractClientPlayer player) {
		LivingEntity mob = this.body(player);
		if (this.morph != Integer.MAX_VALUE && ++this.morph > MORPH_TICKS) {
			this.morph = Integer.MAX_VALUE;
			this.previous = null;
		}

		if (mob == null) {
			return;
		}

		boolean swinging = player.isSwinging();
		if (swinging && !this.wasSwinging) {
			this.aggressive = AGGRESSIVE_TICKS;
			this.pose.swing(mob);
		} else if (player.isUsingItem()) {
			this.aggressive = Math.max(this.aggressive, 2);
		}

		this.wasSwinging = swinging;
		this.aggressive = Math.max(0, this.aggressive - 1);
		if (mob instanceof Mob m) {
			m.setAggressive(this.aggressive > 0);
		}

		this.copyItems(player, mob);
		copyMotion(player, mob);
		copyCondition(player, mob);
		this.pose.before(player, mob, this.aggressive > 0);
		BodyTicker.tick(mob);
		this.pose.after(mob);
		copyMotion(player, mob);
		copyCondition(player, mob);
		if (this.pose.shaking()) {
			mob.setTicksFrozen(mob.getTicksRequiredToFreeze());
		}

		if (player.isPassenger()) {
			mob.walkAnimation.stop();
		}
	}

	private void copyItems(final Player player, final LivingEntity mob) {
		for (EquipmentSlot slot : EquipmentSlot.values()) {
			if (slot == EquipmentSlot.BODY || slot == EquipmentSlot.SADDLE) {
				continue;
			}

			// a skeleton keeps its bow until the player holds something else
			ItemStack worn = player.getItemBySlot(slot);
			ItemStack wanted = worn.isEmpty() ? this.ownItems.getOrDefault(slot, ItemStack.EMPTY) : worn;
			if (!ItemStack.matches(wanted, mob.getItemBySlot(slot))) {
				Quiet.run(() -> mob.setItemSlot(slot, wanted.copy()));
			}
		}
	}

	private static void copyCondition(final Player player, final LivingEntity mob) {
		mob.setHealth(Math.max(1.0F, player.getHealth() / Math.max(player.getMaxHealth(), 1.0F) * mob.getMaxHealth()));
		mob.hurtTime = player.hurtTime;
		mob.hurtDuration = player.hurtDuration;
		mob.setInvisible(player.isInvisible());
		mob.setSprinting(player.isSprinting());
		mob.setShiftKeyDown(player.isShiftKeyDown());
		mob.setTicksFrozen(player.getTicksFrozen());
		mob.setAirSupply(player.getAirSupply());
	}

	/** Places the mob exactly where the player is, including the previous tick, so interpolation matches. */
	static void copyMotion(final Player player, final LivingEntity mob) {
		mob.setPos(player.getX(), player.getY(), player.getZ());
		mob.xo = player.xo;
		mob.yo = player.yo;
		mob.zo = player.zo;
		mob.xOld = player.xOld;
		mob.yOld = player.yOld;
		mob.zOld = player.zOld;
		// the dragon model looks the other way
		float turn = mob instanceof EnderDragon ? 180.0F : 0.0F;
		mob.setYRot(player.getYRot() + turn);
		mob.yRotO = player.yRotO + turn;
		mob.setXRot(player.getXRot());
		mob.xRotO = player.xRotO;
		mob.yHeadRot = player.yHeadRot + turn;
		mob.yHeadRotO = player.yHeadRotO + turn;
		mob.yBodyRot = player.yBodyRot + turn;
		mob.yBodyRotO = player.yBodyRotO + turn;
		mob.setOnGround(player.onGround());
		Vec3 moved = new Vec3(player.getX() - player.xo, player.getY() - player.yo, player.getZ() - player.zo);
		mob.setDeltaMovement(moved.lengthSqr() > Mth.square(4.0) ? Vec3.ZERO : moved);
	}
}
