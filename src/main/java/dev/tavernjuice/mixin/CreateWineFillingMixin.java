package dev.tavernjuice.mixin;

import dev.tavernjuice.JuiceData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import com.github.ysbbbbbb.kaleidoscopetavern.item.DrinkBlockItem;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.fluids.spout.FillingBySpout", remap = false)
abstract class CreateWineFillingMixin {
    @WrapOperation(method = "getRequiredAmountForItem", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/fluids/crafting/FluidIngredient;test(Lnet/neoforged/neoforge/fluids/FluidStack;)Z"))
    private static boolean tavernJuice$matchFluid(FluidIngredient ingredient, FluidStack fluid,
                                                 Operation<Boolean> original) {
        return original.call(ingredient, fluid) || (JuiceData.makers(fluid) != null
                && original.call(ingredient, JuiceData.unsignedCopy(fluid)));
    }

    @WrapOperation(method = {"lambda$matchItemAndFluid$2", "lambda$fillItem$1", "lambda$fillItem$0"},
            at = @At(value = "INVOKE",
                    target = "Lnet/neoforged/neoforge/fluids/crafting/SizedFluidIngredient;test(Lnet/neoforged/neoforge/fluids/FluidStack;)Z"))
    private static boolean tavernJuice$matchSizedFluid(SizedFluidIngredient ingredient, FluidStack fluid,
                                                      Operation<Boolean> original) {
        return original.call(ingredient, fluid) || (JuiceData.makers(fluid) != null
                && original.call(ingredient, JuiceData.unsignedCopy(fluid)));
    }

    @WrapMethod(method = "fillItem")
    private static ItemStack tavernJuice$preserveMakers(Level level, int amount, ItemStack container,
                                                       FluidStack fluid, Operation<ItemStack> original) {
        FluidStack portion = JuiceData.makers(fluid) == null ? FluidStack.EMPTY : fluid.copyWithAmount(amount);
        ItemStack result = original.call(level, amount, container, fluid);
        if (result.getItem() instanceof DrinkBlockItem) JuiceData.copyMakers(portion, result, amount);
        return result;
    }
}
