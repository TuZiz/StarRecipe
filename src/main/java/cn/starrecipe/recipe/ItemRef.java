package cn.starrecipe.recipe;

import cn.starrecipe.integration.CraftEngineItems;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;

/** Immutable persisted identity; parsing performs no CraftEngine/Bukkit registry access. */
public record ItemRef(Material material, String craftEngineId) {
    public ItemRef {
        if ((material == null) == (craftEngineId == null)) throw new IllegalArgumentException("Expected one item identity");
        if (material != null && (material == Material.AIR || material == Material.CAVE_AIR || material == Material.VOID_AIR)) throw new IllegalArgumentException("Invalid material " + material);
        if (craftEngineId != null && !craftEngineId.matches("[a-z0-9_.-]+:[a-z0-9_./-]+"))
            throw new IllegalArgumentException("Invalid CraftEngine ID " + craftEngineId);
    }

    public static ItemRef parse(String value) {
        if (value != null && value.startsWith("craftengine:")) return new ItemRef(null, value.substring(12));
        Material material = value == null ? null : Material.matchMaterial(value);
        if (material == null) throw new IllegalArgumentException("Unknown item reference " + value);
        return new ItemRef(material, null);
    }

    public static ItemRef sample(ItemStack stack) {
        String id = CraftEngineItems.id(stack);
        if (id != null) return new ItemRef(null, id);
        if (stack.hasItemMeta()) throw new IllegalArgumentException("Unsupported non-CraftEngine metadata");
        return new ItemRef(stack.getType(), null);
    }

    public String serialized() { return craftEngineId == null ? material.getKey().toString() : "craftengine:" + craftEngineId; }
    public ItemStack stack() {
        if (material != null && !material.isItem()) throw new IllegalArgumentException("Not an item: " + material);
        return craftEngineId == null ? new ItemStack(material) : CraftEngineItems.build(craftEngineId);
    }
    public RecipeChoice choice() {
        return craftEngineId == null ? new RecipeChoice.MaterialChoice(material) : new RecipeChoice.ExactChoice(stack());
    }
}

