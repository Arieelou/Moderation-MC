package fr.hyzaria.hyzariamod.command;

import fr.hyzaria.hyzariamod.service.GuiService;
import fr.hyzaria.hyzariamod.service.MessageService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class StaffCommand extends BaseCommand {
    private final GuiService guiService;

    public StaffCommand(MessageService messageService, GuiService guiService) {
        super(messageService);
        this.guiService = guiService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!checkPermission(sender, "hyzariamod.dashboard")) {
            return true;
        }
        Player player = playerOnly(sender);
        if (player == null) {
            return true;
        }
        guiService.openDashboard(player, 0);
        return true;
    }
}
