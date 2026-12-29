package dev.tavernjuice.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import dev.tavernjuice.compat.CreateMakerMixingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.processing.basin.BasinRecipe", remap = false)
abstract class CreateBasinRecipeMixin {
    @ModifyExpressionValue(
            method = "apply(Lcom/simibubi/create/content/processing/basin/BasinBlockEntity;Lnet/minecraft/world/item/crafting/Recipe;Z)Z",
            at = @At(value = "INVOKE", ordinal = 1,
                    target = "Lnet/minecraft/world/level/Level;getCapability(Lnet/neoforged/neoforge/capabilities/BlockCapability;Lnet/minecraft/core/BlockPos;Ljava/lang/Object;)Ljava/lang/Object;"))
    private static Object tavernJuice$useOnlyInputFluid(Object original, BasinBlockEntity basin, Recipe<?> recipe) {
        // The combined capability also exposes the output tanks as possible ingredients.
        return recipe instanceof CreateMakerMixingRecipe ? basin.inputTank.getCapability() : original;
    }
}
