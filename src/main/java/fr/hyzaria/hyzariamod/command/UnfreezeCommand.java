package fr.hyzaria.hyzariamod.command;

import fr.hyzaria.hyzariamod.service.FreezeService;
import fr.hyzaria.hyzariamod.service.MessageService;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;

public final class UnfreezeCommand extends BaseCommand {
    private final FreezeService freezeService;

    public UnfreezeCommand(MessageService messageService, FreezeService freezeService) {
        super(messageService);
        this.freezeService = freezeService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!checkPermission(sender, "hyzariamod.unfreeze")) {
            return true;
        }
        Player player = playerOnly(sender);
        if (player == null) {
            return true;
        }
        if (args.length < 1) {
            messageService.send(sender, "errors.usage", Map.of("usage", "/unfreeze <joueur>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            messageService.send(sender, "errors.player-not-found");
            return true;
        }
        if (!freezeService.unfreeze(player, target)) {
            messageService.send(sender, "errors.not-frozen", Map.of("player", target.getName()));
            return true;
        }
        messageService.send(sender, "freeze.disabled", Map.of("player", target.getName()));
        return true;
    }
}
