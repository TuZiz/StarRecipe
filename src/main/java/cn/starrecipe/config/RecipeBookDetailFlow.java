package cn.starrecipe.config;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.configuration.file.YamlConfiguration;

/** Async startup migration for view-first recipe navigation; no YAML reserialization. */
final class RecipeBookDetailFlow {
    private RecipeBookDetailFlow() {}

    static String upgrade(String name, String source, String defaults) throws Exception {
        var yaml = parse(source);
        int version = yaml.getInt("interaction-version", 0);
        if (version == 1) return source;
        if (version != 0) throw new IllegalArgumentException(name + " interaction-version=" + version);
        String newline = source.contains("\r\n") ? "\r\n" : "\n";
        String result = source;
        if (name.equals("gui/main.yml")) {
            String hint = parse(defaults).getStringList("items.r.lore").getLast();
            result = replace(result, "<#83DDCD>左键 <#D5DACC>填入一份材料（需已解锁）", List.of(hint), newline);
            result = replace(result, "<#88D4FF>右键 <#D5DACC>查看配方详情", List.of(), newline);
        } else if (name.equals("gui/detail.yml")) {
            result = replace(result, "<#83DDCD>点击 <#D5DACC>填入一份材料（需已解锁）", List.of(), newline);
            var shape = yaml.getStringList("shape");
            if (shape.size() < 3 || shape.stream().anyMatch(row -> row.length() != 9))
                throw new IllegalArgumentException(name + " shape requires at least3 rows of9 cells");
            var items = yaml.getConfigurationSection("items");
            if (items == null) throw new IllegalArgumentException(name + " items missing");
            char symbol = 'F';
            while (items.contains(String.valueOf(symbol)) || String.join("", shape).indexOf(symbol) >= 0) {
                if (++symbol > 'Z') throw new IllegalArgumentException(name + " no unused fill symbol F-Z");
            }
            char previous = shape.get(2).charAt(5);
            if (previous != ' ' && !yaml.getString("items." + previous + ".action", "decoration").equals("decoration"))
                throw new IllegalArgumentException(name + " shape row3 column6 occupied; cannot safely insert fill button");
            var rows = new ArrayList<>(List.of(result.split("\n", -1)));
            boolean inShape = false;
            int index = 0;
            for (int i = 0; i < rows.size(); i++) {
                String line = rows.get(i);
                if (line.stripTrailing().matches("shape:.*")) { inShape = true; continue; }
                if (!inShape) continue;
                if (line.matches("^[^ #\\r].*")) break;
                var match = Pattern.compile("^( *- *)(['\"])(.{9})\\2([^\\n]*)$").matcher(line);
                if (!match.matches()) continue;
                if (index++ == 2) {
                    char[] row = match.group(3).toCharArray(); row[5] = symbol;
                    rows.set(i, match.group(1) + "'" + new String(row) + "'" + match.group(4));
                }
            }
            if (index != shape.size()) throw new IllegalArgumentException(name + " shape requires quoted block rows");
            result = String.join("\n", rows);
            // Copy the configured button block verbatim from the packaged GUI, keeping text out of Java.
            var button = Pattern.compile("(?ms)^  'F':\\r?\\n.*?(?=^  [^ ]|\\z)").matcher(defaults);
            if (!button.find()) throw new IllegalArgumentException(name + " bundled items.F missing");
            String mapping = button.group().replace("\r\n", "\n").replaceFirst("'F':", "'" + symbol + "':").replace("\n", newline);
            result = result.replaceFirst("(?m)^items:(?=\\r?$)", Matcher.quoteReplacement("items:" + newline + mapping.stripTrailing()));
            if (!parse(result).getString("items." + symbol + ".action", "").equals("fill"))
                throw new IllegalArgumentException(name + " failed inserting fill mapping");
        }
        if (yaml.contains("interaction-version")) result = result.replaceFirst("(?m)^interaction-version: *0(?= *($|#))", "interaction-version: 1");
        else result = "interaction-version: 1" + newline + result;
        if (parse(result).getInt("interaction-version") != 1) throw new IllegalArgumentException(name + " invalid migrated version");
        return result;
    }

    private static String replace(String source, String legacy, List<String> replacement, String newline) {
        var pattern = Pattern.compile("(?m)^([ ]*)- '" + Pattern.quote(legacy) + "'[ ]*\\r?\\n?");
        return pattern.matcher(source).replaceAll(match -> Matcher.quoteReplacement(replacement.stream()
                .map(text -> match.group(1) + "- '" + text.replace("'", "''") + "'" + newline)
                .collect(java.util.stream.Collectors.joining())));
    }

    private static YamlConfiguration parse(String source) throws Exception {
        var yaml = new YamlConfiguration(); yaml.loadFromString(source); return yaml;
    }
}
