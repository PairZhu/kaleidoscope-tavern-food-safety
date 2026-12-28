package dev.tavernjuice.mixin;

import dev.tavernjuice.JuiceData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.resources.ResourceLocation;
import com.llamalad7.mixinextras.sugar.Local;

@Pseudo
@Mixin(targets = "com.yision.creategearsandtavern.compat.kaleidoscope.CGTKaleidoscopeBarrelFluids$BarrelFluidHandler", remap = false)
abstract class GearsWineBarrelMixin {
    @WrapOperation(method = "visibleFluid", at = @At(value = "INVOKE",
            target = "Lcom/yision/creategearsandtavern/registry/CGTFluids;of(Lnet/minecraft/resources/ResourceLocation;II)Lnet/neoforged/neoforge/fluids/FluidStack;"))
    private FluidStack tavernJuice$preserveMakers(ResourceLocation id, int amount, int quality,
                                                 Operation<FluidStack> original, @Local(ordinal = 0) ItemStack bottle) {
        FluidStack fluid = original.call(id, amount, quality);
        return JuiceData.withMakers(fluid, JuiceData.itemMakers(bottle), JuiceData.servingMb(bottle));
    }
}
