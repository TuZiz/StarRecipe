package cn.starrecipe.recipe;

import java.nio.file.*;
import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;

/** Owns folder IO and recipe-to-file locations on the storage worker. */
public final class RecipeFiles {
    private final Path directory;
    private Map<String, Path> locations = Map.of();
    public RecipeFiles(Path directory) { this.directory = directory; }

    public Catalog load() throws Exception {
        Map<Path, YamlConfiguration> documents = new LinkedHashMap<>();
        try (var paths = Files.list(directory)) {
            for (Path file : paths.filter(Files::isRegularFile).filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".yml")).sorted().toList())
                documents.put(file, RecipeDocument.parse(Files.readString(file), file.toString()));
        }
        Map<String, String> categories = new LinkedHashMap<>();
        Map<String, Path> categoryFiles = new LinkedHashMap<>();
        for (var document : documents.entrySet()) {
            var yaml = document.getValue();
            var section = yaml.getConfigurationSection("categories");
            if (yaml.contains("categories") && section == null) throw new IllegalArgumentException(document.getKey() + " categories must be a mapping");
            if (section == null) continue;
            for (String id : section.getKeys(false)) {
                if (!id.matches("[a-z0-9_-]+") || !section.isString(id)) throw new IllegalArgumentException(document.getKey() + " categories." + id + "=" + section.get(id));
                String name = section.getString(id);
                if (categories.containsKey(id) && !categories.get(id).equals(name))
                    throw new IllegalArgumentException("Conflicting categories." + id + ": " + categoryFiles.get(id) + " and " + document.getKey());
                categories.putIfAbsent(id, name);categoryFiles.putIfAbsent(id, document.getKey());
            }
        }
        if (categories.isEmpty()) throw new IllegalArgumentException(directory + " categories is empty; define categories in at least one .yml file");
        Map<String, RecipeSpec> recipes = new LinkedHashMap<>();
        Map<String, Path> owners = new LinkedHashMap<>();
        for (var document : documents.entrySet()) {
            var yaml = document.getValue();var entries = yaml.getConfigurationSection("recipes");
            if (yaml.contains("recipes") && entries == null) throw new IllegalArgumentException(document.getKey() + " recipes must be a mapping");
            if (entries == null) continue;
            var combined = new YamlConfiguration();categories.forEach((id, name) -> combined.set("categories." + id, name));
            combined.set("recipes", entries);
            var parsed = Catalog.parse(combined, document.getKey().toString());
            for (var recipe : parsed.recipes().entrySet()) {
                Path previous = owners.putIfAbsent(recipe.getKey(), document.getKey());
                if (previous != null) throw new IllegalArgumentException("Duplicate recipes." + recipe.getKey() + ": " + previous + " and " + document.getKey());
                recipes.put(recipe.getKey(), recipe.getValue());
            }
        }
        locations = Map.copyOf(owners);
        return new Catalog(Collections.unmodifiableMap(categories), recipes);
    }

    public void save(String id, RecipeSpec recipe) throws Exception {
        if (!id.matches("[a-z0-9_-]+") || recipe != null && !id.equals(recipe.id())) throw new IllegalArgumentException("Invalid recipe id=" + id);
        Path file = locations.get(id);
        if (file == null && recipe == null) return;
        if (file == null) file = directory.resolve("generated.yml");
        try {
            String source = Files.exists(file) ? Files.readString(file) : "# 游戏内新增的配方；每个文件可以配置多个配方。\nschema-version: 1\n";
            var yaml = RecipeDocument.parse(source, file.toString());
            if (locations.containsKey(id) && !yaml.isConfigurationSection("recipes." + id)) throw new IllegalStateException("recipes." + id + " changed on disk; restart after editing files");
            if (!locations.containsKey(id) && yaml.contains("recipes." + id)) throw new IllegalStateException("recipes." + id + " already exists on disk");
            String result = RecipeDocument.set(source, id, recipe == null ? null : RecipeDocument.render(recipe));
            RecipeDocument.write(file, result);
            var updated = new LinkedHashMap<>(locations);
            if (recipe == null) updated.remove(id);else updated.put(id, file);
            locations = Map.copyOf(updated);
        } catch (Exception error) { throw new java.io.IOException(file + " recipes." + id + ": " + error.getMessage(), error); }
    }
}
