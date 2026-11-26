package cn.starrecipe.recipe;

import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.inventory.*;

/** Registry access is restricted to the global region during recipe installation. */
final class NativeDeviceRecipes {
    private NativeDeviceRecipes() {}

    static Recipe create(RecipeSpec spec, NamespacedKey key) {
        RecipeChoice input = spec.ingredients().getFirst().choice();
        var result = spec.resultStack();
        return switch (spec.type()) {
            case FURNACE -> new FurnaceRecipe(key, result, input, spec.experience(), spec.cookingTicks());
            case BLASTING -> new BlastingRecipe(key, result, input, spec.experience(), spec.cookingTicks());
            case SMOKING -> new SmokingRecipe(key, result, input, spec.experience(), spec.cookingTicks());
            case CAMPFIRE -> new CampfireRecipe(key, result, input, 0, spec.cookingTicks());
            case STONECUTTING -> new StonecuttingRecipe(key, result, input);
            case SMITHING_TRANSFORM -> new SmithingTransformRecipe(key, result, input,
                    spec.ingredients().get(1).choice(), spec.ingredients().get(2).choice(), spec.result().craftEngineId() == null);
            case SMITHING_TRIM -> {
                var pattern = Registry.TRIM_PATTERN.get(NamespacedKey.fromString(spec.trimPattern()));
                if (pattern == null) throw new IllegalArgumentException("Unknown trim-pattern " + spec.trimPattern() + " recipe=" + spec.id());
                yield new SmithingTrimRecipe(key, input, spec.ingredients().get(1).choice(),
                        spec.ingredients().get(2).choice(), pattern, true);
            }
            default -> throw new IllegalArgumentException("Not a device recipe: " + spec.type());
        };
    }
}
