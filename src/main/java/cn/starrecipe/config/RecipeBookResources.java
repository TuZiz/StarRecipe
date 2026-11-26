package cn.starrecipe.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** Async startup migration of the two recipe-book menus, preserving source comments and custom keys. */
public final class RecipeBookResources {
    private RecipeBookResources() {}

    public static YamlConfiguration load(JavaPlugin plugin, String name) throws Exception {
        Path file = plugin.getDataFolder().toPath().resolve(name);
        try {
            if (!Files.exists(file)) plugin.saveResource(name, false);
            String source = Files.readString(file);
            String defaults;
            try (var stream = plugin.getResource(name)) {
                if (stream == null) throw new IOException("Missing bundled resource");
                defaults = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
            }
            String upgraded = upgrade(name, source, defaults);
            if (name.equals("gui/main.yml")) upgraded = RecipeBookCloseLayout.upgrade(upgraded, defaults);
            upgraded = RecipeBookDetailFlow.upgrade(name, upgraded, defaults);
            upgraded = RecipeBookSkinLayout.upgrade(name, upgraded, defaults);
            upgraded = BookManagementLayout.upgrade(name, upgraded, defaults);
            if (name.equals("gui/main.yml")) upgraded = RecipeBookReturn.upgrade(upgraded);
            if (!upgraded.equals(source)) {
                Path backup = file.resolveSibling(file.getFileName() + ".before-workbench-return.bak");
                if (!Files.exists(backup)) Files.copy(file, backup);
                Path temporary = Files.createTempFile(file.getParent(), "recipe-book-", ".tmp");
                try {
                    Files.writeString(temporary, upgraded);
                    try { Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
                    catch (java.nio.file.AtomicMoveNotSupportedException error) {
                        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
                    }
                } finally { Files.deleteIfExists(temporary); }
            }
            return GuiSkinDefaults.apply(plugin, name, parse(upgraded));
        } catch (Exception error) {
            throw new IOException(name + " schema-version 1 -> 2: " + error.getMessage(), error);
        }
    }

    static String upgrade(String name, String source, String defaults) throws Exception {
        int version = parse(source).getInt("schema-version");
        if (version == 2) return source;
        if (version != 1) throw new IllegalArgumentException("Unsupported schema-version=" + version);
        String result = source.replaceFirst("(?m)^schema-version: *1(?= *($|#))", "schema-version: 2");
        var current = parse(defaults);
        if (name.equals("gui/main.yml")) {
            var hints = current.getStringList("items.r.lore");
            result = replaceLegacyLine(result, "<#83DDCD>▶ 点击查看配方详情", List.of(hints.getLast()));
            result = replaceLegacyLine(result, "<#A9BADA>点击查看配方详情", List.of(hints.getLast()));
        } else if (name.equals("gui/detail.yml")) {
            result = replaceLegacyLine(result, "<#A9BADA>产物数量 · <amount>", current.getStringList("items.o.lore"));
        }
        if (parse(result).getInt("schema-version") != 2) throw new IOException("Cannot safely migrate version marker");
        return result;
    }

    private static String replaceLegacyLine(String source, String legacy, java.util.List<String> lines) {
        var pattern = java.util.regex.Pattern.compile("(?m)^([ ]*)- '" + java.util.regex.Pattern.quote(legacy) + "'[ ]*(?=\\r?$)");
        var matcher = pattern.matcher(source);
        String newline = source.contains("\r\n") ? "\r\n" : "\n";
        return matcher.replaceAll(match -> java.util.regex.Matcher.quoteReplacement(lines.stream()
                .map(line -> match.group(1) + "- '" + line.replace("'", "''") + "'").collect(java.util.stream.Collectors.joining(newline))));
    }

    private static YamlConfiguration parse(String source) throws Exception {
        var yaml = new YamlConfiguration();
        yaml.loadFromString(source);
        return yaml;
    }
}
