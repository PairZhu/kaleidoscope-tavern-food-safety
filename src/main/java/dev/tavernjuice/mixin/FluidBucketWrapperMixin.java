package dev.tavernjuice.mixin;

import dev.tavernjuice.JuiceData;
import dev.tavernjuice.Shares;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FluidBucketWrapper.class, remap = false)
abstract class FluidBucketWrapperMixin {
    @Shadow public abstract ItemStack getContainer();

    @Inject(method = "getFluid", at = @At("RETURN"))
    private void tavernJuice$readBucketMakers(CallbackInfoReturnable<FluidStack> callback) {
        FluidStack fluid = callback.getReturnValue();
        if (JuiceData.isGrapeJuice(fluid)) {
            Shares shares = getContainer().get(JuiceData.component());
            if (shares != null) fluid.set(JuiceData.component(), shares.reduced());
        }
    }
}
