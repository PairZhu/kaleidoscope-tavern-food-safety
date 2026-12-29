package dev.tavernjuice.compat;

import com.github.ysbbbbbb.kaleidoscopetavern.init.ModFluids;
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
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.ModList;

import java.util.List;

@JeiPlugin
public final class FoodSafetyJeiPlugin implements IModPlugin {
    private static final RecipeType<Example> MIXER = RecipeType.create(TavernJuice.ID, "juice_mixer", Example.class);
    private static final RecipeType<Example> FILTER = RecipeType.create(TavernJuice.ID, "juice_filter", Example.class);
    private static final RecipeType<MakerEffectExample> MAKER_EFFECT =
            RecipeType.create(TavernJuice.ID, "maker_effect", MakerEffectExample.class);
    private static final String TEXT = "jei." + TavernJuice.ID + ".";
    private static IJeiRuntime runtime;
    private static List<MakerEffectExample> shownMakerEffects = List.of();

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
            return ids.stream().map(id -> new MakerEffectExample(new net.minecraft.world.item.ItemStack(
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.parse(id))), rule));
        }).toList();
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
    }

    private record Example(Fluid fluid) {}

    private record MakerEffectExample(net.minecraft.world.item.ItemStack drink, FoodSafetyScripts.MakerEffect rule) {}

    private static final class MakerEffectCategory implements IRecipeCategory<MakerEffectExample> {
        private final Component title = Component.translatable(TEXT + "maker_effect_title");
        private final IDrawable icon;

        private MakerEffectCategory(IGuiHelper gui) {
            icon = gui.createDrawableItemLike(TavernJuice.MIXER.get());
        }

        @Override public RecipeType<MakerEffectExample> getRecipeType() { return MAKER_EFFECT; }
        @Override public Component getTitle() { return title; }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 190; }
        @Override public int getHeight() { return 52; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, MakerEffectExample recipe, IFocusGroup focuses) {
            builder.addInputSlot(5, 5).setStandardSlotBackground().addItemStack(recipe.drink());
        }

        @Override
        public void draw(MakerEffectExample recipe, IRecipeSlotsView slots, GuiGraphics graphics,
                         double mouseX, double mouseY) {
            var rule = recipe.rule();
            drawWrapped(graphics, Component.translatable(TEXT + "maker_effect_rule", rule.makerId(),
                    rule.minimumShare() * 100), 42, 5);
            drawWrapped(graphics, Component.translatable(TEXT + "maker_effect_result", rule.effectId(),
                    rule.ticks(), rule.amplifier() + 1), 42, 23);
        }

        private static void drawWrapped(GuiGraphics graphics, Component text, int x, int y) {
            var font = Minecraft.getInstance().font;
            var lines = font.split(text, 142);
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
