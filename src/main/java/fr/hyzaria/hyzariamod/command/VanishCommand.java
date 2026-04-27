package fr.hyzaria.hyzariamod.command;

import fr.hyzaria.hyzariamod.service.MessageService;
import fr.hyzaria.hyzariamod.service.VanishService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class VanishCommand extends BaseCommand {
    private final VanishService vanishService;

    public VanishCommand(MessageService messageService, VanishService vanishService) {
        super(messageService);
        this.vanishService = vanishService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!checkPermission(sender, "hyzariamod.vanish")) {
            return true;
        }
        Player player = playerOnly(sender);
        if (player == null) {
            return true;
        }
        vanishService.toggle(player);
        return true;
    }
}
