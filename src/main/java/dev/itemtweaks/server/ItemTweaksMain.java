package dev.itemtweaks.server;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Gemeinsamer Einstiegspunkt (Server, Singleplayer/LAN). Enthält bewusst KEINEN Client-Code:
 * Item Tweaks läuft damit auch auf einem Dedicated Server (dort nur dieses Modul, alle Client-Mixins werden nicht geladen).
 */
public class ItemTweaksMain implements ModInitializer {
	private static final Logger LOG = LoggerFactory.getLogger("itemtweaks");

	@Override
	public void onInitialize() {
		ServerConfig.load();
		ServerConfig cfg = ServerConfig.get();
		if (!cfg.enableCommand) {
			LOG.info("Item Tweaks: Server-Befehl ist in der Config deaktiviert.");
			return;
		}
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> InvseeCommand.register(dispatcher));
		LOG.info("Item Tweaks: Befehl /{} registriert (Rechte: {}, nur ansehen: {})", cfg.commandName, cfg.permission, cfg.readOnly);
	}
}
