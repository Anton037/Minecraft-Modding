package dev.soulshift.ability;

import dev.soulshift.form.Ability;
import dev.soulshift.net.BodyAnims;
import dev.soulshift.world.Tasks;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.animal.feline.CatSoundVariants;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Protection, healing, gathering and other peaceful talents. */
public final class Support {
	public static final Ability ROLL_UP = new Ability("roll_up", Items.ARMADILLO_SCUTE, 240, (p, m) -> shell(p, 60 + 20 * m, 3, SoundEvents.ARMADILLO_ROLL, SoundEvents.ARMADILLO_UNROLL_FINISH));
	public static final Ability SHELL_UP = new Ability("shell_up", Items.TURTLE_SCUTE, 300, (p, m) -> shell(p, 80 + 20 * m, 3, SoundEvents.TURTLE_SHAMBLE, SoundEvents.TURTLE_AMBIENT_LAND));
	public static final Ability CLOSE_SHELL = new Ability("close_shell", Items.SHULKER_BOX, 240, (p, m) -> shell(p, 60 + 20 * m, 3, SoundEvents.SHULKER_CLOSE, SoundEvents.SHULKER_OPEN));
	public static final Ability HEARTWOOD = new Ability("heartwood", Items.CREAKING_HEART, 400, (p, m) -> shell(p, 50 + 10 * m, 4, SoundEvents.CREAKING_FREEZE, SoundEvents.CREAKING_UNFREEZE));
	public static final Ability PLAY_DEAD = new Ability("play_dead", Items.AXOLOTL_BUCKET, 600, Support::playDead);
	public static final Ability FRESH_MILK = new Ability("fresh_milk", Items.MILK_BUCKET, 600, Support::freshMilk);
	public static final Ability MUSHROOM_FEAST = new Ability("mushroom_feast", Items.MUSHROOM_STEW, 900, Support::mushroomFeast);
	public static final Ability WOOLLY_GUARD = new Ability("woolly_guard", Items.SHEARS, 500, Support::woollyGuard);
	public static final Ability LAY_EGG = new Ability("lay_egg", Items.EGG, 1200, Support::layEgg);
	public static final Ability MUD_ROLL = new Ability("mud_roll", Items.MUD, 400, Support::mudRoll);
	public static final Ability TRUFFLE_HUNT = new Ability("truffle_hunt", Items.BROWN_MUSHROOM, 1200, Support::truffleHunt);
	public static final Ability DIG_SEEDS = new Ability("dig_seeds", Items.TORCHFLOWER_SEEDS, 2400, Support::digSeeds);
	public static final Ability ITEM_MAGNET = new Ability("item_magnet", Items.AMETHYST_SHARD, 100, Support::itemMagnet);
	public static final Ability SOOTHING_SONG = new Ability("soothing_song", Items.NOTE_BLOCK, 600, Support::soothingSong);
	public static final Ability POLLINATE = new Ability("pollinate", Items.HONEY_BOTTLE, 400, Support::pollinate);
	public static final Ability MIMICRY = new Ability("mimicry", Items.COOKIE, 400, Support::mimicry);
	public static final Ability PURR = new Ability("purr", Items.STRING, 500, Support::purr);
	public static final Ability HAGGLE = new Ability("haggle", Items.EMERALD, 6000, Support::haggle);
	public static final Ability STRANGE_WARES = new Ability("strange_wares", Items.BUNDLE, 6000, Support::strangeWares);
	public static final Ability VANISH = new Ability("vanish", Items.POTION, 600, Support::vanish);
	public static final Ability BARTER = new Ability("barter", Items.GOLD_INGOT, 60, Support::barter);
	public static final Ability WITCH_SIP = new Ability("witch_sip", Items.GLASS_BOTTLE, 400, Support::witchSip);
	public static final Ability UPDRAFT = new Ability("updraft", Items.DRIED_GHAST, 400, Support::updraft);
	public static final Ability NAUTILUS_BREATH = new Ability("nautilus_breath", Items.CONDUIT, 600, Support::nautilusBreath);
	public static final Ability SCALE_FLASH = new Ability("scale_flash", Items.TROPICAL_FISH, 200, Support::scaleFlash);
	public static final Ability AXE_FRENZY = new Ability("axe_frenzy", Items.IRON_AXE, 500, Support::axeFrenzy);

