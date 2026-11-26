package cn.starrecipe.integration;

import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;

/** Optional public-API bridge, called only on the global/player ownership thread. */
public final class CraftEngineItems {
    private CraftEngineItems() {}

    private static Class<?> api() throws ReflectiveOperationException {
        var plugin = Bukkit.getPluginManager().getPlugin("CraftEngine");
        if (plugin == null || !plugin.isEnabled()) throw new IllegalStateException("CraftEngine is not enabled");
        return Class.forName("net.momirealms.craftengine.bukkit.api.CraftEngineItems", true,
                plugin.getClass().getClassLoader());
    }

    public static String id(ItemStack stack) {
        if (Bukkit.getPluginManager().getPlugin("CraftEngine") == null) return null;
        try {
            Object key = api().getMethod("getCustomItemId", ItemStack.class).invoke(null, stack);
            return key == null ? null : key.toString();
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("CraftEngine getCustomItemId failed", error);
        }
    }

    public static ItemStack build(String id) {
        try {
            Object definition = api().getMethod("byId", String.class).invoke(null, id);
            if (definition == null) throw new IllegalArgumentException("Unknown CraftEngine item: " + id);
            return ((ItemStack) definition.getClass().getMethod("buildBukkitItem").invoke(definition)).clone();
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("CraftEngine build item failed: " + id, error);
        }
    }
}
