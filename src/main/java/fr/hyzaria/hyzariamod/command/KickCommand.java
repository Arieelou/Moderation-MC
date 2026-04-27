package fr.hyzaria.hyzariamod.command;

import fr.hyzaria.hyzariamod.model.SanctionType;
import fr.hyzaria.hyzariamod.service.ConfigService;
import fr.hyzaria.hyzariamod.service.MessageService;
import fr.hyzaria.hyzariamod.service.SanctionService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;

public final class KickCommand extends BaseCommand {
    private final SanctionService sanctionService;
    private final ConfigService configService;

    public KickCommand(MessageService messageService, SanctionService sanctionService, ConfigService configService) {
        super(messageService);
        this.sanctionService = sanctionService;
        this.configService = configService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!checkPermission(sender, "hyzariamod.kick")) {
            return true;
        }
        Player player = playerOnly(sender);
        if (player == null) {
            return true;
        }
        if (args.length < 1) {
            messageService.send(sender, "errors.usage", Map.of("usage", "/kick <joueur> [raison]"));
            return true;
        }
        String reason = joinReason(args, 1, configService.config().getString("default-reasons.kick"));
        sanctionService.sanction(player, args[0], SanctionType.KICK, null, reason)
                .thenAccept(optional -> runSync(() -> {
                    if (optional.isPresent()) {
                        messageService.send(player, optional.get());
                    } else {
                        messageService.send(player, "moderation.kick.success", Map.of("player", args[0]));
                    }
                }));
        return true;
    }
}
