package cn.starrecipe.config;

import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

public final class Texts {
    private final YamlConfiguration language;

    public Texts(YamlConfiguration language) {
        this.language = language;
        for (String key : ("permission player-only loading unavailable usage unknown-player unknown-recipe "
                + "locked unlocked shaped shapeless empty page craft-locked saved save-error blueprint-name "
                + "blueprint-lore blueprint-given blueprint-learned blueprint-known blueprint-spent inventory-full queued").split(" ")) {
            if (!language.isString(key)) throw new IllegalArgumentException("lang/zh_CN.yml " + key + "=" + language.get(key));
        }
    }

    public Component message(String key, TagResolver... tags) {
        return render(language.getString(key), tags);
    }

    public static Component render(String template, TagResolver... tags) {
        return MiniMessage.miniMessage().deserialize(template, tags);
    }

    public static ItemStack item(ItemStack item, Component name, List<Component> lore) {
        item.editMeta(meta -> {
            if (name != null) meta.displayName(itemText(name));
            if (!lore.isEmpty()) meta.lore(lore.stream().map(Texts::itemText).toList());
        });
        return item;
    }

    public static Component itemText(Component component) {
        return component.children(component.children().stream().map(Texts::itemText).toList())
                .decoration(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }
}

