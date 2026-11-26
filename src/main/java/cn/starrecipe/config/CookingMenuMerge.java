package cn.starrecipe.config;

import cn.starrecipe.recipe.RecipeType;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/** Pure migration planner. Keep custom values as variants; retain source comments in the merged file. */
public final class CookingMenuMerge {
    public static final String HEADER = "# StarRecipe cooking migration v1\n";
    private static final Set<String> META = Set.of("schema-version", "pixel-layout-version", "management-layout-version", "typed-layout-version", "shape", "skin-shape", "variants");
    private CookingMenuMerge() {}

    public static String merge(String kind, String shared, Map<RecipeType, String> sources) throws Exception {
        var base = parse(shared);
        StringBuilder additions = new StringBuilder();
        for (var entry : sources.entrySet()) {
            RecipeType type = entry.getKey();
            String file = "gui/" + kind + "-" + type.id() + ".yml";
            var expected = CookingMenus.resolve(base, type);
            String source = entry.getValue();
            if (parse(source).getInt("schema-version") != 1) throw new IllegalArgumentException(file + " schema-version must be 1");
            if (kind.equals("detail")) {
                String defaults = write(expected.getValues(false), 0);
                source = RecipeBookSkinLayout.upgrade(file, source, defaults);
                source = BookManagementLayout.upgrade(file, source, defaults);
            }
            var old = parse(source);
            var shape = old.getStringList("shape");
            if (kind.equals("editor") && type == RecipeType.CAMPFIRE)
                shape = shape.stream().map(row -> row.equals("##T######") ? "##T###E##" : row).toList();
            if (!shape.equals(expected.getStringList("shape")))
                throw new IllegalArgumentException(file + " custom shape differs from gui/" + kind + "-cooking.yml; consolidate it manually; original files preserved");
            String label = switch (type) { case FURNACE -> "熔炉"; case BLASTING -> "高炉"; case SMOKING -> "烟熏炉"; case CAMPFIRE -> "营火"; default -> throw new IllegalArgumentException(type.id()); };
            if (old.getString("title", "").equals("<#D8DCC0>新增配方 · " + label)) old.set("title", expected.getString("title"));
            if (old.getString("items.W.name", "").equals("<#D8BE8A>" + label)) old.set("items.W.name", expected.getString("items.W.name"));
            Map<String, Object> diff = differences(old, expected, kind.equals("editor"), true);
            // A nonmatching legacy skin guard must stay disabled after consolidation.
            if (kind.equals("detail") && !old.getStringList("shape").equals(old.getStringList("skin-shape"))) diff.put("skin-id", null);
            if (!diff.isEmpty()) {
                ConfigurationSection variant = base.getConfigurationSection("variants." + type.id());
                if (variant == null) variant = base.createSection("variants." + type.id());
                for (var value : diff.entrySet()) mergeValue(variant, value.getKey(), value.getValue());
            }
            List<String> comments = entry.getValue().lines().filter(line -> line.stripLeading().startsWith("#")).toList();
            if (!comments.isEmpty()) {
                additions.append("\n# 原配置注释：").append(file).append('\n');
                comments.forEach(line -> additions.append(line.stripLeading()).append('\n'));
            }
            var original = parse(entry.getValue());
            for (String key : original.getKeys(true))
                for (String comment : original.getInlineComments(key))
                    if (comment != null) additions.append("# ").append(file).append(" · ").append(key).append(": ").append(comment).append('\n');
        }
        // Preserve bundled/user shared comments verbatim; append only type differences to its variants.
        String result = shared;
        if (!sources.isEmpty()) {
            var variants = base.getConfigurationSection("variants");
            if (variants != null) {
                String block = "variants:\n" + write(variants.getValues(false), 2);
                var matcher = java.util.regex.Pattern.compile("(?ms)^variants:.*?(?=^[^ #\\r\\n]|\\z)").matcher(result);
                if (matcher.find()) {
                    String comments = matcher.group().lines().filter(l -> l.stripLeading().startsWith("#")).collect(java.util.stream.Collectors.joining("\n"));
                    result = matcher.replaceFirst(java.util.regex.Matcher.quoteReplacement(block + (comments.isEmpty() ? "" : comments + "\n")));
                } else result = result.stripTrailing() + "\n" + block;
            }
        }
        result = (result.startsWith(HEADER) ? "" : HEADER) + result + additions;
        parse(result);
        return result;
    }

