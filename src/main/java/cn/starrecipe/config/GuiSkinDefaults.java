package cn.starrecipe.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** Only optional skin metadata is supplemented, and only an exact Shape may enable it. */
final class GuiSkinDefaults {
    private GuiSkinDefaults() {}
    static YamlConfiguration apply(JavaPlugin plugin, String file, YamlConfiguration yaml) throws Exception {
        if (!file.startsWith("gui/")) return yaml;
        try (var stream = plugin.getResource(file)) {
            if (stream == null) throw new IllegalArgumentException("Missing GUI " + file);
            var defaults = new YamlConfiguration();
            defaults.loadFromString(new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8));
            for (String key : java.util.List.of("skin-id", "skin-title", "skin-shape"))
                if (defaults.contains(key) && !yaml.contains(key)) yaml.addDefault(key, defaults.get(key));
        }
        return yaml;
    }
}
