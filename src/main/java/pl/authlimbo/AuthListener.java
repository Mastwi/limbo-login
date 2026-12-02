package pl.authlimbo;

import io.papermc.paper.event.player.AsyncChatEvent;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityTargetEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

public final class AuthListener implements Listener {

    private final AuthLimboPlugin plugin;
    private final AuthManager auth;

    public AuthListener(AuthLimboPlugin plugin, AuthManager auth) {
        this.plugin = plugin;
        this.auth = auth;
    }

    private boolean restricted(Entity e) {
        return e instanceof Player p && auth.isRestricted(p);
    }

    // ---------------------------------------------------------------- join / quit

    @EventHandler(priority = EventPriority.LOWEST)
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        boolean autoLogged = auth.handleJoin(p);
        if (!autoLogged && plugin.getConfig().getBoolean("hide-join-quit-messages", true)) {
            auth.holdJoinMessage(p, e.joinMessage());
            e.joinMessage(null);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onQuit(PlayerQuitEvent e) {
        Player p = e.getPlayer();
        boolean wasRestricted = auth.isRestricted(p);
        if (wasRestricted && plugin.getConfig().getBoolean("hide-join-quit-messages", true)) {
            e.quitMessage(null);
        }
        auth.handleQuit(p);
    }

    // ---------------------------------------------------------------- blokady

    /** Gracz może się rozglądać, ale nie może zmienić pozycji - zostaje dokładnie tam, gdzie był. */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onMove(PlayerMoveEvent e) {
        if (!restricted(e.getPlayer()) || !e.hasChangedPosition()) return;
        Location from = e.getFrom();
        Location to = e.getTo();
        Location fixed = from.clone();
        fixed.setYaw(to.getYaw());
        fixed.setPitch(to.getPitch());
        e.setTo(fixed);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncChatEvent e) {
        if (restricted(e.getPlayer())) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(plugin.msg("not-logged-in"));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onCommand(PlayerCommandPreprocessEvent e) {
        if (!restricted(e.getPlayer())) return;
        String raw = e.getMessage();
        if (raw.startsWith("/")) raw = raw.substring(1);
        String label = raw.trim().toLowerCase(Locale.ROOT).split(" ", 2)[0];
        int colon = label.indexOf(':');
        if (colon >= 0) label = label.substring(colon + 1);

        Set<String> allowed = new HashSet<>();
        for (String s : plugin.getConfig().getStringList("allowed-commands")) {
            allowed.add(s.toLowerCase(Locale.ROOT));
        }
        if (!allowed.contains(label)) {
            e.setCancelled(true);
            e.getPlayer().sendMessage(plugin.msg("not-logged-in"));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteract(PlayerInteractEvent e) {
        if (restricted(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        if (restricted(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onBreak(BlockBreakEvent e) {
        if (restricted(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlace(BlockPlaceEvent e) {
        if (restricted(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrop(PlayerDropItemEvent e) {
        if (restricted(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        if (restricted(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onConsume(PlayerItemConsumeEvent e) {
        if (restricted(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPickup(EntityPickupItemEvent e) {
        if (restricted(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInvOpen(InventoryOpenEvent e) {
        if (restricted(e.getPlayer())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onInvClick(InventoryClickEvent e) {
        if (restricted(e.getWhoClicked())) e.setCancelled(true);
    }

    /** Gracz w limbo jest nieśmiertelny (bez zmiany flagi invulnerable, która zapisuje się w danych gracza). */
    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamage(EntityDamageEvent e) {
        if (restricted(e.getEntity())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDamageByEntity(EntityDamageByEntityEvent e) {
        if (restricted(e.getDamager())) e.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onTarget(EntityTargetEvent e) {
        if (restricted(e.getTarget())) e.setCancelled(true);
    }
}
