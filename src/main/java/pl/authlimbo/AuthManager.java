package pl.authlimbo;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Stan uwierzytelnienia graczy i logika limbo. Wszystko działa w głównym wątku. */
public final class AuthManager {

    private final AuthLimboPlugin plugin;
    private final AccountStorage accounts;
    private final LimboStore limbo;

    private final Set<UUID> authenticated = new HashSet<>();
    private final Set<UUID> busy = new HashSet<>();
    private final Map<UUID, Integer> attempts = new HashMap<>();
    private final Map<UUID, BukkitTask> tasks = new HashMap<>();
    private final Map<UUID, Component> heldJoin = new HashMap<>();

    public AuthManager(AuthLimboPlugin plugin, AccountStorage accounts, LimboStore limbo) {
        this.plugin = plugin;
        this.accounts = accounts;
        this.limbo = limbo;
    }

    public boolean isRestricted(Player p) {
        return !authenticated.contains(p.getUniqueId());
    }

    public boolean tryBusy(UUID id) { return busy.add(id); }

    public void done(UUID id) { busy.remove(id); }

    public static String ip(Player p) {
        InetSocketAddress sa = p.getAddress();
        if (sa == null) return "";
        InetAddress a = sa.getAddress();
        return a == null ? sa.getHostString() : a.getHostAddress();
    }

    // ---------------------------------------------------------------- join / quit

    /** @return true jeśli gracz został zalogowany automatycznie (sesja). */
    public boolean handleJoin(Player p) {
        UUID id = p.getUniqueId();
        authenticated.remove(id);
        attempts.remove(id);

        // nowo wchodzący nie widzi graczy będących jeszcze w limbo
        for (Player o : Bukkit.getOnlinePlayers()) {
            if (o != p && isRestricted(o)) p.hidePlayer(plugin, o);
        }

        if (sessionValid(p)) {
            accounts.touch(id, ip(p));
            authenticate(p);
            p.sendMessage(plugin.msg("session-login"));
            return true;
        }

        restrict(p);
        return false;
    }

    public void holdJoinMessage(Player p, Component message) {
        if (message != null) heldJoin.put(p.getUniqueId(), message);
    }

    public void handleQuit(Player p) {
        UUID id = p.getUniqueId();
        if (authenticated.contains(id)) {
            accounts.touch(id, ip(p)); // odświeża sesję
        } else {
            // zdejmij efekty, żeby nie zapisały się w danych gracza
            clearEffects(p);
        }
        cancelTask(id);
        authenticated.remove(id);
        attempts.remove(id);
        busy.remove(id);
        heldJoin.remove(id);
    }

    public void shutdown() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (isRestricted(p)) clearEffects(p);
        }
        for (BukkitTask t : tasks.values()) t.cancel();
        tasks.clear();
    }

    // ---------------------------------------------------------------- limbo

    private void restrict(Player p) {
        UUID id = p.getUniqueId();

        p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS,
                PotionEffect.INFINITE_DURATION, 0, false, false, false));

        for (Player o : Bukkit.getOnlinePlayers()) {
            if (o != p) o.hidePlayer(plugin, p);
        }

        if (plugin.getConfig().getBoolean("limbo.teleport", false)) {
            // jeśli wpis już istnieje (np. po crashu), NIE nadpisujemy oryginalnej pozycji
            if (!limbo.has(id)) limbo.put(id, p.getLocation());
            Location l = limboLocation();
            if (l != null) p.teleportAsync(l);
        }

        p.sendMessage(plugin.msg(accounts.has(id) ? "login-prompt" : "register-prompt"));

        int timeout = Math.max(10, plugin.getConfig().getInt("login-timeout-seconds", 60));
        BukkitTask task = new BukkitRunnable() {
            int elapsed = 0;

            @Override
            public void run() {
                if (!p.isOnline() || !isRestricted(p)) {
                    cancel();
                    return;
                }
                elapsed += 5;
                if (elapsed >= timeout) {
                    cancel();
                    p.kick(plugin.msg("timeout"));
                    return;
                }
                p.sendMessage(plugin.msg(accounts.has(id) ? "reminder-login" : "reminder-register"));
            }
        }.runTaskTimer(plugin, 100L, 100L);
        tasks.put(id, task);
    }

    /** Kończy limbo: zdejmuje ograniczenia i przywraca pozycję sprzed limbo. */
    public void authenticate(Player p) {
        UUID id = p.getUniqueId();
        authenticated.add(id);
        attempts.remove(id);
        cancelTask(id);
        clearEffects(p);

        for (Player o : Bukkit.getOnlinePlayers()) {
            o.showPlayer(plugin, p);
        }
        p.setFallDistance(0f);

        LimboStore.Saved saved = limbo.remove(id);
        if (saved != null) {
            Location loc = saved.toLocation();
            if (loc != null) p.teleportAsync(loc);
        }

        Component join = heldJoin.remove(id);
        if (join != null) Bukkit.broadcast(join);
    }

    private Location limboLocation() {
        String worldName = plugin.getConfig().getString("limbo.world", "");
        World w = (worldName == null || worldName.isBlank()) ? null : Bukkit.getWorld(worldName);
        if (w == null) {
            if (Bukkit.getWorlds().isEmpty()) return null;
            w = Bukkit.getWorlds().get(0);
        }
        return new Location(w,
                plugin.getConfig().getDouble("limbo.x", 0.5),
                plugin.getConfig().getDouble("limbo.y", 200.0),
                plugin.getConfig().getDouble("limbo.z", 0.5));
    }

    private void clearEffects(Player p) {
        for (PotionEffect e : p.getActivePotionEffects()) {
            if (e.getType().equals(PotionEffectType.BLINDNESS) && e.getDuration() == PotionEffect.INFINITE_DURATION) {
                p.removePotionEffect(PotionEffectType.BLINDNESS);
            }
        }
    }

    private void cancelTask(UUID id) {
        BukkitTask t = tasks.remove(id);
        if (t != null) t.cancel();
    }

    // ---------------------------------------------------------------- logowanie

    private boolean sessionValid(Player p) {
        int minutes = plugin.getConfig().getInt("session-minutes", 0);
        if (minutes <= 0) return false;
        AccountStorage.Account a = accounts.get(p.getUniqueId());
        if (a == null || a.lastIp == null || a.lastIp.isEmpty()) return false;
        return a.lastIp.equals(ip(p))
                && System.currentTimeMillis() - a.lastLogin <= minutes * 60_000L;
    }

    /** @return ile prób zostało (0 = wyrzucić). */
    public int recordFailure(Player p) {
        int max = Math.max(1, plugin.getConfig().getInt("max-login-attempts", 3));
        int n = attempts.merge(p.getUniqueId(), 1, Integer::sum);
        return Math.max(0, max - n);
    }
}
