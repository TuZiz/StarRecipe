package cn.starrecipe.config;

import java.nio.file.Path;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VanillaRecipeSettingsTest {
    @Test void defaultsRetainAllAndOnlyTrueEntriesAreSelected() throws Exception {
        var yaml = new YamlConfiguration();yaml.load(Path.of("src/main/resources/vanilla-recipes.yml").toFile());
        assertTrue(VanillaRecipeSettings.parse(yaml).disabledResults().isEmpty());
        yaml.set("disabled-results.minecraft:diamond_sword",true);
        yaml.set("disabled-results.minecraft:netherite_chestplate",true);
        var settings=VanillaRecipeSettings.parse(yaml);
        assertEquals(Set.of(Material.DIAMOND_SWORD,Material.NETHERITE_CHESTPLATE),settings.disabledResults());
        assertThrows(UnsupportedOperationException.class,()->settings.disabledResults().clear());
    }
    @Test void invalidIdsAndNonBooleanValuesIdentifyFileAndPath() throws Exception {
        for(String entry:new String[]{"minecraft:made_up: true","starrecipe:sword: true","minecraft:air: true","minecraft:diamond_sword: 'true'","minecraft:diamond_sword: 1","diamond_sword: false"}) {
            var yaml=new YamlConfiguration();yaml.loadFromString("schema-version: 1\ndisabled-results:\n  "+entry+"\n");
            var error=assertThrows(IllegalArgumentException.class,()->VanillaRecipeSettings.parse(yaml));
            assertTrue(error.getMessage().contains("vanilla-recipes.yml disabled-results."));
        }
        var yaml=new YamlConfiguration();assertThrows(IllegalArgumentException.class,()->VanillaRecipeSettings.parse(yaml));
    }
}
