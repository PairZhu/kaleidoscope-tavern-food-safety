package dev.tavernjuice.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tavernjuice.JuiceData;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import snownee.jade.api.fluid.JadeFluidObject;

@Pseudo
@Mixin(targets = "snownee.jade.api.view.FluidView", remap = false)
abstract class JadeFluidViewMixin {
    @WrapOperation(method = "readDefault(Lnet/minecraft/nbt/CompoundTag;Lcom/mojang/serialization/DynamicOps;)Lsnownee/jade/api/view/FluidView;",
            at = @At(value = "INVOKE",
                    target = "Lsnownee/jade/util/CommonProxy;getFluidName(Lsnownee/jade/api/fluid/JadeFluidObject;)Lnet/minecraft/network/chat/Component;"))
    private static Component tavernJuice$showMakerSummary(JadeFluidObject fluid, Operation<Component> original) {
        Component name = original.call(fluid);
        if (fluid.isEmpty()) return name;

        var makers = fluid.getComponents().get(JuiceData.component());
        if (makers == null || makers.isEmpty()) return name;

        var shares = makers.get();
        var first = JuiceData.sortedMakers(shares).findFirst().orElseThrow();
        return Component.translatable("tooltip.tavern_juice_provenance.fluid_makers",
                name, JuiceData.makerName(first), shares.makers().size());
    }
}