	private static final List<Item> TRUFFLES = List.of(
		Items.BROWN_MUSHROOM, Items.RED_MUSHROOM, Items.CARROT, Items.POTATO, Items.BEETROOT, Items.HANGING_ROOTS, Items.BONE, Items.CLAY_BALL
	);
	private static final List<Item> WARES = List.of(
		Items.FERN, Items.POINTED_DRIPSTONE, Items.LILY_PAD, Items.NAUTILUS_SHELL, Items.SLIME_BALL, Items.GLOWSTONE_DUST, Items.SEA_PICKLE, Items.GUNPOWDER,
		Items.ACACIA_SAPLING, Items.CHERRY_SAPLING, Items.MANGROVE_PROPAGULE, Items.SMALL_DRIPLEAF, Items.MOSS_BLOCK, Items.BLUE_ICE
	);

	private Support() {
	}

	// Protection

	/** Hides: nearly nothing gets through, but there is no walking and hardly any fighting. */
	private static boolean shell(final ServerPlayer player, final int ticks, final int resistance, final SoundEvent close, final SoundEvent open) {
		Fx.effect(player, player, MobEffects.RESISTANCE, ticks, resistance);
		Fx.effect(player, player, MobEffects.SLOWNESS, ticks, 6);
		Fx.effect(player, player, MobEffects.WEAKNESS, ticks, 3);
		BodyAnims.send(player, BodyAnims.HIDE);
		Fx.sound(player, close);
		Tasks.later(player, ticks, p -> {
			BodyAnims.send(p, BodyAnims.UNHIDE);
			Fx.sound(p, open);
		});
		return true;
	}

	private static boolean playDead(final ServerPlayer player, final int mastery) {
		int ticks = 100;
		Fx.effect(player, player, MobEffects.REGENERATION, ticks, mastery);
		Fx.effect(player, player, MobEffects.SLOWNESS, ticks, 6);
		Fx.effect(player, player, MobEffects.WEAKNESS, ticks, 3);
		BodyAnims.send(player, BodyAnims.HIDE);
		Tasks.each(player, ticks, tick -> {
			if (tick % 10 == 1) {
				Targets.around(player, 24.0).forEach(hunter -> Blasts.loseTrack(hunter, player));
			}

			if (tick == ticks) {
				BodyAnims.send(player, BodyAnims.UNHIDE);
				Fx.sound(player, SoundEvents.AXOLOTL_SPLASH);
			}
		});
		return true;
	}

	private static boolean woollyGuard(final ServerPlayer player, final int mastery) {
		Fx.effect(player, player, MobEffects.ABSORPTION, 400, mastery);
		player.setTicksFrozen(0);
		BodyAnims.send(player, 10);
		Fx.on(player, ParticleTypes.CLOUD, 20, 0.02);
		Fx.sound(player, SoundEvents.SHEEP_SHEAR);
		return true;
	}

	private static boolean mudRoll(final ServerPlayer player, final int mastery) {
		player.clearFire();
		player.removeEffect(MobEffects.POISON);
		Fx.effect(player, player, MobEffects.FIRE_RESISTANCE, 100 + 40 * mastery, 0);
		Fx.effect(player, player, MobEffects.RESISTANCE, 100 + 40 * mastery, 0);
		Blasts.dust(player, Blocks.MUD.defaultBlockState(), 40, 0.5);
		Fx.sound(player, SoundEvents.SLIME_SQUISH, 1.0F, 0.7F);
		return true;
	}

	private static boolean axeFrenzy(final ServerPlayer player, final int mastery) {
		Fx.effect(player, player, MobEffects.STRENGTH, 120 + 20 * mastery, 1);
		Fx.effect(player, player, MobEffects.SPEED, 120 + 20 * mastery, 1);
		Fx.on(player, ParticleTypes.ANGRY_VILLAGER, 6, 0.0);
		Fx.sound(player, SoundEvents.VINDICATOR_CELEBRATE, 1.0F, 0.8F);
		return true;
	}

