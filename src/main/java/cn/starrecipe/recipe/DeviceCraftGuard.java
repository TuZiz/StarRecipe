package cn.starrecipe.recipe;

import cn.starrecipe.config.Texts;
import io.papermc.paper.event.player.PlayerStonecutterRecipeSelectEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.view.StonecutterView;

/** Native smithing/stonecutting preview and take checks on the player's ownership thread. */
public final class DeviceCraftGuard implements Listener {
    private final RecipeAccess access;
    private final Texts texts;
    public DeviceCraftGuard(RecipeAccess access, Texts texts) { this.access=access;this.texts=texts; }

    @EventHandler(priority=EventPriority.HIGHEST)
    public void smithPreview(PrepareSmithingEvent event) {
        var inv=event.getInventory(); var recipe=inv.getRecipe();
        if(access.ours(recipe) && (!(event.getView().getPlayer() instanceof Player player)
                || !access.allowed(player,recipe,inv.getInputTemplate(),inv.getInputEquipment(),inv.getInputMineral()))) event.setResult(null);
        else if(access.ours(recipe)) {
            var spec=access.spec(recipe);
            if(spec.type()==RecipeType.SMITHING_TRANSFORM && spec.result().craftEngineId()!=null)
                event.setResult(SmithingOutput.customResult(spec,inv.getInputEquipment()));
        }
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void smithTake(SmithItemEvent event) {
        var inv=event.getInventory();var recipe=inv.getRecipe();
        if(event.getWhoClicked() instanceof Player player && !access.allowed(player,recipe,
                inv.getInputTemplate(),inv.getInputEquipment(),inv.getInputMineral())) {
            event.setCancelled(true);inv.setResult(null);player.sendMessage(texts.message("device-denied"));
        }
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void stoneSelect(PlayerStonecutterRecipeSelectEvent event) {
        if(!access.allowed(event.getPlayer(),event.getStonecuttingRecipe(),event.getStonecutterInventory().getInputItem())) {
            event.setCancelled(true);event.getStonecutterInventory().setResult(null);
            event.getPlayer().sendMessage(texts.message("device-denied"));
        }
    }
    @EventHandler(priority=EventPriority.HIGHEST,ignoreCancelled=true)
    public void stoneTake(InventoryClickEvent event) {
        if(!(event.getView() instanceof StonecutterView view) || event.getRawSlot()!=1
                || !(event.getWhoClicked() instanceof Player player)) return;
        int selected=view.getSelectedRecipeIndex();var recipes=view.getRecipes();
        if(selected<0 || selected>=recipes.size()) return;
        if(!access.allowed(player,recipes.get(selected),view.getTopInventory().getInputItem())) {
            event.setCancelled(true);view.getTopInventory().setResult(null);player.sendMessage(texts.message("device-denied"));
        }
    }
}
