package cn.starrecipe.config;

import org.bukkit.configuration.ConfigurationSection;

/** Immutable global settings, parsed on the storage worker before installation. */
public record PluginSettings(boolean vanillaRecipesEnabled) {
    public static PluginSettings parse(ConfigurationSection yaml) {
        if (!yaml.isBoolean("vanilla-recipes-enabled")) {
            throw new IllegalArgumentException("config.yml vanilla-recipes-enabled="
                    + yaml.get("vanilla-recipes-enabled") + " (expected true or false)");
        }
        return new PluginSettings(yaml.getBoolean("vanilla-recipes-enabled"));
    }
}
