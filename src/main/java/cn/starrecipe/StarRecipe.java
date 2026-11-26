package cn.starrecipe;

import cn.starrecipe.blueprint.Blueprints;
import cn.starrecipe.scheduling.PluginTasks;
import cn.starrecipe.command.RecipeCommand;
import cn.starrecipe.config.Resources;
import cn.starrecipe.config.Texts;
import cn.starrecipe.gui.MenuLayout;
import cn.starrecipe.gui.RecipeBook;
import cn.starrecipe.gui.RecipeAdmin;
import cn.starrecipe.gui.WorkbenchEntry;
import cn.starrecipe.gui.WorkbenchSkin;
import cn.starrecipe.recipe.RecipeChanges;
import cn.starrecipe.recipe.RecipeFiles;
import cn.starrecipe.recipe.Catalog;
import cn.starrecipe.recipe.CraftGuard;
import cn.starrecipe.storage.StorageWorker;
import cn.starrecipe.storage.UnlockStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;

public final class StarRecipe extends JavaPlugin {
    private final List<NamespacedKey> registered = new ArrayList<>();
    private StorageWorker worker;
    private PluginTasks tasks;
    private UnlockStore store;
    private RecipeBook book;
    private cn.starrecipe.gui.AdminLayouts adminLayouts;
    private java.util.Map<cn.starrecipe.recipe.RecipeType, MenuLayout> deviceDetails;
    private RecipeFiles recipeFiles;
    private WorkbenchSkin workbenchSkin;
    private cn.starrecipe.config.PluginSettings settings;
    private cn.starrecipe.config.VanillaRecipeSettings vanillaRecipeSettings;
    private cn.starrecipe.recipe.VanillaRecipePolicy vanillaRecipes;
    private cn.starrecipe.workbench.WorkbenchView workbenchView;
    private cn.starrecipe.workbench.WorkbenchGui workbench;
    private volatile boolean active;
    private volatile boolean stopping;

    @Override
    public void onEnable() {
        worker = new StorageWorker(this);
        tasks = new PluginTasks(this);
        worker.submit("Initialize StarRecipe configuration/schema=1 and unlocks.db", () -> {
            settings = cn.starrecipe.config.PluginSettings.parse(Resources.load(this, "config.yml"));
            vanillaRecipeSettings = cn.starrecipe.config.VanillaRecipeSettings.parse(Resources.load(this, "vanilla-recipes.yml"));
            var language = cn.starrecipe.config.LanguageResources.load(this);
            Texts texts = new Texts(language);
            workbenchSkin = WorkbenchSkin.parse(Resources.load(this, "workbench-skin.yml"));
            workbenchView = cn.starrecipe.workbench.WorkbenchView.parse(cn.starrecipe.config.WorkbenchResources.load(this));
            cn.starrecipe.config.CookingMenuMigration.initialize(this);
            adminLayouts = cn.starrecipe.gui.AdminLayouts.load(this);
            recipeFiles = cn.starrecipe.recipe.RecipeFolderMigration.initialize(this);
            Catalog catalog = recipeFiles.load();
            var mainYaml = cn.starrecipe.config.RecipeBookResources.load(this, "gui/main.yml");
            MenuLayout main = MenuLayout.parse(mainYaml, "gui/main.yml",
                    Set.of("decoration", "recipe", "previous", "next", "category", "page", "close", "admin-add"),
                    Set.of("recipe", "previous", "next", "close"));
            MenuLayout detail = MenuLayout.parse(cn.starrecipe.config.RecipeBookResources.load(this, "gui/detail.yml"), "gui/detail.yml",
                    Set.of("decoration", "result", "status", "back", "fill", "admin-delete", "ingredient-1", "ingredient-2",
                            "ingredient-3", "ingredient-4", "ingredient-5", "ingredient-6", "ingredient-7",
                            "ingredient-8", "ingredient-9"), Set.of("result", "back", "fill", "ingredient-1"));
            String all = mainYaml.getString("all-categories");
            deviceDetails = cn.starrecipe.gui.DeviceDetails.load(this, detail);
            String emptyId = mainYaml.getString("empty-material", "");
            Material empty = Material.matchMaterial(emptyId);
            MenuLayout.require(all != null, "gui/main.yml", mainYaml, "all-categories");
            MenuLayout.require(empty != null && empty.isItem() && !empty.isAir(),
                    "gui/main.yml", mainYaml, "empty-material");
            UnlockStore store = new UnlockStore(getDataFolder().toPath().resolve("unlocks.db"));
            store.initialize();
            if (stopping) return;
            tasks.global(() -> {
                if (!stopping && isEnabled()) install(catalog, store, texts, main, detail, all, empty);
            });
        }, this::failStartup);
    }

