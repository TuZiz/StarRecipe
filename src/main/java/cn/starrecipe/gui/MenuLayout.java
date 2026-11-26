package cn.starrecipe.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

public record MenuLayout(String title, List<Slot> slots, int size, String skinId, String skinTitle, boolean skinMatches, String fillItemModel) {
    public record Slot(int index, String action, Material material, String name, List<String> lore) {}

    public static MenuLayout parse(ConfigurationSection yaml, String file, Set<String> actions) {
        return parse(yaml, file, actions, actions);
    }

    public static MenuLayout parse(ConfigurationSection yaml, String file, Set<String> actions, Set<String> required) {
        List<String> shape = yaml.getStringList("shape");
        require(shape.size() >= 1 && shape.size() <= 6 && shape.stream().allMatch(row -> row.length() == 9),
                file, yaml, "shape");
        require(yaml.isString("title"), file, yaml, "title");
        List<Slot> slots = new ArrayList<>();
        String layout = String.join("", shape);
        for (int index = 0; index < layout.length(); index++) {
            char symbol = layout.charAt(index);
            if (symbol == ' ') continue;
            String path = "items." + symbol;
            require(yaml.isConfigurationSection(path), file, yaml, path);
            String action = yaml.getString(path + ".action", "decoration");
            require(actions.contains(action), file, yaml, path + ".action");
            String id = yaml.getString(path + ".material");
            Material material = id == null ? null : Material.matchMaterial(id);
            boolean dynamic = Set.of("recipe", "result").contains(action) || action.startsWith("ingredient-");
            require((id == null && dynamic) || (material != null && material.isItem() && !material.isAir()),
                    file, yaml, path + ".material");
            slots.add(new Slot(index, action, material, yaml.getString(path + ".name"), yaml.getStringList(path + ".lore")));
        }
        require(required.stream().filter(action -> !action.equals("decoration"))
                .allMatch(action -> slots.stream().anyMatch(slot -> slot.action().equals(action))), file, yaml, "shape");
        // Retain the full chest size when the final row contains empty cells.
        return new MenuLayout(yaml.getString("title"), List.copyOf(slots), layout.length(),
                yaml.getString("skin-id"), yaml.getString("skin-title"), shape.equals(yaml.getStringList("skin-shape")), yaml.getString("fill-item-model"));
    }

    public boolean skinned(org.bukkit.entity.Player player) {
        return skinMatches && skinId != null && skinTitle != null && player.hasResourcePack()
                && cn.starrecipe.integration.CraftEngineImages.loaded(skinId);
    }

    public net.kyori.adventure.text.Component displayTitle(org.bukkit.entity.Player player,
            net.kyori.adventure.text.minimessage.tag.resolver.TagResolver... tags) {
        var titleComponent = cn.starrecipe.config.Texts.render(title, tags);
        return skinned(player) ? cn.starrecipe.config.Texts.render(skinTitle,
                net.kyori.adventure.text.minimessage.tag.resolver.Placeholder.component("title", titleComponent)) : titleComponent;
    }

    public static void require(boolean valid, String file, ConfigurationSection yaml, String path) {
        if (!valid) throw new IllegalArgumentException(file + " " + path + "=" + yaml.get(path));
    }
}
