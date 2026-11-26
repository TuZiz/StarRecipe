package cn.starrecipe.workbench;

import cn.starrecipe.recipe.Catalog;
import cn.starrecipe.recipe.IngredientIdentity;
import cn.starrecipe.storage.UnlockStore;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemCraftResult;
import org.bukkit.inventory.ItemStack;

/** Player-thread recipe evaluation on cloned input; never mutates the real grid. */
public final class WorkbenchRecipes {
    private final Catalog catalog;
    private final UnlockStore store;

    public WorkbenchRecipes(Catalog catalog, UnlockStore store) {
        this.catalog = catalog;
        this.store = store;
    }

    public ItemCraftResult evaluate(Player player, ItemStack[] matrix) {
        if (!player.hasPermission("starrecipe.use")) return null;
        var recipe = Bukkit.getCraftingRecipe(matrix, player.getWorld());
        if (!(recipe instanceof Keyed keyed)) return null;
        String namespace = keyed.getKey().getNamespace();
        if (namespace.equals("starrecipe")) {
            var spec = catalog.recipes().get(keyed.getKey().getKey());
            if (spec == null || !store.unlocked(player.getUniqueId(), spec) || !IngredientIdentity.matches(spec, matrix)) return null;
        } else if (!namespace.equals("minecraft")) {
            // Other plugins may rely on their own CraftItemEvent transactions; do not bypass those.
            return null;
        } else {
            // Keep CraftEngine items out of vanilla MaterialChoice recipes.
            for (var item : matrix) if (item != null && !item.getType().isAir()
                    && cn.starrecipe.integration.CraftEngineItems.id(item) != null) return null;
        }
        ItemStack[] copy = java.util.Arrays.stream(matrix).map(item -> item == null ? null : item.clone()).toArray(ItemStack[]::new);
        ItemCraftResult result = Bukkit.getServer().craftItemResult(copy, player.getWorld(), player);
        return result == null || result.getResult() == null || result.getResult().getType().isAir() ? null : result;
    }
}
