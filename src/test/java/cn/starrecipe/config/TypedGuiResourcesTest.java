package cn.starrecipe.config;

import java.nio.file.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TypedGuiResourcesTest {
    @Test void migratesLegacyEditorAndDeleteWithoutLosingCommentsOrCustomData() throws Exception {
        for(String name:java.util.List.of("editor","delete")) {
            String defaults=Files.readString(Path.of("src/main/resources/gui/"+name+".yml")).replace("\r\n","\n");
            String source=defaults.replace("typed-layout-version: 1\n","");
            if(name.equals("editor")) source=source.replace("'####S###B'","'TCU#S###B'")+"\n"; // legacy definitions below
            if(name.equals("editor")) {
                var yaml=new YamlConfiguration();yaml.loadFromString(source);
                yaml.set("items.T.action","type");yaml.set("items.C.action","category");yaml.set("items.U.action","unlock");
                source=yaml.saveToString();
            } else source=source.replace("'####O####'","'#########'").replace("'##Y###B##'","'##Y#O#B##'");
            source+="\n# 保留用户注释\nunknown-field: '原值'\n";
            for(String newline:java.util.List.of("\n","\r\n")) {
                String migrated=TypedGuiResources.upgrade("gui/"+name+".yml",source.replace("\n",newline),defaults);
                assertTrue(migrated.contains("# 保留用户注释"));assertTrue(migrated.contains("unknown-field: '原值'"));
                var yaml=new YamlConfiguration();yaml.loadFromString(migrated);
                assertEquals(name.equals("editor")?"####S###B":"#########",yaml.getStringList("shape").getLast(),migrated);
                if(name.equals("delete")) assertEquals("####O####",yaml.getStringList("shape").getFirst());
                assertEquals(migrated,TypedGuiResources.upgrade("gui/"+name+".yml",migrated,defaults));
            }
        }
    }
}
