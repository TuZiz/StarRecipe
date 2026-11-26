package cn.starrecipe.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BookManagementLayoutTest {
    private String defaults(String file) throws Exception {
        return Files.readString(file.equals("gui/main.yml") ? Path.of("src/test/resources/legacy-book/main.yml") : Files.exists(Path.of("src/main/resources", file)) ? Path.of("src/main/resources", file) : Path.of("src/test/resources/legacy-cooking", Path.of(file).getFileName().toString())).replace("\r\n", "\n");
    }
    private String old(String text) {
        return text.replace("management-layout-version: 1\n", "")
                .replace("<##AX###>", "<###X###>").replace("####B##D#", "####B####")
                .replaceAll("(?ms)^  '[AD]':.*?(?=^  [^ ]|^[^ #\\r\\n]|\\z)", "");
    }
    private YamlConfiguration parse(String text) throws Exception {
        var yaml = new YamlConfiguration(); yaml.loadFromString(text); return yaml;
    }
    @Test void upgradesAllNineScreensPreservingTextCommentsAndSkinAlignment() throws Exception {
        var files = Files.list(Path.of("src/main/resources/gui"));
        try (files) {
            for (var path : files.filter(p -> p.getFileName().toString().matches("main.yml|detail.*\\.yml")).toList()) {
                String file = "gui/" + path.getFileName(), defaults = defaults(file);
                for (String nl : List.of("\n", "\r\n")) {
                    String source = (old(defaults) + "\n# 自定义注释\ncustom: '保留'\n").replace("\n", nl);
                    String migrated = BookManagementLayout.upgrade(file, source, defaults);
                    var yaml = parse(migrated);
                    assertEquals(yaml.getStringList("shape"), yaml.getStringList("skin-shape"), file);
                    assertEquals("保留", yaml.getString("custom"));
                    assertTrue(migrated.contains("# 自定义注释"));
                    assertEquals(parse(source).getString("title"), yaml.getString("title"));
                    assertEquals(migrated, BookManagementLayout.upgrade(file, migrated, defaults));
                    char symbol = file.equals("gui/main.yml") ? 'A' : 'D';
                    assertTrue(String.join("", yaml.getStringList("shape")).contains("" + symbol));
                    assertNotNull(yaml.getString("items." + symbol + ".action"));
                }
            }
        }
    }
    @Test void preservesCustomSkinGuardAndRejectsOccupiedButtonPosition() throws Exception {
        String defaults = defaults("gui/main.yml"), source = old(defaults);
        String custom = source.replaceFirst("#rrrrrrr#", "##rrrrrr#");
        var yaml = parse(BookManagementLayout.upgrade("gui/main.yml", custom, defaults));
        assertNotEquals(yaml.getStringList("shape"), yaml.getStringList("skin-shape"));
        String occupied = source.replace("<###X###>", "<##rX###>");
        assertThrows(IllegalArgumentException.class, () -> BookManagementLayout.upgrade("gui/main.yml", occupied, defaults));
    }
    @Test void chainsHistoricalPixelMigrationBeforeManagementMigration() throws Exception {
        for (String file : List.of("gui/main.yml", "gui/detail.yml", "gui/detail-furnace.yml")) {
            String defaults = defaults(file), source = old(defaults).replace("pixel-layout-version: 1\n", "");
            source = source.replace("<###X###>", "##<#X>###")
                    .replace("#def#FFF#", "#def#F###").replace("#ghi#FFF#", "#ghi#s###");
            String pixel = RecipeBookSkinLayout.upgrade(file, source, defaults);
            var yaml = parse(BookManagementLayout.upgrade(file, pixel, defaults));
            assertEquals(yaml.getStringList("shape"), yaml.getStringList("skin-shape"), file);
            assertEquals(parse(defaults).getStringList("shape"), yaml.getStringList("shape"));
        }
    }
}

