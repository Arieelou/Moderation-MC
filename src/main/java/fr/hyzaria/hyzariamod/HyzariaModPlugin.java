package fr.hyzaria.hyzariamod;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class HyzariaModPlugin extends JavaPlugin {

    private final MiniMessage mini = MiniMessage.miniMessage();

    private Configs configs;
    private DatabaseService databaseService;
    private PlayerDataService playerDataService;
    private SanctionService sanctionService;
    private StaffFeedService staffFeedService;
    private AlertService alertService;
    private CpsMonitorService cpsMonitorService;
    private VanishService vanishService;
    private StaffModeService staffModeService;
    private GuiService guiService;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveResource("messages.yml", false);
        saveResource("staffmode.yml", false);
        saveResource("alerts.yml", false);

        this.configs = new Configs(this);
        this.databaseService = new DatabaseService(this, configs);
        this.playerDataService = new PlayerDataService(databaseService);
        this.sanctionService = new SanctionService(this, configs, databaseService, playerDataService);
        this.staffFeedService = new StaffFeedService(configs);
        this.alertService = new AlertService(this, configs, staffFeedService);
        this.cpsMonitorService = new CpsMonitorService(this, configs, alertService);
        this.vanishService = new VanishService(this, configs);
        this.staffModeService = new StaffModeService(configs, vanishService);
        this.guiService = new GuiService(this, configs, sanctionService, cpsMonitorService);

        databaseService.initialize();
        sanctionService.loadActiveSanctions();
        cpsMonitorService.start();

        registerCommands();
        registerListeners();
    }

    @Override
    public void onDisable() {
        Bukkit.getOnlinePlayers().forEach(staffModeService::disableIfActive);
        cpsMonitorService.stop();
        databaseService.shutdown();
    }

    private void registerCommands() {
        bind("staffmode", new StaffModeCommand());
        bind("staff", new StaffCommand());
        bind("freeze", new FreezeCommand());
        bind("ban", new ModerationCommand(SanctionType.BAN, false, "hyzariamod.ban"));
        bind("tempban", new ModerationCommand(SanctionType.TEMP_BAN, true, "hyzariamod.ban"));
        bind("mute", new ModerationCommand(SanctionType.MUTE, false, "hyzariamod.mute"));
        bind("tempmute", new ModerationCommand(SanctionType.TEMP_MUTE, true, "hyzariamod.mute"));
        bind("warn", new ModerationCommand(SanctionType.WARN, false, "hyzariamod.warn"));
        bind("kick", new KickCommand());
        bind("unban", new UnpunishCommand(SanctionType.BAN));
        bind("unmute", new UnpunishCommand(SanctionType.MUTE));
        bind("invsee", new InvSeeCommand());
        bind("endersee", new EnderSeeCommand());
    }

    private void registerListeners() {
        Bukkit.getPluginManager().registerEvents(new CoreListener(), this);
        Bukkit.getPluginManager().registerEvents(new ChatListener(), this);
        Bukkit.getPluginManager().registerEvents(new FreezeListener(), this);
        Bukkit.getPluginManager().registerEvents(new ToolListener(), this);
        Bukkit.getPluginManager().registerEvents(new DashboardListener(), this);
    }

    private void bind(String name, CommandExecutor executor) {
        PluginCommand command = getCommand(name);
        if (command == null) {
            throw new IllegalStateException("Commande manquante: " + name);
        }
        command.setExecutor(executor);
    }

    private Component mm(String path) {
        return mm(path, Map.of());
    }

    private Component mm(String path, Map<String, String> placeholders) {
        return mini.deserialize(configs.render(path, placeholders));
    }

    private ItemStack item(Material material, String name, List<String> lore, boolean glow) {
        ItemStack itemStack = new ItemStack(material);
        ItemMeta meta = itemStack.getItemMeta();
        meta.displayName(mini.deserialize(name));
        meta.lore(lore.stream().map(mini::deserialize).toList());
        if (glow) {
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            itemStack.addUnsafeEnchantment(Enchantment.UNBREAKING, 1);
        }
        itemStack.setItemMeta(meta);
        return itemStack;
    }

    private final class Configs {
        private final HyzariaModPlugin plugin;
        private FileConfiguration config;
        private YamlConfiguration messages;
        private YamlConfiguration staffmode;
        private YamlConfiguration alerts;

        private Configs(HyzariaModPlugin plugin) {
            this.plugin = plugin;
            reload();
        }

        private void reload() {
            plugin.reloadConfig();
            this.config = plugin.getConfig();
            this.messages = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "messages.yml"));
            this.staffmode = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "staffmode.yml"));
            this.alerts = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "alerts.yml"));
        }

        private String render(String path, Map<String, String> placeholders) {
            String raw = messages.getString(path, path);
            String text = messages.getString("prefix", "") + raw;
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                text = text.replace("%" + entry.getKey() + "%", entry.getValue());
            }
            return text;
        }
    }

    private enum SanctionType {
        BAN, TEMP_BAN, MUTE, TEMP_MUTE, WARN, KICK;

        private boolean isBan() {
            return this == BAN || this == TEMP_BAN;
        }

        private boolean isMute() {
            return this == MUTE || this == TEMP_MUTE;
        }
    }

    private enum StaffTool {
        FREEZE("freeze"), INSPECT("inspect"), BAN("ban"), MUTE("mute"), HISTORY("history"), RANDOM_TP("random-teleport"), TP_COMPASS("teleport-compass"), CPS("cps"), FOLLOW("follow");

        private final String key;

        StaffTool(String key) {
            this.key = key;
        }
    }

    private record Sanction(long id, UUID targetUuid, String targetName, UUID staffUuid, String staffName, SanctionType type, String reason, Instant createdAt, Instant expiresAt, boolean active) {
    }

    private record StaffState(ItemStack[] contents, ItemStack[] armor, GameMode gameMode, boolean allowFlight, boolean flying) {
    }

    private record GuiState(String type, UUID target, int page) {
    }

    private record CpsSnapshot(int current, double average, int max) {
    }

    private final class DatabaseService {
        private final HyzariaModPlugin plugin;
        private final Configs configs;
        private final ExecutorService executor = Executors.newFixedThreadPool(4);
        private HikariDataSource source;

        private DatabaseService(HyzariaModPlugin plugin, Configs configs) {
            this.plugin = plugin;
            this.configs = configs;
        }

        private void initialize() {
            HikariConfig hikari = new HikariConfig();
            hikari.setPoolName("HyzariaModPool");
            hikari.setMaximumPoolSize(configs.config.getInt("database.pool.maximum-pool-size", 10));
            hikari.setMinimumIdle(configs.config.getInt("database.pool.minimum-idle", 2));
            hikari.setConnectionTimeout(configs.config.getLong("database.pool.connection-timeout-ms", 10000));

            String type = configs.config.getString("database.type", "SQLITE").toUpperCase(Locale.ROOT);
            if (type.equals("MYSQL")) {
                String jdbc = "jdbc:mysql://" + configs.config.getString("database.mysql.host", "localhost") + ":" + configs.config.getInt("database.mysql.port", 3306) + "/" + configs.config.getString("database.mysql.database", "hyzariamod") + configs.config.getString("database.mysql.parameters", "");
                hikari.setJdbcUrl(jdbc);
                hikari.setUsername(configs.config.getString("database.mysql.username", "root"));
                hikari.setPassword(configs.config.getString("database.mysql.password", ""));
            } else {
                File db = new File(plugin.getDataFolder(), configs.config.getString("database.sqlite-file", "data/hyzariamod.db"));
                if (db.getParentFile() != null) {
                    db.getParentFile().mkdirs();
                }
                hikari.setJdbcUrl("jdbc:sqlite:" + db.getAbsolutePath());
            }

            this.source = new HikariDataSource(hikari);
            execute(connection -> {
                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("CREATE TABLE IF NOT EXISTS players (uuid VARCHAR(36) PRIMARY KEY, name VARCHAR(32) NOT NULL, last_seen BIGINT NOT NULL)");
                    statement.executeUpdate("CREATE TABLE IF NOT EXISTS sanctions (id INTEGER PRIMARY KEY AUTOINCREMENT, target_uuid VARCHAR(36) NOT NULL, target_name VARCHAR(32) NOT NULL, staff_uuid VARCHAR(36) NOT NULL, staff_name VARCHAR(32) NOT NULL, type VARCHAR(16) NOT NULL, reason TEXT NOT NULL, created_at BIGINT NOT NULL, expires_at BIGINT, active BOOLEAN NOT NULL)");
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
                return null;
            }).join();
        }

        private <T> CompletableFuture<T> execute(Function<Connection, T> function) {
            return CompletableFuture.supplyAsync(() -> {
                try (Connection connection = source.getConnection()) {
                    return function.apply(connection);
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
            }, executor);
        }

        private void shutdown() {
            executor.shutdownNow();
            if (source != null) {
                source.close();
            }
        }
    }

    private final class PlayerDataService {
        private final DatabaseService database;

        private PlayerDataService(DatabaseService database) {
            this.database = database;
        }

        private void touch(Player player) {
            database.execute(connection -> {
                try (PreparedStatement statement = connection.prepareStatement("INSERT INTO players(uuid, name, last_seen) VALUES (?, ?, ?) ON CONFLICT(uuid) DO UPDATE SET name = excluded.name, last_seen = excluded.last_seen")) {
                    statement.setString(1, player.getUniqueId().toString());
                    statement.setString(2, player.getName());
                    statement.setLong(3, Instant.now().toEpochMilli());
                    statement.executeUpdate();
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
                return null;
            });
        }
    }

    private final class SanctionService {
        private final HyzariaModPlugin plugin;
        private final Configs configs;
        private final DatabaseService database;
        private final PlayerDataService playerData;
        private final Set<UUID> frozen = ConcurrentHashMap.newKeySet();
        private final Map<UUID, Sanction> activeMutes = new ConcurrentHashMap<>();
        private final Map<UUID, Sanction> activeBans = new ConcurrentHashMap<>();

        private SanctionService(HyzariaModPlugin plugin, Configs configs, DatabaseService database, PlayerDataService playerData) {
            this.plugin = plugin;
            this.configs = configs;
            this.database = database;
            this.playerData = playerData;
        }

        private void loadActiveSanctions() {
            database.execute(connection -> {
                List<Sanction> sanctions = new ArrayList<>();
                try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM sanctions WHERE active = 1")) {
                    try (ResultSet result = statement.executeQuery()) {
                        while (result.next()) {
                            sanctions.add(map(result));
                        }
                    }
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
                return sanctions;
            }).thenAccept(list -> list.forEach(this::cache));
        }

        private void apply(Player staff, Player target, SanctionType type, String reason, String durationText) {
            Instant expiresAt = null;
            if (type == SanctionType.TEMP_BAN || type == SanctionType.TEMP_MUTE) {
                expiresAt = Instant.now().plus(parseDuration(durationText));
            }
            final Instant finalExpiresAt = expiresAt;
            playerData.touch(target);
            database.execute(connection -> {
                try (PreparedStatement statement = connection.prepareStatement("INSERT INTO sanctions(target_uuid, target_name, staff_uuid, staff_name, type, reason, created_at, expires_at, active) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS)) {
                    statement.setString(1, target.getUniqueId().toString());
                    statement.setString(2, target.getName());
                    statement.setString(3, staff.getUniqueId().toString());
                    statement.setString(4, staff.getName());
                    statement.setString(5, type.name());
                    statement.setString(6, reason);
                    statement.setLong(7, Instant.now().toEpochMilli());
                    if (finalExpiresAt == null) {
                        statement.setNull(8, java.sql.Types.BIGINT);
                    } else {
                        statement.setLong(8, finalExpiresAt.toEpochMilli());
                    }
                    statement.setBoolean(9, type.isBan() || type.isMute());
                    statement.executeUpdate();
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
                return null;
            }).thenRun(() -> Bukkit.getScheduler().runTask(plugin, () -> afterApply(target, type, reason, finalExpiresAt)));
        }

        private void revoke(UUID uuid, SanctionType type) {
            database.execute(connection -> {
                try (PreparedStatement statement = connection.prepareStatement("UPDATE sanctions SET active = 0 WHERE target_uuid = ? AND active = 1 AND (type = ? OR type = ?)")) {
                    statement.setString(1, uuid.toString());
                    statement.setString(2, type.name());
                    statement.setString(3, type == SanctionType.BAN ? SanctionType.TEMP_BAN.name() : SanctionType.TEMP_MUTE.name());
                    statement.executeUpdate();
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
                return null;
            });
            if (type == SanctionType.BAN) {
                activeBans.remove(uuid);
            } else {
                activeMutes.remove(uuid);
            }
        }

        private CompletableFuture<List<Sanction>> history(UUID uuid) {
            return database.execute(connection -> {
                List<Sanction> sanctions = new ArrayList<>();
                try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM sanctions WHERE target_uuid = ? ORDER BY created_at DESC LIMIT 21")) {
                    statement.setString(1, uuid.toString());
                    try (ResultSet result = statement.executeQuery()) {
                        while (result.next()) {
                            sanctions.add(map(result));
                        }
                    }
                } catch (Exception exception) {
                    throw new RuntimeException(exception);
                }
                return sanctions;
            });
        }

        private boolean isFrozen(UUID uuid) {
            return frozen.contains(uuid);
        }

        private void toggleFreeze(Player target) {
            if (!frozen.add(target.getUniqueId())) {
                frozen.remove(target.getUniqueId());
                target.sendMessage(mm("freeze-disabled", Map.of("player", target.getName())));
                return;
            }
            target.sendMessage(mm("freeze-target"));
        }

        private boolean isMuted(UUID uuid) {
            return activeMutes.containsKey(uuid) && !expired(activeMutes.get(uuid));
        }

        private Sanction activeMute(UUID uuid) {
            return activeMutes.get(uuid);
        }

        private Sanction activeBan(UUID uuid) {
            return activeBans.get(uuid);
        }

        private void unfreeze(UUID uuid) {
            frozen.remove(uuid);
        }

        private List<UUID> flaggedPlayers() {
            return Bukkit.getOnlinePlayers().stream().filter(player -> isFrozen(player.getUniqueId()) || activeMutes.containsKey(player.getUniqueId()) || activeBans.containsKey(player.getUniqueId())).map(Player::getUniqueId).sorted(Comparator.comparing(UUID::toString)).toList();
        }

        private void afterApply(Player target, SanctionType type, String reason, Instant expiresAt) {
            Sanction sanction = new Sanction(0L, target.getUniqueId(), target.getName(), UUID.randomUUID(), "SYSTEM", type, reason, Instant.now(), expiresAt, type.isBan() || type.isMute());
            cache(sanction);
            if (type.isBan()) {
                target.kick(mm("sanction-layout.banned-screen", Map.of("reason", reason, "expires", expiresAt == null ? "Permanent" : formatInstant(expiresAt))));
            } else if (type.isMute()) {
                target.sendMessage(mm("mute-applied", Map.of("player", target.getName())));
            } else if (type == SanctionType.WARN) {
                target.sendMessage(mm("warn-applied", Map.of("player", target.getName())));
            } else if (type == SanctionType.KICK) {
                target.kick(mm("kick-applied", Map.of("player", target.getName())));
            }
        }

        private void cache(Sanction sanction) {
            if (!sanction.active()) {
                return;
            }
            if (sanction.type().isBan()) {
                activeBans.put(sanction.targetUuid(), sanction);
            }
            if (sanction.type().isMute()) {
                activeMutes.put(sanction.targetUuid(), sanction);
            }
        }

        private boolean expired(Sanction sanction) {
            return sanction != null && sanction.expiresAt() != null && sanction.expiresAt().isBefore(Instant.now());
        }

        private Sanction map(ResultSet result) throws Exception {
            long expires = result.getLong("expires_at");
            Instant expiresAt = result.wasNull() ? null : Instant.ofEpochMilli(expires);
            return new Sanction(result.getLong("id"), UUID.fromString(result.getString("target_uuid")), result.getString("target_name"), UUID.fromString(result.getString("staff_uuid")), result.getString("staff_name"), SanctionType.valueOf(result.getString("type")), result.getString("reason"), Instant.ofEpochMilli(result.getLong("created_at")), expiresAt, result.getBoolean("active"));
        }
    }

    private final class StaffFeedService {
        private final Configs configs;

        private StaffFeedService(Configs configs) {
            this.configs = configs;
        }

        private void send(String path, Map<String, String> placeholders) {
            if (!configs.config.getBoolean("feed.enabled", true)) {
                return;
            }
            Component component = mini.deserialize(configs.messages.getString(path, path).replace("%player%", placeholders.getOrDefault("player", "")).replace("%message%", placeholders.getOrDefault("message", "")).replace("%command%", placeholders.getOrDefault("command", "")));
            Bukkit.getOnlinePlayers().stream().filter(player -> player.hasPermission("hyzariamod.feed")).forEach(player -> player.sendMessage(component));
        }
    }

    private final class AlertService {
        private final HyzariaModPlugin plugin;
        private final Configs configs;
        private final StaffFeedService feed;
        private final Map<String, Instant> cooldowns = new ConcurrentHashMap<>();

        private AlertService(HyzariaModPlugin plugin, Configs configs, StaffFeedService feed) {
            this.plugin = plugin;
            this.configs = configs;
            this.feed = feed;
        }

        private void send(String path, Player player, String value, String severity) {
            String key = path + ":" + player.getUniqueId();
            Instant next = cooldowns.get(key);
            if (next != null && next.isAfter(Instant.now())) {
                return;
            }
            cooldowns.put(key, Instant.now().plusSeconds(configs.config.getInt("performance.alert-cooldown-seconds", 8)));
            String raw = configs.messages.getString(path, path)
                    .replace("%player%", player.getName())
                    .replace("%value%", value)
                    .replace("%severity%", severity);
            Component component = mini.deserialize(raw);
            Bukkit.getOnlinePlayers().stream().filter(p -> p.hasPermission("hyzariamod.alerts")).forEach(p -> {
                p.sendMessage(component);
                p.playSound(p.getLocation(), Sound.valueOf(configs.config.getString("sounds.alert", "BLOCK_NOTE_BLOCK_PLING")), 0.7F, 1.3F);
            });
        }
    }

    private final class CpsMonitorService {
        private final HyzariaModPlugin plugin;
        private final Configs configs;
        private final AlertService alerts;
        private final Map<UUID, Integer> clicks = new ConcurrentHashMap<>();
        private final Map<UUID, Deque<Integer>> history = new ConcurrentHashMap<>();
        private int taskId = -1;

        private CpsMonitorService(HyzariaModPlugin plugin, Configs configs, AlertService alerts) {
            this.plugin = plugin;
            this.configs = configs;
            this.alerts = alerts;
        }

        private void start() {
            int window = Math.max(5, configs.config.getInt("performance.cps-window-seconds", 10));
            taskId = Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, () -> Bukkit.getOnlinePlayers().forEach(player -> {
                int current = clicks.getOrDefault(player.getUniqueId(), 0);
                Deque<Integer> samples = history.computeIfAbsent(player.getUniqueId(), key -> new ArrayDeque<>());
                samples.addLast(current);
                while (samples.size() > window) {
                    samples.removeFirst();
                }
                clicks.put(player.getUniqueId(), 0);
                if (configs.alerts.getBoolean("high-cps.enabled", true) && current >= configs.alerts.getInt("high-cps.threshold", 16)) {
                    alerts.send("alerts.high-cps", player, String.valueOf(current), configs.alerts.getString("high-cps.severity", "HIGH"));
                }
            }), 20L, 20L);
        }

        private void stop() {
            if (taskId != -1) {
                Bukkit.getScheduler().cancelTask(taskId);
            }
        }

        private void click(Player player) {
            clicks.merge(player.getUniqueId(), 1, Integer::sum);
        }

        private CpsSnapshot snapshot(UUID uuid) {
            Deque<Integer> samples = history.getOrDefault(uuid, new ArrayDeque<>());
            int current = samples.peekLast() == null ? 0 : samples.peekLast();
            return new CpsSnapshot(current, samples.stream().mapToInt(Integer::intValue).sum() / Math.max(samples.size(), 1), samples.stream().mapToInt(Integer::intValue).max().orElse(0));
        }

        private String graph(UUID uuid) {
            StringBuilder builder = new StringBuilder();
            for (int sample : history.getOrDefault(uuid, new ArrayDeque<>())) {
                builder.append("▌".repeat(Math.max(1, Math.min(sample, 10)))).append(' ');
            }
            return builder.isEmpty() ? "Aucune donnee" : builder.toString().trim();
        }
    }

    private final class VanishService {
        private final HyzariaModPlugin plugin;
        private final Configs configs;
        private final Set<UUID> vanished = ConcurrentHashMap.newKeySet();

        private VanishService(HyzariaModPlugin plugin, Configs configs) {
            this.plugin = plugin;
            this.configs = configs;
        }

        private void vanish(Player player) {
            vanished.add(player.getUniqueId());
            Bukkit.getOnlinePlayers().forEach(online -> {
                if (!online.equals(player) && !online.hasPermission("hyzariamod.staff")) {
                    online.hidePlayer(plugin, player);
                }
            });
            player.setCanPickupItems(!configs.config.getBoolean("vanish.disable-pickup", true));
            player.setCollidable(!configs.config.getBoolean("vanish.disable-collision", true));
            player.sendMessage(mm("vanish-enabled"));
        }

        private void reveal(Player player) {
            vanished.remove(player.getUniqueId());
            Bukkit.getOnlinePlayers().forEach(online -> online.showPlayer(plugin, player));
            player.setCanPickupItems(true);
            player.setCollidable(true);
            player.sendMessage(mm("vanish-disabled"));
        }

        private boolean isVanished(UUID uuid) {
            return vanished.contains(uuid);
        }
    }

    private final class StaffModeService {
        private final Configs configs;
        private final VanishService vanish;
        private final Map<UUID, StaffState> sessions = new ConcurrentHashMap<>();
        private final Map<UUID, UUID> following = new ConcurrentHashMap<>();

        private StaffModeService(Configs configs, VanishService vanish) {
            this.configs = configs;
            this.vanish = vanish;
        }

        private boolean toggle(Player player) {
            if (sessions.containsKey(player.getUniqueId())) {
                disableIfActive(player);
                return false;
            }
            enable(player);
            return true;
        }

        private void enable(Player player) {
            sessions.put(player.getUniqueId(), new StaffState(player.getInventory().getContents().clone(), player.getInventory().getArmorContents().clone(), player.getGameMode(), player.getAllowFlight(), player.isFlying()));
            if (configs.staffmode.getBoolean("clear-inventory", true)) {
                player.getInventory().clear();
            }
            if (configs.staffmode.getBoolean("hide-armor", true)) {
                player.getInventory().setArmorContents(new ItemStack[4]);
            }
            player.setAllowFlight(configs.staffmode.getBoolean("allow-flight", true));
            player.setFlying(configs.staffmode.getBoolean("allow-flight", true));
            player.setGameMode(GameMode.ADVENTURE);
            vanish.vanish(player);
            giveTools(player);
            player.sendMessage(mm("staffmode-enabled"));
        }

        private void disableIfActive(Player player) {
            StaffState state = sessions.remove(player.getUniqueId());
            if (state == null) {
                return;
            }
            player.getInventory().clear();
            player.getInventory().setContents(state.contents());
            player.getInventory().setArmorContents(state.armor());
            player.setGameMode(state.gameMode());
            player.setAllowFlight(state.allowFlight());
            player.setFlying(state.flying());
            vanish.reveal(player);
            player.sendMessage(mm("staffmode-disabled"));
        }

        private boolean inStaffMode(UUID uuid) {
            return sessions.containsKey(uuid);
        }

        private void follow(Player staff, Player target) {
            following.put(staff.getUniqueId(), target.getUniqueId());
            staff.teleport(target.getLocation().add(0.0, 2.0, 0.0));
        }

        private UUID followTarget(UUID uuid) {
            return following.get(uuid);
        }

        private void giveTools(Player player) {
            ConfigurationSection slots = configs.staffmode.getConfigurationSection("item-slot-map");
            Map<StaffTool, ItemStack> tools = new EnumMap<>(StaffTool.class);
            for (StaffTool tool : StaffTool.values()) {
                String path = "items." + tool.key;
                Material material = Material.matchMaterial(configs.staffmode.getString(path + ".material", "BARRIER"));
                tools.put(tool, item(material == null ? Material.BARRIER : material, configs.staffmode.getString(path + ".name", tool.name()), configs.staffmode.getStringList(path + ".lore"), true));
            }
            if (slots != null) {
                tools.forEach((tool, item) -> player.getInventory().setItem(slots.getInt(tool.key, 0), item));
            }
        }

        private Optional<StaffTool> identify(ItemStack itemStack) {
            if (itemStack == null || itemStack.getType() == Material.AIR || !itemStack.hasItemMeta()) {
                return Optional.empty();
            }
            return java.util.Arrays.stream(StaffTool.values()).filter(tool -> {
                String path = "items." + tool.key;
                Material material = Material.matchMaterial(configs.staffmode.getString(path + ".material", "BARRIER"));
                return material != null && material == itemStack.getType();
            }).findFirst();
        }
    }

    private final class GuiService {
        private final HyzariaModPlugin plugin;
        private final Configs configs;
        private final SanctionService sanctions;
        private final CpsMonitorService cps;
        private final Map<UUID, GuiState> contexts = new ConcurrentHashMap<>();

        private GuiService(HyzariaModPlugin plugin, Configs configs, SanctionService sanctions, CpsMonitorService cps) {
            this.plugin = plugin;
            this.configs = configs;
            this.sanctions = sanctions;
            this.cps = cps;
        }

        private void openDashboard(Player player, int page) {
            List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());
            int pageSize = configs.config.getInt("staff-dashboard.page-size", 28);
            int start = Math.max(0, page * pageSize);
            int end = Math.min(online.size(), start + pageSize);
            Inventory inventory = Bukkit.createInventory(player, 54, mini.deserialize(configs.config.getString("staff-dashboard.title", "<dark_gray>HyzariaMod")));
            for (int i = start; i < end; i++) {
                inventory.addItem(head(online.get(i), sanctions.isFrozen(online.get(i).getUniqueId())));
            }
            inventory.setItem(45, item(Material.ARROW, "<yellow>Page precedente", List.of("<gray>Retour"), false));
            inventory.setItem(49, item(Material.COMPASS, "<aqua>Joueurs signales", List.of("<gray>Vue rapide"), false));
            inventory.setItem(53, item(Material.ARROW, "<yellow>Page suivante", List.of("<gray>Continuer"), false));
            contexts.put(player.getUniqueId(), new GuiState("dashboard", null, page));
            player.openInventory(inventory);
        }

        private void openProfile(Player staff, UUID targetUuid) {
            OfflinePlayer target = Bukkit.getOfflinePlayer(targetUuid);
            String name = target.getName() == null ? targetUuid.toString() : target.getName();
            Inventory inventory = Bukkit.createInventory(staff, 54, Component.text("Profil moderation"));
            inventory.setItem(13, head(target, sanctions.isFrozen(targetUuid)));
            inventory.setItem(28, item(Material.IRON_AXE, "<red>Ban", List.of("<gray>Ban instantane"), false));
            inventory.setItem(29, item(Material.BOOK, "<gold>Mute", List.of("<gray>Mute instantane"), false));
            inventory.setItem(30, item(Material.BARRIER, "<red>Kick", List.of("<gray>Kick rapide"), false));
            inventory.setItem(31, item(Material.PACKED_ICE, "<aqua>Freeze", List.of("<gray>Geler / degeler"), false));
            inventory.setItem(32, item(Material.ENDER_PEARL, "<green>Teleportation", List.of("<gray>Se teleporter"), false));
            inventory.setItem(33, item(Material.CHEST, "<yellow>Inspecter l'inventaire", List.of("<gray>Voir l'inventaire live"), false));
            sanctions.history(targetUuid).thenAccept(list -> Bukkit.getScheduler().runTask(plugin, () -> {
                int slot = 45;
                for (Sanction sanction : list.stream().limit(9).toList()) {
                    inventory.setItem(slot++, item(Material.PAPER, "<white>" + sanction.type().name() + " <gray>- <red>" + name, List.of("<gray>Raison: <white>" + sanction.reason(), "<gray>Date: <white>" + formatInstant(sanction.createdAt())), false));
                }
                contexts.put(staff.getUniqueId(), new GuiState("profile", targetUuid, 0));
                staff.openInventory(inventory);
            }));
        }

        private void openCps(Player staff, Player target) {
            CpsSnapshot snap = cps.snapshot(target.getUniqueId());
            Inventory inventory = Bukkit.createInventory(staff, 27, Component.text("Analyse CPS"));
            inventory.setItem(13, item(Material.BLAZE_ROD, "<red><bold>" + target.getName(), List.of("<gray>CPS actuel: <white>" + snap.current(), "<gray>CPS moyen: <white>" + snap.average(), "<gray>CPS max: <white>" + snap.max(), "<gray>Graphique: <white>" + cps.graph(target.getUniqueId())), true));
            contexts.put(staff.getUniqueId(), new GuiState("cps", target.getUniqueId(), 0));
            staff.openInventory(inventory);
        }

        private void openTeleport(Player staff) {
            Inventory inventory = Bukkit.createInventory(staff, 54, Component.text("Teleportation"));
            Bukkit.getOnlinePlayers().forEach(player -> inventory.addItem(head(player, false)));
            contexts.put(staff.getUniqueId(), new GuiState("teleport", null, 0));
            staff.openInventory(inventory);
        }

        private GuiState context(UUID uuid) {
            return contexts.get(uuid);
        }

        private ItemStack head(OfflinePlayer player, boolean flagged) {
            CpsSnapshot snap = cps.snapshot(player.getUniqueId());
            ItemStack itemStack = item(Material.PLAYER_HEAD, (flagged ? "<red>" : "<green>") + (player.getName() == null ? "Inconnu" : player.getName()), List.of("<gray>Ping: <white>" + (player.getPlayer() == null ? "-" : player.getPlayer().getPing()), "<gray>CPS: <white>" + snap.current(), "<gray>Statut: <white>" + (flagged ? "Surveille" : "Normal")), false);
            SkullMeta meta = (SkullMeta) itemStack.getItemMeta();
            meta.setOwningPlayer(player);
            itemStack.setItemMeta(meta);
            return itemStack;
        }
    }

    private abstract class BaseCommand implements CommandExecutor {
        protected Player requirePlayer(CommandSender sender) {
            if (sender instanceof Player player) {
                return player;
            }
            sender.sendMessage(mm("player-only"));
            return null;
        }

        protected boolean requirePermission(CommandSender sender, String permission) {
            if (sender.hasPermission(permission)) {
                return true;
            }
            sender.sendMessage(mm("no-permission"));
            return false;
        }
    }

    private final class StaffModeCommand extends BaseCommand {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!requirePermission(sender, "hyzariamod.staffmode")) {
                return true;
            }
            Player player = requirePlayer(sender);
            if (player == null) {
                return true;
            }
            staffModeService.toggle(player);
            return true;
        }
    }

    private final class StaffCommand extends BaseCommand {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!requirePermission(sender, "hyzariamod.dashboard")) {
                return true;
            }
            Player player = requirePlayer(sender);
            if (player == null) {
                return true;
            }
            guiService.openDashboard(player, 0);
            return true;
        }
    }

    private final class FreezeCommand extends BaseCommand {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!requirePermission(sender, "hyzariamod.freeze")) {
                return true;
            }
            if (args.length == 0) {
                sender.sendMessage(mm("player-not-found"));
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[0]);
            if (target == null) {
                sender.sendMessage(mm("player-not-found"));
                return true;
            }
            sanctionService.toggleFreeze(target);
            sender.sendMessage(mm(sanctionService.isFrozen(target.getUniqueId()) ? "freeze-enabled" : "freeze-disabled", Map.of("player", target.getName())));
            return true;
        }
    }

    private final class ModerationCommand extends BaseCommand {
        private final SanctionType type;
        private final boolean timed;
        private final String permission;

        private ModerationCommand(SanctionType type, boolean timed, String permission) {
            this.type = type;
            this.timed = timed;
            this.permission = permission;
        }

        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!requirePermission(sender, permission)) {
                return true;
            }
            Player player = requirePlayer(sender);
            if (player == null) {
                return true;
            }
            if (args.length < (timed ? 3 : 2)) {
                sender.sendMessage(mm("player-not-found"));
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[0]);
            if (target == null) {
                sender.sendMessage(mm("player-not-found"));
                return true;
            }
            String duration = timed ? args[1] : null;
            int start = timed ? 2 : 1;
            String reason = String.join(" ", java.util.Arrays.copyOfRange(args, start, args.length));
            sanctionService.apply(player, target, type, reason, duration);
            return true;
        }
    }

    private final class KickCommand extends BaseCommand {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!requirePermission(sender, "hyzariamod.kick")) {
                return true;
            }
            Player player = requirePlayer(sender);
            if (player == null) {
                return true;
            }
            if (args.length < 2) {
                sender.sendMessage(mm("player-not-found"));
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[0]);
            if (target == null) {
                sender.sendMessage(mm("player-not-found"));
                return true;
            }
            sanctionService.apply(player, target, SanctionType.KICK, String.join(" ", java.util.Arrays.copyOfRange(args, 1, args.length)), null);
            return true;
        }
    }

    private final class UnpunishCommand extends BaseCommand {
        private final SanctionType type;

        private UnpunishCommand(SanctionType type) {
            this.type = type;
        }

        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!requirePermission(sender, type == SanctionType.BAN ? "hyzariamod.ban" : "hyzariamod.mute")) {
                return true;
            }
            if (args.length == 0) {
                sender.sendMessage(mm("player-not-found"));
                return true;
            }
            OfflinePlayer target = Bukkit.getOfflinePlayer(args[0]);
            sanctionService.revoke(target.getUniqueId(), type);
            return true;
        }
    }

    private final class InvSeeCommand extends BaseCommand {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!requirePermission(sender, "hyzariamod.invsee")) {
                return true;
            }
            Player player = requirePlayer(sender);
            if (player == null) {
                return true;
            }
            if (args.length == 0) {
                sender.sendMessage(mm("player-not-found"));
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[0]);
            if (target == null) {
                sender.sendMessage(mm("player-not-found"));
                return true;
            }
            player.openInventory(target.getInventory());
            return true;
        }
    }

    private final class EnderSeeCommand extends BaseCommand {
        @Override
        public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
            if (!requirePermission(sender, "hyzariamod.endersee")) {
                return true;
            }
            Player player = requirePlayer(sender);
            if (player == null) {
                return true;
            }
            if (args.length == 0) {
                sender.sendMessage(mm("player-not-found"));
                return true;
            }
            Player target = Bukkit.getPlayerExact(args[0]);
            if (target == null) {
                sender.sendMessage(mm("player-not-found"));
                return true;
            }
            player.openInventory(target.getEnderChest());
            return true;
        }
    }

    private final class CoreListener implements Listener {
        @EventHandler
        public void onJoin(PlayerJoinEvent event) {
            Player player = event.getPlayer();
            playerDataService.touch(player);
            Sanction ban = sanctionService.activeBan(player.getUniqueId());
            if (ban != null) {
                event.setJoinMessage(null);
                player.kick(mm("sanction-layout.banned-screen", Map.of("reason", ban.reason(), "expires", ban.expiresAt() == null ? "Permanent" : formatInstant(ban.expiresAt()))));
                return;
            }
            if (configs.config.getBoolean("feed.show-joins", true)) {
                staffFeedService.send("feed.join", Map.of("player", player.getName()));
            }
            Bukkit.getOnlinePlayers().forEach(online -> {
                if (!online.equals(player) && vanishService.isVanished(online.getUniqueId()) && !player.hasPermission("hyzariamod.staff")) {
                    player.hidePlayer(HyzariaModPlugin.this, online);
                }
            });
        }

        @EventHandler
        public void onQuit(PlayerQuitEvent event) {
            playerDataService.touch(event.getPlayer());
            sanctionService.unfreeze(event.getPlayer().getUniqueId());
            if (configs.config.getBoolean("feed.show-quits", true)) {
                staffFeedService.send("feed.quit", Map.of("player", event.getPlayer().getName()));
            }
        }

        @EventHandler
        public void onCommand(PlayerCommandPreprocessEvent event) {
            if (configs.config.getBoolean("feed.show-commands", true)) {
                staffFeedService.send("feed.command", Map.of("player", event.getPlayer().getName(), "command", event.getMessage()));
            }
            if (configs.alerts.getBoolean("commands.enabled", true)) {
                for (String watched : configs.alerts.getStringList("commands.watched")) {
                    if (event.getMessage().toLowerCase(Locale.ROOT).startsWith(watched.toLowerCase(Locale.ROOT))) {
                        alertService.send("alerts.command", event.getPlayer(), event.getMessage(), configs.alerts.getString("commands.severity", "MEDIUM"));
                        break;
                    }
                }
            }
        }
    }

    private final class ChatListener implements Listener {
        private final Map<UUID, Deque<Instant>> windows = new ConcurrentHashMap<>();

        @EventHandler
        public void onChat(AsyncPlayerChatEvent event) {
            Player player = event.getPlayer();
            if (sanctionService.isMuted(player.getUniqueId())) {
                event.setCancelled(true);
                event.getPlayer().sendMessage(mm("sanction-layout.muted-chat", Map.of("reason", sanctionService.activeMute(player.getUniqueId()).reason())));
                return;
            }
            if (configs.config.getBoolean("feed.show-chat", true)) {
                staffFeedService.send("feed.chat", Map.of("player", player.getName(), "message", event.getMessage()));
            }
            Deque<Instant> deque = windows.computeIfAbsent(player.getUniqueId(), key -> new ArrayDeque<>());
            deque.addLast(Instant.now());
            int interval = configs.alerts.getInt("spam.interval-seconds", 4);
            while (!deque.isEmpty() && deque.peekFirst().isBefore(Instant.now().minusSeconds(interval))) {
                deque.removeFirst();
            }
            if (configs.alerts.getBoolean("spam.enabled", true) && deque.size() >= configs.alerts.getInt("spam.threshold-messages", 5)) {
                alertService.send("alerts.spam", player, String.valueOf(deque.size()), configs.alerts.getString("spam.severity", "MEDIUM"));
            }
        }
    }

    private final class FreezeListener implements Listener {
        @EventHandler
        public void onMove(PlayerMoveEvent event) {
            if (!sanctionService.isFrozen(event.getPlayer().getUniqueId()) || event.getTo() == null) {
                return;
            }
            if (event.getFrom().distanceSquared(event.getTo()) > 0.0D) {
                event.setTo(event.getFrom());
                event.getPlayer().sendActionBar(mm("freeze-actionbar"));
            }
        }
    }

    private final class ToolListener implements Listener {
        @EventHandler
        public void onInteract(PlayerInteractEvent event) {
            if (event.getAction() == Action.LEFT_CLICK_AIR || event.getAction() == Action.LEFT_CLICK_BLOCK || event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK) {
                cpsMonitorService.click(event.getPlayer());
            }
            Player player = event.getPlayer();
            if (!staffModeService.inStaffMode(player.getUniqueId())) {
                return;
            }
            StaffTool tool = staffModeService.identify(player.getInventory().getItemInMainHand()).orElse(null);
            if (tool == null) {
                return;
            }
            if (tool == StaffTool.RANDOM_TP) {
                Bukkit.getOnlinePlayers().stream().filter(target -> !target.getUniqueId().equals(player.getUniqueId())).findAny().ifPresent(target -> player.teleport(target.getLocation()));
            }
            if (tool == StaffTool.TP_COMPASS) {
                guiService.openTeleport(player);
            }
        }

        @EventHandler
        public void onEntity(PlayerInteractEntityEvent event) {
            if (!(event.getRightClicked() instanceof Player target)) {
                return;
            }
            Player staff = event.getPlayer();
            if (!staffModeService.inStaffMode(staff.getUniqueId())) {
                return;
            }
            StaffTool tool = staffModeService.identify(staff.getInventory().getItemInMainHand()).orElse(null);
            if (tool == null) {
                return;
            }
            event.setCancelled(true);
            switch (tool) {
                case FREEZE -> sanctionService.toggleFreeze(target);
                case INSPECT, HISTORY -> guiService.openProfile(staff, target.getUniqueId());
                case BAN -> sanctionService.apply(staff, target, SanctionType.BAN, "Ban rapide staff mode", null);
                case MUTE -> sanctionService.apply(staff, target, SanctionType.MUTE, "Mute rapide staff mode", null);
                case CPS -> {
                    guiService.openCps(staff, target);
                    staff.sendActionBar(Component.text("CPS " + target.getName() + ": " + cpsMonitorService.snapshot(target.getUniqueId()).current()));
                }
                case FOLLOW -> staffModeService.follow(staff, target);
                default -> {
                }
            }
        }
    }

    private final class DashboardListener implements Listener {
        @EventHandler
        public void onClick(InventoryClickEvent event) {
            if (!(event.getWhoClicked() instanceof Player player)) {
                return;
            }
            GuiState state = guiService.context(player.getUniqueId());
            if (state == null) {
                return;
            }
            event.setCancelled(true);
            ItemStack current = event.getCurrentItem();
            if (current == null || current.getType() == Material.AIR) {
                return;
            }
            if (current.getType() == Material.PLAYER_HEAD && current.getItemMeta() instanceof SkullMeta meta && meta.getOwningPlayer() != null) {
                if (state.type().equals("teleport")) {
                    Player target = meta.getOwningPlayer().getPlayer();
                    if (target != null) {
                        player.teleport(target.getLocation());
                    }
                    return;
                }
                guiService.openProfile(player, meta.getOwningPlayer().getUniqueId());
                return;
            }
            if (state.type().equals("dashboard")) {
                if (event.getSlot() == 45) {
                    guiService.openDashboard(player, Math.max(0, state.page() - 1));
                }
                if (event.getSlot() == 49) {
                    List<UUID> flagged = sanctionService.flaggedPlayers();
                    if (!flagged.isEmpty()) {
                        guiService.openProfile(player, flagged.getFirst());
                    }
                }
                if (event.getSlot() == 53) {
                    guiService.openDashboard(player, state.page() + 1);
                }
                return;
            }
            if (state.type().equals("profile") && state.target() != null) {
                Player target = Bukkit.getPlayer(state.target());
                if (target == null) {
                    player.closeInventory();
                    return;
                }
                switch (event.getSlot()) {
                    case 28 -> sanctionService.apply(player, target, SanctionType.BAN, "Ban via profil", null);
                    case 29 -> sanctionService.apply(player, target, SanctionType.MUTE, "Mute via profil", null);
                    case 30 -> sanctionService.apply(player, target, SanctionType.KICK, "Kick via profil", null);
                    case 31 -> sanctionService.toggleFreeze(target);
                    case 32 -> player.teleport(target.getLocation());
                    case 33 -> player.openInventory(target.getInventory());
                    case 40 -> guiService.openCps(player, target);
                    default -> {
                    }
                }
            }
        }
    }

    private Duration parseDuration(String input) {
        if (input == null || input.isBlank()) {
            return Duration.ZERO;
        }
        Matcher matcher = Pattern.compile("(\\d+)([smhdwy])", Pattern.CASE_INSENSITIVE).matcher(input);
        Duration duration = Duration.ZERO;
        while (matcher.find()) {
            long value = Long.parseLong(matcher.group(1));
            duration = duration.plus(switch (matcher.group(2).toLowerCase(Locale.ROOT)) {
                case "s" -> Duration.ofSeconds(value);
                case "m" -> Duration.ofMinutes(value);
                case "h" -> Duration.ofHours(value);
                case "d" -> Duration.ofDays(value);
                case "w" -> Duration.ofDays(value * 7);
                case "y" -> Duration.ofDays(value * 365);
                default -> Duration.ZERO;
            });
        }
        return duration;
    }

    private String formatInstant(Instant instant) {
        return DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault()).format(instant);
    }
}
