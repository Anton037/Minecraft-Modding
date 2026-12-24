package dev.soulshift.client.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.soulshift.Soulshift;
import dev.soulshift.client.body.BodyRender;
import dev.soulshift.client.body.Previews;
import dev.soulshift.client.mixin.LivingEntityRendererInvoker;
import dev.soulshift.form.Form;
import dev.soulshift.world.ShapeBody;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/** One live mob in the interface, measured by its real model so that a cod and a dragon both fill their frame. */
final class SoulPreview {
	private static final float DEGREES = (float)(Math.PI / 180.0);
	/** Turned a little to the side, which shows the shape best. */
	static final float REST_YAW = 28.0F;
	/** Furthest turn towards the mouse. */
	static final float MAX_YAW = 40.0F;
	/** Wings and hovering need some ticks until they reach their widest pose. */
	private static final int MEASURED_TICKS = 24;

	private final Form form;
	private final @Nullable LivingEntity body;
	private boolean broken;
	private float halfWidth;
	private float halfWidthTurned;
	private float bottom;
	private float top;

	SoulPreview(final Form form, final CompoundTag look) {
		this.form = form;
		this.body = Minecraft.getInstance().level == null ? null : ShapeBody.create(form, look, Minecraft.getInstance().level);
		if (this.body != null) {
			Previews.prepare(this.body);
			this.measureAll();
		}
	}

	void tick() {
		if (this.body != null && !this.broken) {
			Previews.tick(this.body);
		}
	}

	private <T extends LivingEntity> @Nullable EntityRenderState state(final T mob, final float partialTicks) {
		EntityRenderState state = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(mob).createRenderState(mob, partialTicks);
		state.nameTag = null;
		state.scoreText = null;
		state.outlineColor = 0;
		state.shadowPieces.clear();
		state.leashStates = null;
		state.displayFireAnimation = false;
		if (state instanceof LivingEntityRenderState living) {
			// a fish on land would lie on its side
			living.isInWater = true;
			living.hasRedOverlay = false;
			living.deathTime = 0.0F;
		}

		return state;
	}

	/** Finds the real extents of the moving model, seen from the front. */
	private void measureAll() {
		this.bottom = Float.MAX_VALUE;
		this.top = -Float.MAX_VALUE;
		for (int tick = 0; tick < MEASURED_TICKS; tick += 4) {
			for (int i = 0; i < 4; i++) {
				this.tick();
			}

			this.halfWidth = Math.max(this.halfWidth, this.measure(REST_YAW));
			this.halfWidthTurned = Math.max(this.halfWidthTurned, this.measure(MAX_YAW));
		}

		if (this.body instanceof EnderDragon) {
			// not a living entity renderer; these are the wing tips over one beat
			this.halfWidth = 6.7F;
			this.bottom = -2.5F;
			this.top = 7.5F;
		} else if (this.bottom >= this.top) {
			this.halfWidth = this.body.getBbWidth() * 0.42F;
			this.bottom = 0.0F;
			this.top = this.body.getBbHeight();
		}

		this.halfWidthTurned = Math.max(this.halfWidth, this.halfWidthTurned);
	}

	/** Widens bottom and top to the current pose and returns half the width, or 0 if the model is unknown. */
	@SuppressWarnings("unchecked")
	private float measure(final float yaw) {
		LivingEntity mob = this.body;
		try {
			EntityRenderer<? super LivingEntity, ?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(mob);
			if (this.state(mob, 1.0F) instanceof LivingEntityRenderState state && renderer instanceof LivingEntityRenderer<?, ?, ?> living) {
				turn(state, yaw, 0.0F);
				float[] range = {Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE};
				PoseStack pose = new PoseStack();
				LivingEntityRendererInvoker<LivingEntityRenderState> parts = (LivingEntityRendererInvoker<LivingEntityRenderState>)living;
				pose.scale(state.scale, state.scale, state.scale);
				parts.soulshift$setupRotations(state, pose, state.bodyRot, state.scale);
				pose.scale(-1.0F, -1.0F, 1.0F);
				parts.soulshift$scale(state, pose);
				pose.translate(0.0F, -1.501F, 0.0F);
				EntityModel<LivingEntityRenderState> model = (EntityModel<LivingEntityRenderState>)living.getModel();
				model.setupAnim(state);
				model.root().getExtentsForGui(pose, corner -> {
					range[0] = Math.min(range[0], corner.x());
					range[1] = Math.max(range[1], corner.x());
					range[2] = Math.min(range[2], corner.y());
					range[3] = Math.max(range[3], corner.y());
				});
				if (range[1] > range[0] && range[3] > range[2]) {
					this.bottom = Math.min(this.bottom, range[2]);
					this.top = Math.max(this.top, range[3]);
					return Math.max(-range[0], range[1]);
				}
			}
		} catch (RuntimeException | LinkageError e) {
			Soulshift.LOG.debug("Using the hitbox to fit the preview of {}", this.form.id(), e);
		}

		return 0.0F;
	}

	private static void turn(final LivingEntityRenderState state, final float yaw, final float pitch) {
		state.bodyRot = 180.0F + yaw;
		state.yRot = yaw * 0.35F;
		state.xRot = pitch;
	}

	/**
	 * Draws the mob so that it fits into the rectangle.
	 *
	 * @param yaw   turn to the side in degrees
	 * @param pitch look up or down in degrees
	 */
	void draw(
		final GuiGraphicsExtractor g, final int x0, final int y0, final int x1, final int y1, final float yaw, final float pitch, final float zoom, final boolean silhouette
	) {
		if (this.body == null || this.broken) {
			Theme.soul(g, (x0 + x1) / 2 - 4, (y0 + y1) / 2 - 5, Theme.SOUL_DARK);
			return;
		}

		try {
			EntityRenderState state = this.state(this.body, g.partialTicks());
			Quaternionf rotation = new Quaternionf().rotateZ((float)Math.PI);
			Quaternionf tilt = new Quaternionf().rotateX(-pitch * DEGREES * 0.6F);
			rotation.mul(tilt);
			if (state instanceof LivingEntityRenderState living) {
				turn(living, yaw, pitch);
			} else {
				rotation.rotateY((180.0F - yaw) * DEGREES);
			}

			if (silhouette) {
				state.setData(BodyRender.SILHOUETTE, true);
			}

			float height = Math.max(this.top - this.bottom, 0.1F);
			float width = 2.0F * (yaw == REST_YAW ? this.halfWidth : this.halfWidthTurned);
			float scale = Math.min((x1 - x0) / width, (y1 - y0) / height) * zoom;
			Vector3f center = new Vector3f(0.0F, (this.top + this.bottom) / 2.0F, 0.0F);
			g.entity(state, scale, center, rotation, tilt, x0, y0, x1, y1);
			if (silhouette && !(state instanceof LivingEntityRenderState)) {
				// the dragon has its own renderer, which cannot be tinted
				g.nextStratum();
				g.fill(x0, y0, x1, y1, 0xA0061418);
			}
		} catch (RuntimeException | LinkageError e) {
			this.broken = true;
			Soulshift.LOG.warn("No preview for {}", this.form.id(), e);
		}
	}
}
