package dev.tavernjuice;

import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

public final class FoodSafetyConfig {
    private static final String DIRECTORY = "kaleidoscope-tavern-food-safety";
    private static final String COMMON_FILE = "common.toml";
    public static final String MAKER_EFFECTS_FILE = "maker-effects.json";
    public static final String FILE_NAME = DIRECTORY + "/" + COMMON_FILE;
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

    public static Path directory() {
        return FMLPaths.CONFIGDIR.get().resolve(DIRECTORY);
    }

    static void prepareDirectory() {
        Path directory = directory();
        try {
            Files.createDirectories(directory);
            migrate(directory, COMMON_FILE);
            migrate(directory, MAKER_EFFECTS_FILE);
        } catch (IOException exception) {
            throw new UncheckedIOException("Could not prepare Food Safety config directory " + directory, exception);
        }
    }

    private static void migrate(Path directory, String fileName) throws IOException {
        Path legacy = directory.resolveSibling(DIRECTORY + "-" + fileName);
        Path target = directory.resolve(fileName);
        if (!Files.isRegularFile(legacy) || Files.exists(target)) return;

        try {
            Files.move(legacy, target);
        } catch (FileAlreadyExistsException | NoSuchFileException exception) {
            if (!Files.exists(target)) throw exception;
        }
    }
}
