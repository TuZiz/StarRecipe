package cn.starrecipe.gui;

import cn.starrecipe.config.Resources;
import cn.starrecipe.config.TypedGuiResources;
import cn.starrecipe.recipe.RecipeType;
import java.util.*;
import org.bukkit.plugin.java.JavaPlugin;

/** Immutable layout bundle, parsed on the startup IO worker. */
public record AdminLayouts(MenuLayout types, MenuLayout delete,
                           Map<RecipeType, MenuLayout> editors) {
    public static AdminLayouts load(JavaPlugin plugin) throws Exception {
        var delete = MenuLayout.parse(TypedGuiResources.load(plugin, "gui/delete.yml"), "gui/delete.yml",
                Set.of("decoration", "delete", "result", "back"));
        Set<String> types = new HashSet<>(Set.of("decoration", "back"));
        for (var type : RecipeType.values()) types.add("select-" + type.id());
        var chooser = MenuLayout.parse(Resources.load(plugin, "gui/types.yml"), "gui/types.yml", types);
        Map<RecipeType, MenuLayout> editors = new EnumMap<>(RecipeType.class);
        Set<String> actions = new HashSet<>(Set.of("decoration", "result", "save", "back", "help", "time", "experience", "pattern"));
        for (int i=1;i<=9;i++) actions.add("ingredient-" + i);
        for (var type : RecipeType.values()) {
            String file = type.crafting() ? "gui/editor.yml" : type.cooking() ? "gui/editor-cooking.yml" : "gui/editor-" + type.id() + ".yml";
            var yaml = type.cooking() ? cn.starrecipe.config.CookingMenus.load(plugin, "editor", type) : type.crafting() ? TypedGuiResources.load(plugin, file) : Resources.load(plugin, file);
            editors.put(type, MenuLayout.parse(yaml, file, actions, Set.of("save", "back", "result", "ingredient-1")));
        }
        return new AdminLayouts(chooser, delete, Map.copyOf(editors));
    }
}
