package cn.starrecipe.recipe;

import java.util.Locale;

public enum RecipeType {
    SHAPED, SHAPELESS, FURNACE, BLASTING, SMOKING, CAMPFIRE, STONECUTTING, SMITHING_TRANSFORM, SMITHING_TRIM;

    public String id() { return name().toLowerCase(Locale.ROOT); }
    public boolean crafting() { return this == SHAPED || this == SHAPELESS; }
    public boolean cooking() { return this == FURNACE || this == BLASTING || this == SMOKING || this == CAMPFIRE; }
    public boolean smithing() { return this == SMITHING_TRANSFORM || this == SMITHING_TRIM; }
    public static RecipeType parse(String id) { return valueOf(id.toUpperCase(Locale.ROOT)); }
}
