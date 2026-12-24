package dev.soulshift.form;

import net.minecraft.world.entity.EntityTypes;

/** Every hand-made form. */
public final class FormCatalog {
	private FormCatalog() {
	}

	public static void init() {
		Forms.register(Form.of(EntityTypes.ZOMBIE).health(24).damage(3).speed(-0.1).armor(2)
			.traits(Trait.UNDEAD, Trait.SUNBURN, Trait.IRON_STOMACH, Trait.MONSTER_KIN, Trait.HUNTED_BY_GOLEMS, Trait.FEARED_BY_VILLAGERS).build());
	}
}
