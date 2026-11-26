package cn.starrecipe.gui;

import cn.starrecipe.config.Texts;
import cn.starrecipe.recipe.Catalog;
import cn.starrecipe.recipe.RecipeChanges;
import cn.starrecipe.recipe.RecipeSpec;
import cn.starrecipe.recipe.ItemRef;
import cn.starrecipe.scheduling.PluginTasks;
import java.util.List;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

/** Player-owned, non-consuming sample menus. No real items are deposited in these inventories. */
public final class RecipeAdmin implements Listener {
    private final Catalog catalog;
    private final RecipeChanges changes;
    private final PluginTasks tasks;
    private final Texts texts;
    private final AdminLayouts layouts;
    private final java.util.function.Consumer<Player> book;
    private final java.util.function.BiConsumer<Player, String> detail;
    private final MenuLayout delete;

    public RecipeAdmin(Catalog catalog, RecipeChanges changes, PluginTasks tasks, Texts texts,
                       AdminLayouts layouts, java.util.function.Consumer<Player> book,
                       java.util.function.BiConsumer<Player, String> detail) {
        this.catalog = catalog;
        this.changes = changes;
        this.tasks = tasks;
        this.texts = texts;
        this.layouts = layouts;
        this.book = book;
        this.detail = detail;
        this.delete = layouts.delete();
    }

    public void create(Player player) {
        if (allowed(player)) display(player, new Screen(player, layouts.types(), 0, new RecipeDraft(), null));
    }

    public void confirmDelete(Player player, String id) {
        if (!allowed(player)) return;
        RecipeSpec recipe = catalog.recipes().get(id);
        if (recipe == null) { book.accept(player); return; }
        display(player, new Screen(player, delete, 0, new RecipeDraft(), recipe));
    }

    private boolean allowed(Player player) {
        if (player.hasPermission("starrecipe.admin")) return true;
        player.sendMessage(texts.message("permission"));
        return false;
    }

    private void display(Player player, Screen screen) {
        for (var slot : screen.layout.slots()) {
            String action = slot.action();
            if (action.equals("experience") && screen.draft.type == cn.starrecipe.recipe.RecipeType.CAMPFIRE) continue;
            ItemStack item = slot.material() == null ? null : new ItemStack(slot.material());
            RecipeSpec selected = screen.recipe;
            if (action.startsWith("ingredient-")) {
                ItemRef material = screen.draft.grid[Integer.parseInt(action.substring(11)) - 1];
                if (material == null) continue;
                item = material.stack();
            } else if (action.equals("result")) {
                item = selected == null ? (screen.draft.type == cn.starrecipe.recipe.RecipeType.SMITHING_TRIM && screen.draft.grid[1] != null ? screen.draft.grid[1].stack() : screen.draft.output) : selected.resultStack();
                if (item == null) continue;
                item = item.clone();
            }
            TagResolver[] tags = {
                Placeholder.unparsed("recipe", selected == null ? screen.draft.id : selected.id()),
                Placeholder.unparsed("page", Integer.toString(screen.page + 1)),
                Placeholder.unparsed("ticks", Integer.toString(screen.draft.cookingTicks)),
                Placeholder.unparsed("experience", String.format(java.util.Locale.ROOT, "%.1f", screen.draft.experience)),
                Placeholder.unparsed("pattern", screen.draft.pattern),
                Placeholder.component("type", texts.message(screen.draft.type.id())),
                Placeholder.component("state", texts.message("locked")),
                Placeholder.component("category", Texts.render(catalog.categories().get(category(screen.draft))))
            };
            if (item != null) screen.inventory.setItem(slot.index(), Texts.item(item,
                    slot.name() == null ? null : Texts.render(slot.name(), tags),
                    slot.lore().stream().map(line -> Texts.render(line, tags)).toList()));
        }
        player.openInventory(screen.inventory);
    }

    private String category(RecipeDraft draft) {
        return catalog.categories().keySet().iterator().next();
    }

