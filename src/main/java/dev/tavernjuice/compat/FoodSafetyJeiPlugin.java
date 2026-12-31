package dev.tavernjuice.compat;

import com.mojang.authlib.GameProfile;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModBlocks;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModFluids;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModItems;
import com.mojang.logging.LogUtils;
import dev.tavernjuice.FoodSafetyConfig;
import dev.tavernjuice.JuiceData;
import dev.tavernjuice.TavernJuice;
import dev.tavernjuice.compat.FoodSafetyScripts.MakerEffect;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.ModList;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.Logger;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@JeiPlugin
public final class FoodSafetyJeiPlugin implements IModPlugin {
    private static final RecipeType<Example> MIXER = RecipeType.create(TavernJuice.ID, "juice_mixer", Example.class);
    private static final RecipeType<Example> FILTER = RecipeType.create(TavernJuice.ID, "juice_filter", Example.class);
    private static final RecipeType<MakerEffectExample> MAKER_EFFECT =
            RecipeType.create(TavernJuice.ID, "maker_effect", MakerEffectExample.class);
    private static final String TEXT = "jei." + TavernJuice.ID + ".";
    private static final ResourceLocation MAID_TYPE = ResourceLocation.parse(JuiceData.MAID_TYPE);
    private static final String WINE_FOX_MODEL = "geckolib:winefox";
    private static final ResourceLocation MAID_INFO = MAID_TYPE.withPath("maid_info");
    private static final Logger LOGGER = LogUtils.getLogger();
    private static IJeiRuntime runtime;
    private static final Map<MakerEffectPreview, MakerEffectExample> registeredMakerEffects = new HashMap<>();
    private static Set<MakerEffectPreview> shownMakerEffects = Set.of();
    private static long makerEffectRevision;

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(TavernJuice.ID, "fluid_machines");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(new MachineCategory(gui, MIXER, TavernJuice.MIXER.get()),
                new MachineCategory(gui, FILTER, TavernJuice.FILTER.get()), new MakerEffectCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        List<Fluid> juices = List.of(ModFluids.GRAPE_JUICE.get(), ModFluids.ICE_GRAPE_JUICE.get(),
                ModFluids.GOLD_GRAPE_JUICE.get(), ModFluids.GREEN_GRAPE_JUICE.get());
        List<Example> examples = juices.stream().map(Example::new).toList();
        registration.addRecipes(MIXER, examples);
        registration.addRecipes(FILTER, examples);
        registeredMakerEffects.clear();
        shownMakerEffects = currentMakerEffectPreviews();
        List<MakerEffectExample> makerEffects = new ArrayList<>();
        for (MakerEffectPreview preview : shownMakerEffects) {
            MakerEffectExample example = makerEffectExample(preview);
            registeredMakerEffects.put(preview, example);
            makerEffects.add(example);
        }
        registration.addRecipes(MAKER_EFFECT, makerEffects);
        if (ModList.get().isLoaded("create")) CreateMakerMixingJei.register(registration);
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
        FoodSafetyScripts.API.setMakerEffectListener(FoodSafetyJeiPlugin::refreshMakerEffects);
        refreshMakerEffects();
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
        shownMakerEffects = Set.of();
        registeredMakerEffects.clear();
        FoodSafetyScripts.API.setMakerEffectListener(() -> {});
    }

    private static Set<MakerEffectPreview> currentMakerEffectPreviews() {
        List<Item> supported = BuiltInRegistries.ITEM.stream().filter(FoodSafetyScripts::isSupportedDrink).toList();
        Set<MakerEffectPreview> previews = new LinkedHashSet<>();
        for (MakerEffect rule : FoodSafetyScripts.API.makerEffectsForJei()) {
            List<Item> drinks = supported.stream().filter(rule::matchesDrink).toList();
            if (!drinks.isEmpty()) previews.add(new MakerEffectPreview(rule, drinks));
        }
        return previews;
    }


