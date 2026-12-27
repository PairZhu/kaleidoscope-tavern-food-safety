package dev.tavernjuice;

import com.github.ysbbbbbb.kaleidoscopetavern.block.mixology.CocktailBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.block.mixology.SignatureCocktailBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.game.tap.TapBehaviorManager;
import dev.tavernjuice.block.CocktailMakersBlockEntity;
import dev.tavernjuice.compat.FoodSafetyScripts;
import dev.tavernjuice.block.FluidMachineBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.BottleBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.DrinkBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.item.DrinkBlockItem;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModBlocks;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import dev.tavernjuice.block.FluidMachineBlockEntity;
import dev.tavernjuice.block.FluidMachineTapBehavior;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

@Mod(TavernJuice.ID)
public final class TavernJuice {
    public static final String ID = "tavern_juice_provenance";
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPES =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ID);

    public enum JuiceBottle {
        GRAPE("grape"), ICE("ice_grape"), GOLD("gold_grape"), GREEN("green_grape");

        private final String fluidPath;
        private final Supplier<DrinkBlock> block;
        private final Supplier<DrinkBlockItem> item;

        JuiceBottle(String name) {
            fluidPath = name + "_juice";
            String id = fluidPath + "_bottle";
            block = BLOCKS.register(id, () -> new DrinkBlock(2, BottleBlock.SIMPLE_BOTTLE_SHAPE,
                    BottleBlock.SIMPLE_BOTTLE_SHAPE) {
                @Override
                public boolean tryIncreaseCount(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos,
                                                net.minecraft.world.level.block.state.BlockState state, ItemStack stack) {
                    return false;
                }
            });
            item = ITEMS.register(id, () -> new DrinkBlockItem(block.get()));
        }

        public DrinkBlock block() { return block.get(); }

        public ItemStack filled(FluidStack fluid) {
            ItemStack result = new ItemStack(item.get());
            JuiceData.copyMakers(fluid, result);
            return result;
        }

        public static JuiceBottle forFluid(FluidStack fluid) {
            if (!JuiceData.isGrapeJuice(fluid)) return null;
            String path = BuiltInRegistries.FLUID.getKey(fluid.getFluid()).getPath();
            for (JuiceBottle bottle : values()) {
                if (bottle.fluidPath.equals(path)) return bottle;
            }
            return null;
        }
    }

    public static final Supplier<FluidMachineBlock> MIXER = BLOCKS.register("juice_mixer",
            () -> new FluidMachineBlock(true, BlockBehaviour.Properties.of().strength(2.5F)));
    public static final Supplier<FluidMachineBlock> FILTER = BLOCKS.register("juice_filter",
            () -> new FluidMachineBlock(false, BlockBehaviour.Properties.of().strength(2.5F)));
    public static final Supplier<BlockEntityType<FluidMachineBlockEntity>> MACHINE = BLOCK_ENTITIES.register(
            "fluid_machine", () -> BlockEntityType.Builder.of(FluidMachineBlockEntity::new,
                    MIXER.get(), FILTER.get()).build(null));
    public static final Supplier<DataComponentType<Shares>> MAKERS = COMPONENTS.register("makers",
            () -> DataComponentType.<Shares>builder().persistent(JuiceData.CODEC)
                    .networkSynchronized(ByteBufCodecs.fromCodec(JuiceData.CODEC)).build());
    public static final Supplier<AttachmentType<Shares>> COCKTAIL_MAKERS = ATTACHMENTS.register("cocktail_makers",
            () -> AttachmentType.<Shares>builder(() -> {
                throw new IllegalStateException("Cocktail makers must be set explicitly");
            }).serialize(JuiceData.CODEC).build());
    public static final Supplier<BlockEntityType<CocktailMakersBlockEntity>> COCKTAIL =
            BLOCK_ENTITIES.register("cocktail", () -> BlockEntityType.Builder.of(CocktailMakersBlockEntity::new,
                    BuiltInRegistries.BLOCK.stream()
                            .filter(block -> block instanceof CocktailBlock && !(block instanceof SignatureCocktailBlock))
                            .toArray(Block[]::new)).build(null));

    public static final Supplier<RecipeSerializer<MakerListRecipe>> MAKER_LIST = RECIPES.register(
            "maker_list", () -> new SimpleCraftingRecipeSerializer<>(MakerListRecipe::new));

    private static final Supplier<CreativeModeTab> TAB = TABS.register("food_safety",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.tavern_juice_provenance.food_safety"))
                    .icon(() -> new ItemStack(MIXER.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(MIXER.get());
                        output.accept(FILTER.get());
                    })
                    .build());

    public TavernJuice(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, FoodSafetyConfig.SPEC, FoodSafetyConfig.FILE_NAME);
        ITEMS.registerSimpleBlockItem("juice_mixer", MIXER);
        ITEMS.registerSimpleBlockItem("juice_filter", FILTER);
        JuiceBottle.values();
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        RECIPES.register(modBus);
        TABS.register(modBus);
        COMPONENTS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(TavernJuice::registerCapabilities);
        modBus.addListener(TavernJuice::registerJuiceBottleEntities);
        modBus.addListener(TavernJuice::registerTapBehaviors);
        NeoForge.EVENT_BUS.addListener(TavernJuice::addTooltip);
        NeoForge.EVENT_BUS.addListener(FoodSafetyScripts::finishDrink);
    }

    private static void registerTapBehaviors(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            var behavior = new FluidMachineTapBehavior();
            TapBehaviorManager.register(MIXER.get(), behavior);
            TapBehaviorManager.register(FILTER.get(), behavior);
        });
    }

    private static void registerJuiceBottleEntities(BlockEntityTypeAddBlocksEvent event) {
        for (JuiceBottle bottle : JuiceBottle.values()) event.modify(ModBlocks.DRINK_BE.get(), bottle.block());
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, MACHINE.get(), FluidMachineBlockEntity::handler);
    }

    private static void addTooltip(ItemTooltipEvent event) {
        Shares shares = event.getItemStack().get(MAKERS.get());
        if (shares == null) return;
        event.getToolTip().add(Component.translatable("tooltip.tavern_juice_provenance.makers")
                .withStyle(ChatFormatting.GRAY));
        JuiceData.sortedMakers(shares).limit(3).forEach(maker ->
                event.getToolTip().add(JuiceData.makerLine(maker).withStyle(ChatFormatting.GRAY)));
        if (shares.makers().size() > 3) {
            event.getToolTip().add(Component.literal("…").withStyle(ChatFormatting.GRAY));
        }
    }
}
