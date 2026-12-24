package dev.soulshift;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** Server side rules, stored in config/soulshift.json. */
public final class Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static Config instance = new Config();

	/** Dying in a form breaks the form instead of killing you. */
	public boolean soulBreak = true;
	public int soulBreakCooldownSeconds = 60;
	public int shiftCooldownSeconds = 3;
	/** Undead forms burn in daylight without a helmet. */
	public boolean sunburn = true;
	/** Monsters ignore players in a fitting form until provoked. */
	public boolean mobsRespectForms = true;
	/** Flying in a form uses up food. */
	public boolean flightCostsFood = true;
	/** Abilities such as the creeper blast may break blocks (only if the mobGriefing game rule also allows it). */
	public boolean abilitiesBreakBlocks = true;

	public static Config get() {
		return instance;
	}

	static void load() {
		Path file = FabricLoader.getInstance().getConfigDir().resolve("soulshift.json");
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
