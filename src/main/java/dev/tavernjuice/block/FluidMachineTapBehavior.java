package dev.tavernjuice.block;

import com.github.ysbbbbbb.kaleidoscopetavern.api.blockentity.ITapBehavior;
import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.TapBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.game.tap.impl.LavaCauldronTapBehavior;
import com.github.ysbbbbbb.kaleidoscopetavern.game.tap.impl.WaterCauldronTapBehavior;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModBlocks;
import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.BottleBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.blockentity.brew.DrinkBlockEntity;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModParticles;
import com.github.ysbbbbbb.kaleidoscopetavern.item.DrinkBlockItem;
import dev.tavernjuice.compat.CreateBottleFilling;
import net.neoforged.fml.ModList;
import dev.tavernjuice.TavernJuice.JuiceBottle;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

public final class FluidMachineTapBehavior implements ITapBehavior {
    private static final ITapBehavior WATER = new WaterCauldronTapBehavior();
    private static final ITapBehavior LAVA = new LavaCauldronTapBehavior();
    private static final int BOTTLE_VOLUME = FluidType.BUCKET_VOLUME / 4;

    @Override
    public boolean isMatch(Level level, @Nullable Player player, BlockPos tapPos, BlockState tapState,
                           BlockState sourceState, BlockState destinationState) {
        return findExtraction(level, player, tapPos, tapState, sourceState, destinationState) != null;
    }

    @Override
    public ParticleOptions onStartExtract(Level level, @Nullable Player player, BlockPos tapPos, BlockState tapState,
                                          BlockState sourceState, BlockState destinationState) {
        Extraction extraction = findExtraction(level, player, tapPos, tapState, sourceState, destinationState);
        if (extraction == null) return null;
        if (!extraction.bottle().isEmpty()) return ModParticles.WATER_TAP_DRIP.get();
        return extraction.behavior().onStartExtract(level, player, tapPos, tapState, sourceState, destinationState);
    }

    @Override
    public void onEndExtract(Level level, BlockPos tapPos, BlockState tapState,
                             BlockState sourceState, BlockState destinationState) {
        if (level.isClientSide) return;
        Extraction extraction = findExtraction(level, null, tapPos, tapState, sourceState, destinationState);
        if (extraction == null) return;

        BlockPos below = tapPos.below();
        if (!extraction.bottle().isEmpty()) {
            ItemStack bottle = extraction.bottle();
            var filledState = ((DrinkBlockItem) bottle.getItem()).getBlock().defaultBlockState()
                    .setValue(BottleBlock.FACING, destinationState.getValue(BottleBlock.FACING))
                    .setValue(BottleBlock.WATERLOGGED, destinationState.getValue(BottleBlock.WATERLOGGED));
            if (!level.setBlockAndUpdate(below, filledState)) return;
            if (!(level.getBlockEntity(below) instanceof DrinkBlockEntity drink)
                    || !drink.addItem(bottle)) {
                level.setBlockAndUpdate(below, destinationState);
                return;
            }
            drink.setChanged();
            extraction.source().drain(extraction.fluid(), IFluidHandler.FluidAction.EXECUTE);
            level.playSound(null, below, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 1, 1);
            ITapBehavior.sendParticles(level, tapPos);
            return;
        }
        extraction.behavior().onEndExtract(level, tapPos, tapState, sourceState, destinationState);
        if (level.getBlockState(below) != destinationState) {
            extraction.source().drain(extraction.fluid(), IFluidHandler.FluidAction.EXECUTE);
        }
    }

    @Nullable
    private static Extraction findExtraction(Level level, @Nullable Player player, BlockPos tapPos,
                                             BlockState tapState, BlockState sourceState, BlockState destinationState) {
        Direction side = tapState.getValue(TapBlock.FACING);
        BlockPos sourcePos = tapPos.relative(side.getOpposite());
        if (!(level.getBlockEntity(sourcePos) instanceof FluidMachineBlockEntity machine)
                || machine.getBlockState().getValue(FluidMachineBlock.FACING) != side) {
            return null;
        }

        IFluidHandler source = machine.handler(side);
        boolean emptyBottle = destinationState.is(ModBlocks.EMPTY_BOTTLE.get());
        if (emptyBottle && ModList.get().isLoaded("create")) {
            var filling = CreateBottleFilling.find(level, source.getFluidInTank(0));
            if (filling != null) {
                return new Extraction(source, filling.fluid(), null, filling.bottle());
            }
        }
        int amount = emptyBottle ? BOTTLE_VOLUME : FluidType.BUCKET_VOLUME;
        FluidStack fluid = source.drain(amount, IFluidHandler.FluidAction.SIMULATE);
        if (fluid.getAmount() != amount) return null;
        if (emptyBottle) {
            JuiceBottle juice = JuiceBottle.forFluid(fluid);
            if (juice != null) return new Extraction(source, fluid, null, juice.filled(fluid));
        }
        ITapBehavior behavior;
        if (fluid.is(Fluids.WATER)) {
            behavior = WATER;
        } else if (fluid.is(Fluids.LAVA)) {
            behavior = LAVA;
        } else {
            return null;
        }
        return behavior.isMatch(level, player, tapPos, tapState, sourceState, destinationState)
                ? new Extraction(source, fluid, behavior, ItemStack.EMPTY) : null;
    }

    private record Extraction(IFluidHandler source, FluidStack fluid, ITapBehavior behavior, ItemStack bottle) {}
}
