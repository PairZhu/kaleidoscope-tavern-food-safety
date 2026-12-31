package dev.tavernjuice;

import com.github.ysbbbbbb.kaleidoscopetavern.block.mixology.CocktailBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.block.mixology.SignatureCocktailBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.game.tap.TapBehaviorManager;
import dev.tavernjuice.block.CocktailMakersBlockEntity;
import dev.tavernjuice.compat.FoodSafetyScripts;
import dev.tavernjuice.compat.FoodSafetyNetwork;
import dev.tavernjuice.compat.MakerEffectConfig;
import dev.tavernjuice.block.FluidMachineBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModBlocks;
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
import net.minecraft.world.item.Item;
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

    private static final Supplier<Item> TAB_ICON = ITEMS.registerSimpleItem("food_safety_icon");

    private static final Supplier<CreativeModeTab> TAB = TABS.register("food_safety",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.tavern_juice_provenance.food_safety"))
                    .icon(() -> new ItemStack(TAB_ICON.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(MIXER.get());
                        output.accept(FILTER.get());
                    })
                    .build());

    public TavernJuice(IEventBus modBus, ModContainer container) {
        FoodSafetyConfig.prepareDirectory();
        container.registerConfig(ModConfig.Type.COMMON, FoodSafetyConfig.SPEC, FoodSafetyConfig.FILE_NAME);
        ITEMS.registerSimpleBlockItem("juice_mixer", MIXER);
        ITEMS.registerSimpleBlockItem("juice_filter", FILTER);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        RECIPES.register(modBus);
        TABS.register(modBus);
        COMPONENTS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        ATTACHMENTS.register(modBus);
        modBus.addListener(TavernJuice::registerCapabilities);
        modBus.addListener(TavernJuice::registerTapBehaviors);
        modBus.addListener(FoodSafetyNetwork::registerPayloads);
        NeoForge.EVENT_BUS.addListener(TavernJuice::addTooltip);
        NeoForge.EVENT_BUS.addListener(FoodSafetyScripts::finishDrink);
        NeoForge.EVENT_BUS.addListener(FoodSafetyNetwork::onPlayerLogin);
        NeoForge.EVENT_BUS.addListener(FoodSafetyNetwork::onServerTick);
        NeoForge.EVENT_BUS.addListener(FoodSafetyNetwork::onTagsUpdated);
        NeoForge.EVENT_BUS.addListener(MakerEffectConfig::onAddReloadListeners);
    }

    private static void registerTapBehaviors(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            var behavior = new FluidMachineTapBehavior();
            TapBehaviorManager.register(MIXER.get(), behavior);
            TapBehaviorManager.register(FILTER.get(), behavior);
        });
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, MACHINE.get(), FluidMachineBlockEntity::handler);
    }

    private static void addTooltip(ItemTooltipEvent event) {
        Shares shares = JuiceData.itemMakers(event.getItemStack());
        if (shares == null) return;
        event.getToolTip().add(Component.translatable("tooltip.tavern_juice_provenance.makers", shares.makers().size())
                .withStyle(ChatFormatting.GRAY));
        JuiceData.sortedMakers(shares).limit(3).forEach(maker ->
                event.getToolTip().add(JuiceData.makerLine(maker).withStyle(ChatFormatting.GRAY)));
        if (shares.makers().size() > 3) {
            event.getToolTip().add(Component.literal("…").withStyle(ChatFormatting.GRAY));
        }
    }
}
