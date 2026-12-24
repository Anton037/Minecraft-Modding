package dev.soulshift.form;

import static dev.soulshift.form.Change.Cause.*;
import static dev.soulshift.form.Trait.*;

import dev.soulshift.ability.Blasts;
import dev.soulshift.ability.Movement;
import dev.soulshift.ability.Projectiles;
import dev.soulshift.ability.Spells;
import dev.soulshift.ability.Strikes;
import dev.soulshift.ability.Summons;
import dev.soulshift.ability.Support;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Every hand-made form, in the order of the Soul Book. Health is in half hearts, speed is relative to a human.
 * Rule of thumb: whatever a form is great at, it pays for somewhere else.
 */
public final class FormCatalog {
	private FormCatalog() {
	}

	public static void init() {
		Summons.init();
		monsters();
		zombies();
		skeletons();
		illagers();
		nether();
		end();
		bosses();
		farmAnimals();
		mounts();
		wildAnimals();
		fliers();
		water();
		villageAndGolems();
	}

	private static void add(final Form.Builder form) {
		Forms.register(form.build());
	}

	/** Hostile to villages: monsters accept you, golems do not. */
	private static Form.Builder monster(final EntityType<? extends LivingEntity> type) {
		return Form.of(type).traits(MONSTER_KIN, HUNTED_BY_GOLEMS);
	}

	private static Form.Builder undead(final EntityType<? extends LivingEntity> type) {
		return monster(type).traits(UNDEAD, FREEZE_IMMUNE, BREATHLESS);
	}

	private static Form.Builder zombie(final EntityType<? extends LivingEntity> type) {
		return undead(type).traits(IRON_STOMACH, FEARED_BY_VILLAGERS);
	}

	private static Form.Builder skeleton(final EntityType<? extends LivingEntity> type) {
		return undead(type).traits(HUNTED_BY_WOLVES);
	}

