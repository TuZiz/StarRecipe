package cn.starrecipe.gui;

import cn.starrecipe.config.Texts;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

/** Optional preview skin; native UI remains usable until the pack is installed and accepted. */
public record WorkbenchSkin(boolean enabled, String mainTitle, String detailTitle) {
    public static WorkbenchSkin parse(ConfigurationSection yaml) {
        if (!yaml.isBoolean("enabled") || !yaml.isString("main-title") || !yaml.isString("detail-title"))
            throw new IllegalArgumentException("workbench-skin.yml requires enabled/main-title/detail-title");
        return new WorkbenchSkin(yaml.getBoolean("enabled"), yaml.getString("main-title"), yaml.getString("detail-title"));
    }

    public boolean active(Player player, MenuLayout main, MenuLayout detail) {
        // This first skin has exact coordinates for the shipped 6-row list and 5-row detail.
        return enabled && player.hasResourcePack() && main.size() == 54 && detail.size() == 45;
    }

    public Component title(MenuLayout layout, boolean main, boolean active) {
        Component title = Texts.render(layout.title());
        return active ? Texts.render(main ? mainTitle : detailTitle, Placeholder.component("title", title)) : title;
    }
}
