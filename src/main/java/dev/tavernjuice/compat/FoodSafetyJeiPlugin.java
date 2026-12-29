package dev.tavernjuice.compat;

import com.github.ysbbbbbb.kaleidoscopetavern.init.ModFluids;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModBlocks;
import com.mojang.logging.LogUtils;
import dev.tavernjuice.FoodSafetyConfig;
import dev.tavernjuice.TavernJuice;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cod;
import net.minecraft.world.entity.animal.Pufferfish;
import net.minecraft.world.entity.animal.Rabbit;
import net.minecraft.world.entity.animal.Salmon;
import net.minecraft.world.entity.animal.TropicalFish;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.ModList;

import java.util.List;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;

@JeiPlugin
public final class FoodSafetyJeiPlugin implements IModPlugin {
    private static final RecipeType<Example> MIXER = RecipeType.create(TavernJuice.ID, "juice_mixer", Example.class);
    private static final RecipeType<Example> FILTER = RecipeType.create(TavernJuice.ID, "juice_filter", Example.class);
    private static final RecipeType<MakerEffectExample> MAKER_EFFECT =
            RecipeType.create(TavernJuice.ID, "maker_effect", MakerEffectExample.class);
    private static final String TEXT = "jei." + TavernJuice.ID + ".";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static IJeiRuntime runtime;
    private static List<MakerEffectExample> shownMakerEffects = List.of();
    private static final Map<EntityType<?>, LivingEntity> DISPLAY_ENTITIES = new HashMap<>();

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(TavernJuice.ID, "fluid_machines");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new MachineCategory(gui, MIXER, TavernJuice.MIXER.get()),
                new MachineCategory(gui, FILTER, TavernJuice.FILTER.get()), new MakerEffectCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        List<Fluid> juices = List.of(ModFluids.GRAPE_JUICE.get(), ModFluids.ICE_GRAPE_JUICE.get(),
                ModFluids.GOLD_GRAPE_JUICE.get(), ModFluids.GREEN_GRAPE_JUICE.get());
        List<Example> examples = juices.stream().map(Example::new).toList();
        registration.addRecipes(MIXER, examples);
        registration.addRecipes(FILTER, examples);
        shownMakerEffects = makerEffectExamples();
        registration.addRecipes(MAKER_EFFECT, shownMakerEffects);
        if (ModList.get().isLoaded("create")) CreateMakerMixingJei.register(registration);
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
        FoodSafetyScripts.API.setMakerEffectListener(FoodSafetyJeiPlugin::refreshMakerEffects);
        refreshMakerEffects();
    }

    private static List<MakerEffectExample> makerEffectExamples() {
        return FoodSafetyScripts.API.makerEffectsForJei().stream().flatMap(rule -> {
            var ids = rule.drinkItemIds().isEmpty()
                    ? List.of("kaleidoscope_tavern:grape_bucket")
                    : rule.drinkItemIds();
            EntityType<?> makerType = makerType(rule.makerId());
            return ids.stream().map(id -> new MakerEffectExample(makerType,
                    new ItemStack(ModBlocks.PRESSING_TUB.get()),
                    new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))), rule));
        }).toList();
    }

    private static EntityType<?> makerType(String makerId) {
        try {
            java.util.UUID.fromString(makerId);
            return EntityType.PLAYER;
        } catch (IllegalArgumentException ignored) {
            ResourceLocation id = ResourceLocation.parse(makerId);
            return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(EntityType.PLAYER);
        }
    }

    private static LivingEntity makerEntity(EntityType<?> type) {
        Minecraft minecraft = Minecraft.getInstance();
        if (type == EntityType.PLAYER && minecraft.player != null) return minecraft.player;
        if (minecraft.level == null) return null;
        LivingEntity cached = DISPLAY_ENTITIES.get(type);
        if (cached != null && cached.level() == minecraft.level) return cached;
        try {
            Entity entity;
            if (type == EntityType.RABBIT) entity = new Rabbit(EntityType.RABBIT, minecraft.level);
            else if (type == EntityType.COD) entity = new Cod(EntityType.COD, minecraft.level);
            else if (type == EntityType.SALMON) entity = new Salmon(EntityType.SALMON, minecraft.level);
            else if (type == EntityType.TROPICAL_FISH) entity = new TropicalFish(EntityType.TROPICAL_FISH, minecraft.level);
            else if (type == EntityType.PUFFERFISH) entity = new Pufferfish(EntityType.PUFFERFISH, minecraft.level);
            else entity = type.create(minecraft.level);
            if (entity instanceof LivingEntity living) {
                DISPLAY_ENTITIES.put(type, living);
                return living;
            }
        } catch (RuntimeException exception) {
            LOGGER.warn("Could not create JEI maker preview entity {}", type, exception);
        }
        return null;
    }

    private static void drawMaker(GuiGraphics graphics, EntityType<?> type) {
        LivingEntity entity = makerEntity(type);
        if (entity != null) {
            InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, 70, 0, 70, 48,
                    30, 105.0F, 24.0F, 0.0F, entity);
        }
    }

    private static void refreshMakerEffects() {
        if (runtime == null) return;
        Minecraft.getInstance().execute(FoodSafetyJeiPlugin::applyMakerEffectRefresh);
    }

    private static void applyMakerEffectRefresh() {
        if (runtime == null) return;
        runtime.getRecipeManager().hideRecipes(MAKER_EFFECT, shownMakerEffects);
        shownMakerEffects = makerEffectExamples();
        runtime.getRecipeManager().addRecipes(MAKER_EFFECT, shownMakerEffects);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalysts(MIXER, TavernJuice.MIXER.get());
        registration.addRecipeCatalysts(FILTER, TavernJuice.FILTER.get());
        registration.addRecipeCatalysts(MAKER_EFFECT, ModBlocks.PRESSING_TUB.get());
    }

    private record Example(Fluid fluid) {}

    private record MakerEffectExample(EntityType<?> makerType, ItemStack basin, ItemStack drink,
                                      FoodSafetyScripts.MakerEffect rule) {}

    private static final class MakerEffectCategory implements IRecipeCategory<MakerEffectExample> {
        private final Component title = Component.translatable(TEXT + "maker_effect_title");
        private final IDrawable icon;
        private final IDrawable arrow;

        private MakerEffectCategory(IGuiHelper gui) {
            icon = gui.createDrawableItemLike(ModBlocks.PRESSING_TUB.get());
            arrow = gui.getRecipeArrow();
        }

        @Override public RecipeType<MakerEffectExample> getRecipeType() { return MAKER_EFFECT; }
        @Override public Component getTitle() { return title; }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 190; }
        @Override public int getHeight() { return 60; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, MakerEffectExample recipe, IFocusGroup focuses) {
            builder.addInputSlot(5, 5).setStandardSlotBackground().addItemStack(recipe.basin());
            builder.addOutputSlot(145, 15).setOutputSlotBackground().addItemStack(recipe.drink());
        }

        @Override
        public void draw(MakerEffectExample recipe, IRecipeSlotsView slots, GuiGraphics graphics,
                         double mouseX, double mouseY) {
            var rule = recipe.rule();
            drawMaker(graphics, recipe.makerType());
            arrow.draw(graphics, 116, 17);
            drawWrapped(graphics, Component.translatable(TEXT + "maker_effect_rule", rule.makerId(),
                    rule.minimumShare() * 100), 28, 50, 90);
            Component effectName = BuiltInRegistries.MOB_EFFECT.getOptional(ResourceLocation.parse(rule.effectId()))
                    .map(effect -> effect.getDisplayName())
                    .orElseGet(() -> Component.literal(rule.effectId()));
            drawWrapped(graphics, Component.translatable(TEXT + "maker_effect_result", effectName,
                    rule.ticks(), rule.amplifier() + 1), 128, 50, 60);
        }

        private static void drawWrapped(GuiGraphics graphics, Component text, int x, int y, int width) {
            var font = Minecraft.getInstance().font;
            var lines = font.split(text, width);
            for (int index = 0; index < lines.size() && index < 2; index++) {
                graphics.drawString(font, lines.get(index), x, y + index * 9, 0x333333, false);
            }
        }
    }

    private static final class MachineCategory implements IRecipeCategory<Example> {
        private final RecipeType<Example> type;
        private final Component title;
        private final IDrawable icon;
        private final IDrawable arrow;
        private final IDrawable plus;
        private final boolean mixer;
        private final int inputAmount;

        private MachineCategory(IGuiHelper gui, RecipeType<Example> type, Block machine) {
            this.type = type;
            mixer = type.equals(MIXER);
            inputAmount = mixer ? FoodSafetyConfig.DEFAULT_MIX_UNIT : 1000;
            title = machine.getName();
            icon = gui.createDrawableItemLike(machine);
            arrow = gui.getRecipeArrow();
            plus = gui.getRecipePlusSign();
        }

        @Override
        public RecipeType<Example> getRecipeType() { return type; }

        @Override
        public Component getTitle() { return title; }

        @Override
        public IDrawable getIcon() { return icon; }

        @Override
        public int getWidth() { return 144; }

        @Override
        public int getHeight() { return 51; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, Example recipe, IFocusGroup focuses) {
            var first = builder.addInputSlot(mixer ? 18 : 39, 3)
                    .setStandardSlotBackground().setFluidRenderer(inputAmount, true, 16, 16)
                    .addFluidStack(recipe.fluid(), inputAmount);
            if (mixer) {
                first.addRichTooltipCallback((slot, tooltip) -> tooltip.add(Component.translatable(TEXT + "mix_input")));
                builder.addInputSlot(52, 3).setStandardSlotBackground().setFluidRenderer(inputAmount, true, 16, 16)
                        .addFluidStack(recipe.fluid(), inputAmount)
                        .addRichTooltipCallback((slot, tooltip) -> tooltip.add(Component.translatable(TEXT + "mix_input")));
            }

            int output = outputAmount();
            builder.addOutputSlot(106, 3).setOutputSlotBackground().setFluidRenderer(output, true, 16, 16)
                    .addFluidStack(recipe.fluid(), output)
                    .addRichTooltipCallback((slot, tooltip) -> tooltip.add(Component.translatable(
                            TEXT + (mixer ? "mix_output" : "filter_output"))));
        }

        @Override
        public void draw(Example recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
            if (mixer) plus.draw(graphics, 38, 7);
            arrow.draw(graphics, 75, 3);
            drawCentered(graphics, Component.literal(inputAmount + " mB"), mixer ? 26 : 47, 21);
            if (mixer) drawCentered(graphics, Component.literal(inputAmount + " mB"), 60, 21);
            drawCentered(graphics, Component.literal(outputAmount() + " mB"), 114, 21);
            Component amountType = Component.translatable(TEXT + (mixer ? "default_batch" : "filter_example"));
            Component result = Component.translatable(TEXT + (mixer ? "mix_output" : "filter_output"));
            drawCentered(graphics, amountType, getWidth() / 2, 32);
            drawCentered(graphics, result, getWidth() / 2, 42);
        }

        private int outputAmount() {
            return mixer ? 2 * inputAmount : inputAmount;
        }

        private static void drawCentered(GuiGraphics graphics, Component text, int center, int y) {
            var font = Minecraft.getInstance().font;
            graphics.drawString(font, text, center - font.width(text) / 2, y, 0x555555, false);
        }
    }
}
