package dev.soulshift.world;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.soulshift.data.SoulData;
import dev.soulshift.form.Form;
import dev.soulshift.form.Forms;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/** /soulshift unlock|shift|human|reset, for operators. */
public final class SoulCommand {
	private static final ServerOnlyCustomSuggestion FORMS = (server, c, b) -> SuggestionContext.suggestResource(Forms.catalog().keySet(), b);

	private SoulCommand() {
	}

	public static void init() {
		CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> dispatcher.register(
			Commands.literal("soulshift")
				.requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
				.then(Commands.literal("unlock").then(Commands.argument("player", EntityArgument.player())
					.then(Commands.literal("all").executes(c -> {
						ServerPlayer player = EntityArgument.getPlayer(c, "player");
						Forms.catalog().values().forEach(form -> ShapeManager.unlock(player, form, killsOf(player, form)));
						return done(c, Component.translatable("command.soulshift.unlocked_all", player.getDisplayName()));
					}))
					.then(formArgument().executes(c -> unlock(c, 0))
						.then(Commands.argument("kills", IntegerArgument.integer(1)).executes(c -> unlock(c, IntegerArgument.getInteger(c, "kills")))))))
				.then(Commands.literal("shift").then(Commands.argument("player", EntityArgument.player()).then(formArgument().executes(c -> {
					ServerPlayer player = EntityArgument.getPlayer(c, "player");
					Form form = form(c);
					if (form == null) {
						return unknown(c);
					}

					var soul = SoulData.book(player).get(form.id());
					boolean ok = ShapeManager.shift(player, form, soul == null ? new net.minecraft.nbt.CompoundTag() : soul.look(), soul == null ? 1 : soul.mastery());
					return ok ? done(c, Component.translatable("command.soulshift.shifted", player.getDisplayName(), form.name())) : 0;
				}))))
				.then(Commands.literal("human").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
					ServerPlayer player = EntityArgument.getPlayer(c, "player");
					ShapeManager.unshift(player, true);
					return done(c, Component.translatable("command.soulshift.human", player.getDisplayName()));
				})))
				.then(Commands.literal("reset").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
					ServerPlayer player = EntityArgument.getPlayer(c, "player");
					ShapeManager.forgetAll(player);
					return done(c, Component.translatable("command.soulshift.reset", player.getDisplayName()));
				})))
		));
	}

	private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, Identifier> formArgument() {
		return Commands.argument("form", IdentifierArgument.id()).suggests(FORMS.toBrigadier());
	}

	private static int killsOf(final ServerPlayer player, final Form form) {
		var soul = SoulData.book(player).get(form.id());
		return soul == null ? 1 : soul.kills();
	}

	/** @param kills 0 keeps what the player already has */
	private static int unlock(final CommandContext<CommandSourceStack> c, final int kills) throws CommandSyntaxException {
		ServerPlayer player = EntityArgument.getPlayer(c, "player");
		Form form = form(c);
		if (form == null) {
			return unknown(c);
		}

		ShapeManager.unlock(player, form, kills == 0 ? killsOf(player, form) : kills);
		return done(c, Component.translatable("command.soulshift.unlocked", player.getDisplayName(), form.name()));
	}

	private static Form form(final CommandContext<CommandSourceStack> c) {
		return Forms.get(IdentifierArgument.getId(c, "form"));
	}

	private static int unknown(final CommandContext<CommandSourceStack> c) {
		c.getSource().sendFailure(Component.translatable("command.soulshift.unknown"));
		return 0;
	}

	private static int done(final CommandContext<CommandSourceStack> c, final Component message) {
		c.getSource().sendSuccess(() -> message, true);
		return 1;
	}
}
