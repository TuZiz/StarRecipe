package cn.starrecipe.recipe;

import cn.starrecipe.integration.CraftEngineItems;
import cn.starrecipe.storage.UnlockStore;
import org.bukkit.Keyed;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.Recipe;

/** No mutable player state retained; call player checks only on that player's thread. */
public final class RecipeAccess {
    private final Catalog catalog;
    private final UnlockStore store;
    public RecipeAccess(Catalog catalog, UnlockStore store) { this.catalog=catalog; this.store=store; }
    public boolean ours(Recipe recipe) { return recipe instanceof Keyed k && k.getKey().getNamespace().equals("starrecipe"); }
    public RecipeSpec spec(Recipe recipe) {
        return ours(recipe) ? catalog.recipes().get(((Keyed)recipe).getKey().getKey()) : null;
    }
    public boolean allowed(Player player, Recipe recipe, ItemStack... items) {
        if (!ours(recipe)) return true;
        var spec=spec(recipe);
        return spec!=null && player.hasPermission("starrecipe.use") && store.unlocked(player.getUniqueId(),spec) && matches(spec,items);
    }
    public static boolean identity(ItemRef expected, ItemStack actual) {
        if(actual==null || actual.getType().isAir()) return false;
        String id=CraftEngineItems.id(actual);
        return expected.craftEngineId()!=null ? expected.craftEngineId().equals(id) : id==null && expected.material()==actual.getType();
    }
    public static boolean matches(RecipeSpec spec, ItemStack... items) {
        if(items.length!=spec.ingredients().size()) return false;
        for(int i=0;i<items.length;i++) if(!identity(spec.ingredients().get(i),items[i])) return false;
        return true;
    }
}
