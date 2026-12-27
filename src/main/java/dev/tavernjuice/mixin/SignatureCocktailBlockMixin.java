package dev.tavernjuice.mixin;

import com.github.ysbbbbbb.kaleidoscopetavern.block.mixology.SignatureCocktailBlock;
import dev.tavernjuice.block.CocktailMakersBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(SignatureCocktailBlock.class)
abstract class SignatureCocktailBlockMixin {
    @Inject(method = "setPlacedBy", at = @At("RETURN"))
    private void tavernJuice$storePlacedMakers(Level level, BlockPos pos, BlockState state, LivingEntity placer,
                                               ItemStack cocktail, CallbackInfo callback) {
        CocktailMakersBlockEntity.storeMakers(level, pos, cocktail);
    }

    @Inject(method = "getDrops", at = @At("RETURN"))
    private void tavernJuice$restoreDroppedMakers(BlockState state, LootParams.Builder params,
                                                  CallbackInfoReturnable<List<ItemStack>> callback) {
        CocktailMakersBlockEntity.restoreMakers(params.getOptionalParameter(LootContextParams.BLOCK_ENTITY),
                state.getBlock().asItem(), callback.getReturnValue());
    }
}
