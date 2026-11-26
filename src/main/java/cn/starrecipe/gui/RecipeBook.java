package cn.starrecipe.gui;

import cn.starrecipe.config.Texts;
import cn.starrecipe.scheduling.PluginTasks;
import cn.starrecipe.recipe.Catalog;
import cn.starrecipe.recipe.RecipeSpec;
import cn.starrecipe.storage.UnlockStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.BiConsumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

public final class RecipeBook implements Listener, AutoCloseable {
    private final PluginTasks tasks;
    private final Catalog catalog;
    private final UnlockStore store;
    private final Texts texts;
    private final MenuLayout main;
    private final MenuLayout detail;
    private final String all;
    private final Material empty;
    private final WorkbenchSkin skin;
    private final BiConsumer<Player, String> fill;
    private final Map<cn.starrecipe.recipe.RecipeType, MenuLayout> details;
    private final RecipeAdmin admin;
    private final Consumer<Player> workbench;
    private final Set<Menu> menus = ConcurrentHashMap.newKeySet();

    public RecipeBook(PluginTasks tasks, Catalog catalog, UnlockStore store, Texts texts,
                      MenuLayout main, MenuLayout detail, String all, Material empty, WorkbenchSkin skin,
                      BiConsumer<Player, String> fill, Map<cn.starrecipe.recipe.RecipeType, MenuLayout> details, RecipeAdmin admin, Consumer<Player> workbench) {
        this.tasks = tasks;
        this.catalog = catalog;
        this.store = store;
        this.texts = texts;
        this.main = main;
        this.detail = detail;
        this.all = all;
        this.empty = empty;
        this.skin = skin;
        this.fill = fill;
        this.details = details;
        this.admin = admin;
        this.workbench = workbench;
    }

    public void open(Player player) { list(player, 0, 0); }

    public void openDetail(Player player, String id) {
        RecipeSpec recipe = catalog.recipes().get(id);
        if (recipe == null) open(player);
        else showDetail(player, recipe, 0, 0);
    }

    private void list(Player player, int category, int page) {
        List<String> categories = new ArrayList<>(catalog.categories().keySet());
        String id = category == 0 ? null : categories.get(category - 1);
        List<RecipeSpec> recipes = catalog.recipes().values().stream()
                .filter(recipe -> id == null || recipe.category().equals(id)).toList();
        int capacity = (int) main.slots().stream().filter(slot -> slot.action().equals("recipe")).count();
        int pages = Math.max(1, (recipes.size() + capacity - 1) / capacity);
        int nextIndex = page * capacity;
        boolean skinned = main.skinned(player);
        Menu menu = new Menu(main, main.displayTitle(player), skinned);
        for (MenuLayout.Slot slot : main.slots()) {
            switch (slot.action()) {
                case "admin-add" -> {
                    if (player.hasPermission("starrecipe.admin")) {
                        menu.put(slot);
                        menu.clicks.put(slot.index(), right -> admin.create(player));
                    }
                }
                case "recipe" -> {
                    if (nextIndex < recipes.size()) {
                        RecipeSpec recipe = recipes.get(nextIndex++);
                        menu.put(slot, recipe.resultStack(), null, Placeholder.component("state", state(player, recipe)));
                        menu.clicks.put(slot.index(), right -> showDetail(player, recipe, category, page));
                    } else if (recipes.isEmpty() && nextIndex++ == 0) {
                        menu.inventory.setItem(slot.index(), Texts.item(new ItemStack(empty), texts.message("empty"), List.of()));
                    }
                }
                case "previous" -> {
                    if (page > 0) {
                        menu.put(slot);
                        menu.clicks.put(slot.index(), click -> list(player, category, page - 1));
                    }
                }
                case "next" -> {
                    if (page + 1 < pages) {
                        menu.put(slot);
                        menu.clicks.put(slot.index(), click -> list(player, category, page + 1));
                    }
                }
                case "category" -> {
                    menu.put(slot, new ItemStack(slot.material()), null,
                            Placeholder.component("category", Texts.render(id == null ? all : catalog.categories().get(id))));
                    menu.clicks.put(slot.index(), right -> list(player,
                            Math.floorMod(category + (right ? -1 : 1), categories.size() + 1), 0));
                }
                case "page" -> menu.put(slot, new ItemStack(slot.material()), null, Placeholder.component("page",
                        texts.message("page", Placeholder.unparsed("page", Integer.toString(page + 1)),
                                Placeholder.unparsed("pages", Integer.toString(pages)))));
                case "close" -> {
                    menu.put(slot);
                    menu.clicks.put(slot.index(), right -> workbench.accept(player));
                }
                default -> menu.put(slot);
            }
        }
        display(player, menu);
    }

