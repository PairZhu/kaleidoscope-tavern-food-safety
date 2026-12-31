package dev.tavernjuice.compat;

import com.simibubi.create.content.kinetics.mixer.MixingRecipe;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import dev.tavernjuice.JuiceData;
import dev.tavernjuice.TavernJuice;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeInput;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import org.jetbrains.annotations.Nullable;

public final class CreateDrinkFilteringRecipe extends MixingRecipe {
    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(TavernJuice.ID, "filter_drink");

    private CreateDrinkFilteringRecipe(ProcessingRecipeParams params) {
        super(params);
    }

    @Nullable
    public static CreateDrinkFilteringRecipe find(BasinBlockEntity basin) {
        var inputs = basin.inputInventory;
        for (int slot = 0; slot < inputs.getSlots(); slot++) {
            ItemStack drink = inputs.getStackInSlot(slot);
            if (!FoodSafetyScripts.isSupportedDrink(drink.getItem()) || JuiceData.itemMakers(drink) == null) continue;

            var recipe = of(drink);
            if (BasinRecipe.match(basin, recipe)) return recipe;
        }
        return null;
    }

    static CreateDrinkFilteringRecipe of(ItemStack drink) {
        ItemStack result = drink.copyWithCount(1);
        result.remove(JuiceData.component());
        return new StandardProcessingRecipe.Builder<>(CreateDrinkFilteringRecipe::new, ID)
                .withItemIngredients(Ingredient.of(Items.CHARCOAL), DataComponentIngredient.of(true, drink))
                .withSingleItemOutput(result)
                .build();
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(RecipeInput input) {
        // The output already contains the drink's original container.
        return NonNullList.withSize(input.size(), ItemStack.EMPTY);
    }
}
