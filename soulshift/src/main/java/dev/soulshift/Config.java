package dev.soulshift;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.FriendlyByteBuf;

/** Server side rules, stored in config/soulshift.json. */
public final class Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final int MAX_SECONDS = 3600;
	private static Config instance = new Config();

	/** Dying in a form breaks the form instead of killing you. */
	public boolean soulBreak = true;
	public int soulBreakCooldownSeconds = 60;
	public int shiftCooldownSeconds = 3;
	/** Undead forms burn in daylight without a helmet. */
	public boolean sunburn = true;
	/** Forms change like the real mobs: zombies in deep water, pigs hit by lightning and so on. */
	public boolean transformations = true;
	/** Monsters ignore players in a fitting form until provoked. */
	public boolean mobsRespectForms = true;
	/** Flying in a form uses up food. */
	public boolean flightCostsFood = true;
	/** Abilities such as the creeper blast may break blocks (only if the mobGriefing game rule also allows it). */
	public boolean abilitiesBreakBlocks = true;

	public static Config get() {
		return instance;
	}

	/** Replaces the rules and saves them. */
	public static void change(final Config rules) {
		instance = rules.clamped();
		try {
			Files.createDirectories(file().getParent());
			Files.writeString(file(), GSON.toJson(instance));
		} catch (IOException e) {
			Soulshift.LOG.warn("Could not save {}", file(), e);
		}
	}

	public Config copy() {
		return GSON.fromJson(GSON.toJson(this), Config.class);
	}

	/** A copy with waiting times that make sense. */
	public Config clamped() {
		Config copy = this.copy();
		copy.soulBreakCooldownSeconds = Math.clamp(copy.soulBreakCooldownSeconds, 0, MAX_SECONDS);
		copy.shiftCooldownSeconds = Math.clamp(copy.shiftCooldownSeconds, 0, MAX_SECONDS);
		return copy;
	}

	public void write(final FriendlyByteBuf buf) {
		buf.writeBoolean(this.soulBreak);
		buf.writeVarInt(this.soulBreakCooldownSeconds);
		buf.writeVarInt(this.shiftCooldownSeconds);
		buf.writeBoolean(this.sunburn);
		buf.writeBoolean(this.transformations);
		buf.writeBoolean(this.mobsRespectForms);
		buf.writeBoolean(this.flightCostsFood);
		buf.writeBoolean(this.abilitiesBreakBlocks);
	}

	public static Config read(final FriendlyByteBuf buf) {
		Config rules = new Config();
		rules.soulBreak = buf.readBoolean();
		rules.soulBreakCooldownSeconds = buf.readVarInt();
		rules.shiftCooldownSeconds = buf.readVarInt();
		rules.sunburn = buf.readBoolean();
		rules.transformations = buf.readBoolean();
		rules.mobsRespectForms = buf.readBoolean();
		rules.flightCostsFood = buf.readBoolean();
		rules.abilitiesBreakBlocks = buf.readBoolean();
		return rules;
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("soulshift.json");
	}

	static void load() {
		Path file = file();
		try {
			if (Files.exists(file)) {
				Config read = GSON.fromJson(Files.readString(file), Config.class);
				if (read != null) {
					instance = read;
				}
			}

			Files.createDirectories(file.getParent());
			Files.writeString(file, GSON.toJson(instance));
		} catch (IOException | JsonParseException e) {
			Soulshift.LOG.warn("Could not read {}, using the default settings", file, e);
		}
	}
}
