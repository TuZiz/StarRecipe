package cn.starrecipe.storage;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.logging.Level;
import org.bukkit.plugin.java.JavaPlugin;

public final class StorageWorker implements AutoCloseable {
    @FunctionalInterface
    public interface Operation { void run() throws Exception; }

    private final JavaPlugin plugin;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(task -> new Thread(task, "StarRecipe-storage"));

    public StorageWorker(JavaPlugin plugin) { this.plugin = plugin; }

    public void submit(String context, Operation work, Runnable failure) {
        try {
            executor.execute(() -> {
                try {
                    work.run();
                } catch (Exception | LinkageError error) {
                    plugin.getLogger().log(Level.SEVERE, context, error);
                    failure.run();
                }
            });
        } catch (RejectedExecutionException error) {
            plugin.getLogger().log(Level.WARNING, context + " (worker stopped)", error);
        }
    }

    @Override
    public void close() {
        int cancelled = executor.shutdownNow().size();
        if (cancelled > 0) plugin.getLogger().warning("Cancelled " + cancelled + " pending storage operations during shutdown");
    }
}

