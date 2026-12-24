package dev.soulshift;

import dev.soulshift.data.SoulData;
import dev.soulshift.form.FormCatalog;
import dev.soulshift.net.Net;
import dev.soulshift.world.ModSounds;
import dev.soulshift.world.ShapeEvents;
import dev.soulshift.world.SoulCommand;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Soulshift implements ModInitializer {
	public static final String ID = "soulshift";
	public static final Logger LOG = LoggerFactory.getLogger("Soulshift");

	public static Identifier id(final String path) {
		return Identifier.fromNamespaceAndPath(ID, path);
	}

	@Override
	public void onInitialize() {
		Config.load();
		SoulData.init();
		ModSounds.init();
		FormCatalog.init();
		Net.init();
		ShapeEvents.init();
		SoulCommand.init();
	}
}
