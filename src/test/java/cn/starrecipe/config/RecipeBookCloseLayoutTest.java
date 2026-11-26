package cn.starrecipe.config;

import java.nio.file.Files;
import java.nio.file.Path;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecipeBookCloseLayoutTest {
    @Test void removesCategoryPageButKeepsBothArrowsAndComments() throws Exception {
        String defaults = Files.readString(Path.of("src/main/resources/gui/main.yml"));
        for (String bottom : new String[]{"##<CP>###", "<#######>"}) {
            String source = "schema-version: 2\n# 我的注释\nshape:\n  - '####C####' # 分类\n  - '#rrrrrrr#'\n  - '" + bottom + "'\nitems:\n  '#':\n    material: 'BLACK_STAINED_GLASS_PANE'\n  C:\n    action: 'category'\n  P:\n    action: 'page'\n  '<':\n    action: 'previous'\n  '>':\n    action: 'next'\ncustom: '保留'\n";
            for (String newline : new String[]{"\n", "\r\n"}) {
                String input = source.replace("\n", newline);
                String result = RecipeBookCloseLayout.upgrade(input, defaults);
                var yaml = new YamlConfiguration(); yaml.loadFromString(result);
                assertEquals("#########", yaml.getStringList("shape").getFirst());
                assertEquals(bottom.equals("##<CP>###") ? "##<#X>###" : "<###X###>", yaml.getStringList("shape").getLast());
                assertEquals("close", yaml.getString("items.X.action"));
                assertTrue(result.contains("# 我的注释"));
                assertTrue(result.contains("# 分类"));
                assertTrue(result.contains("custom: '保留'"));
                assertEquals(result, RecipeBookCloseLayout.upgrade(result, defaults));
                if (newline.equals("\r\n")) assertFalse(result.replace("\r\n", "").contains("\n"));
            }
        }
    }
}
