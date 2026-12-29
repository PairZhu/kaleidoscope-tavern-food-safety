package dev.tavernjuice;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.tavernjuice.compat.FoodSafetyScripts;
import dev.tavernjuice.compat.FoodSafetyScripts.MakerEffect;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.ComponentUtils;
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

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.BinaryOperator;

public final class MakerListRecipe extends CustomRecipe {
    private static final ResourceLocation CLIPBOARD = ResourceLocation.fromNamespaceAndPath("create", "clipboard");
    private static final ResourceLocation CLIPBOARD_CONTENT =
            ResourceLocation.fromNamespaceAndPath("create", "clipboard_content");
    private static final String TITLE = "item.tavern_juice_provenance.maker_list";
    private static final BinaryOperator<MakerEffect> PREFERRED_EFFECT =
            BinaryOperator.maxBy(Comparator.comparingInt(MakerEffect::amplifier).thenComparingInt(MakerEffect::ticks));
    // Reserve two rows per maker and keep each pair on the same page.
    private static final int BOOK_MAKERS_PER_PAGE = 4;
    private static final int CLIPBOARD_MAKERS_PER_PAGE = 3;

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
        var effects = FoodSafetyScripts.applicableMakerEffects(drink, shares);
        List<MakerEntry> entries = JuiceData.sortedMakers(shares).map(maker -> makerEntry(maker, effects)).toList();
        if (medium.is(Items.BOOK)) return writeBook(entries);

        ItemStack result = medium.copyWithCount(1);
        if (!writeClipboard(result, entries, registries, BuiltInRegistries.DATA_COMPONENT_TYPE.get(CLIPBOARD_CONTENT))) return ItemStack.EMPTY;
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

    private static MakerEntry makerEntry(Shares.Maker maker, List<MakerEffect> effects) {
        var byEffect = new LinkedHashMap<String, MakerEffect>();
        for (MakerEffect rule : effects) {
            if (rule.matchesMaker(maker)) byEffect.merge(rule.effectId(), rule, PREFERRED_EFFECT);
        }
        var nameLine = Component.translatable(TITLE + ".maker", JuiceData.makerName(maker),
                BigDecimal.valueOf(maker.parts(), 4).stripTrailingZeros().toPlainString());
        var effectLine = byEffect.isEmpty() ? Component.translatable(TITLE + ".no_effects")
                : Component.translatable(TITLE + ".effects",
                        ComponentUtils.formatList(byEffect.values(), Component.translatable(TITLE + ".effect_separator"),
                                rule -> Component.translatable("potion.withDuration", rule.displayName(),
                                        rule.displayDuration())));
        return new MakerEntry(nameLine, effectLine);
    }

    private static ItemStack writeBook(List<MakerEntry> entries) {
        List<Filterable<Component>> pages = new ArrayList<>();
        for (int start = 0; start < entries.size(); start += BOOK_MAKERS_PER_PAGE) {
            int end = Math.min(start + BOOK_MAKERS_PER_PAGE, entries.size());
            var page = Component.empty();
            for (int index = start; index < end; index++) {
                if (index > start) page.append("\n");
                var entry = entries.get(index);
                page.append(entry.maker()).append("\n").append(entry.effects());
            }
            pages.add(Filterable.passThrough(page));
        }
        ItemStack result = new ItemStack(Items.WRITTEN_BOOK);
        result.set(DataComponents.ITEM_NAME, Component.translatable(TITLE));
        result.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
                Filterable.passThrough("Maker List"), "Kaleidoscope Tavern", 0, pages, true));
        return result;
    }

    private static <T> boolean writeClipboard(ItemStack result, List<MakerEntry> entries, HolderLookup.Provider registries,
                                              DataComponentType<T> type) {
        if (type == null) return false;
        var ops = registries.createSerializationContext(JsonOps.INSTANCE);
        JsonArray pages = new JsonArray();
        for (int start = 0; start < entries.size(); start += CLIPBOARD_MAKERS_PER_PAGE) {
            int end = Math.min(start + CLIPBOARD_MAKERS_PER_PAGE, entries.size());
            JsonArray page = new JsonArray();
            for (MakerEntry maker : entries.subList(start, end)) {
                for (Component line : List.of(maker.maker(), maker.effects())) {
                    var encoded = ComponentSerialization.CODEC.encodeStart(ops, line).result();
                    if (encoded.isEmpty()) return false;
                    JsonObject entry = new JsonObject();
                    entry.addProperty("checked", false);
                    entry.add("text", encoded.get());
                    entry.add("icon", new JsonObject());
                    entry.addProperty("item_amount", 0);
                    page.add(entry);
                }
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

    private record MakerEntry(Component maker, Component effects) {}
}
