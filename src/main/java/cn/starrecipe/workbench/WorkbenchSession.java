package cn.starrecipe.workbench;

import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import net.kyori.adventure.text.Component;

/** All mutable session state belongs to this player's ownership thread. */
public final class WorkbenchSession implements InventoryHolder {
    final Player player;
    final List<Integer> grid;
    final int output;
    final Inventory inventory;
    boolean released;

    WorkbenchSession(Player player, List<Integer> grid, int output, int size, Component title) {
        this.player = player;
        this.grid = grid;
        this.output = output;
        inventory = Bukkit.createInventory(this, size, title);
    }

    ItemStack[] matrix() {
        return grid.stream().map(slot -> {
            ItemStack item = inventory.getItem(slot);
            return item == null ? null : item.clone();
        }).toArray(ItemStack[]::new);
    }

    void matrix(ItemStack[] items) {
        for (int i = 0; i < grid.size(); i++) inventory.setItem(grid.get(i), items[i]);
    }

    void release() {
        for (ItemStack item : drain()) {
            if (item == null || item.getType().isAir()) continue;
            player.getInventory().addItem(item).values().forEach(extra ->
                    player.getWorld().dropItemNaturally(player.getLocation(), extra));
        }
    }

    ItemStack[] drain() {
        if (released) return new ItemStack[0];
        released = true;
        ItemStack[] inputs = matrix();
        inventory.clear();
        return inputs;
    }

    @Override public Inventory getInventory() { return inventory; }
}
