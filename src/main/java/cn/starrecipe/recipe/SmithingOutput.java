package cn.starrecipe.recipe;

import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.inventory.ItemStack;

/** Keep custom result identity while carrying player equipment state to the new item. */
final class SmithingOutput {
    private SmithingOutput() {}
    static ItemStack customResult(RecipeSpec spec, ItemStack base) {
        ItemStack result=spec.resultStack();
        var equipment=java.util.Set.of(DataComponentTypes.ENCHANTMENTS,DataComponentTypes.STORED_ENCHANTMENTS,
                DataComponentTypes.DAMAGE,DataComponentTypes.REPAIR_COST,DataComponentTypes.CUSTOM_NAME,DataComponentTypes.TRIM);
        result.copyDataFrom(base,equipment::contains);
        // CE's own PDC values on the output win over inherited input values.
        result.editMeta(meta -> base.getItemMeta().getPersistentDataContainer().copyTo(meta.getPersistentDataContainer(),false));
        return result;
    }
}
