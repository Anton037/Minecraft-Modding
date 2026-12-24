package dev.soulshift.client.body;

import dev.soulshift.Soulshift;
import java.util.HashSet;
import java.util.Set;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EnderDragonRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import org.jspecify.annotations.Nullable;

/** Turns a shifted player into the render state of their body. The game's own renderer does the rest. */
public final class BodyRender {
	/** Size of the whole model during a morph. */
	public static final RenderStateDataKey<Float> MORPH_SCALE = RenderStateDataKey.create(() -> "soulshift morph scale");
	/** How far an upright mob is laid down for swimming, 0 to 1. */
	public static final RenderStateDataKey<Float> PRONE = RenderStateDataKey.create(() -> "soulshift prone");
	/** Factor that makes the body fit into a portrait made for a human. */
	public static final RenderStateDataKey<Float> PORTRAIT_FIT = RenderStateDataKey.create(() -> "soulshift portrait fit");
	/** Set on previews of mobs which are still unknown. */
	public static final RenderStateDataKey<Boolean> SILHOUETTE = RenderStateDataKey.create(() -> "soulshift silhouette");
	public static final int SILHOUETTE_TINT = 0xFF2C6A70;
	private static final float HUMAN_HEIGHT = 1.8F;
	private static final float PORTRAIT_WIDTH = 1.35F;
	private static final float SMALLEST = 0.25F;
	private static final Set<EntityType<?>> BROKEN = new HashSet<>();
	/** The game needs the real player for the first person view. */
	private static boolean humanOnly;

	private BodyRender() {
	}

	/** Mobs that could not be rendered or ticked since the game started. */
	public static Set<EntityType<?>> failures() {
		Set<EntityType<?>> all = new HashSet<>(BROKEN);
		all.addAll(BodyTicker.failures());
		return all;
	}

	public static void setHumanOnly(final boolean on) {
		humanOnly = on;
	}

	/** Render state of a player in the world, or null to render them as usual. */
	public static @Nullable EntityRenderState extract(final Entity entity, final float partialTicks) {
		if (humanOnly || !(entity instanceof AbstractClientPlayer player) || player.isSpectator()) {
			return null;
		}

		BodyView view = BodyView.of(player);
		LivingEntity body = view.body(player);
		if (body == null && !view.isMorphing()) {
			return null;
		}

		float age = view.morphAge(partialTicks);
		LivingEntity shown = age < BodyView.SHRINK_TICKS ? view.previous() : body;
		EntityRenderState state = shown == null ? human(player, partialTicks) : extract(player, shown, partialTicks);
		if (state != null && age < BodyView.MORPH_TICKS) {
			state.setData(MORPH_SCALE, morphScale(age));
		}

		return state;
	}

	/** Shrinks, then grows with a little overshoot. */
	private static float morphScale(final float age) {
		if (age < BodyView.SHRINK_TICKS) {
			float t = age / BodyView.SHRINK_TICKS;
			return 1.0F - (1.0F - SMALLEST) * t * t;
		}

		float t = (age - BodyView.SHRINK_TICKS) / (BodyView.MORPH_TICKS - BodyView.SHRINK_TICKS) - 1.0F;
		float back = 1.0F + 2.4F * t * t * t + 1.4F * t * t;
		return SMALLEST + (1.0F - SMALLEST) * back;
	}

	/** Render state for the inventory and similar portraits, or null. */
	public static @Nullable EntityRenderState portrait(final Entity entity) {
		if (!(entity instanceof AbstractClientPlayer player)) {
			return null;
		}

		LivingEntity body = BodyView.of(player).body(player);
		EntityRenderState state = body == null ? null : extract(player, body, 1.0F);
		if (state != null) {
			state.shadowPieces.clear();
			state.outlineColor = 0;
			state.nameTag = null;
			state.scoreText = null;
			state.lightCoords = 15728880;
			// the hitbox of the dragon is far wider than what one sees of it
			float fill = state instanceof EnderDragonRenderState ? 1.3F : 1.0F;
			state.setData(PORTRAIT_FIT, fill * Math.clamp(Math.min(HUMAN_HEIGHT / state.boundingBoxHeight, PORTRAIT_WIDTH / state.boundingBoxWidth), 0.02F, 1.8F));
		}

		return state;
	}

	public static @Nullable Boolean shouldRender(
		final Entity entity, final Frustum culler, final double camX, final double camY, final double camZ, final float partialTicks
	) {
		if (humanOnly || !(entity instanceof AbstractClientPlayer player)) {
			return null;
		}

		LivingEntity body = BodyView.of(player).body(player);
		if (body == null || BROKEN.contains(body.getType())) {
			return null;
		}

		BodyView.copyMotion(player, body);
		return dispatcher().getRenderer(body).shouldRender(body, culler, camX, camY, camZ, partialTicks);
	}

