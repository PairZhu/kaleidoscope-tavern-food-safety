package dev.tavernjuice.mixin;

import com.github.ysbbbbbb.kaleidoscopetavern.block.mixology.CocktailBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.block.mixology.GlasswareBlock;
import dev.tavernjuice.block.CocktailMakersBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;

import java.util.List;

@Mixin(CocktailBlock.class)
abstract class CocktailBlockMixin extends GlasswareBlock implements EntityBlock {
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CocktailMakersBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack cocktail) {
        super.setPlacedBy(level, pos, state, placer, cocktail);
        CocktailMakersBlockEntity.storeMakers(level, pos, cocktail);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        CocktailMakersBlockEntity.restoreMakers(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY),
                state.getBlock().asItem(), drops);
        return drops;
    }
}
