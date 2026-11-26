package cn.starrecipe.config;

import cn.starrecipe.workbench.WorkbenchView;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** Startup worker owns the comment-preserving migration to the four-row workbench. */
public final class WorkbenchResources {
    private WorkbenchResources() {}
    public static YamlConfiguration load(JavaPlugin plugin) throws Exception {
        Path file = plugin.getDataFolder().toPath().resolve("gui/workbench.yml");
        try {
            if (!Files.exists(file)) plugin.saveResource("gui/workbench.yml", false);
            String source = Files.readString(file), defaults;
            try (var stream = plugin.getResource("gui/workbench.yml")) {
                if (stream == null) throw new IOException("Missing bundled gui/workbench.yml");
                defaults = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            }
            String upgraded = upgrade(source, defaults);
            YamlConfiguration yaml = parse(upgraded);
            WorkbenchView.parse(yaml);
            if (!upgraded.equals(source)) {
                Path backup = file.resolveSibling("workbench.yml.before-layout-v3.bak");
                if (!Files.exists(backup)) Files.copy(file, backup);
                Path temporary = Files.createTempFile(file.getParent(), "workbench-v3-", ".tmp");
                try {
                    Files.writeString(temporary, upgraded);
                    try { Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
                    catch (AtomicMoveNotSupportedException error) { Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING); }
                } finally { Files.deleteIfExists(temporary); }
            }
            return yaml;
        } catch (Exception error) { throw new IOException("gui/workbench.yml workbench-layout-version 0 -> 1: " + error.getMessage(), error); }
    }

    public static String upgrade(String source, String defaults) throws Exception {
        var yaml = parse(source);
        if (yaml.getInt("schema-version") != 1) throw new IllegalArgumentException("schema-version=" + yaml.get("schema-version"));
        int version = yaml.getInt("workbench-layout-version", 0);
        if (version == 1) return source;
        if (version != 0) throw new IllegalArgumentException("workbench-layout-version=" + version);
        List<String> shape = yaml.getStringList("shape");
        boolean standard = shape.equals(List.of("##123####", "B#456##O#", "##789####"))
                || shape.equals(List.of("##123####", "B#456##O#", "##789####", "#########"));
        String result = source;
        if (standard) {
            result = root(result, "shape", block(defaults, "shape"));
            for (String key : List.of("skin-id", "skin-title", "skin-shape")) result = root(result, key, block(defaults, key));
            if (List.of("<#425848>✦ 工作台", "<#D2E5CC>工作台").contains(yaml.getString("title")))
                result = root(result, "title", block(defaults, "title"));
        }
        String nl = source.contains("\r\n") ? "\r\n" : "\n";
        return yaml.contains("workbench-layout-version")
                ? result.replaceFirst("(?m)^workbench-layout-version: *0(?= *($|#))", "workbench-layout-version: 1")
                : "workbench-layout-version: 1" + nl + result;
    }
    private static String block(String source, String key) {
        var matcher = pattern(key).matcher(source);
        if (!matcher.find()) throw new IllegalArgumentException("Missing " + key);
        return matcher.group();
    }
    private static Pattern pattern(String key) {
        String name = Pattern.quote(key);
        return Pattern.compile("(?ms)^" + name + ": *\\[.*?^ *\\][^\\r\\n]*(?:\\r?\\n)?|^" + name + ":.*?(?=^[^ #\\r\\n]|\\z)");
    }
    private static String root(String source, String key, String value) {
        String nl = source.contains("\r\n") ? "\r\n" : "\n";
        String replacement = value.stripTrailing().replace("\r\n", "\n").replace("\n", nl) + nl;
        var matcher = pattern(key).matcher(source);
        if (!matcher.find()) return source.stripTrailing() + nl + replacement;
        String comments = matcher.group().lines().filter(line -> line.stripLeading().startsWith("#"))
                .collect(java.util.stream.Collectors.joining(nl));
        return matcher.replaceFirst(Matcher.quoteReplacement(replacement + (comments.isEmpty() ? "" : comments + nl)));
    }
    private static YamlConfiguration parse(String source) throws Exception {
        var yaml = new YamlConfiguration(); yaml.loadFromString(source); return yaml;
    }
}
