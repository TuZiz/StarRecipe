package cn.starrecipe.config;

import cn.starrecipe.recipe.RecipeType;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** One layout with per-device appearance/text overrides; called by the startup IO worker. */
public final class CookingMenus {
    private CookingMenus() {}

    public static YamlConfiguration load(JavaPlugin plugin, String kind, RecipeType type) throws Exception {
        return resolve(Resources.load(plugin, "gui/" + kind + "-cooking.yml"), type);
    }

    public static YamlConfiguration resolve(YamlConfiguration source, RecipeType type) throws Exception {
        if (!type.cooking()) throw new IllegalArgumentException("Not a cooking type: " + type);
        var result = new YamlConfiguration(); result.loadFromString(source.saveToString());
        ConfigurationSection override = source.getConfigurationSection("variants." + type.id());
        if (override != null) {
            if (override.contains("shape") || override.contains("skin-shape") || override.contains("variants"))
                throw new IllegalArgumentException("variants." + type.id() + ": shape/skin-shape belong to the shared layout");
            apply(result, override);
        }
        result.set("variants", null);
        return result;
    }

    private static void apply(ConfigurationSection target, ConfigurationSection source) {
        for (Map.Entry<String, Object> entry : source.getValues(false).entrySet()) {
            if (entry.getValue() instanceof ConfigurationSection nested) {
                ConfigurationSection child = target.getConfigurationSection(entry.getKey());
                if (child == null) child = target.createSection(entry.getKey());
                apply(child, nested);
            } else target.set(entry.getKey(), entry.getValue());
        }
    }
}
