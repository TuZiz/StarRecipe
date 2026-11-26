package cn.starrecipe.config;

import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class LanguageResourcesTest {
    @TempDir Path data;
    private String defaults() throws Exception { return Files.readString(Path.of("src/main/resources/lang/zh_CN.yml")); }

    @Test void mergesLegacyWithMainPriorityCommentsUnknownDataAndIdempotence() throws Exception {
        for (String nl : java.util.List.of("\n", "\r\n")) {
            Path root = data.resolve(nl.length() == 1 ? "lf" : "crlf");
            Path lang = root.resolve("lang");Files.createDirectories(lang);
            String original = "schema-version: 1 # 旧版本\n# 用户主文件\npermission: '<#ABCDEF>自定义权限'\nunknown:\n  nested: '保留'\n".replace("\n", nl);
            String legacy = "schema-version: 1\n# 自动填充自定义注释\nautofill-missing: '<#ABCDEF>自定义不足'\npermission: '<#ABCDEF>不要覆盖主文件'\ncustom-lines: |\n  第一行\n  第二行\n".replace("\n", nl);
            Files.writeString(lang.resolve("zh_CN.yml"), original);
            Files.writeString(lang.resolve("autofill.yml"), legacy);
            var yaml = LanguageResources.migrate(root, defaults());
            assertEquals(2, yaml.getInt("schema-version"));
            assertEquals("<#ABCDEF>自定义权限", yaml.getString("permission"));
            assertEquals("<#ABCDEF>自定义不足", yaml.getString("autofill-missing"));
            assertEquals("保留", yaml.getString("unknown.nested"));
            assertEquals("第一行\n第二行\n", yaml.getString("custom-lines"));
            assertNotNull(yaml.getString("editor-device-invalid"));
            String merged = Files.readString(lang.resolve("zh_CN.yml"));
            assertTrue(merged.contains("# 用户主文件"));assertTrue(merged.contains("# 自动填充自定义注释"));
            assertFalse(Files.exists(lang.resolve("autofill.yml")));
            try (var folders = Files.list(root.resolve("backups/lang-v1"))) {
                Path backup = folders.findFirst().orElseThrow();
                assertEquals(original, Files.readString(backup.resolve("zh_CN.yml")));
                assertEquals(legacy, Files.readString(backup.resolve("autofill.yml")));
            }
            LanguageResources.migrate(root, defaults());
            assertEquals(merged, Files.readString(lang.resolve("zh_CN.yml")));
        }
    }

    @Test void invalidFragmentLeavesAllOriginalFilesUntouched() throws Exception {
        Path lang = data.resolve("lang");Files.createDirectories(lang);
        String main = "schema-version: 1\n# 原有主文件\npermission: '不变'\n";
        Files.writeString(lang.resolve("zh_CN.yml"), main);
        Files.writeString(lang.resolve("types.yml"), "schema-version: 99\n");
        var error = assertThrows(Exception.class, () -> LanguageResources.migrate(data, defaults()));
        assertTrue(error.getMessage().contains("types.yml"));assertTrue(error.getMessage().contains("99"));
        assertEquals(main, Files.readString(lang.resolve("zh_CN.yml")));
        assertTrue(Files.exists(lang.resolve("types.yml")));
        assertFalse(Files.exists(data.resolve("backups")));
    }

    @Test void freshInstallWritesOnlyOneLanguageFileAndCanReloadSchemaTwo() throws Exception {
        LanguageResources.migrate(data, defaults());
        try (var paths = Files.list(data.resolve("lang"))) { assertEquals(1, paths.count()); }
        String first = Files.readString(data.resolve("lang/zh_CN.yml"));
        LanguageResources.migrate(data, defaults());
        assertEquals(first, Files.readString(data.resolve("lang/zh_CN.yml")));
        assertFalse(Files.exists(data.resolve("backups")));
    }

    @Test void invalidRequiredTextDoesNotSilentlyFallBackOrRetireFragments() throws Exception {
        Path lang = data.resolve("lang");Files.createDirectories(lang);
        String main = "schema-version: 2\npermission: false\n";
        Files.writeString(lang.resolve("zh_CN.yml"), main);
        Files.writeString(lang.resolve("editor.yml"), "schema-version: 1\neditor-busy: '忙碌'\n");
        var error = assertThrows(Exception.class, () -> LanguageResources.migrate(data, defaults()));
        assertTrue(error.getMessage().contains("permission=false"));
        assertEquals(main, Files.readString(lang.resolve("zh_CN.yml")));
        assertTrue(Files.exists(lang.resolve("editor.yml")));
    }
}
