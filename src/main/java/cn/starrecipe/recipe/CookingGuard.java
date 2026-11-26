package cn.starrecipe.recipe;

import cn.starrecipe.config.Texts;
import cn.starrecipe.storage.UnlockStore;
import java.util.UUID;
import org.bukkit.NamespacedKey;
import org.bukkit.block.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockCookEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** Block-region cooking checks. Operator UUID/permission snapshot survives chunk/server reloads.
 * Unlocks are read from a thread-safe cache; no cross-region Player lookup occurs. */
public final class CookingGuard implements Listener {
    private final Catalog catalog;
    private final RecipeAccess access;
    private final UnlockStore store;
    private final Texts texts;
    private final NamespacedKey operator;
    public CookingGuard(JavaPlugin plugin,Catalog catalog,RecipeAccess access,UnlockStore store,Texts texts) {
        this.catalog=catalog;this.access=access;this.store=store;this.texts=texts;
        operator=new NamespacedKey(plugin,"cooking_operator");
    }
    @EventHandler(priority=EventPriority.MONITOR,ignoreCancelled=true)
    public void open(InventoryOpenEvent event) {
        if(event.getPlayer() instanceof Player player && event.getInventory().getHolder(false) instanceof Furnace furnace)
            remember(furnace,player);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void campfire(PlayerInteractEvent event) {
        if(event.getAction()!=Action.RIGHT_CLICK_BLOCK || event.getClickedBlock()==null
                || !(event.getClickedBlock().getState() instanceof Campfire campfire) || event.getItem()==null) return;
        Player player=event.getPlayer();
        boolean matches=catalog.recipes().values().stream().anyMatch(spec -> spec.type()==RecipeType.CAMPFIRE
                && RecipeAccess.identity(spec.ingredients().getFirst(),event.getItem()));
        if(!matches) return;
        boolean allowed=catalog.recipes().values().stream().anyMatch(spec -> spec.type()==RecipeType.CAMPFIRE
                && RecipeAccess.identity(spec.ingredients().getFirst(),event.getItem())
                && player.hasPermission("starrecipe.use") && store.unlocked(player.getUniqueId(),spec));
        if(!allowed) { event.setCancelled(true);player.sendMessage(texts.message("device-denied"));return; }
        remember(campfire,player);
    }
    private void remember(TileState block,Player player) {
        // Permission is checked on the player's owning region, never through a foreign Player.
        var pdc=block.getPersistentDataContainer();
        if(player.hasPermission("starrecipe.use")) pdc.set(operator,PersistentDataType.STRING,player.getUniqueId().toString());
        else pdc.remove(operator);
        block.update(false,false);
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void cooked(BlockCookEvent event) {
        var recipe=event.getRecipe();
        if(!access.ours(recipe)) return;
        var spec=access.spec(recipe);
        if(spec==null || !RecipeAccess.matches(spec,event.getSource()) || !(event.getBlock().getState() instanceof TileState state)) {
            event.setCancelled(true);return;
        }
        String id=state.getPersistentDataContainer().get(operator,PersistentDataType.STRING);
        boolean allowed=false;
        if(id!=null) {
            try { allowed=store.unlocked(UUID.fromString(id),spec); }
            catch(IllegalArgumentException error) { throw new IllegalStateException("Invalid StarRecipe cooking operator block="+event.getBlock().getLocation(),error); }
        }
        if(!allowed) event.setCancelled(true);
    }
}
