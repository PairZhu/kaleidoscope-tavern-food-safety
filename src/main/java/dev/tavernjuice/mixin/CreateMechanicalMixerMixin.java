package dev.tavernjuice.mixin;

import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import dev.tavernjuice.compat.CreateDrinkFilteringRecipe;
import dev.tavernjuice.compat.CreateMakerMixingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlockEntity", remap = false)
abstract class CreateMechanicalMixerMixin {
    @Inject(method = "getMatchingRecipes", at = @At("RETURN"), cancellable = true)
    private void tavernJuice$addMakerMixing(CallbackInfoReturnable<List<Recipe<?>>> callback) {
        if (!callback.getReturnValue().isEmpty()) return;

        BlockEntity mixer = (BlockEntity) (Object) this;
        var level = mixer.getLevel();
        if (level != null && !level.isClientSide
                && level.getBlockEntity(mixer.getBlockPos().below(2)) instanceof BasinBlockEntity basin) {
            var filtering = CreateDrinkFilteringRecipe.find(basin);
            if (filtering != null) {
                callback.setReturnValue(List.of(filtering));
                return;
            }
            var recipe = CreateMakerMixingRecipe.find(basin);
            if (recipe != null) callback.setReturnValue(List.of(recipe));
        }
    }
}
