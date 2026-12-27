package dev.tavernjuice.compat;

import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.DrinkBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModBlocks;
import com.github.ysbbbbbb.kaleidoscopetavern.item.DrinkBlockItem;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.fluids.transfer.FillingRecipe;
import dev.tavernjuice.JuiceData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

public final class CreateBottleFilling {
    private CreateBottleFilling() {}

    @Nullable
    public static Result find(Level level, FluidStack fluid) {
        if (fluid.isEmpty()) return null;
        var input = new SingleRecipeInput(new ItemStack(ModBlocks.EMPTY_BOTTLE.get()));
        var recipes = level.getRecipeManager().getRecipesFor(
                AllRecipeTypes.FILLING.<SingleRecipeInput, FillingRecipe>getType(), input, level);
        var unsigned = JuiceData.unsignedCopy(fluid);
        for (var holder : recipes) {
            var recipe = holder.value();
            var ingredient = recipe.getRequiredFluid();
            if (!ingredient.test(fluid) && !ingredient.test(unsigned)) continue;

            var outputs = recipe.getRollableResults();
            if (outputs.size() != 1 || outputs.getFirst().getChance() != 1) continue;
            ItemStack bottle = outputs.getFirst().getStack().copy();
            if (bottle.getCount() != 1 || !(bottle.getItem() instanceof DrinkBlockItem item)
                    || !(item.getBlock() instanceof DrinkBlock)) continue;

            var makers = JuiceData.makers(fluid);
            if (makers != null) bottle.set(JuiceData.component(), makers);
            return new Result(fluid.copyWithAmount(ingredient.amount()), bottle);
        }
        return null;
    }

    public record Result(FluidStack fluid, ItemStack bottle) {}
}
