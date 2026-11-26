package cn.starrecipe.recipe;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;

public final class Catalog {
    private final Map<String, String> categories;
    private volatile Map<String, RecipeSpec> recipes;
    public Catalog(Map<String, String> categories, Map<String, RecipeSpec> recipes) {
        this.categories = categories;
        replace(recipes);
    }
    public Map<String, String> categories() { return categories; }
    public Map<String, RecipeSpec> recipes() { return recipes; }
    public void replace(Map<String, RecipeSpec> recipes) {
        this.recipes = Collections.unmodifiableMap(new LinkedHashMap<>(recipes));
    }
    public static Catalog parse(ConfigurationSection yaml) {
        return parse(yaml, "recipes.yml");
    }
    public static Catalog parse(ConfigurationSection yaml, String source) {
        try { return parseContents(yaml); }
        catch (RuntimeException error) {
            throw new IllegalArgumentException(source + ": " + error.getMessage().replace("recipes.yml ", ""), error);
        }
    }
    private static Catalog parseContents(ConfigurationSection yaml) {
        Map<String, String> categories = new LinkedHashMap<>();
        ConfigurationSection categorySection = section(yaml, "categories");
        for (String id : categorySection.getKeys(false)) {
            check(id.matches("[a-z0-9_-]+") && categorySection.isString(id), categorySection, id);
            categories.put(id, categorySection.getString(id));
        }
        Map<String, RecipeSpec> recipes = new LinkedHashMap<>();
        ConfigurationSection recipeSection = section(yaml, "recipes");
        for (String id : recipeSection.getKeys(false)) {
            check(id.matches("[a-z0-9_-]+"), recipeSection, id);
            ConfigurationSection entry = section(recipeSection, id);
            String category = entry.getString("category");
            check(categories.containsKey(category), entry, "category");
            check(entry.isBoolean("default-unlocked"), entry, "default-unlocked");
            ConfigurationSection output = section(entry, "result");
            ItemRef result = material(output, "material");
            int amount = output.getInt("amount");
            check(output.isInt("amount") && amount >= 1 && amount <= 99, output, "amount");
            String type = entry.getString("type", "");
            RecipeType recipeType;
            try { recipeType = RecipeType.parse(type); }
            catch (RuntimeException error) { throw new IllegalArgumentException("recipes.yml recipes." + id + ".type=" + type, error); }
            List<String> shape = List.of();
            Map<Character, ItemRef> symbols = new LinkedHashMap<>();
            List<ItemRef> ingredients = List.of();
            if (type.equals("shaped")) {
                shape = strings(entry, "shape");
                int width = shape.getFirst().length();
                check(width >= 1 && width <= 3 && shape.size() <= 3
                        && shape.stream().allMatch(row -> row.length() == width), entry, "shape");
                ConfigurationSection mappings = section(entry, "ingredients");
                for (String symbol : mappings.getKeys(false)) {
                    check(symbol.length() == 1 && !symbol.isBlank() && shape.stream().anyMatch(row -> row.contains(symbol)),
                            mappings, symbol);
                    symbols.put(symbol.charAt(0), material(mappings, symbol));
                }
                check(!symbols.isEmpty() && shape.stream().flatMapToInt(String::chars)
                        .allMatch(c -> c == ' ' || symbols.containsKey((char) c)), entry, "shape");
            } else {
                List<String> values = strings(entry, "ingredients");
                ingredients = values.stream().map(ItemRef::parse).toList();
                check(values.size() <= 9 && ingredients.size() == values.size(), entry, "ingredients");
                if (!recipeType.crafting()) check(values.size() == (recipeType.smithing() ? 3 : 1), entry, "ingredients");
            }
            int ticks = entry.getInt("cooking-ticks", recipeType == RecipeType.CAMPFIRE ? 600 : 200);
            double xp = entry.getDouble("experience", 0);
            check(!entry.contains("cooking-ticks") || entry.isInt("cooking-ticks"), entry, "cooking-ticks");
            check(!entry.contains("experience") || entry.isDouble("experience") || entry.isInt("experience"), entry, "experience");
            check(ticks >= 1 && ticks <= 72000, entry, "cooking-ticks");
            check(Double.isFinite(xp) && xp >= 0 && xp <= 1000, entry, "experience");
            recipes.put(id, new RecipeSpec(id, category, entry.getBoolean("default-unlocked"), result, amount,
                    List.copyOf(shape), Map.copyOf(symbols), ingredients, recipeType, ticks, (float) xp,
                    entry.getString("trim-pattern")));
        }
        return new Catalog(Collections.unmodifiableMap(categories), Collections.unmodifiableMap(recipes));
    }

    private static List<String> strings(ConfigurationSection section, String path) {
        List<?> raw = section.getList(path);
        check(raw != null && !raw.isEmpty() && raw.stream().allMatch(String.class::isInstance), section, path);
        return section.getStringList(path);
    }

    private static ConfigurationSection section(ConfigurationSection parent, String path) {
        check(parent.isConfigurationSection(path), parent, path);
        return parent.getConfigurationSection(path);
    }

    private static ItemRef material(ConfigurationSection section, String path) {
        try { return ItemRef.parse(section.getString(path)); }
        catch (IllegalArgumentException error) {
            throw new IllegalArgumentException("recipes.yml " + section.getCurrentPath() + "." + path
                    + "=" + section.get(path), error);
        }
    }

    private static void check(boolean valid, ConfigurationSection section, String path) {
        if (!valid) throw new IllegalArgumentException("recipes.yml " + section.getCurrentPath() + "."
                + path + "=" + section.get(path));
    }
}

