package dev.soulshift.form;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.jspecify.annotations.Nullable;

/** Everything that defines what it means to be a certain mob. Immutable; built with {@link #of}. */
public final class Form {
	public record Stat(Holder<Attribute> attribute, double amount, AttributeModifier.Operation operation) {
	}

	private final EntityType<? extends LivingEntity> type;
	private final Identifier id;
	private final double health;
	private final double damage;
	private final double speed;
	private final double armor;
	private final float flySpeed;
	private final float maxWidth;
	private final float maxHeight;
	private final boolean boss;
	private final Set<Trait> traits;
	private final List<Stat> stats;
	private final List<Ability> abilities;
	private final List<Change> changes;
	private final int landSeconds;

	private Form(final Builder b) {
		this.type = b.type;
		this.id = EntityType.getKey(b.type);
		this.health = b.health;
		this.damage = b.damage;
		this.speed = b.speed;
		this.armor = b.armor;
		this.flySpeed = b.flySpeed;
		this.maxWidth = b.maxWidth;
		this.maxHeight = b.maxHeight;
		this.boss = b.boss;
		if (b.traits.contains(Trait.WATER_BREATHING)) {
			// Gills say it all.
			b.traits.remove(Trait.BREATHLESS);
		}

		this.traits = Set.copyOf(b.traits);
		this.stats = List.copyOf(b.stats);
		this.abilities = List.copyOf(b.abilities);
		this.changes = List.copyOf(b.changes);
		this.landSeconds = b.landSeconds;
	}

	public static Builder of(final EntityType<? extends LivingEntity> type) {
		return new Builder(type);
	}

	public EntityType<? extends LivingEntity> type() {
		return this.type;
	}

	public Identifier id() {
		return this.id;
	}

	public Component name() {
		return this.type.getDescription();
	}

	/** Max health in half hearts at mastery I. */
	public double health() {
		return this.health;
	}

	/** Added to attack damage. */
	public double damage() {
		return this.damage;
	}

	/** Relative walking speed change, 0.2 = 20% faster. */
	public double speed() {
		return this.speed;
	}

	public double armor() {
		return this.armor;
	}

	/** Ability flying speed; vanilla creative flight is 0.05. */
	public float flySpeed() {
		return this.flySpeed;
	}

	public float maxWidth() {
		return this.maxWidth;
	}

	public float maxHeight() {
		return this.maxHeight;
	}

	public boolean boss() {
		return this.boss;
	}

	public boolean has(final Trait trait) {
		return this.traits.contains(trait);
	}

	public Set<Trait> traits() {
		return this.traits;
	}

	public List<Stat> stats() {
		return this.stats;
	}

	/** At most two: slot 0 is the first ability key, slot 1 the second. */
	public List<Ability> abilities() {
		return this.abilities;
	}

	/** What the world can turn this form into. */
	public List<Change> changes() {
		return this.changes;
	}

	public @Nullable Change change(final Change.Cause cause) {
		for (Change change : this.changes) {
			if (change.cause() == cause) {
				return change;
			}
		}

		return null;
	}

	/** How long a form that dries out lasts on land. */
	public int landSeconds() {
		return this.landSeconds;
	}

	public static final class Builder {
		private final EntityType<? extends LivingEntity> type;
		private double health = 20.0;
		private double damage;
		private double speed;
		private double armor;
		private float flySpeed = 0.04F;
		private float maxWidth = 3.0F;
		private float maxHeight = 4.0F;
		private boolean boss;
		private final EnumSet<Trait> traits = EnumSet.noneOf(Trait.class);
		private final List<Stat> stats = new ArrayList<>();
		private final List<Ability> abilities = new ArrayList<>();
		private final List<Change> changes = new ArrayList<>();
		private int landSeconds = 30;

		private Builder(final EntityType<? extends LivingEntity> type) {
			this.type = type;
		}

		public Builder health(final double halfHearts) {
			this.health = halfHearts;
			return this;
		}

		public Builder damage(final double bonus) {
			this.damage = bonus;
			return this;
		}

		public Builder speed(final double relative) {
			this.speed = relative;
			return this;
		}

		public Builder armor(final double points) {
			this.armor = points;
			return this;
		}

		public Builder fly(final float speed) {
			this.flySpeed = speed;
			this.traits.add(Trait.FLIGHT);
			return this;
		}

		/** Caps the hitbox for very large mobs. */
		public Builder maxSize(final float width, final float height) {
			this.maxWidth = width;
			this.maxHeight = height;
			return this;
		}

		public Builder boss() {
			this.boss = true;
			return this;
		}

		public Builder traits(final Trait... traits) {
			this.traits.addAll(List.of(traits));
			return this;
		}

		public Builder add(final Holder<Attribute> attribute, final double amount) {
			this.stats.add(new Stat(attribute, amount, AttributeModifier.Operation.ADD_VALUE));
			return this;
		}

		public Builder multiply(final Holder<Attribute> attribute, final double relative) {
			this.stats.add(new Stat(attribute, relative, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
			return this;
		}

		public Builder abilities(final Ability... abilities) {
			if (abilities.length > 2) {
				throw new IllegalArgumentException("A form has two ability keys: " + this.type);
			}

			this.abilities.addAll(List.of(abilities));
			return this;
		}

		public Builder becomes(final Change.Cause cause, final EntityType<? extends LivingEntity> into) {
			this.changes.add(new Change(cause, into));
			return this;
		}

		public Builder driesOutAfter(final int seconds) {
			this.landSeconds = seconds;
			this.traits.add(Trait.DRIES_OUT);
			return this;
		}

		public Form build() {
			return new Form(this);
		}
	}
}
