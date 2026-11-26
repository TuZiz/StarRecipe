package cn.starrecipe.integration;

import org.bukkit.Bukkit;

/** Public CE image API; queried on the player ownership thread when opening a menu. */
public final class CraftEngineImages {
    private CraftEngineImages() {}
    public static boolean loaded(String id) {
        var plugin = Bukkit.getPluginManager().getPlugin("CraftEngine");
        if (plugin == null || !plugin.isEnabled()) return false;
        try {
            var api = Class.forName("net.momirealms.craftengine.bukkit.api.CraftEngineImages", true, plugin.getClass().getClassLoader());
            var images = (java.util.Map<?, ?>) api.getMethod("loadedImages").invoke(null);
            return images.keySet().stream().anyMatch(key -> key.toString().equals(id));
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("CraftEngine image lookup failed id=" + id, error);
        }
    }
}
