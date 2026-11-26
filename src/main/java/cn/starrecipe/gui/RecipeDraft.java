package cn.starrecipe.gui;

import cn.starrecipe.recipe.*;
import java.util.*;
import org.bukkit.inventory.ItemStack;

/** Player-owned sample data, never real inventory contents. */
final class RecipeDraft {
    final String id = "gui_" + UUID.randomUUID().toString().replace("-", "");
    final ItemRef[] grid = new ItemRef[9];
    ItemStack sample, output;
    RecipeType type = RecipeType.SHAPED;
    int cookingTicks = 200;
    float experience;
    String pattern = "minecraft:sentry";

    RecipeSpec build(String category) {
        if (type == RecipeType.SMITHING_TRIM) {
            if (grid[1] == null) return null;
            output = grid[1].stack();
            if (!(output.getItemMeta() instanceof org.bukkit.inventory.meta.ArmorMeta)) return null;
        }
        if (output == null || output.getType().isAir() || output.getAmount() < 1
                || output.getAmount() > output.getMaxStackSize() || (type.smithing() && output.getAmount() != 1)) return null;
        List<ItemRef> ingredients = new ArrayList<>();
        Map<Character, ItemRef> symbols = new LinkedHashMap<>();
        List<String> shape = new ArrayList<>();
        if (type.crafting()) {
            for (int row = 0; row < 3; row++) {
                StringBuilder line = new StringBuilder();
                for (int c = 0; c < 3; c++) {
                    int pos = row * 3 + c; char symbol = (char) ('A' + pos);
                    line.append(grid[pos] == null ? ' ' : symbol);
                    if (grid[pos] != null) { ingredients.add(grid[pos]); symbols.put(symbol, grid[pos]); }
                }
                shape.add(line.toString());
            }
        } else {
            for (int pos = 0; pos < (type.smithing() ? 3 : 1); pos++) {
                if (grid[pos] == null) return null;
                ingredients.add(grid[pos]);
            }
        }
        if (ingredients.isEmpty()) return null;
        return new RecipeSpec(id, category, false, ItemRef.sample(output), output.getAmount(),
                type == RecipeType.SHAPED ? shape : List.of(),
                type == RecipeType.SHAPED ? symbols : Map.of(),
                type == RecipeType.SHAPED ? List.of() : ingredients, type, cookingTicks, experience,
                type == RecipeType.SMITHING_TRIM ? pattern : null);
    }
}
