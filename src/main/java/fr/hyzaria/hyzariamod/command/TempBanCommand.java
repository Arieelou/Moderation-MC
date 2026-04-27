package fr.hyzaria.hyzariamod.command;

import fr.hyzaria.hyzariamod.model.SanctionType;
import fr.hyzaria.hyzariamod.service.ConfigService;
import fr.hyzaria.hyzariamod.service.MessageService;
import fr.hyzaria.hyzariamod.service.SanctionService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Map;

public final class TempBanCommand extends BaseCommand {
    private final SanctionService sanctionService;
    private final ConfigService configService;

    public TempBanCommand(MessageService messageService, SanctionService sanctionService, ConfigService configService) {
        super(messageService);
        this.sanctionService = sanctionService;
        this.configService = configService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!checkPermission(sender, "hyzariamod.tempban")) {
            return true;
        }
        Player player = playerOnly(sender);
        if (player == null) {
            return true;
        }
        if (args.length < 2) {
            messageService.send(sender, "errors.usage", Map.of("usage", "/tempban <joueur> <durée> [raison]"));
            return true;
        }
        String reason = joinReason(args, 2, configService.config().getString("default-reasons.ban"));
        sanctionService.sanction(player, args[0], SanctionType.TEMPBAN, args[1], reason).thenAccept(optional ->
                runSync(() -> {
                    if (optional.isPresent()) {
                        messageService.send(player, optional.get());
                    } else {
                        messageService.send(player, "moderation.tempban.success", Map.of("player", args[0], "duration", args[1]));
                    }
                })
        );
        return true;
    }
}
