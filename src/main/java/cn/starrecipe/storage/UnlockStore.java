package cn.starrecipe.storage;

import cn.starrecipe.recipe.RecipeSpec;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

public final class UnlockStore implements AutoCloseable {
    public enum Redeem { LEARNED, KNOWN, SPENT }
    private record Key(UUID player, String recipe) {}

    private final String url;
    private final ConcurrentMap<Key, Boolean> states = new ConcurrentHashMap<>();
    private volatile boolean closed;

    public UnlockStore(Path file) {
        url = "jdbc:sqlite:" + file.toAbsolutePath();
    }

    // Initialization and every write run on the same worker.
    public void initialize() throws Exception {
        Class.forName("org.sqlite.JDBC", true, UnlockStore.class.getClassLoader());
        try (var connection = open(); var statement = connection.createStatement()) {
            try (var version = statement.executeQuery("PRAGMA user_version")) {
                if (!version.next()) throw new SQLException("Missing schema version in unlocks.db");
                int current = version.getInt(1);
                if (current != 0 && current != 1) throw new SQLException("Unsupported schema version " + current);
            }
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS unlocks (
                      player TEXT NOT NULL, recipe TEXT NOT NULL, unlocked INTEGER NOT NULL,
                      PRIMARY KEY (player, recipe)
                    )
                    """);
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS spent_blueprints (id TEXT PRIMARY KEY NOT NULL)");
            statement.executeUpdate("PRAGMA user_version = 1");
            try (var rows = statement.executeQuery("SELECT player, recipe, unlocked FROM unlocks")) {
                while (rows.next()) {
                    states.put(new Key(UUID.fromString(rows.getString(1)), rows.getString(2)), rows.getBoolean(3));
                }
            }
        }
    }

    public boolean unlocked(UUID player, RecipeSpec recipe) {
        return !closed && states.getOrDefault(new Key(player, recipe.id()), recipe.defaultUnlocked());
    }

    public void set(UUID player, String recipe, boolean unlocked) throws SQLException {
        Key key = new Key(player, recipe);
        try (var connection = open()) {
            write(connection, key, unlocked);
            publish(key, unlocked);
        }
    }

    public Redeem redeem(UUID player, RecipeSpec recipe, String serial) throws SQLException {
        Key key = new Key(player, recipe.id());
        try (var connection = open()) {
            connection.setAutoCommit(false);
            try (var query = connection.prepareStatement("SELECT 1 FROM spent_blueprints WHERE id = ?")) {
                query.setString(1, serial);
                try (var row = query.executeQuery()) {
                    if (row.next()) return Redeem.SPENT;
                }
            }
            if (unlocked(player, recipe)) return Redeem.KNOWN;
            try (var insert = connection.prepareStatement("INSERT INTO spent_blueprints (id) VALUES (?)")) {
                insert.setString(1, serial);
                insert.executeUpdate();
            }
            write(connection, key, true);
            connection.commit();
            publish(key, true);
            return Redeem.LEARNED;
        }
    }

    private Connection open() throws SQLException {
        return DriverManager.getConnection(url);
    }

    private synchronized void publish(Key key, boolean unlocked) {
        if (!closed) states.put(key, unlocked);
    }

    @Override
    public synchronized void close() {
        closed = true;
        states.clear();
    }

    private static void write(Connection connection, Key key, boolean unlocked) throws SQLException {
        try (var statement = connection.prepareStatement("""
                INSERT INTO unlocks (player, recipe, unlocked) VALUES (?, ?, ?)
                ON CONFLICT(player, recipe) DO UPDATE SET unlocked = excluded.unlocked
                """)) {
            statement.setString(1, key.player().toString());
            statement.setString(2, key.recipe());
            statement.setBoolean(3, unlocked);
            statement.executeUpdate();
        }
    }
}

