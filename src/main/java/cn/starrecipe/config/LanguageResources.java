package cn.starrecipe.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** Storage-worker-only language migration. Raw blocks retain user formatting and comments. */
public final class LanguageResources {
    private static final List<String> LEGACY = List.of("editor.yml", "craftengine.yml", "workbench.yml", "autofill.yml", "types.yml");
    private static final Pattern ROOT_LINE = Pattern.compile("(?m)^[^\\s#][^\\r\\n]*");
    private LanguageResources() {}

    public static YamlConfiguration load(JavaPlugin plugin) throws Exception {
        try (var stream = plugin.getResource("lang/zh_CN.yml")) {
            if (stream == null) throw new IOException("Missing bundled lang/zh_CN.yml");
            return migrate(plugin.getDataFolder().toPath(), new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    static YamlConfiguration migrate(Path data, String defaults) throws Exception {
        Path main = data.resolve("lang/zh_CN.yml");
        try {
            String original = Files.exists(main) ? Files.readString(main) : defaults;
            var current = parse(original, main.toString());
            int version = current.getInt("schema-version");
            if (version != 1 && version != 2) throw new IOException("schema-version=" + current.get("schema-version"));
            var bundled = parse(defaults, "bundled lang/zh_CN.yml");
            if (bundled.getInt("schema-version") != 2) throw new IOException("Bundled schema-version must be 2");
            String newline = original.contains("\r\n") ? "\r\n" : "\n";
            String result = original;
            if (version == 1) {
                var matcher = Pattern.compile("(?m)^(schema-version:[ \\t]*)1(?=[ \\t]*(?:#.*)?\\r?$)").matcher(result);
                if (!matcher.find()) throw new IOException("Cannot safely upgrade schema-version=1");
                result = matcher.replaceFirst(match -> java.util.regex.Matcher.quoteReplacement(match.group(1) + "2"));
            }
            List<Path> oldFiles = new ArrayList<>();
            Map<Path, String> sources = new LinkedHashMap<>();
            // Prior addDefaults calls gave later fragments priority; explicit main values always win.
            for (String name : LEGACY.reversed()) {
                Path file = main.resolveSibling(name);
                if (!Files.exists(file)) continue;
                String source = Files.readString(file);
                var yaml = parse(source, file.toString());
                if (yaml.getInt("schema-version") != 1) throw new IOException(file + " schema-version=" + yaml.get("schema-version"));
                sources.put(file, source);
                oldFiles.add(file);
                String title = switch (name) {
                    case "editor.yml" -> "配方管理";
                    case "craftengine.yml" -> "物品识别";
                    case "workbench.yml" -> "工作台";
                    case "autofill.yml" -> "自动填入材料";
                    default -> "设备配方";
                };
                result = appendMissing(result, "# " + title + "\n" + source, current, newline, file.toString());
            }
            result = appendMissing(result, defaults, current, newline, "bundled lang/zh_CN.yml");
            var merged = parse(result, main.toString());
            for (String key : bundled.getKeys(false)) {
                if (!key.equals("schema-version") && !merged.isString(key))
                    throw new IOException(key + "=" + merged.get(key) + " (expected text)");
            }
            boolean changed = !Files.exists(main) || !result.equals(original);
            if (!oldFiles.isEmpty() || (changed && Files.exists(main))) {
                Path backup = data.resolve("backups/lang-v1/" + UUID.randomUUID());
                Files.createDirectories(backup);
                if (Files.exists(main)) Files.copy(main, backup.resolve("zh_CN.yml"));
                for (var entry : sources.entrySet()) Files.copy(entry.getKey(), backup.resolve(entry.getKey().getFileName()));
            }
            if (changed) {
                Files.createDirectories(main.getParent());
                Path temp = Files.createTempFile(main.getParent(), "language-", ".tmp");
                try {
                    Files.writeString(temp, result);
                    Files.move(temp, main, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } finally { Files.deleteIfExists(temp); }
            }
            // Only retire fragments after the merged file is validated and atomically committed.
            for (Path file : oldFiles) Files.delete(file);
            return merged;
        } catch (Exception error) {
            throw new IOException(main + " schema-version 1 -> 2 migration: " + error.getMessage(), error);
        }
    }

    private static YamlConfiguration parse(String text, String path) throws Exception {
        var yaml = new YamlConfiguration();
        try { yaml.loadFromString(text); }
        catch (Exception error) { throw new IOException(path + ": " + error.getMessage(), error); }
        return yaml;
    }

    private static String appendMissing(String target, String source, YamlConfiguration known,
                                        String newline, String path) throws Exception {
        var matcher = ROOT_LINE.matcher(source);
        List<Integer> starts = new ArrayList<>();
        while (matcher.find()) starts.add(matcher.start());
        StringBuilder additions = new StringBuilder();
        if (!starts.isEmpty()) additions.append(source, 0, starts.getFirst());
        for (int i = 0; i < starts.size(); i++) {
            String block = source.substring(starts.get(i), i + 1 < starts.size() ? starts.get(i + 1) : source.length());
            var yaml = parse(block, path);
            if (yaml.getKeys(false).size() != 1) throw new IOException(path + " unsupported top-level YAML block: " + block.lines().findFirst().orElse(""));
            String key = yaml.getKeys(false).iterator().next();
            if (key.equals("schema-version")) {
                // The original version header is omitted, its following comments are retained.
                int end = block.indexOf('\n');
                if (end >= 0) additions.append(block.substring(end + 1));
            } else if (!known.contains(key)) {
                additions.append(block);
                if (!block.endsWith("\n")) additions.append('\n');
                known.set(key, yaml.get(key));
            }
        }
        // No missing keys means no repeated comment append on an already migrated file.
        var extra = parse(additions.toString(), path);
        if (extra.getKeys(false).isEmpty()) return target;
        return target.stripTrailing() + newline + newline + additions.toString().stripTrailing()
                .replace("\r\n", "\n").replace("\n", newline) + newline;
    }
}
