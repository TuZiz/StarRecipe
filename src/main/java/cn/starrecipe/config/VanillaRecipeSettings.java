package cn.starrecipe.config;

import java.util.LinkedHashSet;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

/** Immutable result filter, parsed on the startup storage worker; registry validation is global-owned. */
public record VanillaRecipeSettings(Set<Material> disabledResults) {
    public VanillaRecipeSettings { disabledResults = Set.copyOf(disabledResults); }

    public static VanillaRecipeSettings parse(ConfigurationSection yaml) {
        ConfigurationSection section = yaml.getConfigurationSection("disabled-results");
        if (section == null) throw invalid("disabled-results", yaml.get("disabled-results"), "expected a mapping of minecraft item IDs to true/false");
        Set<Material> disabled = new LinkedHashSet<>();
        for (String id : section.getKeys(false)) {
            Object value = section.get(id);
            String path = "disabled-results." + id;
            if (!(value instanceof Boolean flag)) throw invalid(path, value, "expected true or false");
            if (!id.matches("minecraft:[a-z0-9_]+")) throw invalid(path, id, "expected minecraft:item_id");
            Material material = Material.getMaterial(id.substring("minecraft:".length()).toUpperCase(java.util.Locale.ROOT));
            if (material == null || Set.of(Material.AIR, Material.CAVE_AIR, Material.VOID_AIR).contains(material) || material.name().startsWith("LEGACY_")) throw invalid(path, id, "unknown or non-item material");
            // Even disabled=false entries must be valid material names to expose configuration typos.
            if (flag) disabled.add(material);
        }
        return new VanillaRecipeSettings(disabled);
    }

    /** Global-region installation: item registry access requires the server runtime. */
    public void validateItems() {
        for (Material material : disabledResults) if (!material.isItem())
            throw invalid("disabled-results.minecraft:" + material.name().toLowerCase(java.util.Locale.ROOT), true, "material has no item form");
    }

    private static IllegalArgumentException invalid(String path, Object value, String reason) {
        return new IllegalArgumentException("vanilla-recipes.yml " + path + "=" + value + " (" + reason + ")");
    }
}
