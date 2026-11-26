package cn.starrecipe.gui;

import cn.starrecipe.config.Resources;
import cn.starrecipe.recipe.RecipeType;
import java.util.*;
import org.bukkit.plugin.java.JavaPlugin;

public final class DeviceDetails {
    private DeviceDetails() {}
    public static Map<RecipeType, MenuLayout> load(JavaPlugin plugin, MenuLayout crafting) throws Exception {
        Map<RecipeType, MenuLayout> result = new EnumMap<>(RecipeType.class);
        for (var type : RecipeType.values()) {
            if (type.crafting()) { result.put(type, crafting); continue; }
            String file = type.cooking() ? "gui/detail-cooking.yml" : "gui/detail-" + type.id() + ".yml";
            result.put(type, MenuLayout.parse(type.cooking() ? cn.starrecipe.config.CookingMenus.load(plugin, "detail", type)
                    : cn.starrecipe.config.DeviceDetailResources.load(plugin, file), file,
                    Set.of("decoration","result","status","back","station","admin-delete","ingredient-1","ingredient-2","ingredient-3"),
                    Set.of("result","back","station","ingredient-1")));
        }
        return Map.copyOf(result);
    }
}
