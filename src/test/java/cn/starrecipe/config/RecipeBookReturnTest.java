package cn.starrecipe.config;

import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecipeBookReturnTest {
    @Test void migratesLegacyButtonPreservingCustomTextCommentsGeometryAndOtherItems() throws Exception {
        String source = "schema-version: 2\nshape:\n  - '####X####'\nitems:\n  'X':\n    action: 'close'\n    material: 'BARRIER'\n    name: '<#FF9999>关闭菜单'\n  'Y':\n    action: 'decoration'\n    material: 'BARRIER'\n    name: '<#FFFFFF>保留'\n# 我的注释\ncustom: true\n";
        for (String nl : List.of("\n", "\r\n")) {
            String upgraded = RecipeBookReturn.upgrade(source.replace("\n", nl));
            var yaml = new YamlConfiguration(); yaml.loadFromString(upgraded);
            assertEquals("CRAFTING_TABLE", yaml.getString("items.X.material"));
            assertEquals("<#83DDCD>返回工作台", yaml.getString("items.X.name"));
            assertEquals("BARRIER", yaml.getString("items.Y.material"));
            assertEquals(List.of("####X####"), yaml.getStringList("shape"));
            assertTrue(upgraded.contains("# 我的注释")); assertTrue(yaml.getBoolean("custom"));
            assertEquals(upgraded, RecipeBookReturn.upgrade(upgraded));
        }
        assertTrue(RecipeBookReturn.upgrade(source.replace("<#FF9999>关闭菜单", "<#FFFFFF>回到合成台")).contains("<#FFFFFF>回到合成台"));
    }
}
