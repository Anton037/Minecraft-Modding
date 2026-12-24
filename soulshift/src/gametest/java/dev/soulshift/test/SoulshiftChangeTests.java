package dev.soulshift.test;

import com.mojang.authlib.GameProfile;
import dev.soulshift.Config;
import dev.soulshift.data.ShapeState;
import dev.soulshift.data.SoulData;
import dev.soulshift.form.Change;
import dev.soulshift.form.Form;
import dev.soulshift.form.Forms;
import dev.soulshift.form.Trait;
import dev.soulshift.net.Net;
import dev.soulshift.world.ShapeManager;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Forms behave like the real mobs, and turn into what the real mobs turn into. */
public final class SoulshiftChangeTests {
	private static ServerPlayer player(final GameTestHelper helper, final EntityType<?> type) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "changer"), false);
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		player.snapTo(helper.absoluteVec(new Vec3(4.5, 40.0, 4.5)));
		player.setNoGravity(true);
		helper.assertTrue(ShapeManager.shift(player, Forms.of(type), new CompoundTag(), 1), "could not shift into " + type);
		return player;
	}

	private static void leave(final GameTestHelper helper, final ServerPlayer player) {
		helper.getLevel().getServer().getPlayerList().remove(player);
	}

	private static void expect(final GameTestHelper helper, final ServerPlayer player, final EntityType<?> type) {
		ShapeState shape = SoulData.shape(player);
		helper.assertTrue(player.isAlive(), "player died");
		helper.assertTrue(shape != null && shape.form().equals(EntityType.getKey(type)), "expected " + type + " but got " + shape);
	}

	/** Puts the player into a column of a block and lets time pass. */
	private static void soak(final GameTestHelper helper, final ServerPlayer player, final Block block, final int ticks, final Runnable check) {
		// Whoever burns in the sun melts the powder snow around them.
		player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
		player.clearFire();
		BlockPos center = BlockPos.containing(player.position());
		List<BlockPos> column = BlockPos.betweenClosedStream(center.offset(-1, -1, -1), center.offset(1, 3, 1)).map(BlockPos::immutable).toList();
		column.forEach(pos -> helper.getLevel().setBlock(pos, block.defaultBlockState(), 2));
		Vec3 spot = Vec3.atBottomCenterOf(center);
		for (int tick = 1; tick < ticks; tick++) {
			helper.runAfterDelay(tick, () -> {
				player.snapTo(spot);
				player.doTick();
			});
		}

		helper.runAfterDelay(ticks, () -> {
			column.forEach(pos -> helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2));
			check.run();
			leave(helper, player);
			helper.succeed();
		});
	}

	private static LightningBolt bolt(final GameTestHelper helper) {
		return EntityTypes.LIGHTNING_BOLT.create(helper.getLevel(), EntitySpawnReason.COMMAND);
	}

	private static void compare(final List<String> problems, final TagKey<EntityType<?>> tag, final Trait... anyOf) {
		for (Form form : Forms.catalog().values()) {
			if (form.type().builtInRegistryHolder().is(tag) && List.of(anyOf).stream().noneMatch(form::has)) {
				problems.add(form.id().getPath() + " needs " + anyOf[0]);
			}
		}
	}

	@GameTest
	public void formsAreAsToughAsTheRealMobs(final GameTestHelper helper) {
		List<String> problems = new ArrayList<>();
		compare(problems, EntityTypeTags.CAN_BREATHE_UNDER_WATER, Trait.BREATHLESS, Trait.WATER_BREATHING);
		compare(problems, EntityTypeTags.FALL_DAMAGE_IMMUNE, Trait.NO_FALL_DAMAGE, Trait.GLIDE, Trait.BOUNCY);
		compare(problems, EntityTypeTags.POWDER_SNOW_WALKABLE_MOBS, Trait.SNOW_WALKER);
		compare(problems, EntityTypeTags.IMMUNE_TO_FREEZING, Trait.FREEZE_IMMUNE);
		compare(problems, EntityTypeTags.FREEZE_HURTS_EXTRA_TYPES, Trait.FROST_FRAIL);
		compare(problems, EntityTypeTags.DEFLECTS_PROJECTILES, Trait.PROJECTILE_WARD);
		compare(problems, EntityTypeTags.UNDEAD, Trait.UNDEAD);
		compare(problems, EntityTypeTags.IMMUNE_TO_POISON, Trait.POISON_IMMUNE, Trait.UNDEAD);
		compare(problems, EntityTypeTags.IMMUNE_TO_WITHER, Trait.WITHER_IMMUNE, Trait.UNDEAD);
		for (Form form : Forms.catalog().values()) {
			if (form.has(Trait.UNDEAD) && (form.has(Trait.POISON_IMMUNE) || form.has(Trait.WITHER_IMMUNE))) {
				problems.add(form.id().getPath() + " cannot be healed by poison or wither");
			}
		}

		helper.assertTrue(problems.isEmpty(), String.join(", ", problems));
		helper.succeed();
	}

	@GameTest
	public void changesLeadSomewhereAndHaveNames(final GameTestHelper helper) {
		for (Form form : Forms.catalog().values()) {
			for (Change change : form.changes()) {
				helper.assertTrue(Forms.of(change.into()) != null, form.id() + " turns into nothing");
			}
		}

		for (Change.Cause cause : Change.Cause.values()) {
			helper.assertTrue(Language.getInstance().has(cause.key()) && Language.getInstance().has(cause.key() + ".desc"), "no name for " + cause);
		}

		helper.succeed();
	}

	@GameTest(maxTicks = 500)
	public void breezesDoNotDrown(final GameTestHelper helper) {
		ServerPlayer player = player(helper, EntityTypes.BREEZE);
		soak(helper, player, Blocks.WATER, 420, () -> {
			expect(helper, player, EntityTypes.BREEZE);
			helper.assertValueEqual(player.getHealth(), player.getMaxHealth(), "health after 21 seconds under water");
		});
	}

	@GameTest(maxTicks = 1000)
	public void zombiesDrownIntoDrowned(final GameTestHelper helper) {
		ServerPlayer player = player(helper, EntityTypes.ZOMBIE);
		helper.runAfterDelay(850, () -> expect(helper, player, EntityTypes.ZOMBIE));
		soak(helper, player, Blocks.WATER, 930, () -> {
			expect(helper, player, EntityTypes.DROWNED);
			helper.assertTrue(SoulData.book(player).has(EntityType.getKey(EntityTypes.DROWNED)), "the new soul is not in the book");
		});
	}

	@GameTest(maxTicks = 1000)
	public void husksDrownIntoZombies(final GameTestHelper helper) {
		ServerPlayer player = player(helper, EntityTypes.HUSK);
		soak(helper, player, Blocks.WATER, 930, () -> expect(helper, player, EntityTypes.ZOMBIE));
	}

	@GameTest(maxTicks = 550)
	public void skeletonsFreezeIntoStrays(final GameTestHelper helper) {
		ServerPlayer player = player(helper, EntityTypes.SKELETON);
		soak(helper, player, Blocks.POWDER_SNOW, 470, () -> expect(helper, player, EntityTypes.STRAY));
	}

	@GameTest(maxTicks = 550)
	public void zombiesFreezeIntoFrostbites(final GameTestHelper helper) {
		ServerPlayer player = player(helper, EntityTypes.ZOMBIE);
		soak(helper, player, Blocks.POWDER_SNOW, 470, () -> expect(helper, player, EntityTypes.FROSTBITE));
	}

	@GameTest
	public void lightningChangesForms(final GameTestHelper helper) {
		helper.assertTrue(helper.getLevel().getDifficulty() != Difficulty.PEACEFUL, "this test needs monsters");
		ServerPlayer pig = player(helper, EntityTypes.PIG);
		LightningBolt bolt = bolt(helper);
		pig.thunderHit(helper.getLevel(), bolt);
		expect(helper, pig, EntityTypes.ZOMBIFIED_PIGLIN);
		pig.thunderHit(helper.getLevel(), bolt);
		helper.assertValueEqual(pig.getHealth(), pig.getMaxHealth(), "health after the same bolt again");
		leave(helper, pig);

		ServerPlayer villager = player(helper, EntityTypes.VILLAGER);
		villager.thunderHit(helper.getLevel(), bolt(helper));
		expect(helper, villager, EntityTypes.WITCH);
		leave(helper, villager);

		ServerPlayer creeper = player(helper, EntityTypes.CREEPER);
		creeper.thunderHit(helper.getLevel(), bolt(helper));
		expect(helper, creeper, EntityTypes.CREEPER);
		helper.assertTrue(SoulData.shape(creeper).look().getBooleanOr("powered", false), "creeper is not charged");
		leave(helper, creeper);

		ServerPlayer cow = player(helper, EntityTypes.MOOSHROOM);
		cow.thunderHit(helper.getLevel(), bolt(helper));
		helper.assertValueEqual(SoulData.shape(cow).look().getStringOr("Type", ""), "brown", "mooshroom");
		cow.thunderHit(helper.getLevel(), bolt(helper));
		helper.assertValueEqual(SoulData.shape(cow).look().getStringOr("Type", ""), "red", "mooshroom after a second bolt");
		leave(helper, cow);
		helper.succeed();
	}

	@GameTest
	public void someFormsRiseAgain(final GameTestHelper helper) {
		Difficulty difficulty = helper.getLevel().getDifficulty();
		Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, 2, 2, 2);
		ServerPlayer villager = player(helper, EntityTypes.VILLAGER);
		villager.hurtServer(helper.getLevel(), helper.getLevel().damageSources().mobAttack(zombie), 1000.0F);
		helper.assertTrue(villager.isAlive(), "villager died");
		if (difficulty == Difficulty.NORMAL || difficulty == Difficulty.HARD) {
			expect(helper, villager, EntityTypes.ZOMBIE_VILLAGER);
		} else {
			helper.assertTrue(SoulData.shape(villager) == null, "zombies infect on " + difficulty);
		}

		leave(helper, villager);

		ServerPlayer piglin = player(helper, EntityTypes.PIGLIN);
		piglin.hurtServer(helper.getLevel(), piglin.damageSources().generic(), 1000.0F);
		expect(helper, piglin, EntityTypes.ZOMBIFIED_PIGLIN);
		helper.assertValueEqual(piglin.getHealth(), piglin.getMaxHealth() * 0.5F, "health after rising");
		piglin.removeAllEffects();
		// Right after a hit only a harder one counts.
		piglin.hurtServer(helper.getLevel(), piglin.damageSources().generic(), 5000.0F);
		helper.assertTrue(piglin.isAlive() && SoulData.shape(piglin) == null, "the second blow did not break the form");
		leave(helper, piglin);
		helper.succeed();
	}

	@GameTest
	public void zombieFormsInfectVillagers(final GameTestHelper helper) {
		Difficulty difficulty = helper.getLevel().getDifficulty();
		ServerPlayer player = player(helper, EntityTypes.ZOMBIE);
		for (int i = 0; i < 24; i++) {
			Villager villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, 3, 2, 3);
			villager.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000.0F);
		}

		List<ZombieVillager> risen = helper.getLevel().getEntitiesOfClass(ZombieVillager.class, new AABB(helper.absolutePos(new BlockPos(3, 2, 3))).inflate(2.0));
		boolean possible = difficulty == Difficulty.NORMAL || difficulty == Difficulty.HARD;
		helper.assertTrue(risen.isEmpty() != possible, risen.size() + " of 24 villagers rose again on " + difficulty);
		risen.forEach(ZombieVillager::discard);
		leave(helper, player);
		helper.succeed();
	}

	@GameTest
	public void onlyOperatorsChangeTheRules(final GameTestHelper helper) {
		ServerPlayer player = player(helper, EntityTypes.COW);
		Config before = Config.get();
		Config wanted = before.copy();
		wanted.sunburn = !before.sunburn;
		helper.assertTrue(!Net.changeRules(player, wanted), "a normal player changed the rules");
		helper.assertTrue(Config.get() == before, "the rules are different");
		wanted.shiftCooldownSeconds = -5;
		helper.assertValueEqual(wanted.clamped().shiftCooldownSeconds, 0, "negative waiting time");
		leave(helper, player);
		helper.succeed();
	}

	@GameTest
	public void projectilesMissBreezesAndEndermen(final GameTestHelper helper) {
		AbstractArrow arrow = EntityTypes.ARROW.create(helper.getLevel(), EntitySpawnReason.COMMAND);
		ServerPlayer breeze = player(helper, EntityTypes.BREEZE);
		for (int i = 0; i < 20; i++) {
			breeze.hurtServer(helper.getLevel(), breeze.damageSources().arrow(arrow, null), 4.0F);
		}

		helper.assertValueEqual(breeze.getHealth(), breeze.getMaxHealth(), "breeze health after 20 arrows");
		leave(helper, breeze);

		// Teleporting needs ground to land on.
		ServerPlayer enderman = player(helper, EntityTypes.ENDERMAN);
		BlockPos center = BlockPos.containing(enderman.position()).below();
		List<BlockPos> floor = BlockPos.betweenClosedStream(center.offset(-9, 0, -9), center.offset(9, 0, 9)).map(BlockPos::immutable).toList();
		floor.forEach(pos -> helper.getLevel().setBlock(pos, Blocks.STONE.defaultBlockState(), 2));
		Vec3 before = enderman.position();
		enderman.hurtServer(helper.getLevel(), enderman.damageSources().arrow(arrow, null), 4.0F);
		Vec3 after = enderman.position();
		float unhurt = enderman.getHealth();
		enderman.hurtServer(helper.getLevel(), enderman.damageSources().arrow(arrow, null), 4.0F);
		floor.forEach(pos -> helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2));
		helper.assertTrue(before.distanceTo(after) > 0.5, "enderman did not teleport");
		helper.assertValueEqual(unhurt, enderman.getMaxHealth(), "enderman health after the dodge");
		helper.assertTrue(enderman.getHealth() < unhurt, "enderman dodged twice in a row");
		leave(helper, enderman);
		helper.succeed();
	}
}
