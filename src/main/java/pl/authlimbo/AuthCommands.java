package pl.authlimbo;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public final class AuthCommands implements CommandExecutor, TabCompleter {

    private final AuthLimboPlugin plugin;
    private final AuthManager auth;
    private final AccountStorage accounts;

    public AuthCommands(AuthLimboPlugin plugin, AuthManager auth, AccountStorage accounts) {
        this.plugin = plugin;
        this.auth = auth;
        this.accounts = accounts;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "register" -> register(sender, args);
            case "login" -> login(sender, args);
            case "changepassword" -> changePassword(sender, args);
            case "authadmin" -> admin(sender, args);
            default -> { return false; }
        }
        return true;
    }

    // ---------------------------------------------------------------- /register

    private void register(CommandSender sender, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage(plugin.msg("player-only"));
            return;
        }
        UUID id = p.getUniqueId();
        if (!auth.isRestricted(p)) { p.sendMessage(plugin.msg("already-logged-in")); return; }
        if (accounts.has(id)) { p.sendMessage(plugin.msg("already-registered")); return; }
        if (args.length != 2) { p.sendMessage(plugin.msg("usage-register")); return; }
        if (!args[0].equals(args[1])) { p.sendMessage(plugin.msg("password-mismatch")); return; }
        if (!validatePassword(p, args[0])) return;
        if (!auth.tryBusy(id)) { p.sendMessage(plugin.msg("busy")); return; }

        String password = args[0];
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            String hash = PasswordHasher.hash(password);
            Bukkit.getScheduler().runTask(plugin, () -> {
                auth.done(id);
                if (!p.isOnline()) return;
                accounts.create(id, p.getName(), hash, AuthManager.ip(p));
                auth.authenticate(p);
                p.sendMessage(plugin.msg("registered"));
            });
        });
    }

    // ---------------------------------------------------------------- /login

    private void login(CommandSender sender, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage(plugin.msg("player-only"));
            return;
        }
        UUID id = p.getUniqueId();
        if (!auth.isRestricted(p)) { p.sendMessage(plugin.msg("already-logged-in")); return; }
        AccountStorage.Account acc = accounts.get(id);
        if (acc == null) { p.sendMessage(plugin.msg("not-registered")); return; }
        if (args.length != 1) { p.sendMessage(plugin.msg("usage-login")); return; }
        if (!auth.tryBusy(id)) { p.sendMessage(plugin.msg("busy")); return; }

        String password = args[0];
        String stored = acc.hash;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            boolean ok = PasswordHasher.verify(password, stored);
            Bukkit.getScheduler().runTask(plugin, () -> {
                auth.done(id);
                if (!p.isOnline()) return;
                if (ok) {
                    accounts.touch(id, AuthManager.ip(p));
                    auth.authenticate(p);
                    p.sendMessage(plugin.msg("logged-in"));
                } else {
                    int left = auth.recordFailure(p);
                    if (left <= 0) {
                        p.kick(plugin.msg("too-many-attempts"));
                    } else {
                        p.sendMessage(plugin.msg("wrong-password", "remaining", String.valueOf(left)));
                    }
                }
            });
        });
    }

    // ---------------------------------------------------------------- /changepassword

    private void changePassword(CommandSender sender, String[] args) {
        if (!(sender instanceof Player p)) {
            sender.sendMessage(plugin.msg("player-only"));
            return;
        }
        UUID id = p.getUniqueId();
        if (auth.isRestricted(p)) { p.sendMessage(plugin.msg("not-logged-in")); return; }
        AccountStorage.Account acc = accounts.get(id);
        if (acc == null) { p.sendMessage(plugin.msg("not-registered")); return; }
        if (args.length != 2) { p.sendMessage(plugin.msg("usage-changepass")); return; }
        if (!validatePassword(p, args[1])) return;
        if (!auth.tryBusy(id)) { p.sendMessage(plugin.msg("busy")); return; }

        String oldPass = args[0];
        String newPass = args[1];
        String stored = acc.hash;
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            boolean ok = PasswordHasher.verify(oldPass, stored);
            String newHash = ok ? PasswordHasher.hash(newPass) : null;
            Bukkit.getScheduler().runTask(plugin, () -> {
                auth.done(id);
                if (!p.isOnline()) return;
                if (!ok) {
                    p.sendMessage(plugin.msg("wrong-password", "remaining", "-"));
                    return;
                }
                accounts.setHash(id, newHash);
                p.sendMessage(plugin.msg("password-changed"));
            });
        });
    }

    // ---------------------------------------------------------------- /authadmin

    private void admin(CommandSender sender, String[] args) {
        if (!sender.hasPermission("authlimbo.admin")) {
            sender.sendMessage(plugin.msg("no-permission"));
            return;
        }
        if (args.length == 0) { sender.sendMessage(plugin.msg("admin-usage")); return; }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "reload" -> {
                plugin.reloadConfig();
                sender.sendMessage(plugin.msg("admin-reloaded"));
            }
            case "unregister" -> {
                if (args.length != 2) { sender.sendMessage(plugin.msg("admin-usage")); return; }
                UUID id = accounts.findByName(args[1]);
                if (id == null) { sender.sendMessage(plugin.msg("admin-unknown-player", "player", args[1])); return; }
                accounts.remove(id);
                Player online = Bukkit.getPlayer(id);
                if (online != null) online.kick(plugin.msg("kicked-unregistered"));
                sender.sendMessage(plugin.msg("admin-unregistered", "player", args[1]));
            }
            case "changepass" -> {
                if (args.length != 3) { sender.sendMessage(plugin.msg("admin-usage")); return; }
                UUID id = accounts.findByName(args[1]);
                if (id == null) { sender.sendMessage(plugin.msg("admin-unknown-player", "player", args[1])); return; }
                String name = args[1];
                String newPass = args[2];
                Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                    String hash = PasswordHasher.hash(newPass);
                    Bukkit.getScheduler().runTask(plugin, () -> {
                        accounts.setHash(id, hash);
                        sender.sendMessage(plugin.msg("admin-changed", "player", name));
                    });
                });
            }
            default -> sender.sendMessage(plugin.msg("admin-usage"));
        }
    }

    // ---------------------------------------------------------------- pomocnicze

    private boolean validatePassword(Player p, String password) {
        int min = plugin.getConfig().getInt("min-password-length", 6);
        int max = plugin.getConfig().getInt("max-password-length", 64);
        if (password.length() < min) {
            p.sendMessage(plugin.msg("password-short", "min", String.valueOf(min)));
            return false;
        }
        if (password.length() > max) {
            p.sendMessage(plugin.msg("password-long", "max", String.valueOf(max)));
            return false;
        }
        if (password.equalsIgnoreCase(p.getName())) {
            p.sendMessage(plugin.msg("password-is-name"));
            return false;
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (command.getName().equalsIgnoreCase("authadmin") && sender.hasPermission("authlimbo.admin")) {
            if (args.length == 1) {
                for (String s : List.of("unregister", "changepass", "reload")) {
                    if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) out.add(s);
                }
            }
        }
        return out;
    }
}
