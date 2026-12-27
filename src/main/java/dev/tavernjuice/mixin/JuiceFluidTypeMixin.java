package dev.tavernjuice.mixin;

import dev.tavernjuice.JuiceData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FluidType.class, remap = false)
abstract class JuiceFluidTypeMixin {
    @Inject(method = "getBucket", at = @At("RETURN"))
    private void tavernJuice$writeBucketMakers(FluidStack fluid, CallbackInfoReturnable<ItemStack> callback) {
        JuiceData.copyMakers(fluid, callback.getReturnValue());
    }
}
