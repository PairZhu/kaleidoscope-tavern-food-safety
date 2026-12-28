package dev.tavernjuice;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class MakerListRecipe extends CustomRecipe {
    private static final ResourceLocation CLIPBOARD = ResourceLocation.fromNamespaceAndPath("create", "clipboard");
    private static final ResourceLocation CLIPBOARD_CONTENT =
            ResourceLocation.fromNamespaceAndPath("create", "clipboard_content");
    private static final String TITLE = "item.tavern_juice_provenance.maker_list";
    // Match Create's Schematicannon material checklist page sizes.
    private static final int BOOK_MAKERS_PER_PAGE = 5;
    private static final int CLIPBOARD_MAKERS_PER_PAGE = 7;

    public MakerListRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return findInputs(input, level.registryAccess()) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        Inputs ingredients = findInputs(input, registries);
        if (ingredients == null) return ItemStack.EMPTY;

        ItemStack drink = input.getItem(ingredients.drinkSlot());
        ItemStack medium = input.getItem(ingredients.mediumSlot());
        Shares shares = JuiceData.itemMakers(drink);
        if (shares == null) return ItemStack.EMPTY;
        List<Component> lines = JuiceData.sortedMakers(shares)
                .<Component>map(maker -> JuiceData.makerLine(maker, shares.referenceMb())).toList();
        if (medium.is(Items.BOOK)) return writeBook(lines);

        ItemStack result = medium.copyWithCount(1);
        if (!writeClipboard(result, lines, registries, BuiltInRegistries.DATA_COMPONENT_TYPE.get(CLIPBOARD_CONTENT))) return ItemStack.EMPTY;
        result.set(DataComponents.ITEM_NAME, Component.translatable(TITLE));
        return result;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.has(TavernJuice.MAKERS.get())) remaining.set(slot, stack.copyWithCount(1));
        }
        return remaining;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return TavernJuice.MAKER_LIST.get();
    }

    @Nullable
    private static Inputs findInputs(CraftingInput input, HolderLookup.Provider registries) {
        if (input.ingredientCount() != 2) return null;
        int drinkSlot = -1;
        int mediumSlot = -1;
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (stack.isEmpty()) continue;
            if (JuiceData.itemMakers(stack) != null) {
                if (drinkSlot != -1) return null;
                drinkSlot = slot;
            } else if (isBlankMedium(stack, registries)) {
                if (mediumSlot != -1) return null;
                mediumSlot = slot;
            } else {
                return null;
            }
        }
        return drinkSlot == -1 || mediumSlot == -1 ? null : new Inputs(drinkSlot, mediumSlot);
    }

    private static boolean isBlankMedium(ItemStack stack, HolderLookup.Provider registries) {
        if (stack.is(Items.BOOK)) return true;
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(CLIPBOARD_CONTENT);
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(CLIPBOARD)
                && type != null && isBlankClipboard(stack, type, registries);
    }

    private static <T> boolean isBlankClipboard(ItemStack stack, DataComponentType<T> type,
                                                 HolderLookup.Provider registries) {
        T content = stack.get(type);
        return content == null || type.codecOrThrow().encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), content)
                .result().filter(value -> value.isJsonObject() && value.getAsJsonObject().has("type")
                        && value.getAsJsonObject().get("type").getAsString().equals("empty")
                        && value.getAsJsonObject().getAsJsonArray("pages").isEmpty()
                        && !value.getAsJsonObject().has("copied_values")).isPresent();
    }

    private static ItemStack writeBook(List<Component> lines) {
        List<Filterable<Component>> pages = new ArrayList<>();
        for (int start = 0; start < lines.size(); start += BOOK_MAKERS_PER_PAGE) {
            int end = Math.min(start + BOOK_MAKERS_PER_PAGE, lines.size());
            var page = lines.get(start).copy();
            for (Component line : lines.subList(start + 1, end)) {
                page.append("\n").append(line);
            }
            pages.add(Filterable.passThrough(page));
        }
        ItemStack result = new ItemStack(Items.WRITTEN_BOOK);
        result.set(DataComponents.ITEM_NAME, Component.translatable(TITLE));
        result.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
                Filterable.passThrough("Maker List"), "Kaleidoscope Tavern", 0, pages, true));
        return result;
    }

    private static <T> boolean writeClipboard(ItemStack result, List<Component> lines, HolderLookup.Provider registries,
                                              DataComponentType<T> type) {
        if (type == null) return false;
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        JsonArray pages = new JsonArray();
        for (int start = 0; start < lines.size(); start += CLIPBOARD_MAKERS_PER_PAGE) {
            int end = Math.min(start + CLIPBOARD_MAKERS_PER_PAGE, lines.size());
            JsonArray page = new JsonArray();
            for (Component line : lines.subList(start, end)) {
                var encoded = ComponentSerialization.CODEC.encodeStart(ops, line).result();
                if (encoded.isEmpty()) return false;
                JsonObject entry = new JsonObject();
                entry.addProperty("checked", false);
                entry.add("text", encoded.get());
                entry.add("icon", new JsonObject());
                entry.addProperty("item_amount", 0);
                page.add(entry);
            }
            pages.add(page);
        }
        JsonObject content = new JsonObject();
        content.addProperty("type", "written");
        content.add("pages", pages);
        content.addProperty("read_only", false);
        content.addProperty("previously_opened_page", 0);
        var decoded = type.codecOrThrow().parse(ops, content).result();
        if (decoded.isEmpty()) return false;
        result.set(type, decoded.get());
        return true;
    }

    private record Inputs(int drinkSlot, int mediumSlot) {}
}
