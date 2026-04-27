package fr.hyzaria.hyzariamod.command;

import fr.hyzaria.hyzariamod.service.MessageService;
import fr.hyzaria.hyzariamod.service.StaffChatService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class StaffChatCommand extends BaseCommand {
    private final StaffChatService staffChatService;

    public StaffChatCommand(MessageService messageService, StaffChatService staffChatService) {
        super(messageService);
        this.staffChatService = staffChatService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!checkPermission(sender, "hyzariamod.staffchat")) {
            return true;
        }
        Player player = playerOnly(sender);
        if (player == null) {
            return true;
        }
        if (args.length == 1 && args[0].equalsIgnoreCase("toggle")) {
            boolean toggled = staffChatService.toggle(player);
            messageService.send(player, toggled ? "staffchat.toggled-on" : "staffchat.toggled-off");
            return true;
        }
        if (args.length == 0) {
            messageService.send(sender, "errors.usage", java.util.Map.of("usage", "/staffchat <message|toggle>"));
            return true;
        }
        staffChatService.send(player, joinReason(args, 0, ""));
        return true;
    }
}
