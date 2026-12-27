package dev.tavernjuice;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

public final class BuiltinBrewing {
    private BuiltinBrewing() {}

    public static boolean isUnmodified(ResourceLocation id, ResourceManager resources) {
        return isUnmodified(id, resources, "barrel/");
    }

    public static boolean isUnmodifiedShakerRecipe(ResourceLocation id, ResourceManager resources) {
        return isUnmodified(id, resources, "shaker/");
    }

    private static boolean isUnmodified(ResourceLocation id, ResourceManager resources, String directory) {
        if (!id.getNamespace().equals("kaleidoscope_tavern") || !id.getPath().startsWith(directory)) {
            return false;
        }
        String path = "recipe/" + id.getPath() + ".json";
        Optional<Resource> active = resources.getResource(id.withPath(path));
        if (active.isEmpty()) return false;

        String bundled = "/tavern_juice_provenance/builtin/data/" + id.getNamespace() + "/" + path;
        try (InputStream original = TavernJuice.class.getResourceAsStream(bundled)) {
            if (original == null) return false;
            try (var liveReader = active.get().openAsReader();
                 var originalReader = new InputStreamReader(original, StandardCharsets.UTF_8)) {
                JsonElement expected = JsonParser.parseReader(originalReader);
                return expected.equals(JsonParser.parseReader(liveReader));
            }
        } catch (IOException | com.google.gson.JsonParseException exception) {
            return false;
        }
    }
}
