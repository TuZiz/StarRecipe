package cn.starrecipe.command;

import cn.starrecipe.blueprint.Blueprints;
import cn.starrecipe.scheduling.PluginTasks;
import cn.starrecipe.config.Texts;
import cn.starrecipe.gui.RecipeBook;
import cn.starrecipe.recipe.Catalog;
import cn.starrecipe.recipe.RecipeSpec;
import cn.starrecipe.storage.StorageWorker;
import cn.starrecipe.storage.UnlockStore;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.RemoteConsoleCommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class RecipeCommand implements CommandExecutor, TabCompleter {
    private final PluginTasks tasks;
    private final Catalog catalog;
    private final UnlockStore store;
    private final StorageWorker worker;
    private final Texts texts;
    private final RecipeBook book;
    private final Blueprints blueprints;
    private final BooleanSupplier active;

    public RecipeCommand(PluginTasks tasks, Catalog catalog, UnlockStore store, StorageWorker worker,
                         Texts texts, RecipeBook book, Blueprints blueprints, BooleanSupplier active) {
        this.tasks = tasks;
        this.catalog = catalog;
        this.store = store;
        this.worker = worker;
        this.texts = texts;
        this.book = book;
        this.blueprints = blueprints;
        this.active = active;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!active.getAsBoolean()) {
            sender.sendMessage(texts.message("unavailable"));
            return true;
        }
        if (args.length == 0) {
            if (!(sender instanceof Player player)) sender.sendMessage(texts.message("player-only"));
            else if (!player.hasPermission("starrecipe.use")) player.sendMessage(texts.message("permission"));
            else book.open(player);
            return true;
        }
        if (!sender.hasPermission("starrecipe.admin")) {
            sender.sendMessage(texts.message("permission"));
            return true;
        }
        String action = args[0].toLowerCase(Locale.ROOT);
        if (action.equals("manage") && args.length == 1) {
            if (sender instanceof Player player) book.open(player);
            else sender.sendMessage(texts.message("player-only"));
            return true;
        }
        if (args.length != 3 || !List.of("lock", "unlock", "blueprint").contains(action)) {
            sender.sendMessage(texts.message("usage"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(texts.message("unknown-player"));
            return true;
        }
        RecipeSpec recipe = catalog.recipes().get(args[2]);
        if (recipe == null) {
            sender.sendMessage(texts.message("unknown-recipe"));
            return true;
        }
        if (sender instanceof RemoteConsoleCommandSender) sender.sendMessage(texts.message("queued"));
        if (action.equals("blueprint")) {
            tasks.player(target, () -> {
                if (!active.getAsBoolean() || !target.isOnline()) return;
                var leftovers = target.getInventory().addItem(blueprints.create(recipe));
                if (!leftovers.isEmpty()) {
                    reply(sender, "inventory-full", TagResolver.empty());
                    return;
                }
                reply(sender, "blueprint-given", parameters(args[1], recipe.id()));
            });
            return true;
        }
        var uuid = target.getUniqueId();
        worker.submit("Write unlocks.db player=" + uuid + " recipe=" + recipe.id(), () -> {
            store.set(uuid, recipe.id(), action.equals("unlock"));
            reply(sender, "saved", parameters(args[1], recipe.id()));
        }, () -> reply(sender, "save-error", TagResolver.empty()));
        return true;
    }

    private static TagResolver parameters(String player, String recipe) {
        return TagResolver.resolver(Placeholder.unparsed("player", player), Placeholder.unparsed("recipe", recipe));
    }

    private void reply(CommandSender sender, String key, TagResolver tags) {
        if (!active.getAsBoolean()) return;
        if (sender instanceof Player player) {
            tasks.player(player, () -> {
                if (active.getAsBoolean() && player.isOnline()) player.sendMessage(texts.message(key, tags));
            });
        } else {
            tasks.global(() -> {
                if (active.getAsBoolean()) {
                    CommandSender recipient = sender instanceof RemoteConsoleCommandSender ? Bukkit.getConsoleSender() : sender;
                    recipient.sendMessage(texts.message(key, tags));
                }
            });
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 0 || !sender.hasPermission("starrecipe.admin")) return List.of();
        List<String> candidates = switch (args.length) {
            case 1 -> List.of("manage", "lock", "unlock", "blueprint");
            case 2 -> List.of();
            case 3 -> catalog.recipes().keySet().stream().toList();
            default -> List.of();
        };
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        return candidates.stream().filter(value -> value.startsWith(prefix)).toList();
    }
}