	private static boolean vanish(final ServerPlayer player, final int mastery) {
		Fx.effect(player, player, MobEffects.INVISIBILITY, 200 + 60 * mastery, 0);
		Targets.around(player, 24.0).forEach(hunter -> Blasts.loseTrack(hunter, player));
		Fx.on(player, ParticleTypes.POOF, 20, 0.03);
		Fx.sound(player, SoundEvents.WANDERING_TRADER_DISAPPEARED);
		return true;
	}

	// Healing and help for friends

	private static boolean freshMilk(final ServerPlayer player, final int mastery) {
		boolean helped = false;
		for (LivingEntity friend : Targets.friends(player, 6.0)) {
			List<MobEffectInstance> bad = friend.getActiveEffects().stream()
				.filter(e -> e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL)
				.toList();
			for (MobEffectInstance effect : bad) {
				helped |= friend.removeEffect(effect.getEffect());
			}

			if (!bad.isEmpty()) {
				Fx.on(friend, ParticleTypes.HAPPY_VILLAGER, 8, 0.0);
			}
		}

		if (helped) {
			Fx.sound(player, SoundEvents.COW_MILK);
		}

		return helped;
	}

	private static boolean mushroomFeast(final ServerPlayer player, final int mastery) {
		if (!player.getFoodData().needsFood() && player.getHealth() >= player.getMaxHealth()) {
			return false;
		}

		player.getFoodData().eat(5 + mastery, 0.6F);
		Fx.effect(player, player, MobEffects.REGENERATION, 100, 0);
		Fx.sound(player, SoundEvents.MOOSHROOM_MILK_SUSPICIOUSLY);
		Fx.on(player, ParticleTypes.COMPOSTER, 12, 0.02);
		return true;
	}

	private static boolean soothingSong(final ServerPlayer player, final int mastery) {
		for (LivingEntity friend : Targets.friends(player, 12.0)) {
			Fx.effect(player, friend, MobEffects.REGENERATION, 120 + 40 * mastery, 0);
			Fx.on(friend, ParticleTypes.NOTE, 4, 1.0);
		}

		float[] tune = {1.0F, 1.26F, 1.5F, 1.26F, 1.68F, 1.5F, 2.0F};
		Tasks.each(player, tune.length * 4, tick -> {
			if (tick % 4 == 0) {
				Fx.sound(player, SoundEvents.NOTE_BLOCK_BELL.value(), 0.8F, tune[tick / 4 - 1]);
			}
		});
		return true;
	}

	private static boolean purr(final ServerPlayer player, final int mastery) {
		for (LivingEntity friend : Targets.friends(player, 5.0)) {
			Fx.effect(player, friend, MobEffects.REGENERATION, 100 + 40 * mastery, friend == player ? 1 : 0);
			Fx.on(friend, ParticleTypes.HEART, 3, 0.0);
		}

		Fx.sound(player, SoundEvents.CAT_SOUNDS.get(CatSoundVariants.SoundSet.CLASSIC).adultSounds().purrSound(), 1.0F, 1.0F);
		return true;
	}

	private static boolean updraft(final ServerPlayer player, final int mastery) {
		for (LivingEntity friend : Targets.friends(player, 8.0)) {
			if (friend != player) {
				Fx.effect(player, friend, MobEffects.LEVITATION, 40, 2);
			}

			Fx.effect(player, friend, MobEffects.SLOW_FALLING, 300 + 100 * mastery, 0);
			Fx.on(friend, ParticleTypes.CLOUD, 10, 0.03);
		}

		Fx.effect(player, player, MobEffects.REGENERATION, 100, 0);
		Fx.sound(player, SoundEvents.HAPPY_GHAST_AMBIENT);
		return true;
	}

	private static boolean nautilusBreath(final ServerPlayer player, final int mastery) {
		for (LivingEntity friend : Targets.friends(player, 8.0)) {
			Fx.effect(player, friend, MobEffects.BREATH_OF_THE_NAUTILUS, 400 + 200 * mastery, 0);
			Fx.on(friend, ParticleTypes.NAUTILUS, 10, 0.5);
		}

		Fx.sound(player, SoundEvents.CONDUIT_ACTIVATE);
		return true;
	}

