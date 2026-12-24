package dev.soulshift.test;

import com.mojang.authlib.GameProfile;
import dev.soulshift.ability.Blasts;
import dev.soulshift.ability.Movement;
import dev.soulshift.ability.Projectiles;
import dev.soulshift.ability.Spells;
import dev.soulshift.ability.Strikes;
import dev.soulshift.data.SoulData;
import dev.soulshift.form.Ability;
import dev.soulshift.form.Form;
import dev.soulshift.form.Forms;
import dev.soulshift.world.ShapeManager;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The powers of the forms, on a real server. */
public final class SoulshiftAbilityTests {
	private static ServerPlayer player(final GameTestHelper helper, final EntityType<?> form) {
		return player(helper, form, 1, 1);
	}

	/** Stands on a stone floor at the given height, looking along the z axis. */
	private static ServerPlayer player(final GameTestHelper helper, final EntityType<?> form, final int floor, final int mastery) {
		CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "power-tester"), false);
		ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation());
		Connection connection = new Connection(PacketFlow.SERVERBOUND);
		new EmbeddedChannel(connection);
		helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
		player.setGameMode(GameType.SURVIVAL);
		player.connection.handleAcceptPlayerLoad(new ServerboundPlayerLoadedPacket());
		for (int x = 0; x < 8; x++) {
			for (int z = 0; z < 8; z++) {
				helper.setBlock(new BlockPos(x, floor, z), Blocks.STONE);
			}
		}

		player.snapTo(helper.absoluteVec(new Vec3(4.5, floor + 1.0, mastery == 3 ? 3.5 : 1.5)), 0.0F, 0.0F);
		player.setOnGround(true);
		helper.assertTrue(ShapeManager.shift(player, Forms.of(form), new CompoundTag(), mastery), "could not shift into " + form);
		return player;
	}

	private static void lookAt(final ServerPlayer player, final Vec3 point) {
		Vec3 way = point.subtract(player.getEyePosition());
		player.setYRot((float)Math.toDegrees(Math.atan2(-way.x, way.z)));
		player.setXRot((float)-Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
	}

	private static boolean use(final ServerPlayer player, final Ability ability) {
		return ability.action().use(player, 1);
	}

	/** Always takes the player out again, also after a failed check. */
	private static void finish(final GameTestHelper helper, final ServerPlayer player, final int delay, final Consumer<ServerPlayer> check) {
		helper.runAfterDelay(delay, () -> {
			try {
				check.accept(player);
			} finally {
				helper.getLevel().getServer().getPlayerList().remove(player);
			}

			helper.succeed();
		});
	}

	private static List<Projectile> shots(final GameTestHelper helper, final ServerPlayer owner) {
		return helper.getLevel().getEntitiesOfClass(Projectile.class, owner.getBoundingBox().inflate(16.0), p -> p.getOwner() == owner);
	}

	private static Wolf petOf(final GameTestHelper helper, final ServerPlayer player, final int x, final int z) {
		Wolf wolf = helper.spawnWithNoFreeWill(EntityTypes.WOLF, x, 2, z);
		wolf.tame(player);
		return wolf;
	}

	/** Uses every power with a victim in front and behind, and lets it run to its end. */
	@GameTest(maxTicks = 1000, skyAccess = true)
	public void everyPowerRunsToItsEnd(final GameTestHelper helper) {
		Map<String, Form> powers = new LinkedHashMap<>();
		for (Form form : Forms.catalog().values()) {
			for (Ability ability : form.abilities()) {
				powers.putIfAbsent(ability.id(), form);
			}
		}

		// These need water, soil, plants, monsters or a weapon to take.
		Set<String> needsMore = Set.of("dolphin_leap", "riptide", "truffle_hunt", "dig_seeds", "pollinate", "mimicry", "snatch", "fresh_milk");
		List<String> ids = List.copyOf(powers.keySet());
		List<String> problems = new ArrayList<>();
		int layers = 18;
		for (int start = 0; start < ids.size(); start += layers) {
			List<String> batch = ids.subList(start, Math.min(start + layers, ids.size()));
			int begin = start / layers * 120 + 1;
			List<ServerPlayer> players = new ArrayList<>();
			helper.runAfterDelay(begin, () -> {
				for (int i = 0; i < batch.size(); i++) {
					String id = batch.get(i);
					int floor = 10 + i * 14;
					ServerPlayer player = player(helper, powers.get(id).type(), floor, 3);
					players.add(player);
					player.getInventory().add(new ItemStack(Items.GOLD_INGOT));
					player.setHealth(player.getMaxHealth() * 0.7F);
					Mob cow = helper.spawnWithNoFreeWill(EntityTypes.COW, 4, floor + 1, 6);
					helper.spawnWithNoFreeWill(EntityTypes.COW, 4, floor + 1, 1);
					lookAt(player, id.equals("blink") ? helper.absoluteVec(new Vec3(2.5, floor + 1.0, 6.5)) : cow.getBoundingBox().getCenter());
					Ability ability = powers.get(id).abilities().stream().filter(a -> a.id().equals(id)).findFirst().orElseThrow();
					boolean used = ability.action().use(player, 3);
					if (used == needsMore.contains(id)) {
						problems.add(id + (used ? " worked without what it needs" : " was refused"));
					}
				}
			});
			helper.runAfterDelay(begin + 110, () -> {
				for (int i = 0; i < batch.size(); i++) {
					ServerPlayer player = players.get(i);
					if (!player.isAlive() || SoulData.shape(player) == null) {
						problems.add(batch.get(i) + " killed its user");
					}

					helper.getLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(6.0)).forEach(Entity::discard);
					helper.getLevel().getServer().getPlayerList().remove(player);
				}
			});
		}

		helper.runAfterDelay((ids.size() / layers + 1) * 120 + 5, () -> {
			helper.assertTrue(problems.isEmpty(), Component.literal(String.join("; ", problems)));
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 80)
	public void creeperBlastHurtsOthersAndLeavesThePlayerWeak(final GameTestHelper helper) {
		ServerPlayer player = player(helper, EntityTypes.CREEPER);
		Mob cow = helper.spawnWithNoFreeWill(EntityTypes.COW, 4, 2, 3);
		Wolf pet = petOf(helper, player, 5, 2);
		float cowHealth = cow.getHealth();
		float petHealth = pet.getHealth();
		helper.assertTrue(use(player, Blasts.CREEPER_BLAST), "blast refused");
		helper.assertValueEqual(cow.getHealth(), cowHealth, "health before the fuse burned down");
		finish(helper, player, 40, p -> {
			helper.assertTrue(cow.getHealth() < cowHealth, "the blast did not hurt the cow");
			helper.assertValueEqual(pet.getHealth(), petHealth, "health of the own pet");
			helper.assertTrue(p.isAlive() && SoulData.shape(p) != null, "the creeper did not survive its own blast");
			helper.assertTrue(p.getHealth() <= 4.0F, "the blast was free: " + p.getHealth());
		});
	}

	@GameTest(maxTicks = 60)
	public void fishAreFastInWaterOnly(final GameTestHelper helper) {
		ServerPlayer player = player(helper, EntityTypes.COD);
		double onLand = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
		player.level().setBlockAndUpdate(player.blockPosition(), Blocks.WATER.defaultBlockState());
		helper.onEachTick(() -> {
			if (!player.isRemoved()) {
				player.doTick();
			}
		});
		finish(helper, player, 10, p -> {
			helper.assertTrue(p.isInWater(), "the test pool is dry");
			helper.assertTrue(onLand < 0.05, "a cod runs on land: " + onLand);
			helper.assertTrue(p.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.13, "a cod swims slowly: " + p.getAttributeValue(Attributes.MOVEMENT_SPEED));
		});
	}

	@GameTest(maxTicks = 80)
	public void blastIsCancelledByShiftingBack(final GameTestHelper helper) {
		ServerPlayer player = player(helper, EntityTypes.CREEPER);
		Mob cow = helper.spawnWithNoFreeWill(EntityTypes.COW, 4, 2, 3);
		float before = cow.getHealth();
		use(player, Blasts.CREEPER_BLAST);
		ShapeManager.unshift(player, false);
		finish(helper, player, 40, p -> helper.assertValueEqual(cow.getHealth(), before, "health after a cancelled blast"));
	}

	@GameTest(skyAccess = true)
	public void endermanTeleportsWhereTheyLook(final GameTestHelper helper) {
		ServerPlayer player = player(helper, EntityTypes.ENDERMAN);
		Vec3 start = player.position();
		Vec3 goal = helper.absoluteVec(new Vec3(2.5, 2.0, 6.5));
		lookAt(player, goal);
		helper.assertTrue(use(player, Movement.BLINK), "teleport refused");
		helper.assertTrue(player.position().distanceTo(goal) < 1.0, "landed at " + player.position() + " instead of " + goal);
		helper.assertTrue(helper.getLevel().noCollision(player), "stuck in a block");
		player.snapTo(start, 0.0F, -90.0F);
		helper.assertTrue(!use(player, Movement.BLINK), "teleported into the empty sky");
		helper.assertValueEqual(player.position(), start, "position after a refused teleport");
		finish(helper, player, 1, p -> { });
	}

	@GameTest(maxTicks = 60)
	public void skeletonShootsWithoutAmmo(final GameTestHelper helper) {
		ServerPlayer player = player(helper, EntityTypes.SKELETON);
		Mob cow = helper.spawnWithNoFreeWill(EntityTypes.COW, 4, 2, 5);
		float before = cow.getHealth();
		lookAt(player, cow.getBoundingBox().getCenter());
		helper.assertTrue(use(player, Projectiles.BONE_SHOT), "shot refused");
		helper.assertValueEqual(shots(helper, player).size(), 1, "arrows");
		finish(helper, player, 20, p -> helper.assertTrue(cow.getHealth() < before, "the arrow missed"));
	}

	@GameTest(maxTicks = 80)
	public void projectilesSpareOwnerAndPets(final GameTestHelper helper) {
		ServerPlayer player = player(helper, EntityTypes.GHAST);
		Wolf pet = petOf(helper, player, 4, 5);
		// The fireball spares pets, but the fire it leaves on the ground burns everyone.
		pet.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 200));
		Mob cow = helper.spawnWithNoFreeWill(EntityTypes.COW, 5, 2, 5);
		float health = player.getHealth();
		float petHealth = pet.getHealth();
		float cowHealth = cow.getHealth();
		lookAt(player, helper.absoluteVec(new Vec3(4.5, 2.0, 4.5)));
		helper.assertTrue(use(player, Projectiles.GHAST_FIREBALL), "fireball refused");
		finish(helper, player, 50, p -> {
			helper.assertTrue(cow.getHealth() < cowHealth, "the fireball did nothing");
			helper.assertValueEqual(p.getHealth(), health, "health of the shooter");
			helper.assertValueEqual(pet.getHealth(), petHealth, "health of the own pet");
		});
	}

	@GameTest(maxTicks = 80)
	public void everyShotOfAVolleyCounts(final GameTestHelper helper) {
		ServerPlayer player = player(helper, EntityTypes.PILLAGER);
		Mob golem = helper.spawnWithNoFreeWill(EntityTypes.IRON_GOLEM, 4, 2, 5);
		lookAt(player, golem.getBoundingBox().getCenter());
		float before = golem.getHealth();
		helper.assertTrue(use(player, Projectiles.CROSSBOW_BURST), "burst refused");
		finish(helper, player, 40, p -> helper.assertTrue(before - golem.getHealth() >= 9.0F, "only " + (before - golem.getHealth()) + " damage from three bolts"));
	}

	@GameTest(maxTicks = 700)
	public void hordeServesItsOwnerAndDisappears(final GameTestHelper helper) {
		ServerPlayer player = player(helper, EntityTypes.HUSK);
		helper.assertTrue(use(player, Spells.HORDE), "nobody came");
		List<? extends Entity> horde = helper.getLevel().getEntities(EntityTypes.HUSK, player.getBoundingBox().inflate(6.0), Entity::isAlive);
		helper.assertValueEqual(horde.size(), 3, "summoned husks");
		Zombie husk = (Zombie)horde.getFirst();
		float health = player.getHealth();
		ShapeManager.unshift(player, false);
		TargetingConditions sight = TargetingConditions.forCombat().ignoreLineOfSight();
		helper.assertTrue(!sight.test(helper.getLevel(), husk, player), "a summoned husk hunts its owner");
		player.hurtServer(helper.getLevel(), player.damageSources().mobAttack(husk), 5.0F);
		helper.assertValueEqual(player.getHealth(), Math.min(health, 20.0F), "health after a hit by an own husk");
		husk.hurtServer(helper.getLevel(), player.damageSources().generic(), 1000.0F);
		helper.assertTrue(husk.isRemoved(), "a beaten summon stayed");
		finish(helper, player, 620, p -> helper.assertTrue(horde.stream().allMatch(Entity::isRemoved), "the horde stayed for good"));
	}

	@GameTest
	public void abilitiesWithoutATargetAreRefused(final GameTestHelper helper) {
		ServerPlayer player = player(helper, EntityTypes.EVOKER);
		player.setXRot(-90.0F);
		for (Ability ability : List.of(Projectiles.SHULKER_BULLET, Movement.SWAP, Strikes.FROG_TONGUE, Strikes.WEB_SHOT, Strikes.THUNDER_CALL, Strikes.MULE_KICK, Spells.GUARDIAN_BEAM)) {
			helper.assertTrue(!use(player, ability), ability.id() + " worked without a target");
		}

		Wolf pet = petOf(helper, player, 4, 3);
		lookAt(player, pet.getBoundingBox().getCenter());
		helper.assertTrue(!use(player, Strikes.WEB_SHOT), "aimed at the own pet");
		finish(helper, player, 1, p -> { });
	}

	@GameTest(maxTicks = 80)
	public void evokerFangsHurt(final GameTestHelper helper) {
		ServerPlayer player = player(helper, EntityTypes.EVOKER);
		Mob cow = helper.spawnWithNoFreeWill(EntityTypes.COW, 4, 2, 5);
		cow.setPos(helper.absoluteVec(new Vec3(4.5, 2.0, 5.5)));
		float before = cow.getHealth();
		helper.assertTrue(use(player, Spells.EVOKER_FANGS), "no fangs");
		finish(helper, player, 30, p -> helper.assertTrue(cow.getHealth() < before, "the fangs missed"));
	}

	@GameTest(maxTicks = 80)
	public void wallsAreNoObstacleForVexes(final GameTestHelper helper) {
		ServerPlayer player = player(helper, EntityTypes.VEX);
		for (int x = 2; x <= 6; x++) {
			for (int y = 2; y <= 4; y++) {
				helper.setBlock(new BlockPos(x, y, 4), Blocks.STONE);
			}
		}

		helper.assertTrue(!use(player, Movement.SWAP), "swapped with nobody");
		helper.assertTrue(use(player, Movement.PHASE_DASH), "dash refused");
		helper.assertTrue(player.getZ() > helper.absoluteVec(new Vec3(4.5, 2.0, 5.0)).z, "stopped at the wall");
		AABB box = player.getBoundingBox();
		helper.assertTrue(helper.getLevel().noCollision(player, box), "stuck in the wall");
		finish(helper, player, 1, p -> { });
	}
}
