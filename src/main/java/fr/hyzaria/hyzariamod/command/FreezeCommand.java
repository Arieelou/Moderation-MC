package fr.hyzaria.hyzariamod.command;

import fr.hyzaria.hyzariamod.service.ConfigService;
import fr.hyzaria.hyzariamod.service.FreezeService;
import fr.hyzaria.hyzariamod.service.MessageService;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;

public final class FreezeCommand extends BaseCommand {
    private final FreezeService freezeService;
    private final ConfigService configService;

    public FreezeCommand(MessageService messageService, FreezeService freezeService, ConfigService configService) {
        super(messageService);
        this.freezeService = freezeService;
        this.configService = configService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!checkPermission(sender, "hyzariamod.freeze")) {
            return true;
        }
        Player player = playerOnly(sender);
        if (player == null) {
            return true;
        }
        if (args.length < 1) {
            messageService.send(sender, "errors.usage", Map.of("usage", "/freeze <joueur> [raison]"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[0]);
        if (target == null) {
            messageService.send(sender, "errors.player-not-found");
            return true;
        }
        String reason = joinReason(args, 1, configService.config().getString("default-reasons.freeze", "Vérification de modération"));
        if (!freezeService.freeze(player, target, reason)) {
            messageService.send(sender, "errors.already-frozen", Map.of("player", target.getName()));
            return true;
        }
        messageService.send(sender, "freeze.enabled", Map.of("player", target.getName()));
        return true;
    }
}
