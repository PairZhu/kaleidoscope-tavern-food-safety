package dev.tavernjuice.block;

import dev.tavernjuice.JuiceData;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

public record BarrelJuiceTank(FluidTank tank) implements IFluidHandler {
    @Override
    public int fill(FluidStack resource, FluidAction action) {
        FluidStack stored = tank.getFluid();
        if (stored.isEmpty() || !JuiceData.isGrapeJuice(resource) || !tank.isFluidValid(resource)
                || FluidStack.isSameFluidSameComponents(stored, resource)
                || !JuiceData.canMix(stored, resource)) {
            return tank.fill(resource, action);
        }

        int accepted = Math.min(tank.getSpace(), resource.getAmount());
        if (accepted > 0 && action.execute()) {
            tank.setFluid(JuiceData.mix(stored, resource.copyWithAmount(accepted)));
        }
        return accepted;
    }

    @Override public int getTanks() { return tank.getTanks(); }
    @Override public FluidStack getFluidInTank(int index) { return tank.getFluidInTank(index); }
    @Override public int getTankCapacity(int index) { return tank.getTankCapacity(index); }
    @Override public boolean isFluidValid(int index, FluidStack fluid) { return tank.isFluidValid(index, fluid); }
    @Override public FluidStack drain(FluidStack fluid, FluidAction action) { return tank.drain(fluid, action); }
    @Override public FluidStack drain(int amount, FluidAction action) { return tank.drain(amount, action); }
}
