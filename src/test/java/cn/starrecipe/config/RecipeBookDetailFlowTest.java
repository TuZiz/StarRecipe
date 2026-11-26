package cn.starrecipe.config;

import java.nio.file.Files;
import java.nio.file.Path;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecipeBookDetailFlowTest {
    @Test void migratesMainHintsWithoutChangingOtherFields() throws Exception {
        String defaults = Files.readString(Path.of("src/test/resources/legacy-book/main.yml"));
        String source = "schema-version: 2\n# 原有注释\nitems:\n  r:\n    lore:\n      - '<#83DDCD>左键 <#D5DACC>填入一份材料（需已解锁）'\n      - '<#88D4FF>右键 <#D5DACC>查看配方详情'\nunknown: '保留'\n";
        String result = RecipeBookDetailFlow.upgrade("gui/main.yml", source, defaults);
        assertFalse(result.contains("需已解锁"));
        assertTrue(result.contains("查看配方详情"));
        assertTrue(result.contains("# 原有注释"));
        assertTrue(result.contains("unknown: '保留'"));
        assertEquals(result, RecipeBookDetailFlow.upgrade("gui/main.yml", result, defaults));
    }

    @Test void addsSeparateFillButtonPreservingShapeAndResultForLfAndCrLf() throws Exception {
        String defaults = Files.readString(Path.of("src/main/resources/gui/detail.yml"));
        String source = "schema-version: 2\nshape:\n  - '#########'\n  - '#abc#o###'\n  - '#def#####' # 注释\n  - '#ghi#s###'\n  - '####B####'\nitems:\n  '#':\n    action: 'decoration'\n  o:\n    action: 'result'\n    lore:\n      - '<#A9BADA>产物数量 · <amount>'\n      - '<#83DDCD>点击 <#D5DACC>填入一份材料（需已解锁）'\ncustom: '保留'\n";
        for (String newline : new String[]{"\n", "\r\n"}) {
            String result = RecipeBookDetailFlow.upgrade("gui/detail.yml", source.replace("\n", newline), defaults);
            var yaml = new YamlConfiguration(); yaml.loadFromString(result);
            assertEquals("#def#F###", yaml.getStringList("shape").get(2));
            assertEquals("fill", yaml.getString("items.F.action"));
            assertEquals("<#83DDCD>填入合成", yaml.getString("items.F.name"));
            assertEquals(java.util.List.of("<#A9BADA>产物数量 · <amount>"), yaml.getStringList("items.o.lore"));
            assertTrue(result.contains("# 注释"));
            assertTrue(result.contains("custom: '保留'"));
            assertEquals(result, RecipeBookDetailFlow.upgrade("gui/detail.yml", result, defaults));
            if (newline.equals("\r\n")) assertFalse(result.replace("\r\n", "").contains("\n"));
        }
        assertThrows(IllegalArgumentException.class, () -> RecipeBookDetailFlow.upgrade("gui/detail.yml", source.replace("#def#####", "#def#o###"), defaults));
    }
}
