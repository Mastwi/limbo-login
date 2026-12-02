package pl.authlimbo;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Zapamiętane pozycje graczy z limbo (plugins/AuthLimbo/limbo.yml).
 * Dzięki zapisowi na dysku gracz wraca na właściwe miejsce nawet po crashu serwera.
 */
public final class LimboStore {

    public record Saved(String world, double x, double y, double z, float yaw, float pitch) {
        public Location toLocation() {
            World w = world == null ? null : Bukkit.getWorld(world);
            if (w == null) {
                if (Bukkit.getWorlds().isEmpty()) return null;
                return Bukkit.getWorlds().get(0).getSpawnLocation();
            }
            return new Location(w, x, y, z, yaw, pitch);
        }
    }

    private final AuthLimboPlugin plugin;
    private final Path file;
    private final Map<UUID, Saved> data = new HashMap<>();

    public LimboStore(AuthLimboPlugin plugin) {
        this.plugin = plugin;
        this.file = plugin.getDataFolder().toPath().resolve("limbo.yml");
    }

    public void load() {
        data.clear();
        if (!file.toFile().exists()) return;
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file.toFile());
        for (String key : yaml.getKeys(false)) {
            ConfigurationSection s = yaml.getConfigurationSection(key);
            if (s == null) continue;
            try {
                data.put(UUID.fromString(key), new Saved(
                        s.getString("world"), s.getDouble("x"), s.getDouble("y"), s.getDouble("z"),
                        (float) s.getDouble("yaw"), (float) s.getDouble("pitch")));
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    private void save(boolean async) {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, Saved> e : data.entrySet()) {
            String k = e.getKey().toString();
            Saved s = e.getValue();
            yaml.set(k + ".world", s.world());
            yaml.set(k + ".x", s.x());
            yaml.set(k + ".y", s.y());
            yaml.set(k + ".z", s.z());
            yaml.set(k + ".yaw", s.yaw());
            yaml.set(k + ".pitch", s.pitch());
        }
        FileIO.save(plugin, file, yaml, async);
    }

    public void saveNow() { save(false); }

    public boolean has(UUID id) { return data.containsKey(id); }

    /** Zapis synchroniczny - to musi trafić na dysk zanim gracz zostanie przeniesiony. */
    public void put(UUID id, Location loc) {
        data.put(id, new Saved(loc.getWorld() == null ? null : loc.getWorld().getName(),
                loc.getX(), loc.getY(), loc.getZ(), loc.getYaw(), loc.getPitch()));
        save(false);
    }

    public Saved remove(UUID id) {
        Saved s = data.remove(id);
        if (s != null) save(true);
        return s;
    }
}
