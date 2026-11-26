package cn.starrecipe.config;

import java.util.List;
import java.util.regex.Pattern;
import org.bukkit.configuration.file.YamlConfiguration;

/** Conservative default-layout migration. Preserve text/comments and unrelated custom fields. */
public final class RecipeBookSkinLayout {
    private RecipeBookSkinLayout() {}
    public static String upgrade(String file, String source, String defaults) throws Exception {
        var yaml = parse(source);var shipped = parse(defaults);
        int version = yaml.getInt("pixel-layout-version", 0);
        if (version == 1) return source;
        if (version != 0) throw new IllegalArgumentException(file + " pixel-layout-version=" + version);
        String result = source;boolean matches = false;
        var shape = yaml.getStringList("shape");
        if (file.equals("gui/main.yml")) {
            if (shape.equals(List.of("#########", "#rrrrrrr#", "#rrrrrrr#", "#rrrrrrr#", "#rrrrrrr#", "##<#X>###")))
                result = result.replace("'##<#X>###'", "'<###X###>'").replace("\"##<#X>###\"", "'<###X###>'");
            matches = parse(result).getStringList("shape").equals(shipped.getStringList("shape").stream().map(row -> row.replace('A', '#').replace('D', '#')).toList());
        } else {
            if (yaml.getString("title", "").matches("<#D8DCC0>配方详情 · (熔炉|高炉|烟熏炉|营火|切石机|锻造升级|锻造纹饰)")) {
                result = root(result, "title", block(defaults, "title"));
                yaml = parse(result);
            }
            if (!yaml.getString("title", "").contains("<state>"))
                result = root(result, "title", "title: '" + yaml.getString("title").replace("'", "''")
                        + (yaml.getString("title").contains("<type>") ? "" : " <#9CAEA2>· <type>") + " <#9CAEA2>· <state>'\n");
            if (file.equals("gui/detail.yml")) {
                var old = List.of("#########", "#abc#o###", "#def#F###", "#ghi#s###", "####B####");
                if (shape.equals(old)) {
                    result = root(result, "shape", block(defaults, "shape").replace('D', '#'));
                    matches = true;
                } else matches = shape.equals(shipped.getStringList("shape").stream().map(row -> row.replace('A', '#').replace('D', '#')).toList());
            } else {
                // Remove status-only symbols, retain equipment, materials and navigation coordinates.
                for (String row : shape) {
                    char[] chars = row.toCharArray();
                    for (int i = 0; i < chars.length; i++) if (yaml.getString("items." + chars[i] + ".action", "").equals("status")) chars[i] = '#';
                    if (!row.equals(new String(chars))) result = result.replace("'" + row + "'", "'" + new String(chars) + "'")
                            .replace("\"" + row + "\"", "'" + new String(chars) + "'");
                }
                matches = parse(result).getStringList("shape").equals(shipped.getStringList("shape").stream().map(row -> row.replace('A', '#').replace('D', '#')).toList());
            }
        }
        if (matches) {
            for (String key : List.of("skin-id", "skin-title", "skin-shape", "fill-item-model"))
                if (shipped.contains(key)) result = root(result, key, (key.equals("skin-shape") ? block(defaults, key).replace('A', '#').replace('D', '#') : block(defaults, key)));
        }
        return "pixel-layout-version: 1" + (source.contains("\r\n") ? "\r\n" : "\n") + result;
    }
    private static String block(String text, String key) {
        var m = Pattern.compile("(?ms)^" + Pattern.quote(key) + ":.*?(?=^[^ #\\r\\n]|\\z)").matcher(text);
        if (!m.find()) throw new IllegalArgumentException("Missing default " + key);
        return m.group();
    }
    private static String root(String text, String key, String value) {
        String nl = text.contains("\r\n") ? "\r\n" : "\n";
        String replacement = value.stripTrailing().replace("\r\n", "\n").replace("\n", nl) + nl;
        var m = Pattern.compile("(?ms)^" + Pattern.quote(key) + ":.*?(?=^[^ #\\r\\n]|\\z)").matcher(text);
        if (!m.find()) return text.stripTrailing() + nl + replacement;
        String comments = m.group().lines().filter(line -> line.stripLeading().startsWith("#"))
                .filter(line -> !replacement.contains(line)).collect(java.util.stream.Collectors.joining(nl));
        return m.replaceFirst(java.util.regex.Matcher.quoteReplacement(replacement + (comments.isEmpty() ? "" : comments + nl)));
    }
    private static YamlConfiguration parse(String text) throws Exception {
        var yaml = new YamlConfiguration();yaml.loadFromString(text);return yaml;
    }
}
