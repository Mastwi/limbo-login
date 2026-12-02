package pl.authlimbo;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.core.LogEvent;
import org.apache.logging.log4j.core.Logger;
import org.apache.logging.log4j.core.filter.AbstractFilter;
import org.apache.logging.log4j.message.Message;

import java.util.Locale;
import java.util.Set;

/** Ukrywa w konsoli/logach linie "issued server command" z komendami zawierającymi hasła. */
final class PasswordLogFilter extends AbstractFilter {

    private static final Set<String> HIDDEN = Set.of(
            "login", "l", "register", "reg", "changepassword", "changepass", "authadmin");

    static void install() {
        try {
            ((Logger) LogManager.getRootLogger()).addFilter(new PasswordLogFilter());
        } catch (Throwable ignored) {
            // brak log4j-core w runtime - trudno, hasła mogą być widoczne w logach
        }
    }

    private Result check(String message) {
        if (message == null) return Result.NEUTRAL;
        String m = message.toLowerCase(Locale.ROOT);
        int idx = m.indexOf("issued server command: /");
        if (idx < 0) return Result.NEUTRAL;
        String cmd = m.substring(idx + "issued server command: /".length()).trim();
        String label = cmd.split(" ", 2)[0];
        int colon = label.indexOf(':');
        if (colon >= 0) label = label.substring(colon + 1);
        return HIDDEN.contains(label) ? Result.DENY : Result.NEUTRAL;
    }

    @Override
    public Result filter(LogEvent event) {
        return event == null ? Result.NEUTRAL : check(event.getMessage().getFormattedMessage());
    }

    @Override
    public Result filter(Logger logger, Level level, Marker marker, Message msg, Throwable t) {
        return msg == null ? Result.NEUTRAL : check(msg.getFormattedMessage());
    }

    @Override
    public Result filter(Logger logger, Level level, Marker marker, String msg, Object... params) {
        return check(msg);
    }

    @Override
    public Result filter(Logger logger, Level level, Marker marker, Object msg, Throwable t) {
        return msg == null ? Result.NEUTRAL : check(msg.toString());
    }
}
