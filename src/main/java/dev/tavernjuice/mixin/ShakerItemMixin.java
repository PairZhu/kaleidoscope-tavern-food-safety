package dev.tavernjuice.mixin;

import com.github.ysbbbbbb.kaleidoscopetavern.crafting.recipe.ShakerRecipe;
import com.github.ysbbbbbb.kaleidoscopetavern.item.ShakerItem;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tavernjuice.BuiltinBrewing;
import dev.tavernjuice.FoodSafetyConfig;
import dev.tavernjuice.JuiceData;
import dev.tavernjuice.Shares;
import dev.tavernjuice.block.CocktailMakersBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;
import java.util.function.Consumer;

@Mixin(value = ShakerItem.class, remap = false)
abstract class ShakerItemMixin {
    @WrapOperation(method = {"releaseUsing", "lambda$handRecipe$1"}, at = @At(value = "INVOKE",
            target = "Lcom/github/ysbbbbbb/kaleidoscopetavern/item/ShakerItem;setResult(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)V"))
    private static void tavernJuice$writeFallback(ItemStack shaker, ItemStack result, Operation<Void> original) {
        original.call(shaker, tavernJuice$sign(shaker, result));
    }

    @WrapOperation(method = "handRecipe", at = @At(value = "INVOKE",
            target = "Ljava/util/Optional;ifPresentOrElse(Ljava/util/function/Consumer;Ljava/lang/Runnable;)V"))
    private void tavernJuice$writeRecipe(Optional<RecipeHolder<ShakerRecipe>> recipe,
                                         Consumer<RecipeHolder<ShakerRecipe>> present, Runnable absent,
                                         Operation<Void> original, Level level, ItemStack shaker) {
        original.call(recipe, (Consumer<RecipeHolder<ShakerRecipe>>) holder -> {
            present.accept(holder);
            if (level instanceof ServerLevel serverLevel && BuiltinBrewing.isUnmodifiedShakerRecipe(
                    holder.id(), serverLevel.getServer().getResourceManager())) {
                ItemStack result = ShakerItem.getResult(shaker);
                ShakerItem.setResult(shaker, tavernJuice$sign(shaker, result));
            }
        }, absent);
    }

    @Unique
    private static ItemStack tavernJuice$sign(ItemStack shaker, ItemStack result) {
        if (result.isEmpty()) return result;
        var storage = ShakerItem.getStorage(shaker);
        var component = JuiceData.component();
        ItemStack first = storage.getStackInSlot(0);
        ItemStack second = storage.getStackInSlot(1);
        ItemStack third = storage.getStackInSlot(2);
        Shares shares = Shares.combineCocktail(JuiceData.itemMakers(first), JuiceData.servingMb(first),
                JuiceData.itemMakers(second), JuiceData.servingMb(second),
                JuiceData.itemMakers(third), JuiceData.servingMb(third), FoodSafetyConfig.MAX_MAKERS.get());
        if (shares == null) return result;
        ItemStack signed = result.copy();
        signed.set(component, shares);
        return signed;
    }

    @Inject(method = "pourResult", at = @At(value = "INVOKE",
            target = "Lcom/github/ysbbbbbb/kaleidoscopetavern/item/ShakerItem;removeAll(Lnet/minecraft/world/item/ItemStack;)V"))
    private void tavernJuice$storePouredMakers(Level level, ItemStack shaker, BlockPos pos, BlockState state,
                                              CallbackInfo callback) {
        CocktailMakersBlockEntity.storeMakers(level, pos, ShakerItem.getResult(shaker));
    }
}
