package dev.tavernjuice.block;

import dev.tavernjuice.JuiceData;
import dev.tavernjuice.TavernJuice;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public final class CocktailMakersBlockEntity extends BlockEntity {
    public CocktailMakersBlockEntity(BlockPos pos, BlockState state) {
        super(TavernJuice.COCKTAIL.get(), pos, state);
    }

    public static void storeMakers(Level level, BlockPos pos, ItemStack cocktail) {
        var shares = cocktail.get(JuiceData.component());
        if (!level.isClientSide && shares != null
                && level.getBlockState(pos).is(net.minecraft.world.level.block.Block.byItem(cocktail.getItem()))) {
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity != null) entity.setData(TavernJuice.COCKTAIL_MAKERS, shares);
        }
    }

    public static void restoreMakers(BlockEntity entity, Item cocktail, List<ItemStack> drops) {
        if (entity == null) return;
        var shares = entity.getExistingDataOrNull(TavernJuice.COCKTAIL_MAKERS);
        if (shares != null) {
            for (ItemStack drop : drops) {
                if (drop.is(cocktail)) drop.set(JuiceData.component(), shares);
            }
        }
    }
}
