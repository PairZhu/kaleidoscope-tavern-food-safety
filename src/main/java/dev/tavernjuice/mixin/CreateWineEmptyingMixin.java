package dev.tavernjuice.mixin;

import dev.tavernjuice.JuiceData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.simibubi.create.content.fluids.transfer.EmptyingRecipe;
import dev.tavernjuice.Shares;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.fluids.transfer.GenericItemEmptying", remap = false)
abstract class CreateWineEmptyingMixin {
    @Inject(method = "emptyItem", at = @At("HEAD"))
    private static void tavernJuice$captureMakers(Level level, ItemStack bottle, boolean simulate,
                                                  CallbackInfoReturnable<?> callback,
                                                  @Share("makers") LocalRef<Shares> makers) {
        makers.set(JuiceData.itemMakers(bottle));
    }

    @WrapOperation(method = "emptyItem", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/fluids/transfer/EmptyingRecipe;getResultingFluid()Lnet/neoforged/neoforge/fluids/FluidStack;"))
    private static FluidStack tavernJuice$preserveMakers(EmptyingRecipe recipe, Operation<FluidStack> original,
                                                        @Share("makers") LocalRef<Shares> makers) {
        FluidStack fluid = original.call(recipe);
        return JuiceData.withMakers(fluid, makers.get(), fluid.getAmount());
    }
}
