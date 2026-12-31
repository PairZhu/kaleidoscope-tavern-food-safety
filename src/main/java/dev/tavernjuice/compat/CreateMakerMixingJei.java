package dev.tavernjuice.compat;

import com.github.ysbbbbbb.kaleidoscopetavern.init.ModFluids;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import dev.tavernjuice.JuiceData;
import dev.tavernjuice.Shares;
import dev.tavernjuice.TavernJuice;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

final class CreateMakerMixingJei {
    private CreateMakerMixingJei() {}

    static void register(IRecipeRegistration registration) {
        RecipeType<RecipeHolder<BasinRecipe>> type = RecipeType.createRecipeHolderType(
                ResourceLocation.fromNamespaceAndPath("create", "mixing"));
        registration.addRecipes(type, List.of(ModFluids.GRAPE_JUICE.get(), ModFluids.ICE_GRAPE_JUICE.get(),
                ModFluids.GOLD_GRAPE_JUICE.get(), ModFluids.GREEN_GRAPE_JUICE.get())
                .stream().map(CreateMakerMixingJei::example).toList());
        registration.addRecipes(type, BuiltInRegistries.ITEM.stream()
                .filter(FoodSafetyScripts::isSupportedDrink)
                .map(drink -> {
                    var itemId = BuiltInRegistries.ITEM.getKey(drink);
                    var id = ResourceLocation.fromNamespaceAndPath(TavernJuice.ID,
                            "filter_drink/" + itemId.getNamespace() + "/" + itemId.getPath());
                    var signed = new ItemStack(drink);
                    signed.set(JuiceData.component(), Shares.entity("minecraft:villager"));
                    return new RecipeHolder<BasinRecipe>(id, CreateDrinkFilteringRecipe.of(signed));
                }).toList());
    }

    private static RecipeHolder<BasinRecipe> example(Fluid fluid) {
        var id = ResourceLocation.fromNamespaceAndPath(TavernJuice.ID,
                "blend_makers/" + BuiltInRegistries.FLUID.getKey(fluid).getPath());
        FluidStack sample = new FluidStack(fluid, CreateMakerMixingRecipe.INPUT_MB);
        FluidStack villager = JuiceData.withMakers(sample, Shares.entity("minecraft:villager"));
        FluidStack rabbit = JuiceData.withMakers(sample, Shares.entity("minecraft:rabbit"));
        return new RecipeHolder<>(id, CreateMakerMixingRecipe.of(villager, rabbit));
    }
}