	/** Drinks what helps most right now, like a real witch. */
	private static boolean witchSip(final ServerPlayer player, final int mastery) {
		if (player.isOnFire()) {
			Fx.effect(player, player, MobEffects.FIRE_RESISTANCE, 600, 0);
		} else if (player.isUnderWater() && !player.hasEffect(MobEffects.WATER_BREATHING)) {
			Fx.effect(player, player, MobEffects.WATER_BREATHING, 1200, 0);
		} else if (player.getHealth() < player.getMaxHealth() - 3.0F) {
			player.heal(5.0F + mastery);
		} else {
			Fx.effect(player, player, MobEffects.SPEED, 400, 0);
		}

		Fx.on(player, ParticleTypes.WITCH, 16, 0.1);
		Fx.sound(player, SoundEvents.WITCH_DRINK);
		return true;
	}

	/** The parrot copies a creeper: monsters nearby run for their lives. */
	private static boolean mimicry(final ServerPlayer player, final int mastery) {
		int fled = 0;
		for (LivingEntity target : Targets.around(player, 10.0)) {
			if (target instanceof Enemy && target instanceof PathfinderMob mob && mob.getMaxHealth() <= 60.0F) {
				Blasts.loseTrack(mob, player);
				Vec3 away = DefaultRandomPos.getPosAway(mob, 16, 7, player.position());
				if (away != null) {
					mob.getNavigation().moveTo(away.x, away.y, away.z, 1.4);
				}

				Fx.effect(player, mob, MobEffects.WEAKNESS, 60 + 40 * mastery, 1);
				fled++;
			}
		}

		if (fled == 0) {
			return false;
		}

		Fx.on(player, ParticleTypes.NOTE, 5, 1.0);
		Fx.sound(player, SoundEvents.CREEPER_PRIMED, 1.2F, 1.4F);
		return true;
	}

	private static boolean scaleFlash(final ServerPlayer player, final int mastery) {
		List<LivingEntity> targets = Targets.around(player, 6.0);
		if (targets.isEmpty()) {
			return false;
		}

		for (LivingEntity target : targets) {
			Fx.effect(player, target, MobEffects.NAUSEA, 160, 0);
			Fx.effect(player, target, MobEffects.BLINDNESS, 40 + 20 * mastery, 0);
			Blasts.loseTrack(target, player);
		}

		Fx.on(player, ParticleTypes.WAX_ON, 30, 2.0);
		Fx.sound(player, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 1.4F);
		return true;
	}

	// Gathering and trade

	private static boolean layEgg(final ServerPlayer player, final int mastery) {
		player.spawnAtLocation(player.level(), new ItemStack(Items.EGG, mastery));
		Fx.sound(player, SoundEvents.CHICKEN_EGG);
		return true;
	}

	/** The soil the player stands on, or null when there is nothing to dig in. */
	private static @Nullable BlockState soil(final ServerPlayer player) {
		BlockState ground = player.level().getBlockState(player.getOnPos());
		return player.onGround() && ground.is(BlockTags.SNIFFER_DIGGABLE_BLOCK) ? ground : null;
	}

	private static boolean truffleHunt(final ServerPlayer player, final int mastery) {
		BlockState ground = soil(player);
		if (ground == null) {
			return false;
		}

		dig(player, ground, 30, SoundEvents.SNIFFER_SNIFFING, p -> {
			for (int i = 0; i < mastery; i++) {
				p.spawnAtLocation(p.level(), TRUFFLES.get(p.getRandom().nextInt(TRUFFLES.size())));
			}
		});
		return true;
	}

	private static boolean digSeeds(final ServerPlayer player, final int mastery) {
		BlockState ground = soil(player);
		if (ground == null) {
			return false;
		}

		dig(player, ground, 60, SoundEvents.SNIFFER_DIGGING, p -> {
			for (ItemStack found : loot(p, BuiltInLootTables.SNIFFER_DIGGING, true)) {
				p.spawnAtLocation(p.level(), found);
			}

			Fx.sound(p, SoundEvents.SNIFFER_DROP_SEED);
		});
		return true;
	}