    private static Map<String, Object> differences(ConfigurationSection old, ConfigurationSection expected, boolean editor, boolean root) {
        Map<String, Object> result = new LinkedHashMap<>();
        for (var entry : old.getValues(false).entrySet()) {
            String key = entry.getKey();
            if ((root && META.contains(key)) || (editor && key.startsWith("skin-"))) continue;
            Object value = entry.getValue(), original = expected == null ? null : expected.get(key);
            if (value instanceof ConfigurationSection section) {
                var nested = differences(section, original instanceof ConfigurationSection s ? s : null, false, false);
                if (!nested.isEmpty()) result.put(key, nested);
            } else if (!Objects.equals(value, original)) result.put(key, value);
        }
        return result;
    }

    private static void mergeValue(ConfigurationSection target, String key, Object value) {
        if (value instanceof Map<?, ?> map) {
            ConfigurationSection child = target.getConfigurationSection(key);
            if (child == null) child = target.createSection(key);
            for (var entry : map.entrySet()) mergeValue(child, entry.getKey().toString(), entry.getValue());
        } else target.set(key, value == null ? "" : value);
    }

    /** Block YAML with quoted text, including unknown user values. */
    static String write(Map<String, Object> values, int indent) {
        StringBuilder out = new StringBuilder();
        values.forEach((key, value) -> {
            String prefix = " ".repeat(indent) + (indent == 0 ? key : quote(key)) + ":";
            if (value instanceof ConfigurationSection section) value = section.getValues(false);
            if (value instanceof Map<?, ?> map) {
                if (map.isEmpty()) out.append(prefix).append("\n");
                else { out.append(prefix).append('\n'); out.append(writeMap(map, indent + 2)); }
            } else if (value instanceof List<?> list) {
                out.append(prefix).append('\n');
                out.append(writeList(list, indent + 2));
            } else out.append(prefix).append(' ').append(scalar(value, indent + 2)).append('\n');
        });
        return out.toString();
    }
    private static String writeMap(Map<?, ?> map, int indent) {
        Map<String, Object> converted = new LinkedHashMap<>(); map.forEach((k,v) -> converted.put(k.toString(), v)); return write(converted, indent);
    }
    private static String writeList(List<?> values, int indent) {
        StringBuilder out = new StringBuilder();
        for (Object value : values) {
            out.append(" ".repeat(indent)).append('-');
            if (value instanceof Map<?, ?> map) out.append('\n').append(writeMap(map, indent + 2));
            else if (value instanceof List<?> list) out.append('\n').append(writeList(list, indent + 2));
            else out.append(' ').append(scalar(value, indent + 2)).append('\n');
        }
        return out.toString();
    }
    private static String scalar(Object value, int indent) {
        if (value == null || value instanceof Number || value instanceof Boolean) return String.valueOf(value);
        String text = value.toString();
        if (text.contains("\n")) {
            String chomp = text.endsWith("\n\n") ? "+" : text.endsWith("\n") ? "" : "-";
            String body = text.endsWith("\n") ? text.substring(0, text.length() - 1) : text;
            return "|" + chomp + "\n" + " ".repeat(indent) + body.replace("\n", "\n" + " ".repeat(indent));
        }
        return quote(text);
    }
    private static String quote(String text) { return "'" + text.replace("'", "''") + "'"; }
    static YamlConfiguration parse(String source) throws Exception { var yaml = new YamlConfiguration(); yaml.loadFromString(source); return yaml; }
}