    private static MakerEffectExample makerEffectExample(MakerEffectPreview preview) {
        MakerEffect rule = preview.rule();
        UUID makerUuid = rule.makerUuid();
        ResourceLocation typeId = rule.isMaidRule() ? MAID_TYPE
                : makerUuid == null ? ResourceLocation.parse(rule.makerId()) : EntityType.getKey(EntityType.PLAYER);
        EntityType<?> makerType = BuiltInRegistries.ENTITY_TYPE.getOptional(typeId).orElse(null);
        Map<Item, Item> grapes = Map.of(ModItems.GRAPE_BUCKET.get(), ModItems.GRAPE.get(),
                ModItems.ICE_GRAPE_BUCKET.get(), ModItems.ICE_GRAPE.get(),
                ModItems.GOLD_GRAPE_BUCKET.get(), ModItems.GOLD_GRAPE.get(),
                ModItems.GREEN_GRAPE_BUCKET.get(), ModItems.GREEN_GRAPE.get());
        List<ItemStack> inputs = preview.drinks().stream().allMatch(grapes::containsKey)
                ? preview.drinks().stream().map(grapes::get).map(ItemStack::new).toList() : List.of();
        List<ItemStack> outputs = preview.drinks().stream().map(ItemStack::new).toList();
        return new MakerEffectExample(makerType, makerUuid, inputs, outputs, rule);
    }

    private static void refreshMakerEffects() {
        if (runtime == null) return;
        Minecraft.getInstance().execute(FoodSafetyJeiPlugin::applyMakerEffectRefresh);
    }

    private static void applyMakerEffectRefresh() {
        if (runtime == null) return;
        Set<MakerEffectPreview> current = currentMakerEffectPreviews();
        if (current.equals(shownMakerEffects)) return;

        var manager = runtime.getRecipeManager();
        for (MakerEffectPreview preview : shownMakerEffects) {
            if (!current.contains(preview)) {
                manager.hideRecipes(MAKER_EFFECT, List.of(registeredMakerEffects.get(preview)));
            }
        }
        List<MakerEffectExample> added = new ArrayList<>();
        List<MakerEffectExample> restored = new ArrayList<>();
        for (MakerEffectPreview preview : current) {
            if (shownMakerEffects.contains(preview)) continue;
            MakerEffectExample known = registeredMakerEffects.get(preview);
            if (known != null) {
                restored.add(known);
            } else {
                MakerEffectExample example = makerEffectExample(preview);
                registeredMakerEffects.put(preview, example);
                added.add(example);
            }
        }
        if (!added.isEmpty()) manager.addRecipes(MAKER_EFFECT, added);
        if (!restored.isEmpty()) manager.unhideRecipes(MAKER_EFFECT, restored);
        shownMakerEffects = current;
        makerEffectRevision++;
    }

    public static long makerEffectRevision() {
        return makerEffectRevision;
    }

    public static boolean isMakerEffectCategory(IRecipeCategory<?> category) {
        return MAKER_EFFECT.equals(category.getRecipeType());
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalysts(MIXER, TavernJuice.MIXER.get());
        registration.addRecipeCatalysts(FILTER, TavernJuice.FILTER.get());
        registration.addRecipeCatalysts(MAKER_EFFECT, ModBlocks.PRESSING_TUB.get());
    }

    private record Example(Fluid fluid) {}

    private record MakerEffectPreview(MakerEffect rule, List<Item> drinks) {}

    private record MakerEffectExample(EntityType<?> makerType, UUID makerUuid, List<ItemStack> grapes,
                                      List<ItemStack> drinks, MakerEffect rule) {}

    private static final class PlayerPreview extends RemotePlayer {
        private final PlayerAppearance fallback;
        private final CompletableFuture<PlayerAppearance> appearance;

