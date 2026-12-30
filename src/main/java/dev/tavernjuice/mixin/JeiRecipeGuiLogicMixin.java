package dev.tavernjuice.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import dev.tavernjuice.compat.FoodSafetyJeiPlugin;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.common.transfer.RecipeTransferService;
import mezz.jei.gui.recipes.lookups.ILookupState;
import mezz.jei.gui.recipes.lookups.IngredientLookupState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

@Pseudo
@Mixin(targets = "mezz.jei.gui.recipes.RecipeGuiLogic", remap = false)
abstract class JeiRecipeGuiLogicMixin {
    @Shadow @Final private IRecipeManager recipeManager;
    @Shadow @Final private RecipeTransferService recipeTransferService;
    @Shadow private ILookupState state;

    @Shadow
    private boolean setState(ILookupState state, boolean recordHistory) {
        throw new AssertionError();
    }

    @Unique private final Map<ILookupState, List<RecipeType<?>>> tavernJuice$typeFilters = new WeakHashMap<>();
    @Unique private long tavernJuice$makerEffectRevision;

    @WrapOperation(method = "showCategories", at = @At(value = "INVOKE",
            target = "Lmezz/jei/gui/recipes/lookups/IngredientLookupState;create(Lmezz/jei/api/recipe/IRecipeManager;Lmezz/jei/api/recipe/IFocusGroup;Ljava/util/List;Lmezz/jei/common/transfer/RecipeTransferService;)Lmezz/jei/gui/recipes/lookups/ILookupState;"))
    private ILookupState tavernJuice$rememberCategoryFilter(IRecipeManager manager, IFocusGroup focuses,
            List<IRecipeCategory<?>> categories, RecipeTransferService transfers, Operation<ILookupState> original,
            @Local(argsOnly = true) List<RecipeType<?>> types) {
        ILookupState lookup = original.call(manager, focuses, categories, transfers);
        tavernJuice$typeFilters.put(lookup, List.copyOf(types));
        return lookup;
    }

    @Inject(method = {"back", "forward"}, at = @At("RETURN"))
    private void tavernJuice$refreshHistoryEntry(CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValueZ()) tavernJuice$makerEffectRevision = -1;
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void tavernJuice$refreshOpenRecipes(CallbackInfo callback) {
        long revision = FoodSafetyJeiPlugin.makerEffectRevision();
        if (tavernJuice$makerEffectRevision == revision) return;
        tavernJuice$makerEffectRevision = revision;
        if (!(state instanceof IngredientLookupState) || state.getRecipeCategories().isEmpty()) return;

        IRecipeCategory<?> selected = state.getFocusedRecipes().getRecipeCategory();
        List<RecipeType<?>> types = tavernJuice$typeFilters.get(state);
        IFocusGroup focuses = state.getFocuses();
        var lookup = recipeManager.createRecipeCategoryLookup().limitFocus(focuses.getAllFocuses());
        if (types != null) lookup.limitTypes(types);
        List<IRecipeCategory<?>> categories = lookup.get().toList();
        if (categories.isEmpty()) categories = List.of(selected);
        if (!FoodSafetyJeiPlugin.isMakerEffectCategory(selected)
                && categories.size() == state.getRecipeCategories().size()
                && state.getRecipeCategories().containsAll(categories)) return;

        ILookupState refreshed = IngredientLookupState.create(recipeManager, focuses, categories, recipeTransferService);
        if (refreshed.moveToRecipeCategory(selected)) {
            refreshed.setRecipesPerPage(state.getRecipesPerPage());
            int page = Math.min(state.getRecipeIndex() / state.getRecipesPerPage(), refreshed.pageCount() - 1);
            for (int i = 0; i < page; i++) refreshed.nextPage();
        }
        if (types != null) tavernJuice$typeFilters.put(refreshed, types);
        setState(refreshed, false);
    }
}
