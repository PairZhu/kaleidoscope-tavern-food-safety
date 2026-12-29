package dev.tavernjuice.compat;

import com.simibubi.create.content.kinetics.mixer.MixingRecipe;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import dev.tavernjuice.JuiceData;
import dev.tavernjuice.TavernJuice;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.DataComponentFluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;
import org.jetbrains.annotations.Nullable;

public final class CreateMakerMixingRecipe extends MixingRecipe {
    public static final int INPUT_MB = 250;
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(TavernJuice.ID, "blend_makers");

    private CreateMakerMixingRecipe(ProcessingRecipeParams params) {
        super(params);
    }

    @Nullable
    public static CreateMakerMixingRecipe find(BasinBlockEntity basin) {
        var inputs = basin.inputTank.getCapability();
        for (int first = 0; first < inputs.getTanks(); first++) {
            FluidStack left = inputs.getFluidInTank(first);
            if (left.getAmount() < INPUT_MB) continue;

            for (int second = first + 1; second < inputs.getTanks(); second++) {
                FluidStack right = inputs.getFluidInTank(second);
                if (right.getAmount() < INPUT_MB || FluidStack.isSameFluidSameComponents(left, right)
                        || !JuiceData.canMix(left, right)) continue;

                var recipe = of(left, right);
                if (BasinRecipe.match(basin, recipe)) return recipe;
            }
        }
        return null;
    }

    static CreateMakerMixingRecipe of(FluidStack left, FluidStack right) {
        FluidStack first = left.copyWithAmount(INPUT_MB);
        FluidStack second = right.copyWithAmount(INPUT_MB);
        return new StandardProcessingRecipe.Builder<>(CreateMakerMixingRecipe::new, ID)
                .withFluidIngredients(exactInput(first), exactInput(second))
                .withFluidOutputs(JuiceData.mix(first, second))
                .build();
    }

    private static SizedFluidIngredient exactInput(FluidStack fluid) {
        return new SizedFluidIngredient(DataComponentFluidIngredient.of(true, fluid), fluid.getAmount());
    }
}
