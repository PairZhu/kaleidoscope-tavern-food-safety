package dev.tavernjuice.mixin;

import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.PressingTubBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.blockentity.brew.PressingTubBlockEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import dev.tavernjuice.JuiceData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = PressingTubBlock.class, remap = false)
abstract class PressingTubBlockMixin {
    @WrapOperation(method = "pickupBlock", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/fluids/capability/templates/FluidTank;drain(ILnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)Lnet/neoforged/neoforge/fluids/FluidStack;"))
    private FluidStack tavernJuice$captureJuice(FluidTank tank, int amount, FluidAction action,
                                                Operation<FluidStack> original,
                                                @Share("drained") LocalRef<FluidStack> drained) {
        FluidStack result = original.call(tank, amount, action);
        drained.set(result);
        return result;
    }

    @WrapOperation(method = "pickupBlock", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/Item;getDefaultInstance()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack tavernJuice$signBucket(Item item, Operation<ItemStack> original,
                                            @Share("drained") LocalRef<FluidStack> drained) {
        ItemStack result = original.call(item);
        JuiceData.copyMakers(drained.get(), result);
        return result;
    }
}
