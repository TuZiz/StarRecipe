package cn.starrecipe.workbench;

import java.util.List;
import org.bukkit.inventory.ItemStack;

/** Pure capacity plan: either every stack fits or the real inventory remains untouched. */
public final class InventoryCapacity {
    private InventoryCapacity() {}

    public static ItemStack[] add(ItemStack[] storage, List<ItemStack> incoming) {
        ItemStack[] plan = java.util.Arrays.stream(storage).map(item -> item == null ? null : item.clone()).toArray(ItemStack[]::new);
        for (var original : incoming) {
            if (original == null || original.getType().isAir()) continue;
            int remaining = original.getAmount();
            for (var slot : plan) {
                if (slot != null && slot.isSimilar(original)) {
                    int moved = Math.min(remaining, Math.max(0, slot.getMaxStackSize() - slot.getAmount()));
                    slot.setAmount(slot.getAmount() + moved);
                    remaining -= moved;
                }
            }
            for (int i = 0; i < plan.length && remaining > 0; i++) {
                if (plan[i] == null || plan[i].getType().isAir()) {
                    plan[i] = original.clone();
                    int moved = Math.min(remaining, original.getMaxStackSize());
                    plan[i].setAmount(moved);
                    remaining -= moved;
                }
            }
            if (remaining > 0) return null;
        }
        return plan;
    }
}
