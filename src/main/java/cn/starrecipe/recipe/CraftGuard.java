package cn.starrecipe.recipe;

import cn.starrecipe.config.Texts;
import cn.starrecipe.storage.UnlockStore;
import org.bukkit.Keyed;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.Recipe;

public final class CraftGuard implements Listener {
    private final Catalog catalog;
    private final UnlockStore store;
    private final Texts texts;

    public CraftGuard(Catalog catalog, UnlockStore store, Texts texts) {
        this.catalog = catalog;
        this.store = store;
        this.texts = texts;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void preview(PrepareItemCraftEvent event) {
        if (ours(event.getRecipe()) && (!(event.getView().getPlayer() instanceof Player player)
                || !allowed(player, event.getRecipe()) || !matches(event.getRecipe(), event.getInventory().getMatrix()))) {
            event.getInventory().setResult(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void craft(CraftItemEvent event) {
        if (!ours(event.getRecipe()) || !(event.getWhoClicked() instanceof Player player)) return;
        boolean validMaterials = matches(event.getRecipe(), event.getInventory().getMatrix());
        if (!allowed(player, event.getRecipe()) || !validMaterials) {
            event.setCancelled(true);
            event.getInventory().setResult(null);
            player.sendMessage(texts.message(!player.hasPermission("starrecipe.use") ? "permission"
                    : !validMaterials ? "craft-material" : "craft-locked"));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void automate(CrafterCraftEvent event) {
        if (ours(event.getRecipe())) event.setCancelled(true);
    }

    private boolean allowed(Player player, Recipe recipe) {
        RecipeSpec spec = catalog.recipes().get(((Keyed) recipe).getKey().getKey());
        return spec != null && player.hasPermission("starrecipe.use") && store.unlocked(player.getUniqueId(), spec);
    }

    private boolean matches(Recipe recipe, org.bukkit.inventory.ItemStack[] matrix) {
        RecipeSpec spec = catalog.recipes().get(((Keyed) recipe).getKey().getKey());
        return spec != null && IngredientIdentity.matches(spec, matrix);
    }

    private static boolean ours(Recipe recipe) {
        return recipe instanceof Keyed keyed && keyed.getKey().getNamespace().equals("starrecipe");
    }
}
