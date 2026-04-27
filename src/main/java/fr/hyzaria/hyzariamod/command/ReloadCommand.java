package fr.hyzaria.hyzariamod.command;

import fr.hyzaria.hyzariamod.HyzariaModPlugin;
import fr.hyzaria.hyzariamod.service.ConfigService;
import fr.hyzaria.hyzariamod.service.MessageService;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;

public final class ReloadCommand extends BaseCommand {
    private final HyzariaModPlugin plugin;
    private final ConfigService configService;

    public ReloadCommand(HyzariaModPlugin plugin, MessageService messageService, ConfigService configService) {
        super(messageService);
        this.plugin = plugin;
        this.configService = configService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            messageService.componentList("general.help", java.util.Map.of()).forEach(component -> sender.sendMessage(component));
            return true;
        }
        if (args[0].equalsIgnoreCase("version")) {
            messageService.send(sender, "general.version", java.util.Map.of("version", plugin.getPluginMeta().getVersion()));
            return true;
        }
        if (args[0].equalsIgnoreCase("reload")) {
            if (!checkPermission(sender, "hyzariamod.reload")) {
                return true;
            }
            configService.reload();
            messageService.send(sender, "general.reload");
            return true;
        }
        messageService.componentList("general.help", java.util.Map.of()).forEach(component -> sender.sendMessage(component));
        return true;
    }
}
