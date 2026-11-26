package cn.starrecipe.recipe;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import org.bukkit.plugin.java.JavaPlugin;

/** One-time worker-owned migration. Commit a validated directory before retiring old files. */
public final class RecipeFolderMigration {
    private static final List<String> OLD = List.of("recipes.yml", "recipe-edits.yml");
    private RecipeFolderMigration() {}
    public static RecipeFiles initialize(JavaPlugin plugin) throws Exception {
        try (var stream = plugin.getResource("recipes/default.yml")) {
            if (stream == null) throw new java.io.IOException("Missing bundled recipes/default.yml");
            return initialize(plugin.getDataFolder().toPath(), new String(stream.readAllBytes(), StandardCharsets.UTF_8));
        }
    }
    public static RecipeFiles initialize(Path data, String bundled) throws Exception {
        Path folder = data.resolve("recipes");
        try {
            if (Files.exists(folder)) {
                retireLegacy(data, folder);
                return new RecipeFiles(folder);
            }
            Files.createDirectories(data);
            Path stage = Files.createTempDirectory(data, ".recipe-migration-");
            try {
                Map<String, byte[]> originals = new LinkedHashMap<>();
                for (String name : OLD) if (Files.exists(data.resolve(name))) originals.put(name, Files.readAllBytes(data.resolve(name)));
                String base = originals.containsKey("recipes.yml") ? new String(originals.get("recipes.yml"), StandardCharsets.UTF_8) : bundled;
                RecipeDocument.parse(base, data.resolve("recipes.yml").toString());
                String edits = null;
                if (originals.containsKey("recipe-edits.yml")) {
                    edits = new String(originals.get("recipe-edits.yml"), StandardCharsets.UTF_8);
                    var yaml = RecipeDocument.parse(edits, data.resolve("recipe-edits.yml").toString());
                    if (yaml.contains("deleted") && (!(yaml.get("deleted") instanceof List<?> list) || list.stream().anyMatch(v -> !(v instanceof String))))
                        throw new IllegalArgumentException("recipe-edits.yml deleted must be a list of recipe IDs");
                    var overrides = yaml.getConfigurationSection("recipes");
                    if (yaml.contains("recipes") && overrides == null) throw new IllegalArgumentException("recipe-edits.yml recipes must be a mapping");
                    if (overrides != null) for (String id : overrides.getKeys(false)) base = RecipeDocument.set(base, id, null);
                    for (String id : yaml.getStringList("deleted")) {
                        if (!id.matches("[a-z0-9_-]+")) throw new IllegalArgumentException("recipe-edits.yml deleted invalid ID=" + id);
                        base = RecipeDocument.set(base, id, null);edits = RecipeDocument.set(edits, id, null);
                    }
                    edits = RecipeDocument.removeRoot(edits, "deleted");
                }
                RecipeDocument.write(stage.resolve("default.yml"), base);
                if (edits != null) RecipeDocument.write(stage.resolve("generated.yml"), edits);
                new RecipeFiles(stage).load(); // Validate categories, all entries and duplicate IDs before commit.
                if (!originals.isEmpty()) {
                    Path backup = data.resolve("backups/recipes-v1/" + UUID.randomUUID());Files.createDirectories(backup);
                    StringBuilder manifest = new StringBuilder();
                    for (var entry : originals.entrySet()) {
                        Files.write(backup.resolve(entry.getKey()), entry.getValue());
                        manifest.append(entry.getKey()).append('=').append(hash(entry.getValue())).append('\n');
                    }
                    Files.writeString(stage.resolve(".migration-v1"), manifest);
                }
                Files.move(stage, folder, StandardCopyOption.ATOMIC_MOVE);
                retireLegacy(data, folder);
            } finally {
                if (Files.exists(stage)) {
                    try (var files = Files.list(stage)) { for (Path file : files.toList()) Files.delete(file); }
                    Files.delete(stage);
                }
            }
            return new RecipeFiles(folder);
        } catch (Exception error) {
            throw new java.io.IOException(folder + " recipe storage schema=1 migration/load: " + error.getMessage(), error);
        }
    }
    private static void retireLegacy(Path data, Path folder) throws Exception {
        Map<String, String> hashes = new HashMap<>();
        Path marker = folder.resolve(".migration-v1");
        if (Files.isRegularFile(marker)) for (String line : Files.readAllLines(marker)) {
            int split = line.indexOf('=');if (split > 0) hashes.put(line.substring(0, split), line.substring(split + 1));
        }
        // Check every leftover before removing any: changed files are never silently discarded.
        for (String name : OLD) {
            Path file = data.resolve(name);
            if (Files.exists(file) && !hash(Files.readAllBytes(file)).equals(hashes.get(name)))
                throw new IllegalStateException(file + " conflicts with recipes/; keep one source of truth, old file preserved");
        }
        for (String name : OLD) Files.deleteIfExists(data.resolve(name));
    }
    private static String hash(byte[] bytes) throws Exception { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
}