	private static void dig(final ServerPlayer player, final BlockState ground, final int ticks, final SoundEvent sound, final Consumer<ServerPlayer> find) {
		Vec3 start = player.position();
		Fx.effect(player, player, MobEffects.SLOWNESS, ticks, 5);
		Fx.sound(player, sound);
		Tasks.each(player, ticks, tick -> {
			if (player.position().distanceToSqr(start) > 4.0) {
				return;
			}

			if (tick % 3 == 0) {
				Vec3 nose = player.position().add(Vec3.directionFromRotation(0.0F, player.getYRot()).scale(player.getBbWidth() * 0.6));
				player.level().sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), nose.x, nose.y + 0.1, nose.z, 5, 0.2, 0.05, 0.2, 0.1);
			}

			if (tick == ticks) {
				find.accept(player);
			}
		});
	}

	private static List<ItemStack> loot(final ServerPlayer player, final ResourceKey<LootTable> table, final boolean gift) {
		ServerLevel level = player.level();
		LootParams.Builder params = new LootParams.Builder(level).withParameter(LootContextParams.THIS_ENTITY, player);
		if (gift) {
			params.withParameter(LootContextParams.ORIGIN, player.position());
		}

		return level.getServer().reloadableRegistries().getLootTable(table).getRandomItems(params.create(gift ? LootContextParamSets.GIFT : LootContextParamSets.PIGLIN_BARTER));
	}

	private static boolean barter(final ServerPlayer player, final int mastery) {
		var inventory = player.getInventory();
		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			ItemStack stack = inventory.getItem(slot);
			if (stack.is(Items.GOLD_INGOT)) {
				stack.shrink(1);
				Fx.sound(player, SoundEvents.PIGLIN_ADMIRING_ITEM);
				for (ItemStack goods : loot(player, BuiltInLootTables.PIGLIN_BARTERING, false)) {
					Fx.give(player, goods);
				}

				BodyAnims.send(player, BodyAnims.SWING);
				return true;
			}
		}

		return false;
	}

	private static boolean haggle(final ServerPlayer player, final int mastery) {
		Fx.give(player, new ItemStack(Items.EMERALD, mastery));
		Fx.on(player, ParticleTypes.HAPPY_VILLAGER, 12, 0.0);
		Fx.sound(player, SoundEvents.VILLAGER_YES);
		return true;
	}

	private static boolean strangeWares(final ServerPlayer player, final int mastery) {
		for (int i = 0; i < mastery; i++) {
			Fx.give(player, new ItemStack(WARES.get(player.getRandom().nextInt(WARES.size()))));
		}

		Fx.sound(player, SoundEvents.WANDERING_TRADER_YES);
		return true;
	}

	private static boolean itemMagnet(final ServerPlayer player, final int mastery) {
		List<ItemEntity> items = player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(12.0 + 4.0 * mastery), item -> !item.hasPickUpDelay());
		if (items.isEmpty()) {
			return false;
		}

		for (ItemEntity item : items) {
			Fx.on(item, ParticleTypes.END_ROD, 2, 0.02);
			item.teleportTo(player.getX(), player.getY() + 0.2, player.getZ());
			item.setDeltaMovement(Vec3.ZERO);
		}

		Fx.sound(player, SoundEvents.ALLAY_ITEM_TAKEN);
		return true;
	}

	private static boolean pollinate(final ServerPlayer player, final int mastery) {
		ServerLevel level = player.level();
		int grown = 0;
		int radius = 2 + mastery;
		for (BlockPos pos : BlockPos.betweenClosed(player.blockPosition().offset(-radius, -2, -radius), player.blockPosition().offset(radius, 1, radius))) {
			BlockState state = level.getBlockState(pos);
			if ((state.is(BlockTags.CROPS) || state.is(BlockTags.SAPLINGS) || state.is(BlockTags.BEE_GROWABLES))
				&& player.mayInteract(level, pos)
				&& BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL), level, pos)) {
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.0);
				grown++;
			}
		}

		if (grown > 0) {
			Fx.sound(player, SoundEvents.BEE_POLLINATE);
		}

		return grown > 0;
	}
}
