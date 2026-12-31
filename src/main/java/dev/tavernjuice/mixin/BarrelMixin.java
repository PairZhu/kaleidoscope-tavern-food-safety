package dev.tavernjuice.mixin;

import com.github.ysbbbbbb.kaleidoscopetavern.blockentity.brew.BarrelBlockEntity;
import com.github.ysbbbbbb.kaleidoscopetavern.crafting.container.BarrelRecipeContainer;
import com.github.ysbbbbbb.kaleidoscopetavern.crafting.recipe.BarrelRecipe;
import com.github.ysbbbbbb.kaleidoscopetavern.item.BottleBlockItem;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tavernjuice.BuiltinBrewing;
import dev.tavernjuice.JuiceData;
import dev.tavernjuice.block.BarrelJuiceTank;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = BarrelBlockEntity.class, remap = false)
abstract class BarrelMixin {
    @Shadow public abstract FluidTank getFluid();
    @Shadow public abstract int getBrewLevel();

    @Unique
    private ItemStack tavernJuice$placedBottle;

    @WrapOperation(method = "addFluid", at = @At(value = "INVOKE",
            target = "Lcom/github/ysbbbbbb/kaleidoscopetavern/util/FluidUtils;emptyItem(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/neoforged/neoforge/fluids/capability/IFluidHandler;I)Z"))
    private boolean tavernJuice$mergeContainerJuice(LivingEntity user, ItemStack container, IFluidHandler target,
                                                    int amount, Operation<Boolean> original) {
        if (target instanceof FluidTank tank
                && (container.getItem() instanceof BucketItem || container.getItem() instanceof BottleBlockItem)) {
            target = new BarrelJuiceTank(tank);
        }
        return original.call(user, container, target, amount);
    }

    @WrapOperation(method = "lambda$tick$0", at = @At(value = "INVOKE",
            target = "Lcom/github/ysbbbbbb/kaleidoscopetavern/crafting/recipe/BarrelRecipe;assemble(Lcom/github/ysbbbbbb/kaleidoscopetavern/crafting/container/BarrelRecipeContainer;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack tavernJuice$recordBrew(BarrelRecipe recipe, BarrelRecipeContainer container,
                                             HolderLookup.Provider registries, Operation<ItemStack> original,
                                             @Local(argsOnly = true) Level level,
                                             @Local(argsOnly = true) RecipeHolder<?> holder) {
        ItemStack result = original.call(recipe, container, registries);
        FluidStack juice = getFluid().getFluid();
        if (level instanceof ServerLevel serverLevel && JuiceData.isGrapeJuice(juice)
                && JuiceData.makers(juice) != null
                && BuiltinBrewing.isUnmodified(holder.id(), serverLevel.getServer().getResourceManager())) {
            JuiceData.copyMakers(juice, result);
        }
        return result;
    }

    @Inject(method = "extractOneOutput", at = @At("RETURN"), cancellable = true)
    private void tavernJuice$restoreExtractedBottle(ItemStack recipeResult,
                                                    CallbackInfoReturnable<ItemStack> callback,
                                                    @Local(index = 2) ItemStack stored) {
        if (callback.getReturnValue().isEmpty() || !stored.has(JuiceData.component())) return;
        ItemStack result = stored.copyWithCount(1);
        if (result.getItem() instanceof BottleBlockItem) BottleBlockItem.setBrewLevel(result, getBrewLevel());
        callback.setReturnValue(result);
    }

    @WrapOperation(method = {"transformPlacedCarrier", "transformItemCarrier"}, at = @At(value = "INVOKE",
            target = "Lcom/github/ysbbbbbb/kaleidoscopetavern/blockentity/brew/BarrelBlockEntity;placeBottleResult(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Lcom/github/ysbbbbbb/kaleidoscopetavern/item/BottleBlockItem;)V"))
    private void tavernJuice$trackPlacedBottle(BarrelBlockEntity barrel, Level level, BlockPos pos,
                                               BlockState state, BottleBlockItem item, Operation<Void> original,
                                               @Local(index = 5) ItemStack extracted) {
        ItemStack previous = tavernJuice$placedBottle;
        tavernJuice$placedBottle = extracted;
        try {
            original.call(barrel, level, pos, state, item);
        } finally {
            tavernJuice$placedBottle = previous;
        }
    }

    @WrapOperation(method = "placeBottleResult", at = @At(value = "INVOKE",
            target = "Lcom/github/ysbbbbbb/kaleidoscopetavern/item/BottleBlockItem;getFilledStack(I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack tavernJuice$placeSignedBottle(BottleBlockItem item, int brewLevel, Operation<ItemStack> original) {
        if (tavernJuice$placedBottle != null && tavernJuice$placedBottle.has(JuiceData.component())) {
            return tavernJuice$placedBottle;
        }
        return original.call(item, brewLevel);
    }
}