        private PlayerPreview(ClientLevel level, UUID id) {
            super(level, new GameProfile(id, "Maker"));
            Minecraft client = Minecraft.getInstance();
            var connection = client.getConnection();
            PlayerInfo knownPlayer = connection == null ? null : connection.getPlayerInfo(id);
            String knownName = knownPlayer == null ? null : knownPlayer.getProfile().getName();
            fallback = new PlayerAppearance(knownName == null ? id.toString() : knownName, DefaultPlayerSkin.get(id));
            boolean offline = knownName != null && id.equals(UUIDUtil.createOfflinePlayerUUID(knownName));
            // Offline player UUIDs are name-based (version 3). A version 4 UUID still needs a Mojang profile.
            appearance = !offline && id.version() == 4
                    ? CompletableFuture.supplyAsync(() -> client.getMinecraftSessionService().fetchProfile(id, true),
                            Util.nonCriticalIoPool()).thenComposeAsync(result -> {
                                if (result == null || !id.equals(result.profile().getId())) {
                                    return CompletableFuture.completedFuture(fallback);
                                }
                                GameProfile profile = result.profile();
                                return client.getSkinManager().getOrLoad(profile).handle((skin, failure) ->
                                        new PlayerAppearance(profile.getName(), skin != null && skin.secure()
                                                ? skin : fallback.skin()));
                            }, client).exceptionally(failure -> fallback)
                    : CompletableFuture.completedFuture(fallback);
        }

        @Override
        public PlayerSkin getSkin() {
            return appearance.getNow(fallback).skin();
        }

        @Override
        public boolean isModelPartShown(PlayerModelPart part) {
            return true;
        }

        private Component makerName() {
            return Component.literal(appearance.getNow(fallback).name());
        }
    }

    private record PlayerAppearance(String name, PlayerSkin skin) {}

    private static final class MakerEffectCategory implements IRecipeCategory<MakerEffectExample> {
        private static final int INPUT_CENTER = 34;
        private static final int MAKER_CENTER = 94;
        private static final int OUTPUT_CENTER = 150;
        private static final int SLOT_Y = 35;
        private static final int LABEL_Y = 58;
        private static final float LABEL_SCALE = 0.8F;
        private static final PlayerSkin STEVE_SKIN = new PlayerSkin(
                ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png"),
                null, null, null, PlayerSkin.Model.WIDE, true);
        private final Component title = Component.translatable(TEXT + "maker_effect_title");
        private final IDrawable icon;
        private final Map<EntityType<?>, Optional<LivingEntity>> previews = new HashMap<>();
        private final Map<UUID, PlayerPreview> playerPreviews = new HashMap<>();
        private final Map<UUID, StoredMaidPreview> storedMaidPreviews = new HashMap<>();
        private ClientLevel previewLevel;

        private record StoredMaidPreview(CustomData source, LivingEntity entity) {}

        private MakerEffectCategory(IGuiHelper gui) {
            icon = gui.createDrawableItemLike(ModBlocks.PRESSING_TUB.get());
        }

        @Override public RecipeType<MakerEffectExample> getRecipeType() { return MAKER_EFFECT; }
        @Override public Component getTitle() { return title; }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 184; }
        @Override public int getHeight() { return 86; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, MakerEffectExample recipe, IFocusGroup focuses) {
            boolean hasGrapes = !recipe.grapes().isEmpty();
            int tubCenter = hasGrapes ? INPUT_CENTER + 13 : INPUT_CENTER;
            builder.addInputSlot(tubCenter - 8, SLOT_Y).setStandardSlotBackground()
                    .addItemStack(new ItemStack(ModBlocks.PRESSING_TUB.get()));
            var output = builder.addOutputSlot(OUTPUT_CENTER - 8, SLOT_Y).setOutputSlotBackground()
                    .addItemStacks(recipe.drinks());
            var tags = recipe.rule().drinkItemIds().stream().filter(selector -> selector.startsWith("#")).toList();
            if (!tags.isEmpty()) {
                output.addRichTooltipCallback((slot, tooltip) ->
                        tags.forEach(tag -> tooltip.add(Component.literal(tag))));
            }
            if (hasGrapes) {
                var grapes = builder.addInputSlot(INPUT_CENTER - 13 - 8, SLOT_Y).setStandardSlotBackground()
                        .addItemStacks(recipe.grapes());
                builder.createFocusLink(grapes, output);
            }
        }

