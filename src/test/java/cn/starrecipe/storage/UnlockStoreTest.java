package cn.starrecipe.storage;

import cn.starrecipe.recipe.RecipeSpec;
import cn.starrecipe.recipe.ItemRef;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class UnlockStoreTest {
    @TempDir Path directory;
    private final UUID player = UUID.randomUUID();

    private RecipeSpec recipe(boolean defaultUnlocked) {
        return new RecipeSpec("test", "utility", defaultUnlocked, ItemRef.parse("DIAMOND"), 1, List.of(), Map.of(),
                List.of(ItemRef.parse("COAL")));
    }

    @Test
    void explicitLockSurvivesRestartAndOverridesDefault() throws Exception {
        Path database = directory.resolve("unlocks.db");
        UnlockStore store = new UnlockStore(database);
        store.initialize();
        assertTrue(store.unlocked(player, recipe(true)));
        store.set(player, "test", false);
        UnlockStore reopened = new UnlockStore(database);
        reopened.initialize();
        assertFalse(reopened.unlocked(player, recipe(true)));
        reopened.set(player, "test", true);
        assertTrue(reopened.unlocked(player, recipe(false)));
    }

    @Test
    void blueprintSerialIsConsumedOnceAcrossPlayersAndRestarts() throws Exception {
        Path database = directory.resolve("unlocks.db");
        UnlockStore store = new UnlockStore(database);
        store.initialize();
        assertEquals(UnlockStore.Redeem.LEARNED, store.redeem(player, recipe(false), "one"));
        assertTrue(store.unlocked(player, recipe(false)));
        assertEquals(UnlockStore.Redeem.SPENT, store.redeem(UUID.randomUUID(), recipe(false), "one"));
        UnlockStore reopened = new UnlockStore(database);
        reopened.initialize();
        assertEquals(UnlockStore.Redeem.SPENT, reopened.redeem(UUID.randomUUID(), recipe(false), "one"));
        assertTrue(reopened.unlocked(player, recipe(false)));
    }

    @Test
    void knownRecipeDoesNotSpendFreshBlueprint() throws Exception {
        UnlockStore store = new UnlockStore(directory.resolve("unlocks.db"));
        store.initialize();
        store.set(player, "test", true);
        assertEquals(UnlockStore.Redeem.KNOWN, store.redeem(player, recipe(false), "new"));
        assertEquals(UnlockStore.Redeem.LEARNED, store.redeem(UUID.randomUUID(), recipe(false), "new"));
    }
}
