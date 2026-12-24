package dev.soulshift.client;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.soulshift.Soulshift;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** What this player wants to see, stored in config/soulshift-client.json. Changes no rules. */
public final class ClientOptions {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static ClientOptions instance = new ClientOptions();

	/** Ability slots beside the hotbar. */
	public boolean abilityBar = true;
	/** Names of the abilities for a few seconds after a shift. */
	public boolean abilityNames = true;
	/** Tips for new players. */
	public boolean hints = true;

	public static ClientOptions get() {
		return instance;
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("soulshift-client.json");
	}

	static void load() {
		try {
			if (Files.exists(file())) {
				ClientOptions read = GSON.fromJson(Files.readString(file()), ClientOptions.class);
				if (read != null) {
					instance = read;
				}
			}
		} catch (IOException | JsonParseException e) {
			Soulshift.LOG.warn("Could not read {}, using the default settings", file(), e);
		}
	}

	public static void reset() {
		instance = new ClientOptions();
		save();
	}

	public static void save() {
		try {
			Files.createDirectories(file().getParent());
			Files.writeString(file(), GSON.toJson(instance));
		} catch (IOException e) {
			Soulshift.LOG.warn("Could not save {}", file(), e);
		}
	}
}