    // Recipe registration and listener/command assembly belong to the global region.
    private void install(Catalog catalog, UnlockStore store, Texts texts, MenuLayout main,
                         MenuLayout detail, String all, Material empty) {
        try {
            this.store = store;
            for (var recipe : catalog.recipes().values()) {
                NamespacedKey key = new NamespacedKey(this, recipe.id());
                if (Bukkit.getRecipe(key) != null || !Bukkit.addRecipe(recipe.nativeRecipe(key), false)) {
                    throw new IllegalStateException("Cannot register recipes.yml recipes." + recipe.id());
                }
                registered.add(key);
            }
            vanillaRecipes = new cn.starrecipe.recipe.VanillaRecipePolicy(this, tasks, settings.vanillaRecipesEnabled(), vanillaRecipeSettings);
            vanillaRecipes.apply();
            Bukkit.getPluginManager().registerEvents(vanillaRecipes, this);
            RecipeChanges changes = new RecipeChanges(this, catalog, recipeFiles, tasks, worker, registered);
            RecipeAdmin admin = new RecipeAdmin(catalog, changes, tasks, texts, adminLayouts,
                    player -> book.open(player), (player, id) -> book.openDetail(player, id));
            book = new RecipeBook(tasks, catalog, store, texts, main, detail, all, empty, workbenchSkin,
                    (player, id) -> workbench.fill(player, id), deviceDetails, admin, player -> workbench.open(player));
            Blueprints blueprints = new Blueprints(this, catalog, store, worker, texts, tasks);
            Bukkit.getPluginManager().registerEvents(book, this);
            workbench = new cn.starrecipe.workbench.WorkbenchGui(this, tasks, book, texts, workbenchView,
                    new cn.starrecipe.workbench.WorkbenchRecipes(catalog, store),
                    new cn.starrecipe.workbench.WorkbenchAutoFill(catalog, store, texts));
            Bukkit.getPluginManager().registerEvents(workbench, this);
            Bukkit.getPluginManager().registerEvents(new WorkbenchEntry(tasks, workbench, texts, () -> active), this);
            Bukkit.getPluginManager().registerEvents(blueprints, this);
            Bukkit.getPluginManager().registerEvents(new CraftGuard(catalog, store, texts), this);
            var access = new cn.starrecipe.recipe.RecipeAccess(catalog, store);
            Bukkit.getPluginManager().registerEvents(new cn.starrecipe.recipe.DeviceCraftGuard(access, texts), this);
            Bukkit.getPluginManager().registerEvents(new cn.starrecipe.recipe.CookingGuard(this, catalog, access, store, texts), this);
            Bukkit.getPluginManager().registerEvents(admin, this);
            RecipeCommand commands = new RecipeCommand(tasks, catalog, store, worker, texts, book, blueprints, () -> active);
            var command = getCommand("starrecipe");
            if (command == null) throw new IllegalStateException("plugin.yml commands.starrecipe is missing");
            command.setExecutor(commands);
            command.setTabCompleter(commands);
            active = true;
            getLogger().info("StarRecipe " + getPluginMeta().getVersion() + " enabled; platform=" + Bukkit.getName()
                    + "; Minecraft=" + Bukkit.getMinecraftVersion() + "; Java=" + Runtime.version()
                    + "; PaperAPI=1.21.11; SQLite=3.53.2.0; schema=1; recipes=" + registered.size()
                    + "; vanilla-recipes-enabled=" + settings.vanillaRecipesEnabled()
                    + "; disabled-vanilla-results=" + vanillaRecipeSettings.disabledResults());
        } catch (Exception | LinkageError error) {
            getLogger().log(Level.SEVERE, "StarRecipe installation failed", error);
            Bukkit.getPluginManager().disablePlugin(this);
        }
    }

    private void failStartup() {
        tasks.global(() -> Bukkit.getPluginManager().disablePlugin(this));
    }

    @Override
    public void onDisable() {
        stopping = true;
        active = false;
        if (workbench != null) workbench.close();
        HandlerList.unregisterAll(this);
        if (tasks != null) tasks.close();
        Bukkit.getGlobalRegionScheduler().cancelTasks(this);
        Bukkit.getAsyncScheduler().cancelTasks(this);
        registered.forEach(key -> Bukkit.removeRecipe(key, false));
        registered.clear();
        if (vanillaRecipes != null) vanillaRecipes.close();
        if (worker != null) worker.close();
        if (store != null) store.close();
        if (book != null) book.close();
    }
}



