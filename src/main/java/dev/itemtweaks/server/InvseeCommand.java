package dev.itemtweaks.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;

/** Server-Befehl /invsee <Spieler>. Läuft immer auf dem Server-Thread. */
final class InvseeCommand {
	private InvseeCommand() {}

	static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		ServerConfig cfg = ServerConfig.get();
		LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(cfg.commandName);

		// Rechte-Check: in 26.x über Commands.hasPermission(...) (nicht mehr über ein beliebiges Predicate)
		switch (cfg.permission) {
			case GAMEMASTER -> root.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS));
			case ADMIN -> root.requires(Commands.hasPermission(Commands.LEVEL_ADMINS));
			case OWNER -> root.requires(Commands.hasPermission(Commands.LEVEL_OWNERS));
			case EVERYONE -> { /* keine Einschränkung */ }
		}

		root.then(Commands.argument("player", EntityArgument.player()).executes(InvseeCommand::run));
		dispatcher.register(root);
	}

	private static int run(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerConfig cfg = ServerConfig.get();
		CommandSourceStack src = ctx.getSource();
		ServerPlayer viewer = src.getPlayerOrException();          // Konsole kann kein Fenster öffnen -> saubere Fehlermeldung
		ServerPlayer target = EntityArgument.getPlayer(ctx, "player");

		if (target.isRemoved()) {
			src.sendFailure(Component.literal("Player is no longer online."));
			return 0;
		}
		if (target.getUUID().equals(viewer.getUUID()) && !cfg.allowSelf) {
			src.sendFailure(Component.literal("You cannot open your own inventory with this command."));
			return 0;
		}

		boolean readOnly = cfg.readOnly;
		InvseeContainer container = new InvseeContainer(target);
		Component title = Component.literal(target.getName().getString() + (readOnly ? " (view only)" : ""));
		viewer.openMenu(new SimpleMenuProvider((id, inv, p) -> new InvseeMenu(id, inv, container, readOnly), title));

		src.sendSuccess(() -> Component.literal("Opened inventory of " + target.getName().getString()), false);
		return 1;
	}
}
