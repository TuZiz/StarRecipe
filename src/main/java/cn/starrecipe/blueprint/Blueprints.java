package cn.starrecipe.blueprint;

import cn.starrecipe.config.Texts;
import cn.starrecipe.scheduling.PluginTasks;
import cn.starrecipe.recipe.Catalog;
import cn.starrecipe.recipe.RecipeSpec;
import cn.starrecipe.storage.StorageWorker;
import cn.starrecipe.storage.UnlockStore;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class Blueprints implements Listener {
    private final PluginTasks tasks;
    private final Catalog catalog;
    private final UnlockStore store;
    private final StorageWorker worker;
    private final Texts texts;
    private final NamespacedKey recipeKey;
    private final NamespacedKey serialKey;

    public Blueprints(JavaPlugin plugin, Catalog catalog, UnlockStore store, StorageWorker worker, Texts texts, PluginTasks tasks) {
        this.tasks = tasks;
        this.catalog = catalog;
        this.store = store;
        this.worker = worker;
        this.texts = texts;
        recipeKey = new NamespacedKey(plugin, "blueprint_recipe");
        serialKey = new NamespacedKey(plugin, "blueprint_serial");
    }

    public ItemStack create(RecipeSpec recipe) {
        ItemStack item = Texts.item(new ItemStack(Material.PAPER), texts.message("blueprint-name",
                Placeholder.unparsed("recipe", recipe.id())), List.of(texts.message("blueprint-lore")));
        item.editPersistentDataContainer(data -> {
            data.set(recipeKey, PersistentDataType.STRING, recipe.id());
            data.set(serialKey, PersistentDataType.STRING, UUID.randomUUID().toString());
        });
        return item;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void use(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack item = event.getItem();
        if (item == null || item.getType() != Material.PAPER) return;
        String id = item.getPersistentDataContainer().get(recipeKey, PersistentDataType.STRING);
        String serial = serial(item);
        if (id == null || serial == null) return;
        event.setCancelled(true);
        if (event.getHand() != EquipmentSlot.HAND) return;
        Player player = event.getPlayer();
        if (!player.hasPermission("starrecipe.use")) {
            player.sendMessage(texts.message("permission"));
            return;
        }
        RecipeSpec recipe = catalog.recipes().get(id);
        if (recipe == null) {
            player.sendMessage(texts.message("unknown-recipe"));
            return;
        }
        UUID uuid = player.getUniqueId();
        worker.submit("Redeem unlocks.db player=" + uuid + " recipe=" + id + " blueprint=" + serial, () -> {
            UnlockStore.Redeem result = store.redeem(uuid, recipe, serial);
            onPlayer(player, () -> {
                if (result != UnlockStore.Redeem.KNOWN) removeSpent(player, serial);
                if (!player.hasPermission("starrecipe.use")) return;
                String key = switch (result) {
                    case LEARNED -> "blueprint-learned";
                    case KNOWN -> "blueprint-known";
                    case SPENT -> "blueprint-spent";
                };
                player.sendMessage(texts.message(key, Placeholder.unparsed("recipe", id)));
            });
        }, () -> onPlayer(player, () -> player.sendMessage(texts.message("save-error"))));
    }

    private String serial(ItemStack item) {
        return item.getPersistentDataContainer().get(serialKey, PersistentDataType.STRING);
    }

    private void removeSpent(Player player, String serial) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack != null && serial.equals(serial(stack))) {
                inventory.setItem(slot, null);
                return;
            }
        }
    }

    private void onPlayer(Player player, Runnable action) {
        tasks.player(player, () -> {
            if (player.isOnline()) action.run();
        });
    }
}

