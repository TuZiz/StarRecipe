package cn.starrecipe.recipe;

import cn.starrecipe.scheduling.PluginTasks;
import cn.starrecipe.storage.StorageWorker;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.plugin.java.JavaPlugin;

/** Global-region mutations, serialized until their async atomic save completes. */
public final class RecipeChanges {
    private final JavaPlugin plugin;
    private final Catalog catalog;
    private final RecipeFiles files;
    private final PluginTasks tasks;
    private final StorageWorker worker;
    private final List<NamespacedKey> registered;
    private boolean busy;

    public RecipeChanges(JavaPlugin plugin, Catalog catalog, RecipeFiles files, PluginTasks tasks,
                         StorageWorker worker, List<NamespacedKey> registered) {
        this.plugin = plugin; this.catalog = catalog; this.files = files;
        this.tasks = tasks; this.worker = worker; this.registered = registered;
    }

    public void submit(String id, RecipeSpec recipe, Consumer<String> reply) {
        tasks.global(() -> change(id, recipe, reply));
    }

    private void change(String id, RecipeSpec recipe, Consumer<String> reply) {
        if (busy) { reply.accept("editor-busy"); return; }
        RecipeSpec old = catalog.recipes().get(id);
        NamespacedKey key = new NamespacedKey(plugin, id);
        if ((recipe == null && old == null) || (recipe != null && (old != null || Bukkit.getRecipe(key) != null))) {
            reply.accept("editor-conflict");
            return;
        }
        if (recipe != null && catalog.recipes().values().stream().anyMatch(existing ->
                (recipe.type().cooking() && existing.type() == recipe.type() || recipe.type().smithing() && existing.type().smithing())
                && existing.ingredients().equals(recipe.ingredients()))) {
            reply.accept("editor-duplicate-device"); return;
        }
        busy = true;
        try {
            if (recipe == null) Bukkit.removeRecipe(key, false);
            else if (!Bukkit.addRecipe(recipe.nativeRecipe(key), false)) throw new IllegalStateException("Registration rejected " + key);
            if (recipe == null) registered.remove(key); else registered.add(key);
        } catch (Exception error) {
            plugin.getLogger().log(java.util.logging.Level.SEVERE, "Recipe edit registration id=" + id, error);
            busy = false;
            reply.accept("save-error");
            return;
        }
        worker.submit("Save recipes/ schema=1 id=" + id, () -> {
            files.save(id, recipe);
            tasks.global(() -> {
                var updated = new LinkedHashMap<>(catalog.recipes());
                if (recipe == null) updated.remove(id); else updated.put(id, recipe);
                catalog.replace(updated);
                busy = false;
                reply.accept("editor-saved");
            });
        }, () -> tasks.global(() -> {
            if (old == null) {
                Bukkit.removeRecipe(key, false);
                registered.remove(key);
            } else {
                if (!Bukkit.addRecipe(old.nativeRecipe(key), false)) {
                    plugin.getLogger().severe("Cannot restore recipe after failed save id=" + id);
                    Bukkit.getPluginManager().disablePlugin(plugin);
                }
                registered.add(key);
            }
            busy = false;
            reply.accept("save-error");
        }));
    }
}
