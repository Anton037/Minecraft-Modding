package dev.soulshift.test;

import com.mojang.authlib.GameProfile;
import dev.soulshift.data.SoulBook;
import dev.soulshift.data.SoulData;
import dev.soulshift.form.Ability;
import dev.soulshift.form.Form;
import dev.soulshift.form.Forms;
import dev.soulshift.world.ShapeBody;
import dev.soulshift.world.ShapeManager;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Runs on a real server. {@code gradlew runGameTest} */
public final class SoulshiftServerTests {
	private static ServerPlayer player(final GameTestHelper helper) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "soul-tester"), false);
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		player.snapTo(helper.absoluteVec(new Vec3(4.5, 2.0, 4.5)));
		return player;
	}

	private static void done(final GameTestHelper helper, final ServerPlayer player) {
		helper.getLevel().getServer().getPlayerList().remove(player);
		helper.succeed();
	}

	private static Form form(final EntityType<?> type) {
		return Forms.of(type);
	}

	private static void become(final GameTestHelper helper, final ServerPlayer player, final EntityType<?> type) {
		helper.assertTrue(ShapeManager.shift(player, form(type), new CompoundTag(), 1), "could not shift into " + type);
	}

	@GameTest
	public void killingUnlocksTheForm(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		for (int kill = 1; kill <= SoulBook.Soul.MASTERY_2; kill++) {
			Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, 2, 2, 2);
			zombie.hurtServer(helper.getLevel(), player.damageSources().playerAttack(player), 1000.0F);
			SoulBook.Soul soul = SoulData.book(player).get(form(EntityTypes.ZOMBIE).id());
			helper.assertTrue(soul != null, "no soul after a kill");
			helper.assertValueEqual(soul.kills(), kill, "kills");
			helper.assertValueEqual(soul.mastery(), kill >= SoulBook.Soul.MASTERY_2 ? 2 : 1, "mastery");
		}

		done(helper, player);
	}

	@GameTest
	public void lockedFormsAreRefused(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		ShapeManager.requestShift(player, form(EntityTypes.ZOMBIE).id());
		helper.assertTrue(SoulData.shape(player) == null, "shifted into a form without its soul");
		ShapeManager.unlock(player, form(EntityTypes.ZOMBIE), 1);
		ShapeManager.requestShift(player, form(EntityTypes.ZOMBIE).id());
		helper.assertTrue(SoulData.shape(player) != null, "could not shift into an unlocked form");
		done(helper, player);
	}

	@GameTest
	public void undeadEffectsAreReversed(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		become(helper, player, EntityTypes.ZOMBIE);
		player.setHealth(10.0F);
		MobEffects.POISON.value().applyEffectTick(helper.getLevel(), player, 0);
		helper.assertValueEqual(player.getHealth(), 11.0F, "health after poison");
		MobEffects.INSTANT_DAMAGE.value().applyInstantaneousEffect(helper.getLevel(), null, null, player, 0, 1.0);
		helper.assertTrue(player.getHealth() > 11.0F, "harming did not heal");
		player.setHealth(10.0F);
		MobEffects.REGENERATION.value().applyEffectTick(helper.getLevel(), player, 0);
		helper.assertTrue(player.getHealth() < 10.0F, "regeneration did not hurt");
		ShapeManager.unshift(player, false);
		player.setHealth(10.0F);
		MobEffects.REGENERATION.value().applyEffectTick(helper.getLevel(), player, 0);
		helper.assertValueEqual(player.getHealth(), 11.0F, "human health after regeneration");
		done(helper, player);
	}

	@GameTest
	public void formBreaksInsteadOfDeath(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		become(helper, player, EntityTypes.ZOMBIE);
		player.hurtServer(helper.getLevel(), player.damageSources().generic(), 1000.0F);
		helper.assertTrue(player.isAlive(), "player died in a form");
		helper.assertTrue(SoulData.shape(player) == null, "form did not break");
		helper.assertValueEqual(player.getMaxHealth(), 20.0F, "max health as a human");
		done(helper, player);
	}

	@GameTest
	public void monstersAreFooledUntilProvoked(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		Zombie zombie = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, 3, 2, 4);
		TargetingConditions sight = TargetingConditions.forCombat().ignoreLineOfSight();
		helper.assertTrue(sight.test(helper.getLevel(), zombie, player), "zombie should see a human");
		become(helper, player, EntityTypes.ZOMBIE);
		helper.assertTrue(!sight.test(helper.getLevel(), zombie, player), "zombie should ignore a zombie form");
		zombie.setLastHurtByMob(player);
		helper.assertTrue(sight.test(helper.getLevel(), zombie, player), "zombie should fight back");
		done(helper, player);
	}

	@GameTest
	public void bigFormsNeedRoom(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		BlockPos roof = BlockPos.containing(player.position()).above(2);
		helper.getLevel().setBlockAndUpdate(roof, Blocks.STONE.defaultBlockState());
		boolean shifted = ShapeManager.shift(player, form(EntityTypes.IRON_GOLEM), new CompoundTag(), 1);
		helper.getLevel().setBlockAndUpdate(roof, Blocks.AIR.defaultBlockState());
		helper.assertTrue(!shifted, "iron golem fit under a two block roof");
		done(helper, player);
	}

	@GameTest
	public void everyFormCanBeWornAndUsed(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		List<String> problems = new ArrayList<>();
		for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
			Form form = Forms.of(type);
			if (form == null) {
				continue;
			}

			player.snapTo(helper.absoluteVec(new Vec3(4.5, 40.0, 4.5)));
			String name = form.id().getPath();
			try {
				if (!ShapeManager.shift(player, form, new CompoundTag(), 3)) {
					problems.add(name + ": refused");
					continue;
				}

				LivingEntity body = ShapeBody.of(player);
				if (body == null || body.getType() != type) {
					problems.add(name + ": wrong body");
				}

				if (Math.abs(player.getMaxHealth() - (form.health() + 4.0)) > 0.01) {
					problems.add(name + ": health " + player.getMaxHealth());
				}

				if (player.getBbHeight() > form.maxHeight() + 0.01F || player.getEyeHeight() > player.getBbHeight()) {
					problems.add(name + ": size " + player.getBbWidth() + "x" + player.getBbHeight() + " eyes " + player.getEyeHeight());
				}

				player.tick();
				for (Ability ability : form.abilities()) {
					ability.action().use(player, 3);
				}

				ShapeManager.unshift(player, false);
				if (player.getMaxHealth() != 20.0F || player.getAbilities().mayfly || Math.abs(player.getBbHeight() - 1.8F) > 0.01F) {
					problems.add(name + ": left something behind");
				}
			} catch (RuntimeException e) {
				problems.add(name + ": " + e);
				e.printStackTrace();
				ShapeManager.unshift(player, false);
			}
		}

		helper.assertTrue(problems.isEmpty(), Component.literal(String.join("; ", problems)));
		done(helper, player);
	}

	@GameTest
	public void everyMobHasAHandMadeForm(final GameTestHelper helper) {
		List<String> missing = new ArrayList<>();
		for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
			if (DefaultAttributes.hasSupplier(type) && Forms.of(type) != null && !Forms.catalog().containsKey(EntityType.getKey(type))) {
				missing.add(EntityType.getKey(type).getPath());
			}
		}

		helper.assertTrue(missing.isEmpty(), Component.literal("no form for: " + String.join(", ", missing)));
		helper.succeed();
	}

	@GameTest
	public void everythingHasAName(final GameTestHelper helper) {
		Language language = Language.getInstance();
		List<String> missing = new ArrayList<>();
		for (Form form : Forms.catalog().values()) {
			for (Ability ability : form.abilities()) {
				for (String suffix : List.of("", ".desc")) {
					String key = "ability.soulshift." + ability.id() + suffix;
					if (!language.has(key) && !missing.contains(key)) {
						missing.add(key);
					}
				}
			}
		}

		for (var trait : dev.soulshift.form.Trait.values()) {
			for (String suffix : List.of("", ".desc")) {
				if (!language.has(trait.key() + suffix)) {
					missing.add(trait.key() + suffix);
				}
			}
		}

		helper.assertTrue(missing.isEmpty(), Component.literal("missing texts: " + String.join(", ", missing)));
		helper.succeed();
	}

	@GameTest(maxTicks = 100)
	public void poisonOverTimeHealsUndead(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		become(helper, player, EntityTypes.ZOMBIE);
		player.setHealth(5.0F);
		player.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 2));
		for (int i = 0; i < 40; i++) {
			player.doTick();
		}

		helper.assertTrue(player.getHealth() > 5.0F, "poison did not heal over time: " + player.getHealth());
		done(helper, player);
	}

	/** Puts a player high above the ground, where nothing blocks the sky. */
	private static void standInTheOpen(final GameTestHelper helper, final ServerPlayer player) {
		player.snapTo(helper.absoluteVec(new Vec3(4.5, 40.0, 4.5)));
		player.setNoGravity(true);
	}

	@GameTest(maxTicks = 100)
	public void undeadFormsBurnInTheSun(final GameTestHelper helper) {
		ServerPlayer bare = player(helper);
		ServerPlayer helmet = player(helper);
		ServerPlayer husk = player(helper);
		become(helper, bare, EntityTypes.ZOMBIE);
		become(helper, helmet, EntityTypes.ZOMBIE);
		become(helper, husk, EntityTypes.HUSK);
		helmet.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
		for (ServerPlayer player : List.of(bare, helmet, husk)) {
			standInTheOpen(helper, player);
		}

		helper.runAfterDelay(40, () -> {
			helper.assertTrue(helper.getLevel().canSeeSky(bare.blockPosition()), "the test spot has no sky");
			helper.assertTrue(bare.isOnFire(), "zombie form does not burn in the sun");
			helper.assertTrue(!helmet.isOnFire(), "a helmet should protect");
			helper.assertTrue(!husk.isOnFire(), "husk form should not burn");
			helper.getLevel().getServer().getPlayerList().remove(helmet);
			helper.getLevel().getServer().getPlayerList().remove(husk);
			done(helper, bare);
		});
	}

	@GameTest(maxTicks = 100)
	public void golemsHuntMonsterForms(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		IronGolem golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, 2, 2, 2);
		golem.setNoAi(false);
		helper.runAfterDelay(30, () -> {
			helper.assertTrue(golem.getTarget() == null, "golem attacks a human");
			become(helper, player, EntityTypes.SKELETON);
		});
		helper.runAfterDelay(60, () -> {
			helper.assertTrue(golem.getTarget() == player, "golem ignores a skeleton form");
			done(helper, player);
		});
	}

	@GameTest(maxTicks = 200)
	public void villagersRunFromZombieForms(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		for (int x = -10; x <= 18; x++) {
			for (int z = -10; z <= 18; z++) {
				helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 60, z)), Blocks.STONE.defaultBlockState());
			}
		}

		player.snapTo(helper.absoluteVec(new Vec3(4.5, 61.0, 4.5)));
		player.setNoGravity(true);
		Villager villager = helper.spawn(EntityTypes.VILLAGER, new BlockPos(6, 61, 5));
		become(helper, player, EntityTypes.ZOMBIE);
		helper.succeedWhen(() -> {
			helper.assertTrue(villager.distanceTo(player) > 6.0F, "villager stays: " + villager.distanceTo(player));
			villager.discard();
			helper.getLevel().getServer().getPlayerList().remove(player);
		});
	}

	@GameTest
	public void abilitiesGiveNoFreeItems(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.snapTo(helper.absoluteVec(new Vec3(4.5, 40.0, 4.5)), 0.0F, 0.0F);
		for (EntityType<?> type : List.of(EntityTypes.DROWNED, EntityTypes.SKELETON, EntityTypes.PILLAGER)) {
			become(helper, player, type);
			form(type).abilities().getFirst().action().use(player, 1);
		}

		List<AbstractArrow> shots = helper.getLevel().getEntitiesOfClass(AbstractArrow.class, player.getBoundingBox().inflate(6.0), shot -> shot.getOwner() == player);
		helper.assertTrue(shots.size() >= 3, "only " + shots.size() + " shots");
		for (AbstractArrow shot : shots) {
			helper.assertTrue(shot.pickup == AbstractArrow.Pickup.CREATIVE_ONLY, shot + " can be picked up");
			shot.discard();
		}

		Vec3 front = player.position().add(0.0, 0.0, 2.0);
		Villager villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, new BlockPos(4, 2, 4));
		villager.setNoGravity(true);
		villager.snapTo(front);
		villager.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_PICKAXE));
		become(helper, player, EntityTypes.FOX);
		Ability snatch = form(EntityTypes.FOX).abilities().getLast();
		helper.assertValueEqual(snatch.id(), "snatch", "second fox ability");
		helper.assertTrue(!snatch.action().use(player, 1), "stole from a villager");
		done(helper, player);
	}

	@GameTest
	public void smallFormsDoNotGetStuck(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		BlockPos hole = BlockPos.containing(helper.absoluteVec(new Vec3(4.5, 40.0, 4.5)));
		List<BlockPos> stones = BlockPos.betweenClosedStream(hole.offset(-1, 0, -1), hole.offset(1, 1, 1)).map(BlockPos::immutable).toList();
		stones.forEach(pos -> helper.getLevel().setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
		helper.getLevel().setBlockAndUpdate(hole, Blocks.STONE_SLAB.defaultBlockState());
		player.snapTo(Vec3.atBottomCenterOf(hole).add(0.0, 0.5, 0.0));
		become(helper, player, EntityTypes.SILVERFISH);
		ShapeManager.requestShift(player, null);
		helper.assertTrue(SoulData.shape(player) != null, "became human inside a gap that is too small");
		player.hurtServer(helper.getLevel(), player.damageSources().generic(), 1000.0F);
		helper.assertTrue(SoulData.shape(player) == null && player.isAlive(), "form did not break");
		boolean free = helper.getLevel().noCollision(player, EntityDimensions.scalable(0.6F, 0.6F).makeBoundingBox(player.position()).deflate(0.001));
		stones.forEach(pos -> helper.getLevel().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
		helper.assertTrue(free, "human is stuck in stone after the form broke");
		done(helper, player);
	}

	@GameTest
	public void cooldownsBelongToTheAbility(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		player.snapTo(helper.absoluteVec(new Vec3(4.5, 40.0, 4.5)));
		become(helper, player, EntityTypes.SKELETON);
		ShapeManager.useAbility(player, 0);
		long now = helper.getLevel().getGameTime();
		helper.assertTrue(SoulData.timers(player).remaining(form(EntityTypes.SKELETON).abilities().getFirst().id(), now) > 0, "no cooldown after use");
		helper.assertValueEqual(SoulData.timers(player).remaining(form(EntityTypes.CREEPER).abilities().getFirst().id(), now), 0, "cooldown of another form");
		done(helper, player);
	}

	@GameTest(maxTicks = 140)
	public void dolphinsNeedAir(final GameTestHelper helper) {
		ServerPlayer player = player(helper);
		BlockPos center = BlockPos.containing(helper.absoluteVec(new Vec3(4.5, 40.0, 4.5)));
		List<BlockPos> water = BlockPos.betweenClosedStream(center.offset(-1, 0, -1), center.offset(1, 3, 1)).map(BlockPos::immutable).toList();
		water.forEach(pos -> helper.getLevel().setBlock(pos, Blocks.WATER.defaultBlockState(), 2));
		player.snapTo(Vec3.atBottomCenterOf(center).add(0.0, 1.0, 0.0));
		become(helper, player, EntityTypes.DOLPHIN);
		player.setNoGravity(true);
		player.setAirSupply(100);
		for (int tick = 1; tick < 110; tick++) {
			helper.runAfterDelay(tick, player::doTick);
		}

		helper.runAfterDelay(110, () -> {
			water.forEach(pos -> helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2));
			helper.assertTrue(player.getAirSupply() < 100, "dolphin form breathes water: " + player.getAirSupply());
			done(helper, player);
		});
	}
}