    @EventHandler
    public void click(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder(false) instanceof Screen screen)) return;
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player) || event.isShiftClick()
                || (!event.isLeftClick() && !event.isRightClick())) return;
        if (!player.hasPermission("starrecipe.admin")) {
            player.sendMessage(texts.message("permission"));
            return;
        }
        int raw = event.getRawSlot();
        boolean right = event.isRightClick();
        ItemStack sample = event.getCurrentItem() == null ? null : event.getCurrentItem().clone();
        tasks.player(player, () -> {
            if (!player.isOnline() || !player.hasPermission("starrecipe.admin")
                    || player.getOpenInventory().getTopInventory().getHolder(false) != screen) return;
            if (raw >= screen.inventory.getSize()) {
                if (layouts.editors().containsValue(screen.layout) && sample != null && !sample.getType().isAir()) {
                    try {
                        ItemRef.sample(sample);
                        screen.draft.sample = sample;
                    } catch (IllegalArgumentException error) {
                        screen.draft.sample = null;
                        player.sendMessage(texts.message("editor-sample-unsupported"));
                    }
                }
                return;
            }
            var slot = screen.layout.slots().stream().filter(entry -> entry.index() == raw).findFirst().orElse(null);
            if (slot != null) act(player, screen, slot.action(), raw, right);
        });
    }

    private void act(Player player, Screen screen, String action, int slot, boolean right) {
        RecipeDraft draft = screen.draft;
        switch (action) {
            case "back" -> {
                if (screen.recipe == null) book.accept(player);
                else detail.accept(player, screen.recipe.id());
            }
            case "time" -> { draft.cookingTicks = Math.max(20, Math.min(72000, draft.cookingTicks + (right ? -20 : 20))); redraw(player, screen); }
            case "experience" -> { if (draft.type == cn.starrecipe.recipe.RecipeType.CAMPFIRE) return; draft.experience = Math.max(0, Math.min(1000, Math.round((draft.experience + (right ? -0.1f : 0.1f))*10)/10f)); redraw(player, screen); }
            case "pattern" -> {
                var patterns = org.bukkit.Registry.TRIM_PATTERN.stream().map(p -> p.getKey().toString()).sorted().toList();
                draft.pattern = patterns.get(Math.floorMod(patterns.indexOf(draft.pattern) + (right ? -1 : 1), patterns.size()));
                redraw(player, screen);
            }
            case "result" -> {
                if (!layouts.editors().containsValue(screen.layout)) return;
                if (draft.type == cn.starrecipe.recipe.RecipeType.SMITHING_TRIM) return;
                draft.output = right || draft.sample == null ? null : draft.sample.clone();
                redraw(player, screen);
            }
            case "save" -> {
                RecipeSpec recipe;
                try { recipe = draft.build(category(draft)); }
                catch (IllegalArgumentException error) { recipe = null; }
                if (recipe == null) player.sendMessage(texts.message("editor-device-invalid"));
                else save(player, recipe.id(), recipe);
            }
            case "delete" -> {
                if (screen.recipe == null) return;
                // A confirmation must still refer to the same catalog entry, not a replaced recipe.
                if (catalog.recipes().get(screen.recipe.id()) != screen.recipe) {
                    detail.accept(player, screen.recipe.id());
                    return;
                }
                save(player, screen.recipe.id(), null);
            }
            default -> {
                if (action.startsWith("select-")) {
                    draft.type = cn.starrecipe.recipe.RecipeType.parse(action.substring(7));
                    draft.cookingTicks = draft.type == cn.starrecipe.recipe.RecipeType.CAMPFIRE ? 600 : 200;
                    display(player, new Screen(player, layouts.editors().get(draft.type), 0, draft, null));
                    return;
                }
                if (!action.startsWith("ingredient-")) return;
                draft.grid[Integer.parseInt(action.substring(11)) - 1] =
                        right || draft.sample == null ? null : ItemRef.sample(draft.sample);
                redraw(player, screen);
            }
        }
    }

    private void redraw(Player player, Screen screen) {
        display(player, new Screen(player, screen.layout, screen.page, screen.draft, screen.recipe));
    }

    private void save(Player player, String id, RecipeSpec recipe) {
        player.closeInventory();
        player.sendMessage(texts.message("editor-saving"));
        changes.submit(id, recipe, message -> tasks.player(player, () -> {
            if (player.isOnline() && player.hasPermission("starrecipe.admin")) {
                player.sendMessage(texts.message(message, Placeholder.unparsed("recipe", id)));
            }
        }));
    }

    @EventHandler
    public void drag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof Screen) event.setCancelled(true);
    }

    private final class Screen implements InventoryHolder {
        private final MenuLayout layout;
        private final int page;
        private final RecipeDraft draft;
        private final RecipeSpec recipe;
        private final Inventory inventory;
        private Screen(Player player, MenuLayout layout, int page, RecipeDraft draft, RecipeSpec recipe) {
            this.layout = layout; this.page = page; this.draft = draft; this.recipe = recipe;
            inventory = Bukkit.createInventory(this, layout.size(), Texts.render(layout.title(),
                    Placeholder.component("type", texts.message(draft.type.id()))));
        }
        @Override public Inventory getInventory() { return inventory; }
    }
}
