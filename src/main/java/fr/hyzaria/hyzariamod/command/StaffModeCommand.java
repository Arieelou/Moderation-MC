package fr.hyzaria.hyzariamod.command;

import fr.hyzaria.hyzariamod.service.MessageService;
import fr.hyzaria.hyzariamod.service.StaffModeService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class StaffModeCommand extends BaseCommand {
    private final StaffModeService staffModeService;

    public StaffModeCommand(MessageService messageService, StaffModeService staffModeService) {
        super(messageService);
        this.staffModeService = staffModeService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!checkPermission(sender, "hyzariamod.staffmode")) {
            return true;
        }
        Player player = playerOnly(sender);
        if (player == null) {
            return true;
        }
        staffModeService.toggle(player);
        return true;
    }
}
