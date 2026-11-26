package cn.starrecipe.recipe;

import cn.starrecipe.integration.CraftEngineItems;
import java.util.HashMap;
import java.util.Map;
import org.bukkit.inventory.ItemStack;

/** Native matching checks positions/components; this closes MaterialChoice's custom-item loophole. */
public final class IngredientIdentity {
    private IngredientIdentity() {}

    public static boolean matches(RecipeSpec spec, ItemStack[] matrix) {
        Map<String, Integer> expected = new HashMap<>();
        if (spec.shaped()) {
            for (String row : spec.shape()) for (char symbol : row.toCharArray()) {
                ItemRef item = spec.symbols().get(symbol);
                if (item != null) expected.merge(item.serialized(), 1, Integer::sum);
            }
        } else spec.ingredients().forEach(item -> expected.merge(item.serialized(), 1, Integer::sum));
        Map<String, Integer> actual = new HashMap<>();
        for (ItemStack item : matrix) {
            if (item == null || item.getType().isAir()) continue;
            String id = CraftEngineItems.id(item);
            String key = id == null ? item.getType().getKey().toString() : "craftengine:" + id;
            actual.merge(key, 1, Integer::sum);
        }
        return expected.equals(actual);
    }
}