        @Override
        public void draw(MakerEffectExample recipe, IRecipeSlotsView slots, GuiGraphics graphics,
                         double mouseX, double mouseY) {
            var rule = recipe.rule();
            LivingEntity maker = preview(recipe);
            if (maker != null) drawMaker(graphics, maker);
            var selectors = rule.drinkItemIds();
            if (selectors.isEmpty() || selectors.contains("*:*")) {
                drawLabel(graphics, Component.translatable(TEXT + "maker_effect_all_drinks"), OUTPUT_CENTER, 10, 64);
            } else if (selectors.size() == 1 && selectors.getFirst().startsWith("#")) {
                var tag = ResourceLocation.parse(selectors.getFirst().substring(1));
                Component tagName = Component.translatableWithFallback(tag.toLanguageKey("tag.item"),
                        "#" + tag.getPath());
                drawLabel(graphics, tagName, OUTPUT_CENTER, 10, 64);
            }
            Component makerName = makerName(recipe, maker);
            int thresholdY = drawLabel(graphics, makerName, INPUT_CENTER, LABEL_Y, 66);
            if (rule.minimumShare() > 0) {
                String percent = BigDecimal.valueOf(rule.minimumShare()).movePointRight(2)
                        .stripTrailingZeros().toPlainString();
                drawLabel(graphics, Component.translatable(TEXT + "maker_effect_threshold", percent),
                        INPUT_CENTER, thresholdY, 66);
            }
            int durationY = drawLabel(graphics, rule.displayName(), OUTPUT_CENTER, LABEL_Y, 64);
            drawLabel(graphics, Component.literal(rule.displayDuration()), OUTPUT_CENTER, durationY, 64);
        }

        private LivingEntity preview(MakerEffectExample recipe) {
            Minecraft client = Minecraft.getInstance();
            if (previewLevel != client.level) {
                previews.clear();
                playerPreviews.clear();
                storedMaidPreviews.clear();
                previewLevel = client.level;
            }
            if (previewLevel == null) return null;
            UUID id = recipe.makerUuid();
            if (id != null) {
                if (!recipe.rule().isSpecificPlayerRule()) {
                    LivingEntity maid = findMaid(id, client.player == null ? null : client.player.getInventory());
                    if (maid != null) return maid;
                }
                if (!recipe.rule().isMaidRule()) {
                    return playerPreviews.computeIfAbsent(id, uuid -> new PlayerPreview(previewLevel, uuid));
                }
            }
            if (recipe.makerType() == null) return null;
            return previews.computeIfAbsent(recipe.makerType(), this::createPreview).orElse(null);
        }

