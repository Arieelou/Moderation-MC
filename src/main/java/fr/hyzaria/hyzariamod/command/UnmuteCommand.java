package fr.hyzaria.hyzariamod.command;

import fr.hyzaria.hyzariamod.model.SanctionType;
import fr.hyzaria.hyzariamod.service.MessageService;
import fr.hyzaria.hyzariamod.service.SanctionService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;

public final class UnmuteCommand extends BaseCommand {
    private final SanctionService sanctionService;

    public UnmuteCommand(MessageService messageService, SanctionService sanctionService) {
        super(messageService);
        this.sanctionService = sanctionService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!checkPermission(sender, "hyzariamod.unmute")) {
            return true;
        }
        Player player = playerOnly(sender);
        if (player == null) {
            return true;
        }
        if (args.length < 1) {
            messageService.send(sender, "errors.usage", Map.of("usage", "/unmute <joueur>"));
            return true;
        }
        sanctionService.revoke(args[0], SanctionType.MUTE).thenAccept(optional -> runSync(() -> {
            if (optional.isPresent()) {
                messageService.send(player, optional.get());
            } else {
                messageService.send(player, "moderation.unmute.success", Map.of("player", args[0]));
            }
        }));
        return true;
    }
}
