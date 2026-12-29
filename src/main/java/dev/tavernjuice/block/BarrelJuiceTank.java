package dev.tavernjuice.block;

import dev.tavernjuice.JuiceData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

public final class BarrelJuiceTank extends FluidTank {
    private final BlockEntity barrel;

    public BarrelJuiceTank(int capacity, BlockEntity barrel) {
        super(capacity);
        this.barrel = barrel;
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        FluidStack stored = getFluid();
        if (stored.isEmpty() || !JuiceData.isGrapeJuice(resource)
                || FluidStack.isSameFluidSameComponents(stored, resource)
                || !JuiceData.canMix(stored, resource)) {
            return super.fill(resource, action);
        }

        int accepted = Math.min(getSpace(), resource.getAmount());
        if (accepted > 0 && action.execute()) {
            setFluid(JuiceData.mix(stored, resource.copyWithAmount(accepted)));
            barrel.setChanged();
        }
        return accepted;
    }
}
