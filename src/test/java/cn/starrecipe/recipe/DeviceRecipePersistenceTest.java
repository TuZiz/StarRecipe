package cn.starrecipe.recipe;

import java.nio.file.Path;
import java.nio.file.Files;
import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class DeviceRecipePersistenceTest {
    @TempDir Path dir;
    @Test void allDeviceTypesRoundTripWithCustomIdentitiesAndParameters() throws Exception {
        Files.writeString(dir.resolve("categories.yml"),"schema-version: 1\ncategories:\n  utility: 'test'\n");
        var edits=new RecipeFiles(dir);edits.load();
        Map<String,RecipeSpec> expected=new LinkedHashMap<>();
        for(var type:RecipeType.values()) {
            if(type.crafting()) continue;
            var ingredients=type.smithing() ? List.of(ItemRef.parse("craftengine:test:template"),ItemRef.parse("DIAMOND_CHESTPLATE"),ItemRef.parse("craftengine:test:alloy"))
                    : List.of(ItemRef.parse("craftengine:test:ore"));
            var spec=new RecipeSpec(type.id(),"utility",false,ItemRef.parse("craftengine:test:output"),1,
                    List.of(),Map.of(),ingredients,type,360,0.7f,type==RecipeType.SMITHING_TRIM?"minecraft:sentry":null);
            edits.save(spec.id(),spec);expected.put(spec.id(),spec);
        }
        var catalog=edits.load();
        assertEquals(expected,catalog.recipes());
        edits.save("furnace",null);catalog=edits.load();
        assertFalse(catalog.recipes().containsKey("furnace"));
        assertEquals(6,catalog.recipes().size());
    }
    @Test void invalidCountsNumbersAndUnknownTypesAreRejectedWithPaths() throws Exception {
        String source="""
                categories:
                  utility: 'test'
                recipes:
                  test:
                    category: 'utility'
                    default-unlocked: false
                    type: 'furnace'
                    ingredients:
                      - 'minecraft:iron_ore'
                    result:
                      material: 'minecraft:iron_ingot'
                      amount: 1
                """;
        var yaml=new YamlConfiguration();yaml.loadFromString(source);
        assertEquals(RecipeType.FURNACE,Catalog.parse(yaml).recipes().get("test").type());
        for(Object value:List.of(0,-1,72001,"fast")) {
            yaml.set("recipes.test.cooking-ticks",value);
            assertTrue(assertThrows(IllegalArgumentException.class,()->Catalog.parse(yaml)).getMessage().contains("cooking-ticks"));
        }
        yaml.set("recipes.test.cooking-ticks",200);
        yaml.set("recipes.test.ingredients",List.of("minecraft:iron_ore","minecraft:coal"));
        assertThrows(IllegalArgumentException.class,()->Catalog.parse(yaml));
        yaml.set("recipes.test.ingredients",List.of("minecraft:iron_ore"));
        yaml.set("recipes.test.type","unknown");
        assertTrue(assertThrows(IllegalArgumentException.class,()->Catalog.parse(yaml)).getMessage().contains("recipes.test.type"));
    }
}
