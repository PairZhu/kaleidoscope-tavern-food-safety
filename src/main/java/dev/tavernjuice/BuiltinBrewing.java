package dev.tavernjuice;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.fml.ModList;

import java.io.IOException;
import java.nio.file.Files;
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

        var mod = ModList.get().getModFileById(id.getNamespace());
        if (mod == null) return false;
        var original = mod.getFile().findResource("data", id.getNamespace(), path);
        if (!Files.isRegularFile(original)) return false;

        try (var originalReader = Files.newBufferedReader(original);
             var liveReader = active.get().openAsReader()) {
            JsonElement expected = JsonParser.parseReader(originalReader);
            return expected.equals(JsonParser.parseReader(liveReader));
        } catch (IOException | com.google.gson.JsonParseException exception) {
            return false;
        }
    }
}
