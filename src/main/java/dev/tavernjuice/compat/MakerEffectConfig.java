package dev.tavernjuice.compat;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import dev.tavernjuice.FoodSafetyConfig;
import dev.tavernjuice.compat.FoodSafetyScripts.MakerEffect;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.GsonHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class MakerEffectConfig {
    private static final String FILE_NAME = FoodSafetyConfig.MAKER_EFFECTS_FILE;
    private static final Logger LOGGER = LogUtils.getLogger();

    private MakerEffectConfig() {}

    public static void onAddReloadListeners(AddReloadListenerEvent event) {
        if (!ModList.get().isLoaded("kubejs")) {
            event.addListener((ResourceManagerReloadListener) resources -> FoodSafetyScripts.API.resetMakerEffects(load()));
        }
    }

    static Map<String, MakerEffect> load() {
        Path path = FoodSafetyConfig.directory().resolve(FILE_NAME);
        try {
            if (Files.notExists(path)) {
                Files.createDirectories(path.getParent());
                try (var defaults = MakerEffectConfig.class.getResourceAsStream("/default-maker-effects.json")) {
                    if (defaults == null) throw new IOException("Missing bundled default maker effects");
                    try (var output = Files.newOutputStream(path, StandardOpenOption.CREATE_NEW)) {
                        defaults.transferTo(output);
                    }
                } catch (FileAlreadyExistsException ignored) {
                    // Read the file if it appeared while creating the default.
                }
            }
            try (var reader = Files.newBufferedReader(path)) {
                JsonObject root = GsonHelper.parse(reader);
                return readRules(root);
            }
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Could not load maker effects from {}", path, exception);
            return Map.of();
        }
    }

    static Map<String, MakerEffect> readRules(JsonObject root) {
        Map<String, MakerEffect> rules = new LinkedHashMap<>();
        for (var entry : root.entrySet()) {
            try {
                String id = FoodSafetyScripts.normalizeRuleId(entry.getKey());
                if (rules.containsKey(id)) throw new IllegalArgumentException("Duplicate rule ID " + id);
                rules.put(id, readRule(entry.getValue().getAsJsonObject()));
            } catch (RuntimeException exception) {
                LOGGER.warn("Skipping maker effect {} in {}: {}", entry.getKey(), FILE_NAME, exception.getMessage());
            }
        }
        return rules;
    }

    private static MakerEffect readRule(JsonObject rule) {
        List<String> drinks = new ArrayList<>();
        for (JsonElement drink : GsonHelper.getAsJsonArray(rule, "drinks")) {
            drinks.add(GsonHelper.convertToString(drink, "drinks entry"));
        }
        return FoodSafetyScripts.createMakerEffect(drinks, GsonHelper.getAsString(rule, "maker"),
                GsonHelper.getAsDouble(rule, "minimumShare"), GsonHelper.getAsString(rule, "effect"),
                readInt(rule, "ticks"), readInt(rule, "amplifier"));
    }

    private static int readInt(JsonObject rule, String key) {
        JsonElement value = rule.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException(key + " must be an integer");
        }
        return value.getAsBigDecimal().intValueExact();
    }
}
