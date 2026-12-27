package dev.tavernjuice.block;

import com.github.ysbbbbbb.kaleidoscopetavern.api.blockentity.ITapBehavior;
import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.TapBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

public final class FluidMachineTapBehavior implements ITapBehavior {
    @Override
    public boolean isMatch(Level level, @Nullable Player player, BlockPos tapPos, BlockState tapState,
                           BlockState sourceState, BlockState destinationState) {
        return transfer(level, tapPos, tapState, false);
    }

    @Override
    public ParticleOptions onStartExtract(Level level, @Nullable Player player, BlockPos tapPos, BlockState tapState,
                                          BlockState sourceState, BlockState destinationState) {
        IFluidHandler source = output(level, tapPos, tapState);
        return source != null && source.getFluidInTank(0).is(Fluids.LAVA)
                ? ModParticles.LAVA_TAP_DRIP.get() : ModParticles.WATER_TAP_DRIP.get();
    }

    @Override
    public void onEndExtract(Level level, BlockPos tapPos, BlockState tapState,
                             BlockState sourceState, BlockState destinationState) {
        if (!level.isClientSide && transfer(level, tapPos, tapState, true)) {
            level.playSound(null, tapPos.below(), SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1, 1);
            ITapBehavior.sendParticles(level, tapPos);
        }
    }

    @Nullable
    private static IFluidHandler output(Level level, BlockPos tapPos, BlockState tapState) {
        Direction side = tapState.getValue(TapBlock.FACING);
        if (level.getBlockEntity(tapPos.relative(side.getOpposite())) instanceof FluidMachineBlockEntity machine
                && machine.getBlockState().getValue(FluidMachineBlock.FACING) == side) {
            return machine.handler(side);
        }
        return null;
    }

    private static boolean transfer(Level level, BlockPos tapPos, BlockState tapState, boolean execute) {
        IFluidHandler source = output(level, tapPos, tapState);
        if (source == null || source.getFluidInTank(0).isEmpty()) return false;

        BlockPos below = tapPos.below();
        IFluidHandler destination = level.getCapability(Capabilities.FluidHandler.BLOCK, below, Direction.UP);
        if (destination != null && !FluidUtil.tryFluidTransfer(
                destination, source, FluidType.BUCKET_VOLUME, execute).isEmpty()) {
            return true;
        }

        for (ItemEntity carrier : level.getEntitiesOfClass(ItemEntity.class, new AABB(below),
                entity -> entity.getItem().is(Items.BUCKET))) {
            var filled = FluidUtil.tryFillContainer(carrier.getItem(), source, FluidType.BUCKET_VOLUME, null, execute);
            if (!filled.isSuccess()) continue;
            if (execute) {
                if (carrier.getItem().getCount() == 1) {
                    carrier.setItem(filled.getResult());
                } else {
                    var remainder = carrier.getItem().copy();
                    remainder.shrink(1);
                    carrier.setItem(remainder);
                    var product = new ItemEntity(level, carrier.getX(), carrier.getY(), carrier.getZ(), filled.getResult());
                    product.setDefaultPickUpDelay();
                    level.addFreshEntity(product);
                }
            }
            return true;
        }
        return false;
    }
}
