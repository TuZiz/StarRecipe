package cn.starrecipe.config;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.configuration.file.YamlConfiguration;

/** Startup worker migration: add management controls without replacing user text or custom layouts. */
public final class BookManagementLayout {
    private BookManagementLayout() {}

    public static String upgrade(String file, String source, String defaults) throws Exception {
        var yaml = parse(source);
        int version = yaml.getInt("management-layout-version", 0);
        if (version == 1) return source;
        if (version != 0) throw new IllegalArgumentException(file + " management-layout-version=" + version);
        boolean main = file.equals("gui/main.yml");
        String action = main ? "admin-add" : "admin-delete";
        char symbol = main ? 'A' : 'D';
        var shape = yaml.getStringList("shape");
        var items = yaml.getConfigurationSection("items");
        if (items == null) throw new IllegalArgumentException(file + " missing items");
        boolean exists = String.join("", shape).chars()
                .anyMatch(c -> action.equals(yaml.getString("items." + (char)c + ".action")));
        String result = source;
        if (!exists) {
            if (items.contains(String.valueOf(symbol)))
                throw new IllegalArgumentException(file + " items." + symbol + " occupied; configure " + action + " before upgrading");
            int target = main ? 48 : 43;
            String layout = String.join("", shape);
            if (target >= layout.length() || !"decoration".equals(yaml.getString("items." + layout.charAt(target) + ".action", "decoration")))
                throw new IllegalArgumentException(file + " slot " + target + " occupied; configure " + action + " in shape/items before upgrading");
            var updated = new ArrayList<>(shape);
            char[] row = updated.get(target / 9).toCharArray();
            row[target % 9] = symbol;
            updated.set(target / 9, new String(row));
            result = replaceRows(result, "shape", updated);
            if (shape.equals(yaml.getStringList("skin-shape"))) result = replaceRows(result, "skin-shape", updated);
            var item = Pattern.compile("(?ms)^  '" + symbol + "':.*?(?=^  [^ ]|^[^ #\\r\\n]|\\z)").matcher(defaults);
            if (!item.find()) throw new IllegalArgumentException(file + " missing default " + action);
            var block = root(result, "items");
            String nl = source.contains("\r\n") ? "\r\n" : "\n";
            result = result.substring(0, block.end()) + item.group().stripTrailing().replace("\r\n", "\n").replace("\n", nl) + nl + result.substring(block.end());
        }
        String nl = source.contains("\r\n") ? "\r\n" : "\n";
        return yaml.contains("management-layout-version")
                ? result.replaceFirst("(?m)^management-layout-version: *0(?= *($|#))", "management-layout-version: 1")
                : "management-layout-version: 1" + nl + result;
    }

    private static String replaceRows(String text, String key, List<String> rows) {
        var matcher = root(text, key);
        var lines = Pattern.compile("(?m)^([ ]*-[ ]*)['\"][^'\"\\r\\n]*['\"]").matcher(matcher.group());
        int[] index = {0};
        String updated = lines.replaceAll(m -> Matcher.quoteReplacement(m.group(1) + "'" + rows.get(index[0]++) + "'"));
        if (index[0] != rows.size()) throw new IllegalArgumentException("Cannot safely migrate " + key);
        return text.substring(0, matcher.start()) + updated + text.substring(matcher.end());
    }

    private static Matcher root(String text, String key) {
        var matcher = Pattern.compile("(?ms)^" + key + ":.*?(?=^[^ #\\r\\n]|\\z)").matcher(text);
        if (!matcher.find()) throw new IllegalArgumentException("Missing " + key);
        return matcher;
    }

    private static YamlConfiguration parse(String source) throws Exception {
        var yaml = new YamlConfiguration(); yaml.loadFromString(source); return yaml;
    }
}
