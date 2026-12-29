package dev.tavernjuice.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import dev.tavernjuice.JuiceData;
import dev.tavernjuice.compat.CreateMakerMixingRecipe;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.compat.jei.category.BasinCategory", remap = false)
abstract class CreateBasinJeiMixin {
    @WrapOperation(
            method = "setRecipe(Lmezz/jei/api/gui/builder/IRecipeLayoutBuilder;Lcom/simibubi/create/content/processing/basin/BasinRecipe;Lmezz/jei/api/recipe/IFocusGroup;)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/simibubi/create/compat/jei/category/BasinCategory;addFluidSlot(Lmezz/jei/api/gui/builder/IRecipeLayoutBuilder;IILnet/neoforged/neoforge/fluids/crafting/SizedFluidIngredient;)Lmezz/jei/api/gui/builder/IRecipeSlotBuilder;"))
    private IRecipeSlotBuilder tavernJuice$showInputMakers(IRecipeLayoutBuilder builder, int x, int y,
            SizedFluidIngredient ingredient, Operation<IRecipeSlotBuilder> original,
            IRecipeLayoutBuilder layout, BasinRecipe recipe) {
        var slot = original.call(builder, x, y, ingredient);
        if (recipe instanceof CreateMakerMixingRecipe) {
            tavernJuice$addSampleTooltip(slot, ingredient.getFluids()[0], "create_mix_input");
        }
        return slot;
    }

    @WrapOperation(
            method = "setRecipe(Lmezz/jei/api/gui/builder/IRecipeLayoutBuilder;Lcom/simibubi/create/content/processing/basin/BasinRecipe;Lmezz/jei/api/recipe/IFocusGroup;)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/simibubi/create/compat/jei/category/BasinCategory;addFluidSlot(Lmezz/jei/api/gui/builder/IRecipeLayoutBuilder;IILnet/neoforged/neoforge/fluids/FluidStack;)Lmezz/jei/api/gui/builder/IRecipeSlotBuilder;"))
    private IRecipeSlotBuilder tavernJuice$showOutputMakers(IRecipeLayoutBuilder builder, int x, int y,
            FluidStack fluid, Operation<IRecipeSlotBuilder> original,
            IRecipeLayoutBuilder layout, BasinRecipe recipe) {
        var slot = original.call(builder, x, y, fluid);
        if (recipe instanceof CreateMakerMixingRecipe) {
            tavernJuice$addSampleTooltip(slot, fluid, "create_mix_output");
        }
        return slot;
    }

    @Unique
    private static void tavernJuice$addSampleTooltip(IRecipeSlotBuilder slot, FluidStack fluid, String key) {
        slot.addRichTooltipCallback((view, tooltip) -> {
            tooltip.add(Component.translatable("jei.tavern_juice_provenance." + key));
            var shares = JuiceData.makers(fluid);
            if (shares != null) JuiceData.sortedMakers(shares).forEach(maker -> tooltip.add(JuiceData.makerLine(maker)));
        });
    }
}
