package fr.hyzaria.hyzariamod.command;

import fr.hyzaria.hyzariamod.service.MessageService;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;

public final class InvSeeCommand extends BaseCommand {
    public InvSeeCommand(MessageService messageService) {
        super(messageService);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!checkPermission(sender, "hyzariamod.invsee")) {
            return true;
        }
        Player player = playerOnly(sender);
        if (player == null) {
            return true;
        }
        if (args.length < 1) {
            messageService.send(sender, "errors.usage", Map.of("usage", "/invsee <joueur>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            messageService.send(sender, "errors.player-not-found");
            return true;
        }
        player.openInventory(target.getInventory());
        return true;
    }
}