	private static EntityRenderDispatcher dispatcher() {
		return Minecraft.getInstance().getEntityRenderDispatcher();
	}

	private static AvatarRenderState human(final AbstractClientPlayer player, final float partialTicks) {
		return (AvatarRenderState)dispatcher().getRenderer(player).createRenderState(player, partialTicks);
	}

	private static @Nullable EntityRenderState extract(final AbstractClientPlayer player, final LivingEntity body, final float partialTicks) {
		if (BROKEN.contains(body.getType())) {
			return null;
		}

		try {
			BodyView.copyMotion(player, body);
			AvatarRenderState human = human(player, partialTicks);
			EntityRenderer<? super LivingEntity, ?> renderer = dispatcher().getRenderer(body);
			EntityRenderState state = renderer.createRenderState(body, partialTicks);
			copy(human, state);
			// again, because the shadow depends on what was just copied
			dispatcher().extractShadow(state, player.level());
			return state;
		} catch (RuntimeException | LinkageError e) {
			BROKEN.add(body.getType());
			Soulshift.LOG.error("The body of {} cannot be rendered; players in that form look human", EntityType.getKey(body.getType()), e);
			return null;
		}
	}

	private static void copy(final AvatarRenderState human, final EntityRenderState state) {
		state.x = human.x;
		state.y = human.y;
		state.z = human.z;
		state.distanceToCameraSq = human.distanceToCameraSq;
		state.isInvisible = human.isInvisible;
		state.isDiscrete = human.isDiscrete;
		state.displayFireAnimation = human.displayFireAnimation;
		state.lightCoords = Math.max(state.lightCoords & 0xFFFF, human.lightCoords & 0xFFFF) | human.lightCoords & 0xFFFF0000;
		state.outlineColor = human.outlineColor;
		state.passengerOffset = human.passengerOffset;
		state.nameTag = human.nameTag;
		state.scoreText = human.scoreText;
		state.nameTagAttachment = human.nameTagAttachment;
		state.leashStates = null;
		if (state instanceof LivingEntityRenderState living) {
			copyLiving(human, living);
		}
	}

	private static void copyLiving(final AvatarRenderState human, final LivingEntityRenderState state) {
		state.bodyRot = human.bodyRot;
		state.yRot = human.yRot;
		state.xRot = human.xRot;
		state.isUpsideDown = false;
		state.isInvisibleToPlayer = human.isInvisibleToPlayer;
		state.isFullyFrozen = human.isFullyFrozen;
		state.isInWater = human.isInWater;
		state.hasRedOverlay = human.hasRedOverlay;
		state.deathTime = human.deathTime;
		state.scale *= human.scale;
		if (human.hasPose(Pose.SLEEPING)) {
			state.pose = Pose.SLEEPING;
			state.bedOrientation = human.bedOrientation;
		}

		float lying = human.isFallFlying ? 1.0F : human.swimAmount;
		boolean upright = state.boundingBoxHeight > state.boundingBoxWidth * 1.8F && state.boundingBoxHeight > 1.2F;
		if (lying > 0.0F && upright && state.entityType != EntityTypes.DROWNED) {
			state.setData(PRONE, lying);
		}

		if (state instanceof ArmedEntityRenderState armed) {
			armed.mainArm = human.mainArm;
			armed.currentSwing = human.currentSwing;
			armed.swingAnimation = human.swingAnimation;
			armed.rightArmPose = armPose(human.rightArmPose, armed.rightArmPose);
			armed.leftArmPose = armPose(human.leftArmPose, armed.leftArmPose);
		}

		if (state instanceof HumanoidRenderState humanoid) {
			humanoid.isCrouching = human.isCrouching;
			humanoid.isPassenger = human.isPassenger;
			humanoid.isUsingItem = human.isUsingItem;
			humanoid.ticksUsingItem = human.ticksUsingItem;
			humanoid.useItemHand = human.useItemHand;
			humanoid.maxCrossbowChargeDuration = human.maxCrossbowChargeDuration;
			if (upright) {
				humanoid.swimAmount = human.swimAmount;
				humanoid.isVisuallySwimming = human.isVisuallySwimming;
			}
		}
	}

	private static HumanoidModel.ArmPose armPose(final HumanoidModel.ArmPose human, final HumanoidModel.ArmPose mob) {
		return human == HumanoidModel.ArmPose.EMPTY || human == HumanoidModel.ArmPose.ITEM ? mob : human;
	}
}
