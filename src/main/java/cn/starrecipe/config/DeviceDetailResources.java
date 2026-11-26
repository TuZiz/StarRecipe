package cn.starrecipe.config;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.configuration.file.YamlConfiguration;

/** Worker-owned layout migration for individual device-detail screens. */
public final class DeviceDetailResources {
    private DeviceDetailResources() {}
    public static YamlConfiguration load(JavaPlugin plugin, String name) throws Exception {
        Path file = plugin.getDataFolder().toPath().resolve(name);
        try {
            if (!Files.exists(file)) plugin.saveResource(name, false);
            String source = Files.readString(file), defaults;
            try (var stream = plugin.getResource(name)) {
                if (stream == null) throw new IllegalArgumentException("Missing bundled " + name);
                defaults = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            }
            String result = RecipeBookSkinLayout.upgrade(name, source, defaults);
            result = BookManagementLayout.upgrade(name, result, defaults);
            if (!result.equals(source)) {
                Path backup = file.resolveSibling(file.getFileName() + ".before-management-layout.bak");
                if (!Files.exists(backup)) Files.copy(file, backup);
                Path temp = Files.createTempFile(file.getParent(), "detail-layout-", ".tmp");
                try { Files.writeString(temp, result);Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
                finally { Files.deleteIfExists(temp); }
            }
            var yaml = new YamlConfiguration();yaml.loadFromString(result);
            if (yaml.getInt("schema-version") != 1) throw new IllegalArgumentException("schema-version=" + yaml.get("schema-version"));
            return GuiSkinDefaults.apply(plugin, name, yaml);
        } catch (Exception error) { throw new java.io.IOException(name + " pixel-layout-version 0 -> 1: " + error.getMessage(), error); }
    }
}
