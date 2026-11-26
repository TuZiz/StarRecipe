package cn.starrecipe.config;

import java.io.File;
import java.io.IOException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class Resources {
    private Resources() {}

    public static YamlConfiguration load(JavaPlugin plugin, String path) throws Exception {
        File file = new File(plugin.getDataFolder(), path);
        try {
            if (!file.exists()) plugin.saveResource(path, false);
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.load(file);
            if (yaml.getInt("schema-version") != 1) {
                throw new IllegalArgumentException("schema-version=" + yaml.get("schema-version"));
            }
            return GuiSkinDefaults.apply(plugin, path, yaml);
        } catch (Exception error) {
            throw new IOException(path + ": " + error.getMessage(), error);
        }
    }
}
