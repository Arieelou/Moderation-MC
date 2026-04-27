package fr.hyzaria.hyzariamod.command;

import fr.hyzaria.hyzariamod.service.MessageService;
import fr.hyzaria.hyzariamod.util.PermissionUtil;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public abstract class BaseCommand implements CommandExecutor {
    protected final MessageService messageService;

    protected BaseCommand(MessageService messageService) {
        this.messageService = messageService;
    }

    protected boolean checkPermission(CommandSender sender, String permission) {
        if (PermissionUtil.has(sender, permission)) {
            return true;
        }
        messageService.send(sender, "errors.no-permission");
        return false;
    }

    protected Player playerOnly(CommandSender sender) {
        if (sender instanceof Player player) {
            return player;
        }
        messageService.send(sender, "errors.player-only");
        return null;
    }

    protected String joinReason(String[] args, int start, String fallback) {
        if (args.length <= start) {
            return fallback;
        }
        StringBuilder builder = new StringBuilder();
        for (int i = start; i < args.length; i++) {
            if (!builder.isEmpty()) {
                builder.append(' ');
            }
            builder.append(args[i]);
        }
        return builder.toString();
    }

    protected void runSync(Runnable runnable) {
        JavaPlugin plugin = JavaPlugin.getProvidingPlugin(getClass());
        plugin.getServer().getScheduler().runTask(plugin, runnable);
    }
}
