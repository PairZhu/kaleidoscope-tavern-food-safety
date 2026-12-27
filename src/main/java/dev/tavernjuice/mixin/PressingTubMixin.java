package dev.tavernjuice.mixin;

import com.github.ysbbbbbb.kaleidoscopetavern.blockentity.brew.PressingTubBlockEntity;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tavernjuice.JuiceData;
import dev.tavernjuice.Shares;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = PressingTubBlockEntity.class, remap = false)
abstract class PressingTubMixin {
    @Unique
    private LivingEntity tavernJuice$presser;

    @WrapMethod(method = "press")
    private boolean tavernJuice$trackPresser(LivingEntity entity, float distance, Operation<Boolean> original) {
        LivingEntity previous = tavernJuice$presser;
        tavernJuice$presser = entity;
        try {
            return original.call(entity, distance);
        } finally {
            tavernJuice$presser = previous;
        }
    }

    @Redirect(method = "lambda$press$0", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/fluids/FluidStack;isSameFluidSameComponents(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/FluidStack;)Z"))
    private boolean tavernJuice$comparePressingOutput(FluidStack incoming, FluidStack stored) {
        return JuiceData.isGrapeJuice(incoming) ? JuiceData.canMix(incoming, stored)
                : FluidStack.isSameFluidSameComponents(incoming, stored);
    }

    @Redirect(method = "lambda$press$0", at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/fluids/capability/templates/FluidTank;fill(Lnet/neoforged/neoforge/fluids/FluidStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler$FluidAction;)I"))
    private int tavernJuice$recordPress(FluidTank tank, FluidStack incoming, FluidAction action) {
        if (!JuiceData.isGrapeJuice(incoming)) return tank.fill(incoming, action);
        int accepted = Math.min(tank.getSpace(), incoming.getAmount());
        if (accepted > 0 && action.execute()) {
            FluidStack addition = incoming.copyWithAmount(accepted);
            LivingEntity presser = tavernJuice$presser;
            if (presser != null && presser.getItemBySlot(EquipmentSlot.FEET).isEmpty()) {
                Shares maker = presser instanceof Player player
                        ? Shares.player(player.getUUID(), player.getGameProfile().getName())
                        : Shares.entity(BuiltInRegistries.ENTITY_TYPE.getKey(presser.getType()).toString());
                addition.set(JuiceData.component(), maker);
            }
            tank.setFluid(JuiceData.mix(tank.getFluid(), addition));
            ((PressingTubBlockEntity) (Object) this).refresh();
        }
        return accepted;
    }
}