        private LivingEntity findMaid(UUID id, Inventory inventory) {
            for (Entity entity : previewLevel.entitiesForRendering()) {
                if (id.equals(entity.getUUID()) && entity instanceof LivingEntity living && isMaid(living)) {
                    return living;
                }
            }

            var component = BuiltInRegistries.DATA_COMPONENT_TYPE.get(MAID_INFO);
            if (inventory == null || component == null) return null;
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                if (!(inventory.getItem(slot).get(component) instanceof CustomData data)) continue;
                CompoundTag stored = data.getUnsafe();
                if (!stored.hasUUID("UUID") || !id.equals(stored.getUUID("UUID"))) continue;

                StoredMaidPreview cached = storedMaidPreviews.get(id);
                if (cached == null || cached.source() != data) {
                    cached = new StoredMaidPreview(data, createStoredMaid(stored));
                    storedMaidPreviews.put(id, cached);
                }
                return cached.entity();
            }
            storedMaidPreviews.remove(id);
            return null;
        }

        private LivingEntity createStoredMaid(CompoundTag stored) {
            try {
                var type = BuiltInRegistries.ENTITY_TYPE.get(MAID_TYPE);
                if (type == null || !(type.create(previewLevel) instanceof LivingEntity maid)) return null;
                CompoundTag appearance = new CompoundTag();
                for (String key : List.of("UUID", "CustomName", "model_id", "IsYsmModel",
                        "YsmModelId", "YsmModelTexture", "YsmModelName")) {
                    var tag = stored.get(key);
                    if (tag != null) appearance.put(key, tag.copy());
                }
                maid.load(appearance);
                return maid;
            } catch (RuntimeException exception) {
                LOGGER.warn("Could not load the stored maid for the JEI preview", exception);
                return null;
            }
        }

        private static boolean isMaid(LivingEntity entity) {
            return MAID_TYPE.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
        }

        private static Component makerName(MakerEffectExample recipe, LivingEntity maker) {
            UUID id = recipe.makerUuid();
            if (id != null && (recipe.rule().isMaidRule() || (maker != null && isMaid(maker)))) {
                Component name = maker != null && id.equals(maker.getUUID())
                        ? maker.getName() : Component.translatable(MAID_TYPE.toLanguageKey("entity"));
                return JuiceData.maidName(name, id);
            }
            if (maker instanceof PlayerPreview player) return player.makerName();
            return recipe.makerType() == null
                    ? Component.translatableWithFallback(MAID_TYPE.toLanguageKey("entity"), JuiceData.MAID_TYPE)
                    : recipe.makerType().getDescription();
        }

        private void drawMaker(GuiGraphics graphics, LivingEntity entity) {
            float scale = Math.min(52.0F, Math.min(55.0F / entity.getBbHeight(), 36.0F / entity.getBbWidth()));
            Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI)
                    .rotateX((float) Math.toRadians(-6))
                    .rotateY((float) Math.toRadians(15));

            float bodyYaw = entity.yBodyRot;
            float previousBodyYaw = entity.yBodyRotO;
            float headYaw = entity.yHeadRot;
            float previousHeadYaw = entity.yHeadRotO;
            float yaw = entity.getYRot();
            float previousYaw = entity.yRotO;
            float pitch = entity.getXRot();
            float previousPitch = entity.xRotO;
            try {
                // Use the vanilla inventory's forward pose, including the angles used for interpolation.
                entity.yBodyRot = entity.yBodyRotO = 180.0F;
                entity.yHeadRot = entity.yHeadRotO = 180.0F;
                entity.setYRot(180.0F);
                entity.yRotO = 180.0F;
                entity.setXRot(0.0F);
                entity.xRotO = 0.0F;

                // JEI translates the pose to the recipe. The inventory shortcut clips in screen coordinates.
                InventoryScreen.renderEntityInInventory(graphics, MAKER_CENTER, SLOT_Y + 8, scale,
                        new Vector3f(0, entity.getBbHeight() / 2, 0), rotation, null, entity);
            } finally {
                entity.yBodyRot = bodyYaw;
                entity.yBodyRotO = previousBodyYaw;
                entity.yHeadRot = headYaw;
                entity.yHeadRotO = previousHeadYaw;
                entity.setYRot(yaw);
                entity.yRotO = previousYaw;
                entity.setXRot(pitch);
                entity.xRotO = previousPitch;
            }
        }

        private Optional<LivingEntity> createPreview(EntityType<?> type) {
            if (type == EntityType.PLAYER) {
                return Optional.of(new RemotePlayer(previewLevel, new GameProfile(new UUID(0L, 0L), "Steve")) {
                    @Override
                    public PlayerSkin getSkin() {
                        return STEVE_SKIN;
                    }

                    @Override
                    public boolean isModelPartShown(PlayerModelPart part) {
                        return true;
                    }
                });
            }
            try {
                Entity entity = type.create(previewLevel);
                if (entity instanceof LivingEntity living) {
                    if (isMaid(living)) {
                        // The maid mod is optional. Its public setter is stable across mappings.
                        try {
                            living.getClass().getMethod("setModelId", String.class).invoke(living, WINE_FOX_MODEL);
                        } catch (ReflectiveOperationException exception) {
                            LOGGER.warn("Could not select the Wine Fox model for the JEI preview", exception);
                        }
                    }
                    return Optional.of(living);
                }
            } catch (RuntimeException exception) {
                LOGGER.warn("Could not create JEI maker preview entity {}", type, exception);
            }
            return Optional.empty();
        }

        private static int drawLabel(GuiGraphics graphics, Component text, int center, int y, int width) {
            var font = Minecraft.getInstance().font;
            var lines = font.split(text, (int) (width / LABEL_SCALE));
            int lineCount = Math.min(lines.size(), 2);
            var pose = graphics.pose();
            pose.pushPose();
            pose.translate(center, y, 0);
            pose.scale(LABEL_SCALE, LABEL_SCALE, 1);
            for (int index = 0; index < lineCount; index++) {
                var line = lines.get(index);
                graphics.drawString(font, line, -font.width(line) / 2, index * font.lineHeight, 0x333333, false);
            }
            pose.popPose();
            return y + (int) Math.ceil(lineCount * font.lineHeight * LABEL_SCALE) + 2;
        }
    }

    private static final class MachineCategory implements IRecipeCategory<Example> {
        private final RecipeType<Example> type;
        private final Component title;
        private final IDrawable icon;
        private final IDrawable arrow;
        private final IDrawable plus;
        private final boolean mixer;
        private final int inputAmount;

        private MachineCategory(IGuiHelper gui, RecipeType<Example> type, Block machine) {
            this.type = type;
            mixer = type.equals(MIXER);
            inputAmount = mixer ? FoodSafetyConfig.DEFAULT_MIX_UNIT : 1000;
            title = machine.getName();
            icon = gui.createDrawableItemLike(machine);
            arrow = gui.getRecipeArrow();
            plus = gui.getRecipePlusSign();
        }

        @Override
        public RecipeType<Example> getRecipeType() { return type; }

        @Override
        public Component getTitle() { return title; }

        @Override
        public IDrawable getIcon() { return icon; }

        @Override
        public int getWidth() { return 144; }

        @Override
        public int getHeight() { return 51; }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, Example recipe, IFocusGroup focuses) {
            var first = builder.addInputSlot(mixer ? 18 : 39, 3)
                    .setStandardSlotBackground().setFluidRenderer(inputAmount, true, 16, 16)
                    .addFluidStack(recipe.fluid(), inputAmount);
            if (mixer) {
                first.addRichTooltipCallback((slot, tooltip) -> tooltip.add(Component.translatable(TEXT + "mix_input")));
                builder.addInputSlot(52, 3).setStandardSlotBackground().setFluidRenderer(inputAmount, true, 16, 16)
                        .addFluidStack(recipe.fluid(), inputAmount)
                        .addRichTooltipCallback((slot, tooltip) -> tooltip.add(Component.translatable(TEXT + "mix_input")));
            }

            int output = outputAmount();
            builder.addOutputSlot(106, 3).setOutputSlotBackground().setFluidRenderer(output, true, 16, 16)
                    .addFluidStack(recipe.fluid(), output)
                    .addRichTooltipCallback((slot, tooltip) -> tooltip.add(Component.translatable(
                            TEXT + (mixer ? "mix_output" : "filter_output"))));
        }

        @Override
        public void draw(Example recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
            if (mixer) plus.draw(graphics, 38, 7);
            arrow.draw(graphics, 75, 3);
            drawCentered(graphics, Component.literal(inputAmount + " mB"), mixer ? 26 : 47, 21);
            if (mixer) drawCentered(graphics, Component.literal(inputAmount + " mB"), 60, 21);
            drawCentered(graphics, Component.literal(outputAmount() + " mB"), 114, 21);
            Component amountType = Component.translatable(TEXT + (mixer ? "default_batch" : "filter_example"));
            Component result = Component.translatable(TEXT + (mixer ? "mix_output" : "filter_output"));
            drawCentered(graphics, amountType, getWidth() / 2, 32);
            drawCentered(graphics, result, getWidth() / 2, 42);
        }

        private int outputAmount() {
            return mixer ? 2 * inputAmount : inputAmount;
        }

        private static void drawCentered(GuiGraphics graphics, Component text, int center, int y) {
            var font = Minecraft.getInstance().font;
            graphics.drawString(font, text, center - font.width(text) / 2, y, 0x555555, false);
        }
    }
}
