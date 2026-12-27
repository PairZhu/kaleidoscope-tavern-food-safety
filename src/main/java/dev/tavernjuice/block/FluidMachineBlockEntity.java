package dev.tavernjuice.block;

import dev.tavernjuice.FoodSafetyConfig;
import dev.tavernjuice.JuiceData;
import dev.tavernjuice.TavernJuice;
import dev.tavernjuice.compat.FoodSafetyScripts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class FluidMachineBlockEntity extends BlockEntity {
    private static final int BUCKET = 1000;
    private final boolean mixer;
    private boolean processing;
    private final List<FluidTank> inputs;
    private final FluidTank output;
    private final IFluidHandler inputHandler;
    private final IFluidHandler outputHandler;
    private final IFluidHandler inspectionHandler;

    public FluidMachineBlockEntity(BlockPos pos, BlockState state) {
        super(TavernJuice.MACHINE.get(), pos, state);
        mixer = ((FluidMachineBlock) state.getBlock()).isMixer();
        inputs = mixer ? List.of(tank(BUCKET), tank(BUCKET)) : List.of(tank(BUCKET));
        output = tank(mixer ? 2 * BUCKET : BUCKET);
        inputHandler = new TankAccess(inputs, true, mixer);
        outputHandler = new TankAccess(List.of(output), false, true);
        List<FluidTank> tanks = new ArrayList<>(inputs);
        tanks.add(output);
        inspectionHandler = new TankAccess(List.copyOf(tanks), false, false);
    }

    private FluidTank tank(int capacity) {
        return new FluidTank(capacity) {
            @Override
            protected void onContentsChanged() {
                setChanged();
            }
        };
    }

    public IFluidHandler handler(@Nullable Direction side) {
        if (side == null) return inspectionHandler;
        return side == getBlockState().getValue(FluidMachineBlock.FACING) ? outputHandler : inputHandler;
    }

    public void process() {
        if (processing || (level != null && level.isClientSide)) return;
        processing = true;
        try {
            processBatch();
        } finally {
            processing = false;
        }
    }

    private void processBatch() {
        if (output.getSpace() == 0) return;
        FluidTank first = inputs.getFirst();
        if (first.isEmpty()) return;
        FluidTank second = mixer ? inputs.get(1) : null;
        FluidStack right = second == null ? FluidStack.EMPTY : second.getFluid();
        var recipe = FoodSafetyScripts.findRecipe(mixer, first.getFluid(), right);
        if (recipe != null) {
            if (first.getFluidAmount() < recipe.firstMb() || right.getAmount() < recipe.secondMb()) return;
            runBatch(first, second, recipe.firstMb(), recipe.secondMb(), recipe.createResult(first.getFluid(), right));
        } else if (mixer) {
            int available = Math.min(first.getFluidAmount(), second.getFluidAmount());
            int mixUnit = FoodSafetyConfig.MIX_UNIT.get();
            int units = Math.min(available / mixUnit, output.getSpace() / (2 * mixUnit));
            if (units == 0 || !JuiceData.canMix(first.getFluid(), second.getFluid())) return;

            int amount = units * mixUnit;
            FluidStack merged = JuiceData.mix(first.getFluid().copyWithAmount(amount),
                    second.getFluid().copyWithAmount(amount));
            runBatch(first, second, amount, amount, merged);
        } else {
            int amount = Math.min(first.getFluidAmount(), output.getSpace());
            FluidStack cleaned = JuiceData.unsignedCopy(first.getFluid()).copyWithAmount(amount);
            runBatch(first, null, amount, 0, cleaned);
        }
    }

    private void runBatch(FluidTank first, @Nullable FluidTank second, int firstMb, int secondMb, FluidStack result) {
        FluidStack left = first.getFluid().copyWithAmount(firstMb);
        FluidStack right = second == null ? FluidStack.EMPTY : second.getFluid().copyWithAmount(secondMb);
        FluidStack product = FoodSafetyScripts.process(mixer, left, right, result);
        if (product.isEmpty() || output.fill(product, IFluidHandler.FluidAction.SIMULATE) != product.getAmount()
                || first.drain(left, IFluidHandler.FluidAction.SIMULATE).getAmount() != firstMb
                || (second != null && second.drain(right, IFluidHandler.FluidAction.SIMULATE).getAmount() != secondMb)) {
            return;
        }

        first.drain(left, IFluidHandler.FluidAction.EXECUTE);
        if (second != null) second.drain(right, IFluidHandler.FluidAction.EXECUTE);
        output.fill(product, IFluidHandler.FluidAction.EXECUTE);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        for (int i = 0; i < inputs.size(); i++) {
            tag.put("input_" + i, inputs.get(i).writeToNBT(registries, new CompoundTag()));
        }
        tag.put("output", output.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        for (int i = 0; i < inputs.size(); i++) {
            inputs.get(i).readFromNBT(registries, tag.getCompound("input_" + i));
        }
        output.readFromNBT(registries, tag.getCompound("output"));
    }

    private record TankAccess(List<FluidTank> tanks, boolean canFill, boolean canDrain) implements IFluidHandler {
        @Override
        public int getTanks() {
            return tanks.size();
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return tanks.get(tank).getFluid().copy();
        }

        @Override
        public int getTankCapacity(int tank) {
            return tanks.get(tank).getCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return canFill && tanks.get(tank).isFluidValid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (!canFill || resource.isEmpty()) return 0;
            int filled = 0;
            for (FluidTank tank : tanks) {
                if (!tank.isEmpty() && FluidStack.isSameFluidSameComponents(tank.getFluid(), resource)) {
                    filled += tank.fill(resource.copyWithAmount(resource.getAmount() - filled), action);
                    if (filled == resource.getAmount()) return filled;
                }
            }
            for (FluidTank tank : tanks) {
                if (tank.isEmpty()) {
                    filled += tank.fill(resource.copyWithAmount(resource.getAmount() - filled), action);
                    if (filled == resource.getAmount()) return filled;
                }
            }
            return filled;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (!canDrain || resource.isEmpty()) return FluidStack.EMPTY;
            for (FluidTank tank : tanks) {
                FluidStack drained = tank.drain(resource, action);
                if (!drained.isEmpty()) return drained;
            }
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            if (!canDrain || maxDrain <= 0) return FluidStack.EMPTY;
            for (FluidTank tank : tanks) {
                FluidStack drained = tank.drain(maxDrain, action);
                if (!drained.isEmpty()) return drained;
            }
            return FluidStack.EMPTY;
        }
    }
}
