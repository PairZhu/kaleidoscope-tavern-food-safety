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

@Pseudo
@Mixin(targets = "com.yision.creategearsandtavern.registry.CGTItems$KaleidoscopeDrinkBottleFluidHandler", remap = false)
abstract class GearsWineBottleMixin {
    @WrapOperation(method = "<init>", at = @At(value = "INVOKE",
            target = "Lcom/yision/creategearsandtavern/registry/CGTFluids;of(Lnet/minecraft/resources/ResourceLocation;II)Lnet/neoforged/neoforge/fluids/FluidStack;"))
    private FluidStack tavernJuice$preserveMakers(ResourceLocation id, int amount, int quality,
                                                 Operation<FluidStack> original, ItemStack bottle, ResourceLocation drinkId) {
        FluidStack fluid = original.call(id, amount, quality);
        return JuiceData.withMakers(fluid, JuiceData.itemMakers(bottle), fluid.getAmount());
    }
}
