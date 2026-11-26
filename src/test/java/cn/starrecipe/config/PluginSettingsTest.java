package cn.starrecipe.config;

import java.nio.file.Path;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PluginSettingsTest {
    @Test void defaultsKeepVanillaAndFalseDisablesIt() throws Exception {
        var yaml = new YamlConfiguration();
        yaml.load(Path.of("src/main/resources/config.yml").toFile());
        assertTrue(PluginSettings.parse(yaml).vanillaRecipesEnabled());
        yaml.set("vanilla-recipes-enabled", false);
        assertFalse(PluginSettings.parse(yaml).vanillaRecipesEnabled());
    }

    @Test void invalidOrMissingFlagFailsWithPathAndValue() {
        var yaml = new YamlConfiguration();
        for (Object value : new Object[] {null, "false", 0}) {
            yaml.set("vanilla-recipes-enabled", value);
            var error = assertThrows(IllegalArgumentException.class, () -> PluginSettings.parse(yaml));
            assertTrue(error.getMessage().contains("config.yml vanilla-recipes-enabled=" + value));
        }
    }
}
