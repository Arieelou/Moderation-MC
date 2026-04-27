package fr.hyzaria.hyzariamod.command;

import fr.hyzaria.hyzariamod.model.SanctionType;
import fr.hyzaria.hyzariamod.service.ConfigService;
import fr.hyzaria.hyzariamod.service.MessageService;
import fr.hyzaria.hyzariamod.service.SanctionService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;

public final class MuteCommand extends BaseCommand {
    private final SanctionService sanctionService;
    private final ConfigService configService;

    public MuteCommand(MessageService messageService, SanctionService sanctionService, ConfigService configService) {
        super(messageService);
        this.sanctionService = sanctionService;
        this.configService = configService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!checkPermission(sender, "hyzariamod.mute")) {
            return true;
        }
        Player player = playerOnly(sender);
        if (player == null) {
            return true;
        }
        if (args.length < 1) {
            messageService.send(sender, "errors.usage", Map.of("usage", "/mute <joueur> [raison]"));
            return true;
        }
        String reason = joinReason(args, 1, configService.config().getString("default-reasons.mute"));
        sanctionService.sanction(player, args[0], SanctionType.MUTE, null, reason)
                .thenAccept(optional -> runSync(() -> {
                    if (optional.isPresent()) {
                        messageService.send(player, optional.get());
                    } else {
                        messageService.send(player, "moderation.mute.success", Map.of("player", args[0]));
                    }
                }));
        return true;
    }
}
