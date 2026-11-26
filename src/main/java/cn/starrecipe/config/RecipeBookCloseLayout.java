package cn.starrecipe.config;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.bukkit.configuration.file.YamlConfiguration;

/** Startup-only text patch: preserve comments/custom fields and the existing pagination coordinates. */
final class RecipeBookCloseLayout {
    private RecipeBookCloseLayout() {}

    static String upgrade(String source, String defaults) throws Exception {
        var yaml = new YamlConfiguration();
        yaml.loadFromString(source);
        int version = yaml.getInt("layout-version", 0);
        if (version == 1) return source;
        if (version != 0) throw new IllegalArgumentException("gui/main.yml layout-version=" + version);
        List<String> shape = yaml.getStringList("shape");
        if (shape.isEmpty() || shape.stream().anyMatch(row -> row.length() != 9))
            throw new IllegalArgumentException("gui/main.yml shape requires rows of 9 characters");
        var items = yaml.getConfigurationSection("items");
        if (items == null) throw new IllegalArgumentException("gui/main.yml items missing");
        char decoration = items.getKeys(false).stream().filter(key -> key.length() == 1
                && yaml.getString("items." + key + ".action", "decoration").equals("decoration"))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("gui/main.yml requires decoration symbol")).charAt(0);
        char close = 'X';
        while (items.contains(String.valueOf(close)) || String.join("", shape).indexOf(close) >= 0) {
            if (++close > 'Z') throw new IllegalArgumentException("gui/main.yml no unused close symbol X-Z");
        }
        var changed = new ArrayList<String>();
        for (String row : shape) {
            var chars = row.toCharArray();
            for (int i = 0; i < chars.length; i++) if (Set.of("category", "page").contains(
                    yaml.getString("items." + chars[i] + ".action", "decoration"))) chars[i] = decoration;
            changed.add(new String(chars));
        }
        int last = changed.size() - 1;
        char[] bottom = changed.get(last).toCharArray();
        if (bottom[4] != decoration && bottom[4] != ' ')
            throw new IllegalArgumentException("gui/main.yml shape bottom center occupied; cannot add close button");
        bottom[4] = close;
        changed.set(last, new String(bottom));
        // Patch only Shape scalars; keep inline comments, all mappings and user text byte-for-byte.
        var lines = new ArrayList<>(List.of(source.split("\n", -1)));
        boolean inShape = false;
        int rowIndex = 0;
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            if (line.stripTrailing().matches("shape:.*")) { inShape = true; continue; }
            if (!inShape) continue;
            if (line.matches("^[^ #\\r].*")) break;
            var matcher = java.util.regex.Pattern.compile("^( *- *)(['\"])(.{9})\\2([^\\n]*)$").matcher(line);
            if (matcher.matches() && rowIndex < changed.size())
                lines.set(i, matcher.group(1) + "'" + changed.get(rowIndex++) + "'" + matcher.group(4));
        }
        if (rowIndex != shape.size()) throw new IllegalArgumentException("gui/main.yml shape must use block list of quoted rows");
        String newline = source.contains("\r\n") ? "\r\n" : "\n";
        String result = String.join("\n", lines);
        String marker = "layout-version: 1";
        if (yaml.contains("layout-version")) result = result.replaceFirst("(?m)^layout-version: *0(?= *($|#))", marker);
        else result = marker + newline + result;
        // Insert into the existing items block, without reserializing or discarding unknown keys.
        var bundled = new YamlConfiguration();
        bundled.loadFromString(defaults);
        String closeName = bundled.getString("items.X.name");
        if (closeName == null) throw new IllegalArgumentException("Bundled gui/main.yml items.X.name missing");
        String button = "items:" + newline + "  '" + close + "':" + newline
                + "    action: 'close'" + newline + "    material: 'BARRIER'" + newline
                + "    name: '" + closeName.replace("'", "''") + "'";
        result = result.replaceFirst("(?m)^items:(?=\\r?$)", java.util.regex.Matcher.quoteReplacement(button));
        var check = new YamlConfiguration();
        check.loadFromString(result);
        if (!check.getString("items." + close + ".action", "").equals("close"))
            throw new IllegalArgumentException("gui/main.yml cannot insert close mapping safely");
        return result;
    }
}
