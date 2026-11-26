package cn.starrecipe.gui;

import cn.starrecipe.config.Texts;
import cn.starrecipe.scheduling.PluginTasks;
import java.util.function.BooleanSupplier;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

/** Interaction runs in the clicked block's region; opening runs on the player's scheduler. */
public final class WorkbenchEntry implements Listener {
    private final PluginTasks tasks;
    private final cn.starrecipe.workbench.WorkbenchGui book;
    private final Texts texts;
    private final BooleanSupplier active;

    public WorkbenchEntry(PluginTasks tasks, cn.starrecipe.workbench.WorkbenchGui book, Texts texts, BooleanSupplier active) {
        this.tasks = tasks;
        this.book = book;
        this.texts = texts;
        this.active = active;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void interact(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null
                || event.getClickedBlock().getType() != Material.CRAFTING_TABLE) return;
        // Deny both hands so offhand processing cannot open the vanilla container or use an item.
        event.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
        event.setUseItemInHand(org.bukkit.event.Event.Result.DENY);
        if (event.getHand() != EquipmentSlot.HAND) return;
        var player = event.getPlayer();
        var location = event.getClickedBlock().getLocation();
        tasks.player(player, () -> {
            if (!player.isOnline() || !player.getWorld().equals(location.getWorld())
                    || player.getLocation().distanceSquared(location) > 64) return;
            if (!active.getAsBoolean()) player.sendMessage(texts.message("unavailable"));
            else if (!player.hasPermission("starrecipe.use")) player.sendMessage(texts.message("permission"));
            else book.open(player);
        });
    }
}
