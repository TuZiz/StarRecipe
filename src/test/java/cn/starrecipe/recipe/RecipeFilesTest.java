package cn.starrecipe.recipe;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class RecipeFilesTest {
    @TempDir Path dir;
    private static final String HEADER = "schema-version: 1\ncategories:\n  utility: '<#ABCDEF>实用'\n";
    private RecipeSpec recipe(String id) { return new RecipeSpec(id,"utility",true,ItemRef.parse("craftengine:test:output"),2,List.of(),Map.of(),List.of(ItemRef.parse("craftengine:test:input"),ItemRef.parse("DIAMOND"))); }
    @Test void loadsMultipleRecipesPerFileAndDeletesFromOriginalSourceWithoutTouchingOtherFiles() throws Exception {
        Files.writeString(dir.resolve("a.yml"), HEADER + "# 中文及 emoji 🔨 保留\nexternal: '原值'\nrecipes:\n" + RecipeDocument.render(recipe("first")) + RecipeDocument.render(recipe("second")));
        String another = "schema-version: 1\nrecipes:\n" + RecipeDocument.render(recipe("third"));
        Files.writeString(dir.resolve("b.yml"), another);
        var files = new RecipeFiles(dir);assertEquals(3,files.load().recipes().size());
        files.save("first",null);files.save("first",null);
        assertEquals(Set.of("second","third"),files.load().recipes().keySet());
        assertEquals(another,Files.readString(dir.resolve("b.yml")));
        assertTrue(Files.readString(dir.resolve("a.yml")).contains("# 中文及 emoji 🔨 保留\nexternal: '原值'"));
        files.save("new_one",recipe("new_one"));files.save("new_two",recipe("new_two"));
        assertTrue(Files.exists(dir.resolve("generated.yml")));assertEquals(4,files.load().recipes().size());
        files.save("new_one",null);files.save("new_two",null);
        assertEquals(2,files.load().recipes().size());
        assertFalse(Files.readString(dir.resolve("generated.yml")).contains("{}"));
    }
    @Test void duplicateIdsAndCategoryConflictsReportBothFiles() throws Exception {
        Files.writeString(dir.resolve("a.yml"),HEADER + "recipes:\n" + RecipeDocument.render(recipe("same")));
        Files.writeString(dir.resolve("b.yml"),"schema-version: 1\nrecipes:\n" + RecipeDocument.render(recipe("same")));
        var error=assertThrows(Exception.class,()->new RecipeFiles(dir).load());
        assertTrue(error.getMessage().contains("a.yml"));assertTrue(error.getMessage().contains("b.yml"));assertTrue(error.getMessage().contains("same"));
        Files.writeString(dir.resolve("b.yml"),HEADER.replace("实用","冲突"));
        error=assertThrows(Exception.class,()->new RecipeFiles(dir).load());assertTrue(error.getMessage().contains("categories.utility"));
    }
    @Test void fileErrorsAndDiskSaveFailuresKeepOriginalData() throws Exception {
        String original=HEADER+"recipes:\n"+RecipeDocument.render(recipe("first"));Files.writeString(dir.resolve("a.yml"),original);
        var files=new RecipeFiles(dir);files.load();
        Files.writeString(dir.resolve("a.yml"),original.replace("schema-version: 1","schema-version: 9"));
        var error=assertThrows(Exception.class,()->files.save("first",null));assertTrue(error.getMessage().contains("a.yml"));
        assertTrue(Files.readString(dir.resolve("a.yml")).contains("schema-version: 9"));
        Files.writeString(dir.resolve("a.yml"),original.replace("amount: 2","amount: 0"));
        error=assertThrows(Exception.class,files::load);assertTrue(error.getMessage().contains("a.yml"));assertTrue(error.getMessage().contains("amount"));
    }
    @Test void handlesCrlfNoFinalNewlineAndRootMetadataAfterRecipes() throws Exception {
        String original=(HEADER+"recipes:\n"+RecipeDocument.render(recipe("first"))+RecipeDocument.render(recipe("second"))+"# 根字段注释\nmetadata:\n  custom: '保留'\n").replace("\n","\r\n").stripTrailing();
        Files.writeString(dir.resolve("a.yml"),original);var files=new RecipeFiles(dir);files.load();
        files.save("first",null);files.save("second",null);
        assertTrue(Files.readString(dir.resolve("a.yml")).contains("metadata:\r\n  custom: '保留'"));assertTrue(files.load().recipes().isEmpty());
        assertTrue(Files.readString(dir.resolve("a.yml")).contains("# 根字段注释"));
    }
    @Test void duplicateYamlKeysWithinOneFileAreRejected() throws Exception {
        Files.writeString(dir.resolve("a.yml"),HEADER+"recipes:\n"+RecipeDocument.render(recipe("same"))+RecipeDocument.render(recipe("same")));
        var error=assertThrows(Exception.class,()->new RecipeFiles(dir).load());
        assertTrue(error.getMessage().contains("a.yml"));assertTrue(error.getMessage().contains("same"));
    }
}