    private void showDetail(Player player, RecipeSpec recipe, int category, int page) {
        MenuLayout selected = details.get(recipe.type());
        boolean skinned = selected.skinned(player);
        Menu menu = new Menu(selected, selected.displayTitle(player,
                Placeholder.component("state", state(player, recipe)),
                Placeholder.component("type", texts.message(recipe.type().id()))), skinned);
        int firstFill = selected.slots().stream().filter(s -> s.action().equals("fill")).mapToInt(MenuLayout.Slot::index).min().orElse(-1);
        for (MenuLayout.Slot slot : selected.slots()) {
            switch (slot.action()) {
                case "admin-delete" -> {
                    if (player.hasPermission("starrecipe.admin")) {
                        menu.put(slot);
                        menu.clicks.put(slot.index(), right -> admin.confirmDelete(player, recipe.id()));
                    }
                }
                case "result" -> {
                    menu.put(slot, recipe.resultStack(), null,
                            Placeholder.unparsed("amount", Integer.toString(recipe.amount())));
                }
                case "fill" -> {
                    if (!recipe.type().crafting()) break;
                    if (!skinned && slot.index() != firstFill) break;
                    ItemStack button = new ItemStack(slot.material());
                    if (skinned && selected.fillItemModel() != null)
                        button.setData(io.papermc.paper.datacomponent.DataComponentTypes.ITEM_MODEL,
                                net.kyori.adventure.key.Key.key(selected.fillItemModel()));
                    menu.put(slot, button, null,
                            Placeholder.component("state", state(player, recipe)));
                    menu.clicks.put(slot.index(), right -> fill.accept(player, recipe.id()));
                }
                case "status" -> menu.put(slot, new ItemStack(slot.material()), null,
                        Placeholder.component("state", state(player, recipe)),
                        Placeholder.component("type", texts.message(recipe.type().id())));
                case "station" -> menu.put(slot, new ItemStack(slot.material()), null,
                        Placeholder.component("type", texts.message(recipe.type().id())),
                        Placeholder.unparsed("ticks", Integer.toString(recipe.cookingTicks())),
                        Placeholder.unparsed("experience", Float.toString(recipe.experience())));
                case "back" -> {
                    menu.put(slot);
                    menu.clicks.put(slot.index(), click -> list(player, category, page));
                }
                case "decoration" -> menu.put(slot);
                default -> {
                    int position = Integer.parseInt(slot.action().substring("ingredient-".length())) - 1;
                    var material = recipe.ingredient(position);
                    if (material != null) menu.put(slot, material.stack(), null);
                }
            }
        }
        display(player, menu);
    }

    private void display(Player player, Menu menu) {
        menus.add(menu);
        player.openInventory(menu.inventory);
        if (player.getOpenInventory().getTopInventory().getHolder(false) != menu) {
            menu.clicks.clear();
            menus.remove(menu);
        }
    }

    private Component state(Player player, RecipeSpec recipe) {
        return texts.message(store.unlocked(player.getUniqueId(), recipe) ? "unlocked" : "locked");
    }

    @EventHandler
    public void click(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder(false) instanceof Menu menu)) return;
        event.setCancelled(true);
        Consumer<Boolean> action = menu.clicks.get(event.getRawSlot());
        if (action == null || !(event.getWhoClicked() instanceof Player player)
                || (!event.isLeftClick() && !event.isRightClick()) || event.isShiftClick()) return;
        boolean right = event.isRightClick();
        tasks.player(player, () -> {
            if (!player.isOnline() || player.getOpenInventory().getTopInventory().getHolder(false) != menu) return;
            if (player.hasPermission("starrecipe.use")) action.accept(right);
            else player.closeInventory();
        });
    }

    @EventHandler
    public void drag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof Menu) event.setCancelled(true);
    }

    @EventHandler
    public void closed(InventoryCloseEvent event) {
        if (event.getInventory().getHolder(false) instanceof Menu menu) {
            menu.clicks.clear();
            menus.remove(menu);
        }
    }

    @Override
    public void close() {
        menus.forEach(menu -> menu.clicks.clear());
        menus.clear();
    }

    private static final class Menu implements InventoryHolder {
        private final Inventory inventory;
        private final Map<Integer, Consumer<Boolean>> clicks = new ConcurrentHashMap<>();
        private final boolean skinned;

        private Menu(MenuLayout layout, Component title, boolean skinned) {
            this.skinned = skinned;
            inventory = Bukkit.createInventory(this, layout.size(), title);
        }

        private void put(MenuLayout.Slot slot) {
            if (skinned && slot.action().equals("decoration")) return;
            put(slot, new ItemStack(slot.material()), null);
        }

        private void put(MenuLayout.Slot slot, ItemStack stack, Component name, TagResolver... tags) {
            Component display = slot.name() == null ? name : Texts.render(slot.name(), tags);
            List<Component> lore = slot.lore().stream().map(line -> Texts.render(line, tags)).toList();
            inventory.setItem(slot.index(), Texts.item(stack, display, lore));
        }

        @Override
        public Inventory getInventory() { return inventory; }
    }
}

