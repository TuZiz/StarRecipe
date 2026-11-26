package cn.starrecipe.config;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.regex.*;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** Worker-owned, comment-preserving Shape migration; retains unknown mappings and fields. */
public final class TypedGuiResources {
    private TypedGuiResources() {}
    public static YamlConfiguration load(JavaPlugin plugin, String name) throws Exception {
        Path file = plugin.getDataFolder().toPath().resolve(name);
        try {
            if (!Files.exists(file)) plugin.saveResource(name, false);
            String source = Files.readString(file);
            String defaults;
            try (var stream = plugin.getResource(name)) {
                if (stream == null) throw new IllegalArgumentException("Missing bundled resource " + name);
                defaults = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            }
            String result = upgrade(name, source, defaults);
            if (!result.equals(source)) {
                Path backup = file.resolveSibling(file.getFileName() + ".before-types.bak");
                if (!Files.exists(backup)) Files.copy(file, backup);
                Path temp = Files.createTempFile(file.getParent(), "typed-gui-", ".tmp");
                try {
                    Files.writeString(temp, result);
                    Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } finally { Files.deleteIfExists(temp); }
            }
            var yaml = new YamlConfiguration(); yaml.loadFromString(result); return GuiSkinDefaults.apply(plugin, name, yaml);
        } catch (Exception error) {
            throw new java.io.IOException(name + " typed-layout-version 0 -> 1: " + error.getMessage(), error);
        }
    }

    static String upgrade(String name, String source, String defaults) throws Exception {
        var yaml = new YamlConfiguration(); yaml.loadFromString(source);
        if (yaml.getInt("schema-version") != 1) throw new IllegalArgumentException("schema-version=" + yaml.get("schema-version"));
        int version = yaml.getInt("typed-layout-version",0);
        if (version == 1) return source;
        if (version != 0) throw new IllegalArgumentException("typed-layout-version=" + version);
        String newline = source.contains("\r\n") ? "\r\n" : "\n";
        String result = source;
        var shape = yaml.getStringList("shape");
        for (String row : shape) {
            if (row.length()!=9) throw new IllegalArgumentException("shape invalid row=" + row);
            String replacement=row;
            if (name.endsWith("editor.yml")) {
                char[] chars=row.toCharArray();
                for(int i=0;i<chars.length;i++) {
                    String action=yaml.getString("items."+chars[i]+".action", "decoration");
                    if (java.util.Set.of("type","category","unlock").contains(action)) chars[i]='#';
                }
                replacement=new String(chars);
            }
            if (!replacement.equals(row)) {
                var match=Pattern.compile("(?m)^([ ]*-[ ]*)(['\"]?)"+Pattern.quote(row)+"\\2(?=[ ]*(?:#.*)?\\r?$)").matcher(result);
                String updated=replacement;
                result=match.replaceAll(m -> Matcher.quoteReplacement(m.group(1)+"'"+updated+"'"));
            }
        }
        if (name.endsWith("delete.yml")) {
            if (!shape.equals(java.util.List.of("#########","##Y#O#B##","#########")))
                throw new IllegalArgumentException("Custom delete shape cannot safely move result; restore default layout before updating");
            result=result.replaceFirst("(?m)^( *- *)'#########'", "$1'####O####'").replace("'##Y#O#B##'", "'##Y###B##'");
        }
        result="typed-layout-version: 1"+newline+result;
        // Append only new skin fields. User text, comments and unknown keys remain verbatim.
        var current=new YamlConfiguration();current.loadFromString(defaults);
        for(String key:java.util.List.of("skin-id","skin-title","skin-shape")) {
            if(yaml.contains(key)) continue;
            var match=Pattern.compile("(?ms)^"+key+":.*?(?=^[^ #\\r\\n]|\\z)").matcher(defaults);
            if(match.find()) result+=newline+match.group().stripTrailing().replace("\r\n","\n").replace("\n",newline)+newline;
        }
        return result;
    }
}
