package dev.tavernjuice.block;

import com.mojang.serialization.MapCodec;
import dev.tavernjuice.TavernJuice;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

public final class FluidMachineBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final MapCodec<FluidMachineBlock> MIXER_CODEC =
            simpleCodec(properties -> new FluidMachineBlock(true, properties));
    private static final MapCodec<FluidMachineBlock> FILTER_CODEC =
            simpleCodec(properties -> new FluidMachineBlock(false, properties));
    private final boolean mixer;

    public FluidMachineBlock(boolean mixer, Properties properties) {
        super(properties);
        this.mixer = mixer;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    boolean isMixer() {
        return mixer;
    }

    @Override
    protected MapCodec<FluidMachineBlock> codec() {
        return mixer ? MIXER_CODEC : FILTER_CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluidMachineBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                 BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, TavernJuice.MACHINE.get(),
                (world, pos, machineState, machine) -> machine.process());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                Player player, InteractionHand hand, BlockHitResult hit) {
        Direction side = hit.getDirection();
        boolean bucket = stack.is(Items.BUCKET) || stack.getItem() instanceof BucketItem;
        if (bucket && side != Direction.UP) return ItemInteractionResult.FAIL;
        if (side == state.getValue(FACING)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (FluidUtil.getFluidHandler(stack.copyWithCount(1)).isEmpty()
                || !(level.getBlockEntity(pos) instanceof FluidMachineBlockEntity machine)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        IFluidHandler handler = stack.is(Items.BUCKET) ? machine.bucketInput() : machine.handler(side);
        if (handler != null && FluidUtil.interactWithFluidHandler(player, hand, handler)) {
            return ItemInteractionResult.CONSUME;
        }
        return bucket ? ItemInteractionResult.FAIL : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
}
