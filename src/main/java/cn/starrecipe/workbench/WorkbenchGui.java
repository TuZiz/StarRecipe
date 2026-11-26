package cn.starrecipe.workbench;

import cn.starrecipe.config.Texts;
import cn.starrecipe.gui.RecipeBook;
import cn.starrecipe.scheduling.PluginTasks;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** Routes GUI events; input cells contain real items, the output is display-only until committed. */
public final class WorkbenchGui implements Listener, AutoCloseable {
    private final JavaPlugin plugin;
    private final PluginTasks tasks;
    private final RecipeBook book;
    private final Texts texts;
    private final WorkbenchView view;
    private final WorkbenchRecipes recipes;
    private final WorkbenchTransactions transactions;
    private final WorkbenchAutoFill autoFill;
    private final Map<UUID, WorkbenchSession> sessions = new ConcurrentHashMap<>();

    public WorkbenchGui(JavaPlugin plugin, PluginTasks tasks, RecipeBook book, Texts texts,
                        WorkbenchView view, WorkbenchRecipes recipes, WorkbenchAutoFill autoFill) {
        this.plugin = plugin;
        this.tasks = tasks;
        this.book = book;
        this.texts = texts;
        this.view = view;
        this.recipes = recipes;
        this.transactions = new WorkbenchTransactions(recipes, texts);
        this.autoFill = autoFill;
    }

    public void open(Player player) { openSession(player); }

    private WorkbenchSession openSession(Player player) {
        if (!player.hasPermission("starrecipe.use")) {
            player.sendMessage(texts.message("permission"));
            return null;
        }
        player.closeInventory();
        var session = view.create(player);
        sessions.put(player.getUniqueId(), session);
        player.openInventory(session.inventory);
        if (player.getOpenInventory().getTopInventory() != session.inventory) { dispose(session); return null; }
        return session;
    }

    /** Called from a recipe-book callback on the player's ownership thread. */
    public void fill(Player player, String recipeId) {
        if (autoFill.prepare(player, recipeId) == null) return;
        var session = openSession(player);
        if (session == null) return;
        // Open/close listeners may change inventory, permissions or recipes: reserve again afterwards.
        var plan = autoFill.prepare(player, recipeId);
        if (plan == null || session.released || player.getOpenInventory().getTopInventory() != session.inventory) return;
        player.getInventory().setStorageContents(plan.storage());
        session.matrix(plan.matrix());
        later(session, () -> {});
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void click(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder(false) instanceof WorkbenchSession session)) return;
        if (event.isCancelled()) return;
        if (session.released || !event.getWhoClicked().getUniqueId().equals(session.player.getUniqueId())) {
            event.setCancelled(true);
            return;
        }
        if (!session.player.hasPermission("starrecipe.use")) {
            event.setCancelled(true);
            tasks.player(session.player, session.player::closeInventory);
            return;
        }
        // Native collection scans the entire view, including the display-only output: use a real-slot whitelist.
        if (event.getClick() == ClickType.DOUBLE_CLICK) {
            event.setCancelled(true);
            int raw = event.getRawSlot();
            if (session.grid.contains(raw) || (raw >= session.inventory.getSize() && raw < event.getView().countSlots()))
                later(session, () -> transactions.collect(session));
            return;
        }
        if (event.getClick() == ClickType.MIDDLE) {
            event.setCancelled(true);
            return;
        }
        int raw = event.getRawSlot();
        if (raw == session.output) {
            event.setCancelled(true);
            if (event.isLeftClick() || event.isRightClick()) later(session, () -> transactions.craft(session, event.isShiftClick()));
            return;
        }
        if (raw >= session.inventory.getSize() && event.isShiftClick()) {
            event.setCancelled(true);
            int slot = event.getSlot();
            later(session, () -> transactions.insert(session, slot));
            return;
        }
        if (raw >= 0 && raw < session.inventory.getSize() && !session.grid.contains(raw)) {
            event.setCancelled(true);
            var element = view.layout().slots().stream().filter(slot -> slot.index() == raw).findFirst().orElse(null);
            if (element != null && element.action().equals("book") && (event.isLeftClick() || event.isRightClick()))
                later(session, () -> book.open(session.player));
            return;
        }
        later(session, () -> {});
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void drag(InventoryDragEvent event) {
        if (!(event.getView().getTopInventory().getHolder(false) instanceof WorkbenchSession session)) return;
        if (event.getRawSlots().stream().anyMatch(slot -> slot < session.inventory.getSize() && !session.grid.contains(slot))) {
            event.setCancelled(true);
            return;
        }
        if (!session.player.hasPermission("starrecipe.use") || session.released) event.setCancelled(true);
        else later(session, () -> {});
    }

    private void later(WorkbenchSession session, Runnable action) {
        tasks.player(session.player, () -> {
            if (session.released || !session.player.isOnline()
                    || session.player.getOpenInventory().getTopInventory() != session.inventory) return;
            if (!session.player.hasPermission("starrecipe.use")) { session.player.closeInventory(); return; }
            try {
                action.run();
                if (session.released) return;
                var result = recipes.evaluate(session.player, session.matrix());
                var slot = view.layout().slots().stream().filter(item -> item.index() == session.output).findFirst().orElseThrow();
                session.inventory.setItem(session.output, result == null ? null : view.item(slot, result.getResult().clone()));
            } catch (Exception error) {
                plugin.getLogger().log(java.util.logging.Level.SEVERE, "Workbench player=" + session.player.getUniqueId(), error);
                session.inventory.setItem(session.output, null);
                session.player.sendMessage(texts.message("workbench-error"));
                session.player.closeInventory();
            }
        });
    }

    private void dispose(WorkbenchSession session) {
        session.release();
        sessions.remove(session.player.getUniqueId(), session);
    }

    @EventHandler public void closed(InventoryCloseEvent event) {
        if (event.getInventory().getHolder(false) instanceof WorkbenchSession session) dispose(session);
    }

    @EventHandler public void quit(PlayerQuitEvent event) {
        var session = sessions.get(event.getPlayer().getUniqueId());
        if (session != null) dispose(session);
    }

    @EventHandler(priority = EventPriority.HIGHEST) public void death(PlayerDeathEvent event) {
        var session = sessions.remove(event.getEntity().getUniqueId());
        if (session == null) return;
        if (event.getKeepInventory()) session.release();
        else for (var item : session.drain()) if (item != null && !item.getType().isAir()) event.getDrops().add(item);
    }

    @Override public void close() {
        // Normal server stop disconnects players first, invoking quit/closed on their ownership threads.
        for (var session : sessions.values()) {
            if (Bukkit.isOwnedByCurrentRegion(session.player)) dispose(session);
            else plugin.getLogger().severe("Unsupported live Folia disable with active workbench player=" + session.player.getUniqueId()
                    + "; close player inventories before disabling StarRecipe");
        }
        sessions.clear();
    }
}
