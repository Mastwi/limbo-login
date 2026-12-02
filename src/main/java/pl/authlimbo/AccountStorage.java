package pl.authlimbo;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Konta graczy (plugins/AuthLimbo/accounts.yml). Dostęp tylko z głównego wątku. */
public final class AccountStorage {

    public static final class Account {
        public String name;
        public String hash;
        public String lastIp;
        public long lastLogin;
    }

    private final AuthLimboPlugin plugin;
    private final Path file;
    private final Map<UUID, Account> accounts = new LinkedHashMap<>();

    public AccountStorage(AuthLimboPlugin plugin) {
        this.plugin = plugin;
        this.file = plugin.getDataFolder().toPath().resolve("accounts.yml");
    }

    public void load() {
        accounts.clear();
        if (!file.toFile().exists()) return;
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file.toFile());
        for (String key : yaml.getKeys(false)) {
            ConfigurationSection s = yaml.getConfigurationSection(key);
            if (s == null) continue;
            try {
                Account a = new Account();
                a.name = s.getString("name", "");
                a.hash = s.getString("hash", "");
                a.lastIp = s.getString("last-ip", "");
                a.lastLogin = s.getLong("last-login", 0L);
                accounts.put(UUID.fromString(key), a);
            } catch (IllegalArgumentException ignored) {
                plugin.getLogger().warning("Pominięto nieprawidłowy wpis: " + key);
            }
        }
        plugin.getLogger().info("Wczytano kont: " + accounts.size());
    }

    private void save(boolean async) {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, Account> e : accounts.entrySet()) {
            Account a = e.getValue();
            String k = e.getKey().toString();
            yaml.set(k + ".name", a.name);
            yaml.set(k + ".hash", a.hash);
            yaml.set(k + ".last-ip", a.lastIp);
            yaml.set(k + ".last-login", a.lastLogin);
        }
        FileIO.save(plugin, file, yaml, async);
    }

    public void saveNow() { save(false); }

    public boolean has(UUID id) { return accounts.containsKey(id); }

    public Account get(UUID id) { return accounts.get(id); }

    public void create(UUID id, String name, String hash, String ip) {
        Account a = new Account();
        a.name = name;
        a.hash = hash;
        a.lastIp = ip;
        a.lastLogin = System.currentTimeMillis();
        accounts.put(id, a);
        save(true);
    }

    public void setHash(UUID id, String hash) {
        Account a = accounts.get(id);
        if (a == null) return;
        a.hash = hash;
        save(true);
    }

    public void touch(UUID id, String ip) {
        Account a = accounts.get(id);
        if (a == null) return;
        a.lastIp = ip;
        a.lastLogin = System.currentTimeMillis();
        save(true);
    }

    public void remove(UUID id) {
        if (accounts.remove(id) != null) save(true);
    }

    public UUID findByName(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        for (Map.Entry<UUID, Account> e : accounts.entrySet()) {
            if (e.getValue().name != null && e.getValue().name.toLowerCase(Locale.ROOT).equals(n)) return e.getKey();
        }
        return null;
    }
}
