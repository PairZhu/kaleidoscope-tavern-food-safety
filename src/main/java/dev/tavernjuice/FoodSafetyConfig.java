package dev.tavernjuice;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class FoodSafetyConfig {
    public static final String FILE_NAME = "kaleidoscope-tavern-food-safety-common.toml";
    public static final int DEFAULT_MIX_UNIT = 250;
    public static final int DEFAULT_MAX_MAKERS = 16;

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue MAX_MAKERS;
    public static final ModConfigSpec.IntValue MIX_UNIT;
    public static final ModConfigSpec.BooleanValue RECORD_WITH_BOOTS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("provenance");
        MAX_MAKERS = builder.comment("Maximum number of makers retained when combining juice. Existing records remain readable.")
                .defineInRange("maxMakers", DEFAULT_MAX_MAKERS, 1, Shares.MAX_STORED_MAKERS);
        RECORD_WITH_BOOTS = builder.comment("Record the maker even when the entity has an item in its feet slot.")
                .define("recordWithBoots", false);
        builder.pop();
        builder.push("mixer");
        MIX_UNIT = builder.comment("Millibuckets taken from each input per mixing unit. Each unit yields twice this amount.")
                .defineInRange("unitMillibuckets", DEFAULT_MIX_UNIT, 1, 1000);
        builder.pop();
        SPEC = builder.build();
    }

    private FoodSafetyConfig() {}
}
