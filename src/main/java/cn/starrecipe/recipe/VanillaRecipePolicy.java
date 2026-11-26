package cn.starrecipe.recipe;

import cn.starrecipe.scheduling.PluginTasks;
import io.papermc.paper.event.server.ServerResourcesReloadedEvent;
import java.util.LinkedHashMap;
import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.inventory.Recipe;
import org.bukkit.plugin.java.JavaPlugin;

/** Owns only removed minecraft recipes. All registry access runs on the global region. */
public final class VanillaRecipePolicy implements Listener, AutoCloseable {
    private final JavaPlugin plugin;
    private final PluginTasks tasks;
    private final boolean enabled;
    private final cn.starrecipe.config.VanillaRecipeSettings filter;
    private final Map<NamespacedKey, Recipe> removed = new LinkedHashMap<>();
    private boolean closed;

    public VanillaRecipePolicy(JavaPlugin plugin, PluginTasks tasks, boolean enabled, cn.starrecipe.config.VanillaRecipeSettings filter) {
        this.plugin = plugin;
        this.tasks = tasks;
        this.enabled = enabled;
        this.filter = filter;
        filter.validateItems();
    }

    public void apply() {
        if ((enabled && filter.disabledResults().isEmpty()) || closed) return;
        // Snapshot before mutations: removing from the registry invalidates its iterator.
        Map<NamespacedKey, Recipe> candidates = new LinkedHashMap<>();
        Bukkit.recipeIterator().forEachRemaining(recipe -> {
            if (recipe instanceof Keyed keyed && keyed.getKey().getNamespace().equals(NamespacedKey.MINECRAFT)
                    && (!enabled || filter.disabledResults().contains(recipe.getResult().getType())))
                candidates.put(keyed.getKey(), recipe);
        });
        candidates.forEach((key, recipe) -> {
            if (!Bukkit.removeRecipe(key, false))
                throw new IllegalStateException("Cannot disable vanilla recipe " + key);
            removed.put(key, recipe);
        });
        plugin.getLogger().info("Vanilla recipe policy; all-disabled=" + !enabled + "; blocked-results=" + filter.disabledResults()
                + "; removed=" + candidates.size()
                + "; retained-for-restore=" + removed.size());
    }

    @EventHandler
    public void serverLoaded(ServerLoadEvent event) {
        reapply();
    }

    @EventHandler
    public void resourcesReloaded(ServerResourcesReloadedEvent event) {
        reapply();
    }

    private void reapply() {
        if ((enabled && filter.disabledResults().isEmpty()) || closed) return;
        tasks.global(() -> {
            try { apply(); }
            catch (Exception error) {
                plugin.getLogger().log(java.util.logging.Level.SEVERE,
                        "Cannot apply config.yml/vanilla-recipes.yml recipe policy after server resources changed", error);
                Bukkit.getPluginManager().disablePlugin(plugin);
            }
        });
    }

    @Override
    public void close() {
        if (closed) return;
        closed = true;
        removed.forEach((key, recipe) -> {
            try {
                // Never overwrite a later replacement installed by another plugin.
                if (Bukkit.getRecipe(key) == null && !Bukkit.addRecipe(recipe, false))
                    plugin.getLogger().severe("Cannot restore vanilla recipe " + key + " during disable");
            } catch (Exception error) {
                plugin.getLogger().log(java.util.logging.Level.SEVERE, "Cannot restore vanilla recipe " + key, error);
            }
        });
        removed.clear();
    }
}
