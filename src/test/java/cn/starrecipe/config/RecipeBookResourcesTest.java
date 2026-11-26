package cn.starrecipe.config;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecipeBookResourcesTest {
    @Test void upgradesKnownHintsWithoutRewritingCommentsOrUnknownFields() throws Exception {
        for (String name : new String[]{"main", "detail"}) {
            String defaults = Files.readString(Path.of(name.equals("main") ? "src/test/resources/legacy-book/main.yml" : "src/main/resources/gui/" + name + ".yml")).replace("\r\n", "\n");
            String source = defaults.replace("schema-version: 2", "schema-version: 1 # 版本注释");
            if (name.equals("main")) source = source.replace("      - '<#83DDCD>点击 <#D5DACC>查看配方详情'", "      - '<#83DDCD>▶ 点击查看配方详情'");
            else source = source.replace("      - ''\n      - '<#83DDCD>点击 <#D5DACC>填入一份材料（需已解锁）'\n", "");
            source += "\n# 我的注释\ncustom-data: '保留我'\n";
            String result = RecipeBookResources.upgrade("gui/" + name + ".yml", source, defaults);
            assertTrue(result.contains("schema-version: 2 # 版本注释"));
            assertTrue(result.endsWith("# 我的注释\ncustom-data: '保留我'\n"));
            assertTrue(result.contains(name.equals("main") ? "查看配方详情" : "产物数量"));
            assertEquals(result, RecipeBookResources.upgrade("gui/" + name + ".yml", result, defaults));
            assertEquals(result.replace("\n", "\r\n"), RecipeBookResources.upgrade("gui/" + name + ".yml", source.replace("\n", "\r\n"), defaults));
            if (name.equals("main")) assertEquals(result, RecipeBookResources.upgrade("gui/main.yml",
                    source.replace("<#83DDCD>▶ 点击查看配方详情", "<#A9BADA>点击查看配方详情"), defaults));
        }
    }

    @Test void preservesCustomHintsAndRejectsUnknownVersion() throws Exception {
        String defaults = Files.readString(Path.of("src/test/resources/legacy-book/main.yml"));
        String custom = "schema-version: 1\n# 定制注释\nitems:\n  custom:\n    lore:\n      - '<#FFFFFF>我的操作说明'\n";
        assertEquals(custom.replace("schema-version: 1", "schema-version: 2"), RecipeBookResources.upgrade("gui/main.yml", custom, defaults));
        assertThrows(IllegalArgumentException.class, () -> RecipeBookResources.upgrade("gui/main.yml", "schema-version: 99", defaults));
    }
}
