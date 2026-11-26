package cn.starrecipe.workbench;

import cn.starrecipe.config.Texts;
import java.util.ArrayList;
import org.bukkit.inventory.ItemStack;

/** Player-thread atomic application; capacity is checked before consuming anything. */
public final class WorkbenchTransactions {
    private final WorkbenchRecipes recipes;
    private final Texts texts;

    public WorkbenchTransactions(WorkbenchRecipes recipes, Texts texts) {
        this.recipes = recipes;
        this.texts = texts;
    }

    public void craft(WorkbenchSession session, boolean shift) {
        var player = session.player;
        for (int attempt = 0; attempt < (shift ? 64 : 1); attempt++) {
            var result = recipes.evaluate(player, session.matrix());
            if (result == null) return;
            ItemStack output = result.getResult().clone();
            var additions = new ArrayList<>(result.getOverflowItems());
            ItemStack cursor = player.getItemOnCursor();
            if (shift) additions.add(output);
            else {
                if (!cursor.getType().isAir() && (!cursor.isSimilar(output)
                        || cursor.getAmount() + output.getAmount() > output.getMaxStackSize())) {
                    player.sendMessage(texts.message("workbench-cursor"));
                    return;
                }
                if (!cursor.getType().isAir()) output.setAmount(output.getAmount() + cursor.getAmount());
            }
            ItemStack[] storage = InventoryCapacity.add(player.getInventory().getStorageContents(), additions);
            if (storage == null) {
                if (attempt == 0) player.sendMessage(texts.message("workbench-full"));
                return;
            }
            session.matrix(result.getResultingMatrix());
            player.getInventory().setStorageContents(storage);
            if (!shift) player.setItemOnCursor(output);
        }
    }

    public void insert(WorkbenchSession session, int playerSlot) {
        var inventory = session.player.getInventory();
        ItemStack stack = inventory.getItem(playerSlot);
        if (stack == null || stack.getType().isAir()) return;
        int remaining = stack.getAmount();
        for (int slot : session.grid) {
            ItemStack target = session.inventory.getItem(slot);
            if (target == null || !target.isSimilar(stack)) continue;
            int moved = Math.min(remaining, Math.max(0, target.getMaxStackSize() - target.getAmount()));
            target = target.clone();
            target.setAmount(target.getAmount() + moved);
            session.inventory.setItem(slot, target);
            remaining -= moved;
        }
        for (int slot : session.grid) {
            if (remaining == 0) break;
            var target = session.inventory.getItem(slot);
            if (target != null && !target.getType().isAir()) continue;
            var inserted = stack.clone();
            int moved = Math.min(remaining, stack.getMaxStackSize());
            inserted.setAmount(moved);
            session.inventory.setItem(slot, inserted);
            remaining -= moved;
        }
        if (remaining == 0) inventory.setItem(playerSlot, null);
        else {
            stack = stack.clone();
            stack.setAmount(remaining);
            inventory.setItem(playerSlot, stack);
        }
    }

    /** Player-thread double-click collection; preview/buttons never enter the source set. */
    public void collect(WorkbenchSession session) {
        var player = session.player;
        ItemStack cursor = player.getItemOnCursor();
        if (cursor.getType().isAir() || cursor.getAmount() >= cursor.getMaxStackSize()) return;
        cursor = cursor.clone();
        var view = player.getOpenInventory();
        // Match vanilla preference: collect partial stacks before taking from full ones.
        for (int pass = 0; pass < 2; pass++) {
            for (int raw = 0; raw < view.countSlots() && cursor.getAmount() < cursor.getMaxStackSize(); raw++) {
                if (raw < session.inventory.getSize() && !session.grid.contains(raw)) continue;
                ItemStack source = view.getItem(raw);
                if (source == null || !source.isSimilar(cursor)
                        || (source.getAmount() < source.getMaxStackSize()) != (pass == 0)) continue;
                int moved = Math.min(source.getAmount(), cursor.getMaxStackSize() - cursor.getAmount());
                ItemStack remaining = source.clone();
                remaining.setAmount(source.getAmount() - moved);
                view.setItem(raw, remaining.getAmount() == 0 ? null : remaining);
                cursor.setAmount(cursor.getAmount() + moved);
            }
        }
        player.setItemOnCursor(cursor);
    }
}
