package cn.starrecipe.config;

import java.nio.file.*;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorkbenchResourcesTest {
    private String defaults() throws Exception { return Files.readString(Path.of("src/main/resources/gui/workbench.yml")).replace("\r\n", "\n"); }
    private YamlConfiguration parse(String text) throws Exception { var yaml = new YamlConfiguration(); yaml.loadFromString(text); return yaml; }
    @Test void expandsLegacyFlowShapePreservingItemsCommentsAndUnknownFields() throws Exception {
        String source = defaults().replace("workbench-layout-version: 1\n", "")
                .replace("shape:\n  - '##123####'\n  - 'B#456##O#'\n  - '##789####'\n  - '#########'", "shape: [\n  '##123####',\n  'B#456##O#',\n  '##789####'\n]")
                .replace("crafting_upper_v3", "crafting_upper_v2").replace("", "")
                .replace("title: '<#E3D5B6>工作台'", "title: '<#425848>✦ 工作台'")
                + "\n# 我的设置\ncustom: '保留我'\n";
        for (String nl : List.of("\n", "\r\n")) {
            String upgraded = WorkbenchResources.upgrade(source.replace("\n", nl), defaults());
            var yaml = parse(upgraded);
            assertEquals(List.of("##123####", "B#456##O#", "##789####", "#########"),yaml.getStringList("shape"));
            assertEquals(yaml.getStringList("shape"),yaml.getStringList("skin-shape"));assertEquals("starrecipe:crafting_upper_v3",yaml.getString("skin-id"));
            assertEquals("<#E3D5B6>工作台",yaml.getString("title"));assertEquals("保留我",yaml.getString("custom"));
            assertTrue(upgraded.contains("# 我的设置"));
            assertEquals(parse(source).getConfigurationSection("items").getValues(true).keySet(), yaml.getConfigurationSection("items").getValues(true).keySet());
            assertEquals(parse(source).getStringList("items.B.lore"),yaml.getStringList("items.B.lore"));
            assertEquals(upgraded,WorkbenchResources.upgrade(upgraded,defaults()));
        }
    }
    @Test void keepsCustomShapesAndTitleAndRejectsUnknownVersion() throws Exception {
        String source=defaults().replace("workbench-layout-version: 1\n", "").replace("'##123####'", "'#123#####'");
        String upgraded=WorkbenchResources.upgrade(source,defaults());assertEquals(parse(source).getStringList("shape"),parse(upgraded).getStringList("shape"));
        source=defaults().replace("workbench-layout-version: 1\n", "").replace("title: '<#E3D5B6>工作台'", "title: '<#ABCDEF>定制标题'");
        assertEquals("<#ABCDEF>定制标题",parse(WorkbenchResources.upgrade(source,defaults())).getString("title"));
        String bad=defaults().replace("workbench-layout-version: 1", "workbench-layout-version: 99");
        assertThrows(IllegalArgumentException.class,()->WorkbenchResources.upgrade(bad,defaults()));
    }
}
