package pl.authlimbo;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.entity.Player;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

public final class AuthLimboPlugin extends JavaPlugin {

    private final MiniMessage mm = MiniMessage.miniMessage();
    private AccountStorage accounts;
    private LimboStore limbo;
    private AuthManager auth;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        accounts = new AccountStorage(this);
        accounts.load();
        limbo = new LimboStore(this);
        limbo.load();
        auth = new AuthManager(this, accounts, limbo);

        getServer().getPluginManager().registerEvents(new AuthListener(this, auth), this);

        AuthCommands commands = new AuthCommands(this, auth, accounts);
        for (String name : List.of("register", "login", "changepassword", "authadmin")) {
            PluginCommand cmd = getCommand(name);
            if (cmd != null) {
                cmd.setExecutor(commands);
                cmd.setTabCompleter(commands);
            }
        }

        PasswordLogFilter.install();

        // obsługa /reload i wczytania pluginu przy działającym serwerze
        for (Player p : getServer().getOnlinePlayers()) {
            auth.handleJoin(p);
        }
    }

    @Override
    public void onDisable() {
        if (auth != null) auth.shutdown();
        if (accounts != null) accounts.saveNow();
        if (limbo != null) limbo.saveNow();
    }

    /** Wiadomość z configu (MiniMessage). Placeholdery: pary nazwa, wartość -> &lt;nazwa&gt;. */
    public Component msg(String key, String... pairs) {
        String prefix = getConfig().getString("messages.prefix", "");
        String raw = getConfig().getString("messages." + key, "<red>Brak wiadomości: " + key);
        List<TagResolver> resolvers = new ArrayList<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            resolvers.add(Placeholder.unparsed(pairs[i], pairs[i + 1]));
        }
        return mm.deserialize(prefix + raw, TagResolver.resolver(resolvers));
    }
}
