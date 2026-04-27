package fr.hyzaria.hyzariamod.command;

import fr.hyzaria.hyzariamod.model.PlayerRecord;
import fr.hyzaria.hyzariamod.service.GuiService;
import fr.hyzaria.hyzariamod.service.MessageService;
import fr.hyzaria.hyzariamod.service.PlayerDataService;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.Optional;

public final class WarningsCommand extends BaseCommand {
    private final GuiService guiService;
    private final PlayerDataService playerDataService;

    public WarningsCommand(MessageService messageService, GuiService guiService, PlayerDataService playerDataService) {
        super(messageService);
        this.guiService = guiService;
        this.playerDataService = playerDataService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!checkPermission(sender, "hyzariamod.warnings")) {
            return true;
        }
        Player player = playerOnly(sender);
        if (player == null) {
            return true;
        }
        if (args.length < 1) {
            messageService.send(sender, "errors.usage", Map.of("usage", "/warnings <joueur>"));
            return true;
        }
        Optional<PlayerRecord> record = playerDataService.findNow(args[0]);
        if (record.isEmpty()) {
            messageService.send(sender, "errors.player-not-found");
            return true;
        }
        guiService.openWarnings(player, Bukkit.getOfflinePlayer(record.get().uuid()), 0);
        return true;
    }
}
