package cn.starrecipe.recipe;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class RecipeFolderMigrationTest {
    @TempDir Path data;
    // Historical migrations must retain their original recipe IDs, independent of today's defaults.
    private String defaults() throws Exception { return Files.readString(Path.of("src/test/resources/legacy-recipes/default.yml")); }
    @Test void migratesOverridesDeletesCommentsAndUnknownDataWithExactBackupsAndRetry() throws Exception {
        String base=defaults();
        RecipeSpec override=new RecipeSpec("glow_bricks","utility",true,ItemRef.parse("DIAMOND"),1,List.of(),Map.of(),List.of(ItemRef.parse("DIRT")));
        String edits="schema-version: 1\n# 旧编辑器注释\nunknown-field: '保留'\nrecipes:\n"+RecipeDocument.render(override)+"deleted:\n  - 'lantern_bundle'\n";
        Files.writeString(data.resolve("recipes.yml"),base);Files.writeString(data.resolve("recipe-edits.yml"),edits);
        var files=RecipeFolderMigration.initialize(data,defaults());assertEquals(Map.of("glow_bricks",override),files.load().recipes());
        assertFalse(Files.exists(data.resolve("recipes.yml")));assertFalse(Files.exists(data.resolve("recipe-edits.yml")));
        assertTrue(Files.readString(data.resolve("recipes/generated.yml")).contains("unknown-field: '保留'"));
        assertTrue(Files.readString(data.resolve("recipes/generated.yml")).contains("# 旧编辑器注释"));
        try(var backups=Files.list(data.resolve("backups/recipes-v1"))){Path backup=backups.findFirst().orElseThrow();assertEquals(base,Files.readString(backup.resolve("recipes.yml")));assertEquals(edits,Files.readString(backup.resolve("recipe-edits.yml")));}
        // Simulate an interruption between committed folder and retirement of old files.
        Files.writeString(data.resolve("recipes.yml"),base);Files.writeString(data.resolve("recipe-edits.yml"),edits);
        assertEquals(files.load().recipes(),RecipeFolderMigration.initialize(data,defaults()).load().recipes());
        assertFalse(Files.exists(data.resolve("recipes.yml")));
        assertEquals(files.load().recipes(),RecipeFolderMigration.initialize(data,defaults()).load().recipes());
    }
    @Test void invalidLegacyOverlayDoesNotCommitOrRemoveOriginals() throws Exception {
        Files.writeString(data.resolve("recipes.yml"),defaults());Files.writeString(data.resolve("recipe-edits.yml"),"schema-version: 8\n");
        var error=assertThrows(Exception.class,()->RecipeFolderMigration.initialize(data,defaults()));assertTrue(error.getMessage().contains("recipe-edits.yml"));
        assertFalse(Files.exists(data.resolve("recipes")));assertEquals(defaults(),Files.readString(data.resolve("recipes.yml")));
    }
    @Test void freshInstallAndAmbiguousLegacyFilesAreHandledWithoutOverwrite() throws Exception {
        String bundled=Files.readString(Path.of("src/main/resources/recipes/default.yml"));
        var files=RecipeFolderMigration.initialize(data,bundled);
        var catalog=files.load();assertEquals(Set.of("timber_generator","cobblestone_generator"),catalog.recipes().keySet());
        var timber=catalog.recipes().get("timber_generator");
        assertTrue(timber.defaultUnlocked());assertTrue(catalog.categories().containsKey(timber.category()));
        assertEquals("genlite:timber_generator",timber.result().craftEngineId());assertEquals(1,timber.amount());
        var cobblestone=catalog.recipes().get("cobblestone_generator");
        assertTrue(cobblestone.defaultUnlocked());assertTrue(catalog.categories().containsKey(cobblestone.category()));
        assertEquals("genlite:cobblestone_generator",cobblestone.result().craftEngineId());assertEquals(1,cobblestone.amount());
        String before=Files.readString(data.resolve("recipes/default.yml"));Files.writeString(data.resolve("recipes.yml"),defaults());
        assertThrows(Exception.class,()->RecipeFolderMigration.initialize(data,defaults()));
        assertEquals(before,Files.readString(data.resolve("recipes/default.yml")));assertTrue(Files.exists(data.resolve("recipes.yml")));
    }
    @Test void legacyInlineDeletedListIsAppliedAndRemoved() throws Exception {
        Files.writeString(data.resolve("recipes.yml"),defaults());
        Files.writeString(data.resolve("recipe-edits.yml"),"schema-version: 1\ndeleted: [lantern_bundle]\nexternal: '保留'\n");
        var result=RecipeFolderMigration.initialize(data,defaults()).load();
        assertEquals(Set.of("glow_bricks"),result.recipes().keySet());
        assertFalse(Files.readString(data.resolve("recipes/generated.yml")).contains("deleted:"));
        assertTrue(Files.readString(data.resolve("recipes/generated.yml")).contains("external: '保留'"));
    }
}
