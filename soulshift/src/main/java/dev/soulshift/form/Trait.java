package dev.soulshift.form;

import java.util.Locale;
import net.minecraft.network.chat.Component;

/** A passive property of a form. Behaviour lives in {@code world/} and the mixins, never here. */
public enum Trait {
	// movement
	FLIGHT(Kind.GOOD), GLIDE(Kind.GOOD), NO_FALL_DAMAGE(Kind.GOOD), CLIMB(Kind.GOOD), BOUNCY(Kind.GOOD), WEB_WALKER(Kind.GOOD), LAVA_WALK(Kind.GOOD), SNOW_WALKER(Kind.GOOD),
	SWIFT_SWIMMER(Kind.GOOD),
	// survival
	WATER_BREATHING(Kind.GOOD), BREATHLESS(Kind.GOOD), FIRE_IMMUNE(Kind.GOOD), FREEZE_IMMUNE(Kind.GOOD), POISON_IMMUNE(Kind.GOOD), WITHER_IMMUNE(Kind.GOOD),
	NIGHT_VISION(Kind.GOOD), IRON_STOMACH(Kind.GOOD), GRAZER(Kind.GOOD), ECHOLOCATION(Kind.GOOD),
	// combat
	VENOM_STRIKE(Kind.GOOD), WITHER_STRIKE(Kind.GOOD), HUNGER_STRIKE(Kind.GOOD), CHILL_STRIKE(Kind.GOOD), FIRE_STRIKE(Kind.GOOD),
	LAUNCH_STRIKE(Kind.GOOD), THORNS(Kind.GOOD), VENOM_THORNS(Kind.GOOD), PROJECTILE_WARD(Kind.GOOD), BLINK_DODGE(Kind.GOOD),
	// double-edged
	UNDEAD(Kind.MIXED),
	// weaknesses
	SUNBURN(Kind.BAD), WATER_HURTS(Kind.BAD), DRIES_OUT(Kind.BAD), MELTS(Kind.BAD), FROST_FRAIL(Kind.BAD), BLIND(Kind.BAD), HUNTED_BY_GOLEMS(Kind.BAD), HUNTED_BY_WOLVES(Kind.BAD),
	HUNTED_BY_FOXES(Kind.BAD), FEARED_BY_VILLAGERS(Kind.BAD),
	// social
	SCARES_CREEPERS(Kind.GOOD), SCARES_SKELETONS(Kind.GOOD), SCARES_SPIDERS(Kind.GOOD), MONSTER_KIN(Kind.GOOD);

	public enum Kind {
		GOOD, MIXED, BAD
	}

	public final Kind kind;

	Trait(final Kind kind) {
		this.kind = kind;
	}

	public String key() {
		return "trait.soulshift." + this.name().toLowerCase(Locale.ROOT);
	}

	public Component title() {
		return Component.translatable(this.key());
	}

	public Component description() {
		return Component.translatable(this.key() + ".desc");
	}
}
