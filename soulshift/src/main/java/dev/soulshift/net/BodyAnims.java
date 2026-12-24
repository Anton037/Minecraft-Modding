package dev.soulshift.net;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

/**
 * Animations of the visible body. Values below 1000 are vanilla entity event ids and are handed to
 * {@code LivingEntity.handleEntityEvent} of the body, the constants here need special handling on the client.
 */
public final class BodyAnims {
	/** Creeper starts to swell; lasts 30 ticks. */
	public static final int SWELL = 1000;
	/** Illager raises its arms to cast; lasts 40 ticks. */
	public static final int CAST = 1001;
	/** Warden sonic boom. */
	public static final int SONIC_BOOM = 1002;
	/** Warden, ravager or similar roars. */
	public static final int ROAR = 1003;
	/** Armadillo, shulker or axolotl hides or plays dead; lasts until {@link #UNHIDE}. */
	public static final int HIDE = 1004;
	public static final int UNHIDE = 1005;
	/** Ghast opens its mouth; lasts 20 ticks. */
	public static final int SHOOT = 1006;
	/** Goat lowers its head, or another animal charges; lasts 20 ticks. */
	public static final int CHARGE = 1007;
	/** Plain arm swing or bite. */
	public static final int SWING = 1008;
	/** About to turn into something else; lasts a little over a second and is sent again until it is over. */
	public static final int SHAKE = 1009;

	private BodyAnims() {
	}

	/** Shows the animation to the player and everybody who sees them. */
	public static void send(final ServerPlayer player, final int anim) {
		BodyAnimPayload payload = new BodyAnimPayload(player.getId(), anim);
		ServerPlayNetworking.send(player, payload);
		for (ServerPlayer viewer : PlayerLookup.tracking(player)) {
			if (viewer != player) {
				ServerPlayNetworking.send(viewer, payload);
			}
		}
	}
}
