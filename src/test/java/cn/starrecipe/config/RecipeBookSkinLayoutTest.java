package cn.starrecipe.config;
import java.nio.file.*;
import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecipeBookSkinLayoutTest {
    private String defaults(String file) throws Exception { return Files.readString(file.equals("gui/main.yml") ? Path.of("src/test/resources/legacy-book/main.yml") : Files.exists(Path.of("src/main/resources/"+file)) ? Path.of("src/main/resources/"+file) : Path.of("src/test/resources/legacy-cooking", Path.of(file).getFileName().toString())).replace("<##AX###>", "<###X###>").replace("####B##D#", "####B####"); }
    private YamlConfiguration parse(String text) throws Exception { var y=new YamlConfiguration();y.loadFromString(text);return y; }
    @Test void fixesActualLegacyMainShapeWithoutLosingUnknownFieldsOrText() throws Exception {
        String defaults=defaults("gui/main.yml");
        String old=defaults.replace("'pixel-layout-version': 1","").replace("pixel-layout-version: 1","")
                .replace("'<###X###>'","'##<#X>###'")+"\n# 管理员注释\ncustom: '保留'\n";
        for(String nl:List.of("\n","\r\n")) {
            String migrated=RecipeBookSkinLayout.upgrade("gui/main.yml",old.replace("\n",nl),defaults);
            var y=parse(migrated);assertEquals(y.getStringList("shape"),y.getStringList("skin-shape"));
            assertEquals("<###X###>",y.getStringList("shape").getLast());assertTrue(migrated.contains("# 管理员注释"));
            assertEquals("保留",y.getString("custom"));assertEquals(migrated,RecipeBookSkinLayout.upgrade("gui/main.yml",migrated,defaults));
        }
    }
    @Test void migratesDetailStatusToTitleAndSixSlotCardWithFallbackModel() throws Exception {
        String defaults=defaults("gui/detail.yml");
        String old=defaults.replace("'pixel-layout-version': 1","").replace("pixel-layout-version: 1","")
                .replace("'#def#FFF#'","'#def#F###'").replace("'#ghi#FFF#'","'#ghi#s###'");
        String migrated=RecipeBookSkinLayout.upgrade("gui/detail.yml",old,defaults);var y=parse(migrated);
        assertEquals("#def#FFF#",y.getStringList("shape").get(2));assertFalse(String.join("",y.getStringList("shape")).contains("s"));
        assertTrue(y.getString("title").contains("<state>"));assertTrue(y.getString("title").contains("<type>"));
        assertEquals("starrecipe:gui_hitbox",y.getString("fill-item-model"));assertTrue(y.getString("skin-id").endsWith("_v2"));
        assertEquals(6,String.join("",y.getStringList("shape")).chars().filter(c->c=='F').count());
    }
    @Test void deviceDetailsRemoveStatusAndCustomShapesKeepSkinGuard() throws Exception {
        for(String file:List.of("gui/detail-furnace.yml","gui/detail-smithing_trim.yml")){
            String defaults=defaults(file);String old=defaults.replace("'pixel-layout-version': 1","").replace("pixel-layout-version: 1","")
                .replace("  - '#########'\n  - '####B####'","  - '####U####'\n  - '####B####'")
                .replace("items:","items:\n  'U':\n    action: 'status'\n    material: 'BOOK'");
            var migrated=parse(RecipeBookSkinLayout.upgrade(file,old,defaults));assertFalse(String.join("",migrated.getStringList("shape")).contains("U"));
        }
        String defaults=defaults("gui/main.yml");String custom=defaults.replace("'pixel-layout-version': 1","").replace("pixel-layout-version: 1","").replace("'<###X###>'","'#<##X##>#'");
        assertTrue(parse(RecipeBookSkinLayout.upgrade("gui/main.yml",custom,defaults)).getStringList("shape").contains("#<##X##>#"));
    }
}
