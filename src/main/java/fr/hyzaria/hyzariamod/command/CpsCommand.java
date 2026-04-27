package fr.hyzaria.hyzariamod.command;

import fr.hyzaria.hyzariamod.service.GuiService;
import fr.hyzaria.hyzariamod.service.MessageService;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;

public final class CpsCommand extends BaseCommand {
    private final GuiService guiService;

    public CpsCommand(MessageService messageService, GuiService guiService) {
        super(messageService);
        this.guiService = guiService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!checkPermission(sender, "hyzariamod.cps")) {
            return true;
        }
        Player player = playerOnly(sender);
        if (player == null) {
            return true;
        }
        if (args.length < 1) {
            messageService.send(sender, "errors.usage", Map.of("usage", "/cps <joueur>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            messageService.send(sender, "errors.player-not-found");
            return true;
        }
        guiService.openCps(player, target);
        return true;
    }
}
