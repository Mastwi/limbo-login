package pl.authlimbo;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/** Zapis plików YAML (atomowy, opcjonalnie asynchroniczny). */
final class FileIO {

    private static final Object LOCK = new Object();

    private FileIO() {}

    static void save(JavaPlugin plugin, Path file, YamlConfiguration yaml, boolean async) {
        String data = yaml.saveToString(); // serializacja w wątku wywołującym
        if (async && plugin.isEnabled()) {
            plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> write(plugin, file, data));
        } else {
            write(plugin, file, data);
        }
    }

    private static void write(JavaPlugin plugin, Path file, String data) {
        synchronized (LOCK) {
            try {
                Files.createDirectories(file.getParent());
                Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
                Files.writeString(tmp, data, StandardCharsets.UTF_8);
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                plugin.getLogger().severe("Nie udało się zapisać " + file + ": " + e.getMessage());
            }
        }
    }
}