	/** Lives in water and is nearly helpless on land. */
	private static Form.Builder swimmer(final EntityType<? extends LivingEntity> type) {
		return Form.of(type).traits(WATER_BREATHING, NIGHT_VISION, SWIFT_SWIMMER).add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1.0).multiply(Attributes.SUBMERGED_MINING_SPEED, 4.0);
	}

	private static void monsters() {
		add(monster(EntityTypes.CREEPER).health(20).damage(-0.5).speed(0.05).add(Attributes.SNEAKING_SPEED, 0.4).abilities(Blasts.CREEPER_BLAST)
				.becomes(LIGHTNING, EntityTypes.CREEPER));
		add(monster(EntityTypes.SPIDER).health(16).damage(1).speed(0.15).traits(CLIMB, WEB_WALKER, NIGHT_VISION, POISON_IMMUNE).abilities(Movement.POUNCE, Strikes.WEB_SHOT));
		add(
			monster(EntityTypes.CAVE_SPIDER).health(12).speed(0.2).traits(CLIMB, WEB_WALKER, NIGHT_VISION, VENOM_STRIKE, POISON_IMMUNE)
				.abilities(Movement.POUNCE, Strikes.VENOM_SPIT)
		);
		add(monster(EntityTypes.SILVERFISH).health(8).damage(-0.5).speed(0.25).traits(CLIMB, SNOW_WALKER).add(Attributes.STEP_HEIGHT, 0.5).abilities(Spells.SWARM));
		add(
			monster(EntityTypes.SLIME).health(24).damage(1).speed(-0.1).traits(BOUNCY).add(Attributes.JUMP_STRENGTH, 0.2).multiply(Attributes.ATTACK_SPEED, -0.2)
				.abilities(Movement.SLIME_SLAM)
		);
		add(
			Form.of(EntityTypes.SULFUR_CUBE).health(18).speed(-0.1).traits(BOUNCY, POISON_IMMUNE).add(Attributes.JUMP_STRENGTH, 0.15)
				.add(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE, 0.5).abilities(Blasts.SULFUR_BURST, Movement.SLIME_SLAM)
		);
		add(
			monster(EntityTypes.WITCH).health(22).damage(-0.5).speed(-0.1).traits(POISON_IMMUNE, FEARED_BY_VILLAGERS)
				.abilities(Projectiles.WITCH_BREW, Support.WITCH_SIP)
		);
		add(
			monster(EntityTypes.CREAKING).health(20).damage(3).speed(0.1).armor(4).traits(WITHER_IMMUNE, POISON_IMMUNE, BREATHLESS).add(Attributes.STEP_HEIGHT, 0.5)
				.add(Attributes.KNOCKBACK_RESISTANCE, 0.6).multiply(Attributes.ATTACK_SPEED, -0.4).abilities(Strikes.ROOT_GRIP, Support.HEARTWOOD)
		);
		add(
			monster(EntityTypes.BREEZE).health(22).speed(0.2).traits(NO_FALL_DAMAGE, PROJECTILE_WARD, BREATHLESS).add(Attributes.JUMP_STRENGTH, 0.25)
				.multiply(Attributes.GRAVITY, -0.15).multiply(Attributes.ARMOR, -0.5).abilities(Projectiles.WIND_BURST, Movement.WIND_LEAP)
		);
		add(
			undead(EntityTypes.PHANTOM).health(14).damage(2).speed(-0.3).fly(0.05F).traits(SUNBURN, NIGHT_VISION, NO_FALL_DAMAGE)
				.abilities(Movement.PHANTOM_DIVE)
		);
		add(
			zombie(EntityTypes.GIANT).health(50).damage(8).speed(0.1).maxSize(2.5F, 6.0F).add(Attributes.STEP_HEIGHT, 1.0).add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
				.add(Attributes.SAFE_FALL_DISTANCE, 6.0).add(Attributes.ENTITY_INTERACTION_RANGE, 2.5).add(Attributes.BLOCK_INTERACTION_RANGE, 2.5)
				.multiply(Attributes.ATTACK_SPEED, -0.6).abilities(Blasts.GIANT_STOMP, Strikes.DEVOUR)
		);
	}

	private static void zombies() {
		add(zombie(EntityTypes.ZOMBIE).health(24).damage(3).speed(-0.1).armor(2).traits(SUNBURN).abilities(Strikes.DEVOUR, Spells.HORDE)
				.becomes(WATER, EntityTypes.DROWNED).becomes(POWDER_SNOW, EntityTypes.FROSTBITE));
		add(zombie(EntityTypes.HUSK).health(24).damage(2).speed(-0.1).armor(2).traits(HUNGER_STRIKE).abilities(Strikes.HUNGER_WAVE, Spells.HORDE)
				.becomes(WATER, EntityTypes.ZOMBIE).becomes(POWDER_SNOW, EntityTypes.ZOMBIE));
		add(
			zombie(EntityTypes.DROWNED).health(22).damage(2).speed(-0.2).armor(2).traits(SUNBURN, WATER_BREATHING, NIGHT_VISION, SWIFT_SWIMMER)
				.add(Attributes.WATER_MOVEMENT_EFFICIENCY, 0.8).multiply(Attributes.SUBMERGED_MINING_SPEED, 4.0).abilities(Projectiles.TRIDENT_THROW, Movement.RIPTIDE)
				.becomes(POWDER_SNOW, EntityTypes.FROSTBITE)
		);
		add(
			zombie(EntityTypes.FROSTBITE).health(26).damage(2).speed(-0.1).armor(2).traits(SUNBURN, CHILL_STRIKE, MELTS, SNOW_WALKER)
				.abilities(Projectiles.ICE_BALLS, Strikes.DEVOUR)
		);
		add(
			zombie(EntityTypes.ZOMBIE_VILLAGER).health(22).damage(2).speed(-0.05).armor(2).traits(SUNBURN).add(Attributes.LUCK, 1.0)
				.abilities(Spells.HORDE, Support.HAGGLE)
		);
		add(
			undead(EntityTypes.ZOMBIFIED_PIGLIN).health(24).damage(4).speed(0.05).armor(2).traits(FIRE_IMMUNE, IRON_STOMACH).multiply(Attributes.ATTACK_SPEED, -0.15)
				.abilities(Spells.HORDE)
		);
		add(
			undead(EntityTypes.ZOMBIE_HORSE).health(26).speed(0.45).traits(SUNBURN, IRON_STOMACH).add(Attributes.STEP_HEIGHT, 0.5).add(Attributes.JUMP_STRENGTH, 0.15)
				.add(Attributes.SAFE_FALL_DISTANCE, 3.0).multiply(Attributes.ATTACK_SPEED, -0.3).abilities(Movement.GALLOP, Strikes.MULE_KICK)
		);
		add(
			undead(EntityTypes.CAMEL_HUSK).health(32).speed(0.15).traits(HUNGER_STRIKE, IRON_STOMACH).add(Attributes.STEP_HEIGHT, 0.9)
				.multiply(Attributes.JUMP_STRENGTH, -0.15).multiply(Attributes.ATTACK_SPEED, -0.3).abilities(Movement.CAMEL_DASH, Strikes.HUNGER_WAVE)
		);
		add(
			undead(EntityTypes.ZOMBIE_NAUTILUS).health(20).damage(1).speed(-0.45).armor(4).traits(SUNBURN, WATER_BREATHING, NIGHT_VISION, SWIFT_SWIMMER)
				.add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1.0).abilities(Movement.NAUTILUS_DASH)
		);
	}

	private static void skeletons() {
		add(skeleton(EntityTypes.SKELETON).health(18).traits(SUNBURN).abilities(Projectiles.BONE_SHOT, Projectiles.ARROW_VOLLEY)
				.becomes(POWDER_SNOW, EntityTypes.STRAY));
		add(skeleton(EntityTypes.STRAY).health(18).speed(-0.05).traits(SUNBURN, CHILL_STRIKE).abilities(Projectiles.FROST_SHOT, Projectiles.ARROW_VOLLEY));
		add(skeleton(EntityTypes.BOGGED).health(16).traits(SUNBURN, VENOM_STRIKE).abilities(Projectiles.BOG_SHOT));
		add(skeleton(EntityTypes.PARCHED).health(16).speed(0.05).traits(IRON_STOMACH).abilities(Projectiles.PARCHED_SHOT, Strikes.HUNGER_WAVE));
		add(
			undead(EntityTypes.WITHER_SKELETON).health(24).damage(4).speed(0.05).traits(FIRE_IMMUNE, WITHER_STRIKE, HUNTED_BY_WOLVES)
				.abilities(Strikes.SOUL_REAP)
		);
		add(
			undead(EntityTypes.SKELETON_HORSE).health(20).speed(0.5).traits(HUNTED_BY_WOLVES).add(Attributes.STEP_HEIGHT, 0.5)
				.add(Attributes.JUMP_STRENGTH, 0.2).add(Attributes.SAFE_FALL_DISTANCE, 3.0).multiply(Attributes.ATTACK_SPEED, -0.3)
				.abilities(Movement.GALLOP, Strikes.THUNDER_CALL)
		);
	}

	private static void illagers() {
		add(monster(EntityTypes.PILLAGER).health(22).damage(1).traits(FEARED_BY_VILLAGERS).abilities(Projectiles.CROSSBOW_BURST));
		add(
			monster(EntityTypes.VINDICATOR).health(24).damage(5).speed(0.05).traits(FEARED_BY_VILLAGERS).multiply(Attributes.ATTACK_SPEED, -0.2)
				.abilities(Support.AXE_FRENZY)
		);
		add(monster(EntityTypes.EVOKER).health(20).damage(-0.5).speed(-0.1).traits(FEARED_BY_VILLAGERS).abilities(Spells.EVOKER_FANGS, Spells.SUMMON_VEXES));
		add(monster(EntityTypes.ILLUSIONER).health(20).speed(0.05).traits(FEARED_BY_VILLAGERS).abilities(Spells.MIRROR_IMAGE, Spells.BLINDING_CURSE));
		add(
			monster(EntityTypes.VEX).health(8).damage(3).speed(-0.2).fly(0.045F).traits(NO_FALL_DAMAGE, FEARED_BY_VILLAGERS, BREATHLESS)
				.abilities(Movement.PHASE_DASH)
		);
		add(
			monster(EntityTypes.RAVAGER).health(50).damage(6).speed(-0.15).armor(4).traits(FEARED_BY_VILLAGERS).add(Attributes.KNOCKBACK_RESISTANCE, 0.75)
				.add(Attributes.STEP_HEIGHT, 0.5).multiply(Attributes.JUMP_STRENGTH, -0.1).multiply(Attributes.ATTACK_SPEED, -0.5)
				.abilities(Blasts.RAVAGER_ROAR, Movement.GORE)
		);
	}

	private static void nether() {
		add(
			monster(EntityTypes.BLAZE).health(20).damage(1).speed(-0.1).fly(0.03F).traits(FIRE_IMMUNE, FIRE_STRIKE, WATER_HURTS, FROST_FRAIL, NO_FALL_DAMAGE, BREATHLESS)
				.abilities(Projectiles.BLAZE_VOLLEY)
		);
		add(
			monster(EntityTypes.GHAST).health(16).damage(-0.5).speed(-0.4).fly(0.035F).maxSize(3.0F, 3.0F).traits(FIRE_IMMUNE, NO_FALL_DAMAGE)
				.abilities(Projectiles.GHAST_FIREBALL)
		);
		add(
			monster(EntityTypes.MAGMA_CUBE).health(26).damage(2).speed(-0.15).armor(4).traits(BOUNCY, FIRE_IMMUNE, FIRE_STRIKE, FROST_FRAIL)
				.add(Attributes.JUMP_STRENGTH, 0.25).multiply(Attributes.ATTACK_SPEED, -0.3).abilities(Movement.MAGMA_SLAM)
		);
		add(monster(EntityTypes.PIGLIN).health(20).damage(2).speed(0.05).add(Attributes.LUCK, 1.0).abilities(Support.BARTER, Projectiles.CROSSBOW_BURST)
				.becomes(ZOMBIFICATION, EntityTypes.ZOMBIFIED_PIGLIN));
		add(
			monster(EntityTypes.PIGLIN_BRUTE).health(40).damage(6).armor(2).add(Attributes.KNOCKBACK_RESISTANCE, 0.3).multiply(Attributes.ATTACK_SPEED, -0.35)
				.multiply(Attributes.JUMP_STRENGTH, -0.1).abilities(Strikes.CLEAVE)
					.becomes(ZOMBIFICATION, EntityTypes.ZOMBIFIED_PIGLIN)
		);
		add(
			monster(EntityTypes.HOGLIN).health(36).damage(4).speed(0.05).traits(LAUNCH_STRIKE).add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
				.multiply(Attributes.ATTACK_SPEED, -0.4).abilities(Movement.GORE).becomes(ZOMBIFICATION, EntityTypes.ZOGLIN)
		);
		add(
			undead(EntityTypes.ZOGLIN).health(36).damage(4).traits(FIRE_IMMUNE, LAUNCH_STRIKE, IRON_STOMACH).add(Attributes.KNOCKBACK_RESISTANCE, 0.6)
				.multiply(Attributes.ATTACK_SPEED, -0.4).abilities(Movement.GORE, Strikes.DEVOUR)
		);
		add(
			Form.of(EntityTypes.STRIDER).health(20).damage(-0.5).speed(-0.15).traits(LAVA_WALK, FIRE_IMMUNE, WATER_HURTS, FROST_FRAIL).add(Attributes.STEP_HEIGHT, 0.5)
				.abilities(Movement.LAVA_STRIDE)
		);
	}

	private static void end() {
		add(
			monster(EntityTypes.ENDERMAN).health(30).damage(4).speed(0.15).traits(WATER_HURTS, BLINK_DODGE).add(Attributes.STEP_HEIGHT, 0.5)
				.add(Attributes.ENTITY_INTERACTION_RANGE, 1.0).add(Attributes.BLOCK_INTERACTION_RANGE, 1.5).abilities(Movement.BLINK, Movement.SWAP)
		);
		add(monster(EntityTypes.ENDERMITE).health(8).damage(-0.5).speed(0.2).traits(SNOW_WALKER).abilities(Movement.SKIP));
		add(
			monster(EntityTypes.SHULKER).health(26).damage(-0.5).speed(-0.6).armor(14).traits(FIRE_IMMUNE, NO_FALL_DAMAGE).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.multiply(Attributes.JUMP_STRENGTH, -0.2).abilities(Projectiles.SHULKER_BULLET, Support.CLOSE_SHELL)
		);
	}

	private static void bosses() {
		add(
			monster(EntityTypes.ELDER_GUARDIAN).boss().health(50).damage(3).speed(-0.5).armor(6).maxSize(2.0F, 2.0F).traits(WATER_BREATHING, NIGHT_VISION, SWIFT_SWIMMER, THORNS)
				.add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1.0).multiply(Attributes.SUBMERGED_MINING_SPEED, 4.0).abilities(Spells.ELDER_BEAM, Spells.ELDER_CURSE)
		);
		add(
			monster(EntityTypes.WARDEN).boss().health(60).damage(9).speed(-0.1).traits(BLIND, ECHOLOCATION, FIRE_IMMUNE).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
				.multiply(Attributes.ATTACK_SPEED, -0.55).multiply(Attributes.JUMP_STRENGTH, -0.1).abilities(Spells.SONIC_BOOM, Spells.ECHO_PULSE)
		);
		add(
			undead(EntityTypes.WITHER).boss().health(60).damage(4).speed(-0.3).armor(4).fly(0.035F)
				.traits(WEB_WALKER, FIRE_IMMUNE, WITHER_STRIKE, NO_FALL_DAMAGE, FEARED_BY_VILLAGERS).abilities(Projectiles.WITHER_SKULLS, Spells.WITHER_NOVA)
		);
		add(
			monster(EntityTypes.ENDER_DRAGON).boss().health(60).damage(6).speed(-0.4).armor(6).fly(0.06F).maxSize(3.0F, 3.0F).traits(FIRE_IMMUNE, NO_FALL_DAMAGE)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0).multiply(Attributes.ATTACK_SPEED, -0.5).abilities(Spells.DRAGON_BREATH, Movement.DRAGON_RUSH)
		);
	}

	private static void farmAnimals() {
		add(Form.of(EntityTypes.COW).health(24).speed(-0.05).traits(GRAZER).abilities(Support.FRESH_MILK));
		add(Form.of(EntityTypes.MOOSHROOM).health(24).speed(-0.05).traits(GRAZER).abilities(Support.MUSHROOM_FEAST, Support.FRESH_MILK)
				.becomes(LIGHTNING, EntityTypes.MOOSHROOM));
		add(
			Form.of(EntityTypes.PIG).health(20).damage(-0.5).speed(0.05).traits(IRON_STOMACH).abilities(Support.TRUFFLE_HUNT, Support.MUD_ROLL)
				.becomes(LIGHTNING, EntityTypes.ZOMBIFIED_PIGLIN)
		);
		add(Form.of(EntityTypes.SHEEP).health(18).damage(-0.5).traits(GRAZER, FREEZE_IMMUNE, HUNTED_BY_WOLVES).abilities(Support.WOOLLY_GUARD));
		add(
			Form.of(EntityTypes.CHICKEN).health(8).damage(-0.5).speed(0.05).traits(GLIDE, HUNTED_BY_FOXES).abilities(Movement.FLUTTER, Support.LAY_EGG)
		);
		add(
			Form.of(EntityTypes.RABBIT).health(6).damage(-0.5).speed(0.35).traits(SNOW_WALKER, HUNTED_BY_WOLVES, HUNTED_BY_FOXES).add(Attributes.JUMP_STRENGTH, 0.2)
				.add(Attributes.SAFE_FALL_DISTANCE, 5.0).abilities(Movement.HIGH_LEAP)
		);
	}

	private static void mounts() {
		add(mount(EntityTypes.HORSE).health(24).speed(0.55).add(Attributes.JUMP_STRENGTH, 0.2).abilities(Movement.GALLOP));
		add(mount(EntityTypes.DONKEY).health(24).speed(0.3).add(Attributes.JUMP_STRENGTH, 0.1).abilities(Strikes.MULE_KICK));
		add(mount(EntityTypes.MULE).health(26).speed(0.35).add(Attributes.JUMP_STRENGTH, 0.1).abilities(Strikes.MULE_KICK, Movement.GALLOP));
		add(mount(EntityTypes.LLAMA).health(24).speed(0.05).abilities(Projectiles.LLAMA_SPIT));
		add(mount(EntityTypes.TRADER_LLAMA).health(22).speed(0.1).abilities(Projectiles.LLAMA_SPIT, Support.STRANGE_WARES));
		add(
			mount(EntityTypes.CAMEL).health(32).speed(0.15).multiply(Attributes.JUMP_STRENGTH, -0.15).add(Attributes.STEP_HEIGHT, 0.4).abilities(Movement.CAMEL_DASH)
		);
	}

	/** Big hoofed animals: fast over hills, clumsy in a fight. */
	private static Form.Builder mount(final EntityType<? extends LivingEntity> type) {
		return Form.of(type).traits(GRAZER).add(Attributes.STEP_HEIGHT, 0.5).add(Attributes.SAFE_FALL_DISTANCE, 3.0).multiply(Attributes.ATTACK_SPEED, -0.3);
	}

	private static void wildAnimals() {
		add(Form.of(EntityTypes.WOLF).health(18).damage(2).speed(0.2).traits(SCARES_SKELETONS, IRON_STOMACH).abilities(Spells.WOLF_HOWL, Movement.POUNCE));
		add(
			Form.of(EntityTypes.CAT).health(12).speed(0.2).traits(SCARES_CREEPERS, NO_FALL_DAMAGE, NIGHT_VISION).add(Attributes.SNEAKING_SPEED, 0.4)
				.abilities(Support.PURR, Movement.POUNCE)
		);
		add(
			Form.of(EntityTypes.OCELOT).health(12).damage(1).speed(0.35).traits(SCARES_CREEPERS, NO_FALL_DAMAGE, NIGHT_VISION).add(Attributes.SNEAKING_SPEED, 0.5)
				.abilities(Movement.POUNCE)
		);
		add(
			Form.of(EntityTypes.FOX).health(12).damage(1).speed(0.25).traits(NIGHT_VISION, SNOW_WALKER, HUNTED_BY_WOLVES).add(Attributes.SAFE_FALL_DISTANCE, 3.0)
				.abilities(Movement.POUNCE, Strikes.SNATCH)
		);
		add(
			Form.of(EntityTypes.GOAT).health(18).damage(1).speed(0.05).traits(GRAZER).add(Attributes.JUMP_STRENGTH, 0.2).add(Attributes.SAFE_FALL_DISTANCE, 7.0)
				.multiply(Attributes.ATTACK_SPEED, -0.2).abilities(Movement.GOAT_RAM, Movement.HIGH_LEAP)
		);
		add(
			Form.of(EntityTypes.PANDA).health(28).damage(3).speed(-0.15).add(Attributes.KNOCKBACK_RESISTANCE, 0.3).multiply(Attributes.ATTACK_SPEED, -0.3)
				.abilities(Blasts.PANDA_SNEEZE)
		);
		add(
			Form.of(EntityTypes.POLAR_BEAR).health(32).damage(4).traits(FREEZE_IMMUNE, MELTS).add(Attributes.WATER_MOVEMENT_EFFICIENCY, 0.5)
				.multiply(Attributes.ATTACK_SPEED, -0.35).abilities(Strikes.MAUL)
		);
		add(Form.of(EntityTypes.ARMADILLO).health(14).damage(-0.5).speed(-0.1).armor(8).traits(SCARES_SPIDERS).abilities(Support.ROLL_UP));
		add(
			Form.of(EntityTypes.SNIFFER).health(34).damage(-0.5).speed(-0.2).armor(2).traits(GRAZER).add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
				.add(Attributes.LUCK, 2.0).multiply(Attributes.BLOCK_BREAK_SPEED, 0.3).abilities(Support.DIG_SEEDS)
		);
		add(
			Form.of(EntityTypes.TURTLE).health(26).damage(-0.5).speed(-0.4).armor(12).traits(WATER_BREATHING, SWIFT_SWIMMER).add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1.0)
				.abilities(Support.SHELL_UP)
		);
		add(
			Form.of(EntityTypes.FROG).health(12).speed(0.05).traits(WATER_BREATHING).add(Attributes.JUMP_STRENGTH, 0.2).add(Attributes.SAFE_FALL_DISTANCE, 5.0)
				.add(Attributes.WATER_MOVEMENT_EFFICIENCY, 0.6).abilities(Strikes.FROG_TONGUE, Movement.FROG_LEAP)
		);
	}

	private static void fliers() {
		add(Form.of(EntityTypes.BAT).health(6).damage(-0.5).speed(-0.3).fly(0.035F).traits(ECHOLOCATION, BLIND, NO_FALL_DAMAGE).abilities(Strikes.VAMPIRE_BITE, Spells.ECHO_PULSE));
		add(
			Form.of(EntityTypes.BEE).health(8).damage(-0.5).speed(-0.3).fly(0.03F).traits(VENOM_STRIKE, WATER_HURTS, NO_FALL_DAMAGE)
				.abilities(Strikes.LAST_STING, Support.POLLINATE)
		);
		add(Form.of(EntityTypes.PARROT).health(8).damage(-0.5).speed(-0.2).fly(0.04F).traits(NO_FALL_DAMAGE).abilities(Support.MIMICRY));
		add(
			Form.of(EntityTypes.ALLAY).health(12).damage(-0.9).speed(-0.2).fly(0.045F).traits(NO_FALL_DAMAGE).add(Attributes.BLOCK_INTERACTION_RANGE, 1.0)
				.abilities(Support.ITEM_MAGNET, Support.SOOTHING_SONG)
		);
		add(
			Form.of(EntityTypes.HAPPY_GHAST).health(24).damage(-0.9).speed(-0.5).fly(0.035F).maxSize(3.0F, 3.0F).traits(NO_FALL_DAMAGE, FREEZE_IMMUNE)
				.abilities(Support.UPDRAFT, Support.SOOTHING_SONG)
		);
	}

	private static void water() {
		add(swimmer(EntityTypes.COD).health(6).damage(-0.5).speed(-0.6).traits(DRIES_OUT).abilities(Movement.DART));
		add(swimmer(EntityTypes.SALMON).health(8).damage(-0.5).speed(-0.5).traits(DRIES_OUT).add(Attributes.JUMP_STRENGTH, 0.1).abilities(Movement.DART, Movement.DOLPHIN_LEAP));
		add(swimmer(EntityTypes.TROPICAL_FISH).health(6).damage(-0.5).speed(-0.6).traits(DRIES_OUT).abilities(Movement.DART, Support.SCALE_FLASH));
		add(swimmer(EntityTypes.PUFFERFISH).health(8).damage(-0.5).speed(-0.6).traits(DRIES_OUT, VENOM_THORNS, POISON_IMMUNE).abilities(Blasts.PUFF_UP));
		add(swimmer(EntityTypes.TADPOLE).health(6).damage(-0.9).speed(-0.6).traits(DRIES_OUT).abilities(Movement.DART));
		add(swimmer(EntityTypes.SQUID).health(14).damage(-0.5).speed(-0.6).traits(DRIES_OUT).abilities(Blasts.INK_CLOUD));
		add(swimmer(EntityTypes.GLOW_SQUID).health(14).damage(-0.5).speed(-0.6).traits(DRIES_OUT).abilities(Blasts.GLOW_FLASH));
		add(
			swimmer(EntityTypes.AXOLOTL).health(16).damage(1).speed(-0.4).driesOutAfter(300).abilities(Support.PLAY_DEAD, Movement.DART)
		);
		// Dolphins breathe air, so no gills: they hold their breath for a long time instead.
		add(
			Form.of(EntityTypes.DOLPHIN).health(16).damage(2).speed(-0.6).driesOutAfter(240).traits(NIGHT_VISION, SWIFT_SWIMMER).add(Attributes.WATER_MOVEMENT_EFFICIENCY, 1.0)
				.add(Attributes.OXYGEN_BONUS, 8.0).abilities(Movement.DOLPHIN_LEAP, Spells.ECHO_PULSE)
		);
		add(swimmer(EntityTypes.NAUTILUS).health(18).speed(-0.5).armor(6).traits(DRIES_OUT, POISON_IMMUNE).abilities(Movement.NAUTILUS_DASH, Support.NAUTILUS_BREATH));
		add(
			swimmer(EntityTypes.GUARDIAN).health(28).damage(2).speed(-0.5).armor(2).traits(MONSTER_KIN, HUNTED_BY_GOLEMS, THORNS)
				.abilities(Spells.GUARDIAN_BEAM)
		);
	}

	private static void villageAndGolems() {
		add(Form.of(EntityTypes.VILLAGER).health(20).damage(-0.5).speed(-0.05).add(Attributes.LUCK, 2.0).abilities(Support.HAGGLE, Spells.CALL_GOLEM)
				.becomes(LIGHTNING, EntityTypes.WITCH).becomes(ZOMBIE_BITE, EntityTypes.ZOMBIE_VILLAGER));
		add(Form.of(EntityTypes.WANDERING_TRADER).health(20).damage(-0.5).speed(0.1).add(Attributes.LUCK, 1.0).abilities(Support.STRANGE_WARES, Support.VANISH));
		add(
			Form.of(EntityTypes.IRON_GOLEM).health(50).damage(8).speed(-0.3).armor(6).traits(LAUNCH_STRIKE, NO_FALL_DAMAGE, POISON_IMMUNE, BREATHLESS)
				.add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.STEP_HEIGHT, 0.5).multiply(Attributes.ATTACK_SPEED, -0.6).abilities(Blasts.GROUND_SLAM)
		);
		add(
			Form.of(EntityTypes.SNOW_GOLEM).health(12).damage(-0.5).speed(0.05).traits(MELTS, WATER_HURTS, FREEZE_IMMUNE, NO_FALL_DAMAGE, BREATHLESS)
				.abilities(Projectiles.SNOWBALL_BARRAGE)
		);
		add(
			Form.of(EntityTypes.COPPER_GOLEM).health(16).speed(-0.05).armor(6).traits(POISON_IMMUNE, NO_FALL_DAMAGE, BREATHLESS).add(Attributes.STEP_HEIGHT, 0.5)
				.abilities(Strikes.STATIC_SHOCK, Support.ITEM_MAGNET).becomes(LIGHTNING, EntityTypes.COPPER_GOLEM)
		);
	}
}
