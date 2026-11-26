package cn.starrecipe.recipe;

import java.util.List;
import java.util.Map;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;

public record RecipeSpec(String id, String category, boolean defaultUnlocked, ItemRef result, int amount,
                         List<String> shape, Map<Character, ItemRef> symbols, List<ItemRef> ingredients,
                         RecipeType type, int cookingTicks, float experience, String trimPattern) {
    public RecipeSpec(String id, String category, boolean unlocked, ItemRef result, int amount,
                      List<String> shape, Map<Character, ItemRef> symbols, List<ItemRef> ingredients) {
        this(id, category, unlocked, result, amount, shape, symbols, ingredients,
                shape.isEmpty() ? RecipeType.SHAPELESS : RecipeType.SHAPED, 200, 0, null);
    }
    public RecipeSpec {
        shape = List.copyOf(shape); symbols = Map.copyOf(symbols); ingredients = List.copyOf(ingredients);
        if (type != null && !type.cooking()) { cookingTicks = 200; experience = 0; }
        if (type == RecipeType.CAMPFIRE) experience = 0;
        if (type == null || amount < 1 || amount > 99 || cookingTicks < 1 || cookingTicks > 72000
                || !Float.isFinite(experience) || experience < 0 || experience > 1000)
            throw new IllegalArgumentException("Invalid recipe parameters: " + id);
        if (!type.crafting() && ingredients.size() != (type.smithing() ? 3 : 1))
            throw new IllegalArgumentException("Invalid ingredients for " + type + ": " + id);
        if (type == RecipeType.SMITHING_TRIM && (trimPattern == null || !trimPattern.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")))
            throw new IllegalArgumentException("Missing trim-pattern: " + id);
        if (type.smithing() && amount != 1) throw new IllegalArgumentException("Smithing output amount must be 1: " + id);
    }
    public boolean shaped() { return type == RecipeType.SHAPED; }
    public ItemStack resultStack() {
        ItemStack stack = result.stack();
        if (amount > stack.getMaxStackSize()) throw new IllegalArgumentException("Invalid result amount for " + id);
        stack.setAmount(amount);
        return stack;
    }

    public ItemRef ingredient(int slot) {
        if (!shaped()) return slot < ingredients.size() ? ingredients.get(slot) : null;
        int row = slot / 3;
        int column = slot % 3;
        return row < shape.size() && column < shape.get(row).length()
                ? symbols.get(shape.get(row).charAt(column)) : null;
    }

    public Recipe nativeRecipe(NamespacedKey key) {
        if (!type.crafting()) return NativeDeviceRecipes.create(this, key);
        if (shaped()) {
            ShapedRecipe recipe = new ShapedRecipe(key, resultStack()).shape(shape.toArray(String[]::new));
            symbols.forEach((symbol, item) -> recipe.setIngredient(symbol, item.choice()));
            return recipe;
        }
        ShapelessRecipe recipe = new ShapelessRecipe(key, resultStack());
        ingredients.forEach(item -> recipe.addIngredient(item.choice()));
        return recipe;
    }
}
