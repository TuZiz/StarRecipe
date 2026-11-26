package cn.starrecipe.scheduling;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.java.JavaPlugin;

/** Owns callbacks that return from IO to a player or the global region. */
public final class PluginTasks implements AutoCloseable {
    private final JavaPlugin plugin;
    private final Map<Object, ScheduledTask> pending = new HashMap<>();
    private boolean closed;

    public PluginTasks(JavaPlugin plugin) { this.plugin = plugin; }

    public synchronized void player(Player player, Runnable work) {
        if (closed || !plugin.isEnabled()) return;
        Object token = new Object();
        try {
            ScheduledTask task = player.getScheduler().run(plugin, callback(token, work),
                    () -> forget(token));
            if (task != null) pending.put(token, task);
        } catch (IllegalPluginAccessException error) {
            if (plugin.isEnabled()) throw error;
        }
    }

    public synchronized void global(Runnable work) {
        if (closed || !plugin.isEnabled()) return;
        Object token = new Object();
        try {
            ScheduledTask task = Bukkit.getGlobalRegionScheduler().run(plugin, callback(token, work));
            pending.put(token, task);
        } catch (IllegalPluginAccessException error) {
            if (plugin.isEnabled()) throw error;
        }
    }

    private Consumer<ScheduledTask> callback(Object token, Runnable work) {
        return task -> {
            synchronized (this) {
                pending.remove(token);
                if (closed || !plugin.isEnabled()) return;
            }
            work.run();
        };
    }

    private synchronized void forget(Object token) { pending.remove(token); }

    @Override
    public synchronized void close() {
        closed = true;
        pending.values().forEach(ScheduledTask::cancel);
        pending.clear();
    }
}
