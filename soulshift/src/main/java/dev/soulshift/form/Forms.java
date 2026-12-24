package dev.soulshift.form;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import org.jspecify.annotations.Nullable;

/** Looks up forms: the hand-made ones from {@link FormCatalog}, or one derived from the mob itself. */
public final class Forms {
	private static final Map<Identifier, Form> CATALOG = new LinkedHashMap<>();
	private static final Map<Identifier, Optional<Form>> DERIVED = new ConcurrentHashMap<>();

	private Forms() {
	}

	public static void register(final Form form) {
		if (CATALOG.put(form.id(), form) != null) {
			throw new IllegalStateException("Form registered twice: " + form.id());
		}
	}

	/** All hand-made forms in catalog order. */
	public static Map<Identifier, Form> catalog() {
		return CATALOG;
	}

	public static @Nullable Form get(final Identifier id) {
		Form form = CATALOG.get(id);
		// Unknown ids are not remembered: they can come from a player.
		return form != null || !BuiltInRegistries.ENTITY_TYPE.containsKey(id)
			? form
			: DERIVED.computeIfAbsent(id, key -> BuiltInRegistries.ENTITY_TYPE.getOptional(key).flatMap(Forms::derive)).orElse(null);
	}

	public static @Nullable Form of(final EntityType<?> type) {
		return get(EntityType.getKey(type));
	}

	@SuppressWarnings("unchecked")
	private static Optional<Form> derive(final EntityType<?> type) {
		if (!DefaultAttributes.hasSupplier(type)
			|| type == EntityTypes.PLAYER
			|| type == EntityTypes.ARMOR_STAND
			|| type == EntityTypes.MANNEQUIN
			|| !type.canSummon()) {
			return Optional.empty();
		}

		EntityType<? extends LivingEntity> living = (EntityType<? extends LivingEntity>)type;
		AttributeSupplier base = DefaultAttributes.getSupplier(living);
		Form.Builder form = Form.of(living).health(Math.clamp(base.getBaseValue(Attributes.MAX_HEALTH), 4.0, 60.0));
		if (base.hasAttribute(Attributes.ATTACK_DAMAGE)) {
			form.damage(Math.clamp(base.getBaseValue(Attributes.ATTACK_DAMAGE) - 1.0, 0.0, 8.0));
		}

		if (base.hasAttribute(Attributes.ARMOR)) {
			form.armor(Math.clamp(base.getBaseValue(Attributes.ARMOR), 0.0, 12.0));
		}

		if (base.hasAttribute(Attributes.FLYING_SPEED)) {
			form.fly(0.035F);
		}

		if (type.fireImmune()) {
			form.traits(Trait.FIRE_IMMUNE);
		}

		if (type.builtInRegistryHolder().is(EntityTypeTags.UNDEAD)) {
			form.traits(Trait.UNDEAD, Trait.IRON_STOMACH);
		}

		if (type.builtInRegistryHolder().is(EntityTypeTags.BURN_IN_DAYLIGHT)) {
			form.traits(Trait.SUNBURN);
		}

		if (type.builtInRegistryHolder().is(EntityTypeTags.AQUATIC)) {
			form.traits(Trait.WATER_BREATHING, Trait.DRIES_OUT);
		}

		if (type.builtInRegistryHolder().is(EntityTypeTags.CAN_BREATHE_UNDER_WATER)) {
			form.traits(Trait.BREATHLESS);
		}

		if (type.builtInRegistryHolder().is(EntityTypeTags.POWDER_SNOW_WALKABLE_MOBS)) {
			form.traits(Trait.SNOW_WALKER);
		}

		if (type.builtInRegistryHolder().is(EntityTypeTags.IMMUNE_TO_FREEZING)) {
			form.traits(Trait.FREEZE_IMMUNE);
		}

		if (type.builtInRegistryHolder().is(EntityTypeTags.FREEZE_HURTS_EXTRA_TYPES)) {
			form.traits(Trait.FROST_FRAIL);
		}

		// Poison and Wither heal undead forms, so for them immunity would be a loss.
		if (!type.builtInRegistryHolder().is(EntityTypeTags.UNDEAD)) {
			if (type.builtInRegistryHolder().is(EntityTypeTags.IMMUNE_TO_POISON)) {
				form.traits(Trait.POISON_IMMUNE);
			}

			if (type.builtInRegistryHolder().is(EntityTypeTags.IMMUNE_TO_WITHER)) {
				form.traits(Trait.WITHER_IMMUNE);
			}
		}

		if (type.builtInRegistryHolder().is(EntityTypeTags.FALL_DAMAGE_IMMUNE)) {
			form.traits(Trait.NO_FALL_DAMAGE);
		}

		if (type.getCategory() == MobCategory.MONSTER) {
			form.traits(Trait.MONSTER_KIN, Trait.HUNTED_BY_GOLEMS);
		}

		return Optional.of(form.build());
	}
}
