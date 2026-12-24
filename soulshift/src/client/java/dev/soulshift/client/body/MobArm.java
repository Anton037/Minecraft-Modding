package dev.soulshift.client.body;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.soulshift.Soulshift;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.jspecify.annotations.Nullable;

/** The first person arm of a shifted player: the mob's own arm or front leg. Mobs without either show nothing. */
public final class MobArm {
	private static final List<String> RIGHT = List.of("right_arm", "right_front_leg", "right_front_leg_joint", "front_right_leg", "right_hand");
	private static final List<String> LEFT = List.of("left_arm", "left_front_leg", "left_front_leg_joint", "front_left_leg", "left_hand");
	/** Tip and shoulder of the vanilla player arm, in model pixels. */
	private static final float SHOULDER_X = -5.0F;
	private static final float SHOULDER_Y = 2.0F;
	private static final float ARM_CENTER = -1.0F;
	private static final float ARM_END = 10.0F;
	private static final float ARM_LENGTH = 12.0F;
	private static final float PIXEL = 1.0F / 16.0F;
	private static final Map<ModelPart, Optional<Limb>> LIMBS = new WeakHashMap<>();

	private record Limb(float width, float length, float centerX, float centerZ, float end) {
	}

	private MobArm() {
	}

	/** Returns false when the player is human and the normal arm should be drawn. */
	public static boolean submit(final PoseStack poseStack, final SubmitNodeCollector collector, final int light, final HumanoidArm arm) {
		LocalPlayer player = Minecraft.getInstance().player;
		LivingEntity body = player == null ? null : BodyView.of(player).body(player);
		if (body == null) {
			return false;
		}

		try {
			submit(poseStack, collector, light, arm == HumanoidArm.RIGHT, body);
		} catch (RuntimeException e) {
			Soulshift.LOG.debug("No first person arm for {}", body, e);
		}

		return true;
	}

	private static void submit(final PoseStack poseStack, final SubmitNodeCollector collector, final int light, final boolean right, final LivingEntity body) {
		EntityRenderer<? super LivingEntity, ?> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(body);
		if (!(renderer instanceof LivingEntityRenderer<?, ?, ?> living)) {
			return;
		}

		ModelPart part = find(living.getModel().root(), right ? RIGHT : LEFT);
		Limb limb = part == null ? null : LIMBS.computeIfAbsent(part, MobArm::measure).orElse(null);
		if (limb == null) {
			return;
		}

		float side = right ? 1.0F : -1.0F;
		float thickness = limb.width < 1.5F ? 1.5F : limb.width > 5.0F ? 5.0F / limb.width : 1.0F;
		float stretch = Math.max(thickness, ARM_LENGTH / limb.length);
		poseStack.pushPose();
		poseStack.translate(SHOULDER_X * side * PIXEL, SHOULDER_Y * PIXEL, 0.0F);
		poseStack.rotate(Axis.ZP, 0.1F * side);
		poseStack.translate(ARM_CENTER * side * PIXEL, ARM_END * PIXEL, 0.0F);
		poseStack.scale(thickness, stretch, thickness);
		poseStack.translate(-limb.centerX * PIXEL, -limb.end * PIXEL, -limb.centerZ * PIXEL);
		rest(part);
		collector.submitModelPart(part, poseStack, RenderTypes.entityTranslucent(texture(living, body)), light, OverlayTexture.NO_OVERLAY, null);
		poseStack.popPose();
	}

	@SuppressWarnings("unchecked")
	private static <S extends LivingEntityRenderState> Identifier texture(final LivingEntityRenderer<?, S, ?> renderer, final LivingEntity body) {
		EntityRenderState state = ((EntityRenderer<LivingEntity, ?>)(EntityRenderer<?, ?>)renderer).createRenderState(body, 1.0F);
		return renderer.getTextureLocation((S)state);
	}

	private static @Nullable ModelPart find(final ModelPart root, final List<String> names) {
		Function<String, @Nullable ModelPart> lookup = root.createPartLookup();
		for (String name : names) {
			ModelPart part = lookup.apply(name);
			if (part != null) {
				return part;
			}
		}

		return null;
	}

	/** Neutral pose at the origin; every model puts its parts back before it is drawn. */
	private static void rest(final ModelPart part) {
		part.resetPose();
		part.setPos(0.0F, 0.0F, 0.0F);
		part.setRotation(0.0F, 0.0F, 0.0F);
		part.visible = true;
		part.skipDraw = false;
	}

	private static Optional<Limb> measure(final ModelPart part) {
		rest(part);
		float[] min = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE};
		float[] max = {-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
		part.getExtentsForGui(new PoseStack(), corner -> {
			for (int i = 0; i < 3; i++) {
				min[i] = Math.min(min[i], corner.get(i) * 16.0F);
				max[i] = Math.max(max[i], corner.get(i) * 16.0F);
			}
		});
		float width = max[0] - min[0];
		float length = max[1] - min[1];
		boolean hangsDown = length >= 3.0F && length > width && max[1] > length * 0.5F;
		return hangsDown ? Optional.of(new Limb(width, length, (min[0] + max[0]) / 2.0F, (min[2] + max[2]) / 2.0F, max[1])) : Optional.empty();
	}
}
