package cn.starrecipe.workbench;

import cn.starrecipe.config.Texts;
import cn.starrecipe.integration.CraftEngineItems;
import cn.starrecipe.recipe.Catalog;
import cn.starrecipe.recipe.RecipeSpec;
import cn.starrecipe.storage.UnlockStore;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Player-thread reservation on copies: one complete recipe, or nothing moves. */
public final class WorkbenchAutoFill {
    public record Plan(ItemStack[] storage, ItemStack[] matrix) {}
    private final Catalog catalog;
    private final UnlockStore store;
    private final Texts texts;

    public WorkbenchAutoFill(Catalog catalog, UnlockStore store, Texts texts) {
        this.catalog = catalog; this.store = store; this.texts = texts;
    }

    public Plan prepare(Player player, String id) {
        if (!player.hasPermission("starrecipe.use")) return reject(player, "permission");
        RecipeSpec recipe = catalog.recipes().get(id);
        if (recipe == null) return reject(player, "unknown-recipe");
        if (!recipe.type().crafting()) return reject(player, "device-required");
        if (!store.unlocked(player.getUniqueId(), recipe)) return reject(player, "autofill-locked");
        if (!player.getItemOnCursor().getType().isAir()) return reject(player, "autofill-cursor");
        ItemStack[] storage = java.util.Arrays.stream(player.getInventory().getStorageContents())
                .map(item -> item == null ? null : item.clone()).toArray(ItemStack[]::new);
        ItemStack[] matrix = new ItemStack[9];
        for (int position = 0; position < 9; position++) {
            var ingredient = recipe.ingredient(position);
            if (ingredient == null) continue;
            var choice = ingredient.choice();
            int found = -1;
            for (int slot = 0; slot < storage.length; slot++) {
                var item = storage[slot];
                if (item == null || item.getAmount() <= 0 || !choice.test(item)) continue;
                if (ingredient.craftEngineId() == null && CraftEngineItems.id(item) != null) continue;
                found = slot;
                break;
            }
            if (found == -1) return reject(player, "autofill-missing");
            matrix[position] = storage[found].clone();
            matrix[position].setAmount(1);
            storage[found].setAmount(storage[found].getAmount() - 1);
            if (storage[found].getAmount() == 0) storage[found] = null;
        }
        return new Plan(storage, matrix);
    }

    private Plan reject(Player player, String message) {
        player.sendMessage(texts.message(message));
        return null;
    }
}
