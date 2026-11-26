package cn.starrecipe.workbench;

import cn.starrecipe.config.Texts;
import cn.starrecipe.gui.MenuLayout;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

public record WorkbenchView(MenuLayout layout, List<Integer> grid, int output, String skinTitle) {
    public static WorkbenchView parse(ConfigurationSection yaml) {
        Set<String> actions = new java.util.HashSet<>(Set.of("decoration", "book", "result"));
        for (int i = 1; i <= 9; i++) actions.add("ingredient-" + i);
        MenuLayout layout = MenuLayout.parse(yaml, "gui/workbench.yml", actions);
        List<Integer> grid = layout.slots().stream().filter(slot -> slot.action().startsWith("ingredient-"))
                .sorted(Comparator.comparingInt(slot -> Integer.parseInt(slot.action().substring(11))))
                .map(MenuLayout.Slot::index).toList();
        if (grid.size() != 9 || layout.slots().stream().filter(slot -> slot.action().equals("result")).count() != 1)
            throw new IllegalArgumentException("gui/workbench.yml requires 9 distinct ingredient slots and one result");
        for (int i = 1; i <= 9; i++) {
            String action = "ingredient-" + i;
            if (layout.slots().stream().filter(slot -> slot.action().equals(action)).count() != 1)
                throw new IllegalArgumentException("gui/workbench.yml requires exactly one " + action);
        }
        return new WorkbenchView(layout, grid, layout.slots().stream().filter(slot -> slot.action().equals("result"))
                .findFirst().orElseThrow().index(), yaml.getString("skin-title"));
    }

    boolean skinned(Player player) {
        if (skinTitle == null || !player.hasResourcePack() || layout.size() != 36 || !layout.skinMatches()
                || !"starrecipe:crafting_upper_v3".equals(layout.skinId())
                || !grid.equals(List.of(2,3,4,11,12,13,20,21,22)) || output != 16) return false;
        var books = layout.slots().stream().filter(slot -> slot.action().equals("book")).toList();
        if (books.size() != 1 || books.getFirst().index() != 9) return false;
        var ce = Bukkit.getPluginManager().getPlugin("CraftEngine");
        if (ce == null || !ce.isEnabled()) return false;
        try {
            Class<?> api = Class.forName("net.momirealms.craftengine.bukkit.api.CraftEngineImages", true, ce.getClass().getClassLoader());
            var images = (java.util.Map<?, ?>) api.getMethod("loadedImages").invoke(null);
            return images.keySet().stream().anyMatch(id -> id.toString().equals(layout.skinId()));
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("CraftEngine image API gui/workbench.yml skin-title", error);
        }
    }

    WorkbenchSession create(Player player) {
        boolean skin = skinned(player);
        var session = new WorkbenchSession(player, grid, output, layout.size(), Texts.render(skin ? skinTitle : layout.title()));
        for (var slot : layout.slots()) {
            if (slot.material() == null || (skin && slot.action().equals("decoration"))) continue;
            session.inventory.setItem(slot.index(), item(slot, new org.bukkit.inventory.ItemStack(slot.material())));
        }
        return session;
    }

    org.bukkit.inventory.ItemStack item(MenuLayout.Slot slot, org.bukkit.inventory.ItemStack stack) {
        return Texts.item(stack, slot.name() == null ? null : Texts.render(slot.name()),
                slot.lore().stream().map(Texts::render).toList());
    }
}
