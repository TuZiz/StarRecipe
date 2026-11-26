package cn.starrecipe.config;

import cn.starrecipe.recipe.RecipeType;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.bukkit.plugin.java.JavaPlugin;

/** Startup IO worker owns migration, byte-exact backups, atomic writes, and obsolete-file cleanup. */
public final class CookingMenuMigration {
    private CookingMenuMigration() {}
    public static void initialize(JavaPlugin plugin) throws Exception {
        Map<String, String> defaults = new LinkedHashMap<>();
        for (String kind : List.of("detail", "editor")) {
            String name = "gui/" + kind + "-cooking.yml";
            try (var stream = plugin.getResource(name)) {
                if (stream == null) throw new IOException("Missing " + name);
                defaults.put(kind, new String(stream.readAllBytes(), StandardCharsets.UTF_8));
            }
        }
        migrate(plugin.getDataFolder().toPath(), defaults);
    }

    public static void migrate(Path data, Map<String, String> defaults) throws Exception {
        Path gui = data.resolve("gui"), backup = data.resolve("backups/gui-cooking-v1");
        try {
            Files.createDirectories(gui);
            Map<String, String> outputs = new LinkedHashMap<>();
            Map<Path, byte[]> originals = new LinkedHashMap<>();
            for (String kind : List.of("detail", "editor")) {
                Map<RecipeType, String> sources = new LinkedHashMap<>();
                for (RecipeType type : RecipeType.values()) {
                    if (!type.cooking()) continue;
                    Path path = gui.resolve(kind + "-" + type.id() + ".yml");
                    if (!Files.exists(path)) continue;
                    byte[] bytes = Files.readAllBytes(path);
                    originals.put(path, bytes);
                    sources.put(type, new String(bytes, StandardCharsets.UTF_8));
                }
                Path target = gui.resolve(kind + "-cooking.yml");
                if (Files.exists(target)) {
                    String existing = Files.readString(target);
                    if (!sources.isEmpty() && !existing.startsWith(CookingMenuMerge.HEADER))
                        throw new IOException(target + " already exists alongside legacy files; consolidate manually to avoid overwriting either configuration");
                    // A previous interrupted migration may have written one or both targets.
                    if (!sources.isEmpty()) {
                        if (!Files.exists(backup.resolve(target.getFileName())))
                            throw new IOException(target + " lacks recovery snapshot; original files retained");
                        if (!Arrays.equals(Files.readAllBytes(target), Files.readAllBytes(backup.resolve(target.getFileName()))))
                            throw new IOException(target + " changed since interrupted migration; original files retained");
                    }
                    CookingMenuMerge.parse(existing);
                } else outputs.put(kind, CookingMenuMerge.merge(kind, defaults.get(kind), sources));
            }
            Path manage = gui.resolve("manage.yml");
            if (Files.exists(manage)) originals.put(manage, Files.readAllBytes(manage));
            // All planning/validation must succeed before any live file is changed.
            Files.createDirectories(backup);
            for (var entry : originals.entrySet()) backup(backup.resolve(entry.getKey().getFileName()), entry.getValue());
            for (var entry : outputs.entrySet()) {
                Path path = gui.resolve(entry.getKey() + "-cooking.yml");
                byte[] bytes = entry.getValue().getBytes(StandardCharsets.UTF_8);
                backup(backup.resolve(path.getFileName()), bytes);
                atomicWrite(path, bytes);
            }
            for (var entry : originals.entrySet()) {
                if (!Arrays.equals(Files.readAllBytes(entry.getKey()), entry.getValue()))
                    throw new IOException(entry.getKey() + " changed during migration; cleanup stopped");
                Files.delete(entry.getKey());
            }
        } catch (Exception error) {
            throw new IOException("gui cooking migration v1; backup=" + backup + ": " + error.getMessage(), error);
        }
    }

    private static void backup(Path path, byte[] bytes) throws IOException {
        if (Files.exists(path)) {
            if (!Arrays.equals(Files.readAllBytes(path), bytes)) throw new IOException(path + " backup conflicts with current source");
        } else Files.write(path, bytes, StandardOpenOption.CREATE_NEW);
    }
    private static void atomicWrite(Path target, byte[] bytes) throws IOException {
        Path temporary = Files.createTempFile(target.getParent(), "cooking-menu-", ".tmp");
        try {
            Files.write(temporary, bytes);
            try { Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException error) { Files.move(temporary, target); }
        } finally { Files.deleteIfExists(temporary); }
    }
}
