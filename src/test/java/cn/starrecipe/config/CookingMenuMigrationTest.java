package cn.starrecipe.config;

import cn.starrecipe.recipe.RecipeType;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class CookingMenuMigrationTest {
    @TempDir Path data;
    private Map<String, String> defaults() throws Exception {
        Map<String, String> result = new LinkedHashMap<>();
        for (String kind : List.of("detail", "editor")) result.put(kind, Files.readString(Path.of("src/main/resources/gui/" + kind + "-cooking.yml")));
        return result;
    }
    private void seed() throws Exception {
        Files.createDirectories(data.resolve("gui"));
        try (var files = Files.list(Path.of("src/test/resources/legacy-cooking"))) {
            for (Path source : files.toList()) Files.copy(source, data.resolve("gui").resolve(source.getFileName()));
        }
        Files.writeString(data.resolve("gui/manage.yml"), "# old unused menu\nschema-version: 1\n");
    }
    @Test void mergesEightMenusBacksUpAndRemovesRetiredFilesIdempotently() throws Exception {
        seed();
        byte[] original = Files.readAllBytes(data.resolve("gui/detail-furnace.yml"));
        CookingMenuMigration.migrate(data, defaults());
        try (var files = Files.list(data.resolve("gui"))) { assertEquals(2, files.count()); }
        assertArrayEquals(original, Files.readAllBytes(data.resolve("backups/gui-cooking-v1/detail-furnace.yml")));
        assertTrue(Files.exists(data.resolve("backups/gui-cooking-v1/manage.yml")));
        String detail = Files.readString(data.resolve("gui/detail-cooking.yml"));
        String editor = Files.readString(data.resolve("gui/editor-cooking.yml"));
        CookingMenuMigration.migrate(data, defaults());
        assertEquals(detail, Files.readString(data.resolve("gui/detail-cooking.yml")));
        assertEquals(editor, Files.readString(data.resolve("gui/editor-cooking.yml")));
        for (RecipeType type : RecipeType.values()) if (type.cooking()) {
            var resolved = CookingMenus.resolve(CookingMenuMerge.parse(detail), type);
            assertEquals("starrecipe:suite_detail_" + type.id() + "_v2", resolved.getString("skin-id"));
            assertEquals(resolved.getStringList("shape"), resolved.getStringList("skin-shape"));
            assertEquals(type != RecipeType.CAMPFIRE, resolved.getStringList("items.W.lore").stream().anyMatch(l -> l.contains("<experience>")));
            assertTrue(CookingMenus.resolve(CookingMenuMerge.parse(editor), type).getString("title").contains("<type>"));
        }
    }
    @Test void preservesCustomTextCommentsUnknownNestedValuesAndMultiline() throws Exception {
        seed();Path path=data.resolve("gui/editor-smoking.yml");
        Files.writeString(path, Files.readString(path).replace("保存配方", "保存烟熏配方")
                + "\n# 中文自定义注释\ncustom:\n  enabled: true # 保留行尾注释\n  message: |-\n    第一行\n    第二行\n  entries:\n    -\n      name: '保留单引号''内容'\n      amount: 2\n");
        CookingMenuMigration.migrate(data, defaults());
        String merged=Files.readString(data.resolve("gui/editor-cooking.yml"));
        assertTrue(merged.contains("中文自定义注释"));assertTrue(merged.contains("保留行尾注释"));
        var resolved=CookingMenus.resolve(CookingMenuMerge.parse(merged),RecipeType.SMOKING);
        assertEquals("<#9AD1B8>保存烟熏配方",resolved.getString("items.S.name"));
        assertEquals("第一行\n第二行",resolved.getString("custom.message"));
        assertTrue(resolved.getBoolean("custom.enabled"));assertEquals(1,resolved.getMapList("custom.entries").size());
        var furnace=CookingMenus.resolve(CookingMenuMerge.parse(merged),RecipeType.FURNACE);
        assertEquals("<#9AD1B8>保存配方",furnace.getString("items.S.name"));
    }
    @Test void rejectsCustomShapeBeforeAnyLiveWriteOrDeletion() throws Exception {
        seed();Path source=data.resolve("gui/editor-smoking.yml");
        Files.writeString(source,Files.readString(source).replace("##1###O##","#1####O##"));
        assertThrows(Exception.class,()->CookingMenuMigration.migrate(data,defaults()));
        assertTrue(Files.exists(data.resolve("gui/detail-furnace.yml")));
        assertFalse(Files.exists(data.resolve("gui/detail-cooking.yml")));
        assertFalse(Files.exists(data.resolve("backups/gui-cooking-v1")));
    }
    @Test void resumesInterruptedCleanupAndDoesNotOverwriteEditedTarget() throws Exception {
        seed();CookingMenuMigration.migrate(data,defaults());
        Path old=data.resolve("gui/detail-furnace.yml"), backup=data.resolve("backups/gui-cooking-v1/detail-furnace.yml");
        Files.copy(backup,old);CookingMenuMigration.migrate(data,defaults());assertFalse(Files.exists(old));
        Files.copy(backup,old);Path target=data.resolve("gui/detail-cooking.yml");Files.writeString(target,Files.readString(target)+"\n# user changed\n");
        assertThrows(Exception.class,()->CookingMenuMigration.migrate(data,defaults()));assertTrue(Files.exists(old));
    }
    @Test void variantCannotIntroduceAnotherLayout() throws Exception {
        var yaml=CookingMenuMerge.parse(defaults().get("detail"));yaml.set("variants.furnace.shape",List.of("#########"));
        assertThrows(IllegalArgumentException.class,()->CookingMenus.resolve(yaml,RecipeType.FURNACE));
    }
}
