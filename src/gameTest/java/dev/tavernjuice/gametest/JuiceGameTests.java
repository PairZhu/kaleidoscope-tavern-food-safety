package dev.tavernjuice.gametest;

import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.TapBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.block.brew.BarrelBlock;
import com.github.ysbbbbbb.kaleidoscopetavern.blockentity.brew.BarrelBlockEntity;
import com.github.ysbbbbbb.kaleidoscopetavern.blockentity.brew.DrinkBlockEntity;
import com.github.ysbbbbbb.kaleidoscopetavern.blockentity.brew.PressingTubBlockEntity;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModBlocks;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModFluids;
import com.github.ysbbbbbb.kaleidoscopetavern.init.ModItems;
import com.github.ysbbbbbb.kaleidoscopetavern.item.BottleBlockItem;
import com.github.ysbbbbbb.kaleidoscopetavern.item.ShakerItem;
import dev.tavernjuice.BuiltinBrewing;
import dev.tavernjuice.JuiceData;
import dev.tavernjuice.MakerListRecipe;
import dev.tavernjuice.Shares;
import dev.tavernjuice.TavernJuice;
import dev.tavernjuice.compat.FoodSafetyScripts;
import dev.tavernjuice.block.FluidMachineBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.neoforged.fml.ModList;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;
import java.util.UUID;

import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
import static net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE;

@GameTestHolder(TavernJuice.ID)
@PrefixGameTestTemplate(false)
public final class JuiceGameTests {
    private static final BlockPos MACHINE = new BlockPos(2, 2, 2);
    private static final Shares FIRST = Shares.individual(new UUID(0, 1), "Player");
    private static final Shares SECOND = Shares.individual(new UUID(0, 2), "Villager");

    @GameTest(template = "test_empty")
    public static void shakerMakers(GameTestHelper test) {
        var level = test.getLevel();
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var shaker = new ItemStack(ModItems.SHAKER.get());
        var ingredients = new ItemStackHandler(3);
        String[] drinks = {"wine", "champagne", "brandy"};
        for (int i = 0; i < drinks.length; i++) {
            var stack = new ItemStack(BuiltInRegistries.ITEM.get(
                    ResourceLocation.fromNamespaceAndPath("kaleidoscope_tavern", drinks[i])));
            if (i < 2) stack.set(JuiceData.component(), FIRST);
            ingredients.setStackInSlot(i, stack);
        }
        var shakerItem = (ShakerItem) shaker.getItem();
        var expected = new Shares(List.of(new Shares.Maker(new UUID(0, 1), "Player", 2_000_000)));
        BlockPos relative = new BlockPos(2, 2, 2);
        BlockPos pos = test.absolutePos(relative);
        for (int ticks : new int[]{30, 75, 90}) {
            ShakerItem.setStorage(shaker, ingredients);
            shakerItem.releaseUsing(shaker, level, player, shakerItem.getUseDuration(shaker, player) - ticks);
            var result = ShakerItem.getResult(shaker);
            test.assertValueEqual(result.get(JuiceData.component()), expected, "two signed wines out of three");
            if (ticks == 90) {
                test.assertValueEqual(BuiltInRegistries.ITEM.getKey(result.getItem()).getPath(),
                        "allium_garden", "builtin shaker recipe");
            }
            test.setBlock(relative, ModBlocks.EMPTY_GLASSWARE.get());
            player.setItemInHand(InteractionHand.MAIN_HAND, shaker);
            shakerItem.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false)));
            var state = level.getBlockState(pos);
            var entity = level.getBlockEntity(pos);
            test.assertTrue(entity != null, "poured glass stores data");
            var saved = entity.saveWithoutMetadata(level.registryAccess());
            level.removeBlockEntity(pos);
            var restored = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(
                    pos, state, entity.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
            test.assertTrue(restored != null, "poured glass reloads");
            level.setBlockEntity(restored);
            test.assertTrue(saved.contains("neoforge:attachments"), "maker shares persist to disk");
            var drops = Block.getDrops(state, level, pos, restored);
            test.assertTrue(drops.stream().anyMatch(drop -> drop.is(result.getItem())
                    && expected.equals(drop.get(JuiceData.component()))), "poured cocktail retains makers");
        }
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void mixer(GameTestHelper test) {
        test.setBlock(MACHINE, TavernJuice.MIXER.get());
        FluidMachineBlockEntity machine = test.getBlockEntity(MACHINE);
        var input = port(test, Direction.SOUTH);
        var output = port(test, Direction.NORTH);
        test.assertValueEqual(input.getTanks(), 2, "input tanks");
        test.assertValueEqual(output.getTanks(), 1, "output tanks");
        var inspection = port(test, null);
        test.assertValueEqual(inspection.getTanks(), 3, "unsided mixer tank count");
        test.assertValueEqual(inspection.fill(juice(1000, FIRST), EXECUTE), 0, "inspection cannot fill");
        test.assertValueEqual(output.fill(juice(1000, FIRST), EXECUTE), 0, "front fill blocked");
        test.assertValueEqual(input.fill(juice(999, FIRST), SIMULATE), 999, "simulated fill");
        test.assertTrue(input.getFluidInTank(0).isEmpty(), "simulation filled an input");
        test.assertValueEqual(input.fill(juice(1500, FIRST), SIMULATE), 1000, "one fluid uses only one tank");
        test.assertValueEqual(input.fill(juice(1500, FIRST), EXECUTE), 1000, "oversized fill stops at first tank");
        test.assertValueEqual(input.fill(juice(250, FIRST), SIMULATE), 0, "full matching tank rejects simulation");
        test.assertValueEqual(input.fill(juice(250, FIRST), EXECUTE), 0, "full matching tank rejects duplicates");
        test.assertTrue(input.getFluidInTank(1).isEmpty(), "second tank remains empty");
        input.drain(100, EXECUTE);
        test.assertValueEqual(input.fill(juice(250, FIRST), SIMULATE), 100, "simulation only tops up matching tank");
        test.assertValueEqual(input.fill(juice(250, FIRST), EXECUTE), 100, "remainder cannot enter second tank");
        input.drain(1000, EXECUTE);
        input.fill(juice(249, FIRST), EXECUTE);
        input.fill(juice(1000, SECOND), EXECUTE);
        machine.process();
        test.assertTrue(output.drain(1000, SIMULATE).isEmpty(), "less than one unit mixed");
        test.assertValueEqual(input.drain(2000, SIMULATE).getAmount(), 249, "first input extraction");
        test.assertValueEqual(input.drain(juice(1000, SECOND), SIMULATE).getAmount(), 1000, "typed input extraction");
        input.fill(juice(500, FIRST), EXECUTE);
        machine.process();
        test.assertValueEqual(output.getFluidInTank(0).getAmount(), 1000, "two units mixed in one check");
        test.assertValueEqual(input.getFluidInTank(0).getAmount(), 249, "first remainder");
        test.assertValueEqual(input.getFluidInTank(1).getAmount(), 500, "second remainder");
        input.fill(juice(251, FIRST), EXECUTE);
        machine.process();
        test.assertTrue(input.getFluidInTank(0).isEmpty() && input.getFluidInTank(1).isEmpty(), "inputs not consumed");
        FluidStack merged = output.getFluidInTank(0);
        test.assertValueEqual(merged.getAmount(), 2000, "merged volume");
        test.assertValueEqual(inspection.getFluidInTank(2).getAmount(), merged.getAmount(), "inspection sees mixer output");
        test.assertTrue(inspection.drain(1000, EXECUTE).isEmpty(), "inspection cannot drain");
        test.assertValueEqual(JuiceData.makers(merged), Shares.combine(FIRST, 1000, SECOND, 1000, 16), "merged provenance");

        input.fill(juice(1000, FIRST), EXECUTE);
        input.fill(juice(1000, SECOND), EXECUTE);
        var registries = test.getLevel().registryAccess();
        CompoundTag saved = machine.saveWithoutMetadata(registries);
        FluidMachineBlockEntity restored = new FluidMachineBlockEntity(machine.getBlockPos(), machine.getBlockState());
        restored.loadWithComponents(saved, registries);
        var restoredOutput = restored.handler(Direction.NORTH);
        var restoredInput = restored.handler(Direction.SOUTH);
        test.assertValueEqual(JuiceData.makers(restoredOutput.drain(700, EXECUTE)), JuiceData.makers(merged), "partial extraction");
        restored.process();
        test.assertValueEqual(restoredOutput.getFluidInTank(0).getAmount(), 1800, "one unit fit in output");
        test.assertValueEqual(restoredInput.getFluidInTank(1).getAmount(), 750, "unprocessed units kept");
        restored.process();
        test.assertValueEqual(restoredInput.getFluidInTank(0).getAmount(), 750, "insufficient space keeps input");
        restoredOutput.drain(1800, EXECUTE);
        restored.process();
        test.assertValueEqual(restoredOutput.getFluidInTank(0).getAmount(), 1500, "remaining three units");

        restoredInput.fill(juice(250, null), EXECUTE);
        restoredInput.fill(juice(250, SECOND), EXECUTE);
        restored.process();
        test.assertValueEqual(restoredOutput.getFluidInTank(0).getAmount(), 1500, "different output shares kept separate");
        test.assertValueEqual(restoredInput.getFluidInTank(0).getAmount(), 250, "incompatible output keeps input");
        restoredOutput.drain(1500, EXECUTE);
        restored.process();
        test.assertValueEqual(restoredOutput.getFluidInTank(0).getAmount(), 500, "one unit per input");

        output.drain(2000, EXECUTE);
        input.drain(1000, EXECUTE);
        input.drain(1000, EXECUTE);
        input.fill(juice(1000, FIRST), EXECUTE);
        input.fill(new FluidStack(Fluids.WATER, 1000), EXECUTE);
        machine.process();
        test.assertTrue(output.getFluidInTank(0).isEmpty(), "different fluids mixed");
        input.drain(new FluidStack(Fluids.WATER, 1000), EXECUTE);
        FluidStack custom = juice(1000, SECOND);
        custom.set(DataComponents.CUSTOM_NAME, Component.literal("Other component"));
        input.fill(custom, EXECUTE);
        machine.process();
        test.assertTrue(output.getFluidInTank(0).isEmpty(), "different components mixed");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void filter(GameTestHelper test) {
        test.setBlock(MACHINE, TavernJuice.FILTER.get());
        FluidMachineBlockEntity machine = test.getBlockEntity(MACHINE);
        var input = port(test, Direction.UP);
        var output = port(test, Direction.NORTH);
        var inspection = port(test, null);
        test.assertValueEqual(inspection.getTanks(), 2, "unsided filter tank count");
        var name = Component.literal("Keep this component");
        var marked = juice(1000, FIRST);
        marked.set(DataComponents.CUSTOM_NAME, name);
        input.fill(marked, EXECUTE);
        test.assertValueEqual(inspection.getFluidInTank(0).getAmount(), 1000, "inspection sees filter input");
        test.assertTrue(input.drain(1000, EXECUTE).isEmpty(), "unfiltered input can be drawn");
        machine.process();
        test.assertValueEqual(output.getFluidInTank(0).getComponents().get(DataComponents.CUSTOM_NAME), name, "other component");
        test.assertTrue(JuiceData.makers(output.getFluidInTank(0)) == null, "filter left provenance");
        input.fill(marked, EXECUTE);
        output.drain(400, EXECUTE);
        machine.process();
        test.assertValueEqual(input.getFluidInTank(0).getAmount(), 600, "pending fluid");
        test.assertValueEqual(output.getFluidInTank(0).getAmount(), 1000, "filtered fluid");
        output.drain(1000, EXECUTE);
        machine.process();
        output.drain(600, EXECUTE);
        input.fill(new FluidStack(Fluids.WATER, 1000), EXECUTE);
        machine.process();
        test.assertTrue(output.getFluidInTank(0).is(Fluids.WATER), "ordinary fluid was not filtered");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void pressingAndBuckets(GameTestHelper test) {
        test.setBlock(MACHINE, ModBlocks.PRESSING_TUB.get());
        PressingTubBlockEntity tub = test.getBlockEntity(MACHINE);
        var profile = UUIDUtil.createOfflineProfile("OfflinePresser");
        var player = new ServerPlayer(test.getLevel().getServer(), test.getLevel(), profile,
                ClientInformation.createDefault());
        var villager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 3, 2, 3);
        var otherVillager = test.spawnWithNoFreeWill(EntityType.VILLAGER, 4, 2, 3);
        villager.setCustomName(Component.literal("First villager"));
        otherVillager.setCustomName(Component.literal("Second villager"));
        player.setCustomName(Component.literal("Not the account name"));
        tub.addIngredient(new ItemStack(ModItems.GRAPE.get(), 8));
        test.assertTrue(tub.press(player, 1) && tub.press(player, 1), "player press failed");
        test.assertTrue(tub.press(villager, 1), "first villager press failed");
        test.assertTrue(tub.press(otherVillager, 1), "second villager press failed");
        assertParts(test, tub.getFluid().getFluid(), List.of(500_000, 500_000));
        var makers = JuiceData.makers(tub.getFluid().getFluid()).makers();
        test.assertTrue(makers.contains(new Shares.Maker(player.getUUID(), "minecraft:player",
                player.getGameProfile().getName(), 500_000)), "player UUID and account name");
        test.assertTrue(makers.contains(new Shares.Maker(null, "minecraft:villager", null, 500_000)),
                "both villagers contributed under the entity type alone");
        var legacy = new com.google.gson.JsonArray();
        legacy.add(com.google.gson.JsonParser.parseString(
                "{\"uuid\":[0,0,0,1],\"name\":\"Player\",\"parts\":1000000}"));
        test.assertValueEqual(JuiceData.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, legacy).getOrThrow(),
                FIRST, "legacy UUID-only provenance");
        villager.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
        for (int i = 0; i < 4; i++) test.assertTrue(tub.press(villager, 1), "press with boots failed");
        assertParts(test, tub.getFluid().getFluid(), List.of(250_000, 250_000));

        var signed = JuiceData.makers(tub.getFluid().getFluid());
        var filled = FluidUtil.tryFillContainer(new ItemStack(Items.BUCKET), tub.getFluid(), 1000, null, true);
        test.assertTrue(filled.isSuccess(), "normal bucket fill failed");
        test.assertValueEqual(filled.getResult().get(JuiceData.component()), signed, "normal bucket provenance");
        var registries = test.getLevel().registryAccess();
        var reloaded = ItemStack.parseOptional(registries, (CompoundTag) filled.getResult().save(registries));
        var offlineMaker = reloaded.get(JuiceData.component()).makers().stream()
                .filter(maker -> profile.getId().equals(maker.id())).findFirst().orElseThrow();
        test.assertValueEqual(JuiceData.makerName(offlineMaker).getString(), "OfflinePresser",
                "offline player name without a profile lookup");

        test.setBlock(new BlockPos(3, 2, 2), ModBlocks.BARREL.get());
        BarrelBlockEntity barrel = test.getBlockEntity(new BlockPos(3, 2, 2));
        var emptied = FluidUtil.tryEmptyContainer(filled.getResult(), barrel.getFluid(), 1000, null, true);
        test.assertTrue(emptied.isSuccess(), "bucket empty failed");
        test.assertValueEqual(JuiceData.makers(barrel.getFluid().getFluid()), signed, "bucket transfer");

        tub.addIngredient(new ItemStack(ModItems.GRAPE.get(), 8));
        for (int i = 0; i < 8; i++) test.assertTrue(tub.press(villager, 1), "unsigned press failed");
        test.assertTrue(JuiceData.makers(tub.getFluid().getFluid()) == null, "all-boots juice was signed");
        tub.getFluid().setFluid(juice(1000, FIRST));
        ItemStack pickup = ((net.minecraft.world.level.block.BucketPickup) ModBlocks.PRESSING_TUB.get())
                .pickupBlock(player, test.getLevel(),
                test.absolutePos(MACHINE), tub.getBlockState());
        test.assertValueEqual(pickup.get(JuiceData.component()), FIRST, "direct pickup provenance");
        test.assertTrue(tub.getFluid().isEmpty(), "pickup did not drain tub");
        test.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 130)
    public static void brewing(GameTestHelper test) {
        var signedPos = new BlockPos(1, 3, 2);
        var plainPos = new BlockPos(4, 3, 2);
        test.setBlock(signedPos, ModBlocks.BARREL.get());
        test.setBlock(plainPos, ModBlocks.BARREL.get());
        BarrelBlockEntity signed = test.getBlockEntity(signedPos);
        BarrelBlockEntity plain = test.getBlockEntity(plainPos);
        var expected = new Shares(List.of(new Shares.Maker(new UUID(0, 1), "Player", 250_000),
                new Shares.Maker(new UUID(0, 2), "Villager", 250_000)));
        var source = new net.neoforged.neoforge.fluids.capability.templates.FluidTank(1000);
        source.setFluid(juice(1000, FIRST));
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var bucket = FluidUtil.tryFillContainer(new ItemStack(Items.BUCKET), source, 1000, null, true);
        test.assertTrue(bucket.isSuccess() && signed.addFluid(player, bucket.getResult()), "pour first juice bucket");

        IFluidHandler inlet = signed.getFluid();
        if (ModList.get().isLoaded("creategearsandtavern")) {
            inlet = java.util.Arrays.stream(Direction.values())
                    .map(side -> test.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                            signed.getBlockPos(), side))
                    .filter(handler -> handler != null && handler.fill(juice(1000, FIRST), SIMULATE) == 1000)
                    .findFirst().orElseThrow();
        }
        var marked = juice(1000, SECOND);
        marked.set(DataComponents.CUSTOM_NAME, Component.literal("Different batch"));
        test.assertValueEqual(inlet.fill(marked, EXECUTE), 0, "reject other components");
        test.assertValueEqual(inlet.fill(new FluidStack(Fluids.WATER, 1000), EXECUTE), 0, "reject other fluids");
        test.assertValueEqual(inlet.fill(juice(1000, FIRST), SIMULATE), 1000, "automation accepts the same makers");
        test.assertValueEqual(inlet.fill(juice(1000, SECOND), SIMULATE), 0, "automation rejects different makers");
        test.assertValueEqual(signed.getFluid().getFluidAmount(), 1000, "simulation keeps volume");
        test.assertValueEqual(JuiceData.makers(signed.getFluid().getFluid()), FIRST, "simulation keeps makers");
        test.assertValueEqual(inlet.fill(juice(1000, SECOND), EXECUTE), 0, "automation cannot merge different makers");
        source.setFluid(juice(1000, SECOND));
        var secondBucket = FluidUtil.tryFillContainer(new ItemStack(Items.BUCKET), source, 1000, null, true);
        test.assertTrue(secondBucket.isSuccess() && signed.addFluid(player, secondBucket.getResult()),
                "a poured bucket can merge different makers");
        for (int i = 0; i < 2; i++) {
            test.assertTrue(signed.addFluid(player, new ItemStack(ModItems.GRAPE_BUCKET.get())),
                    "a poured bucket can merge unsigned juice");
        }
        test.assertValueEqual(JuiceData.makers(signed.getFluid().getFluid()), expected, "volume-weighted barrel makers");
        plain.getFluid().fill(juice(4000, null), EXECUTE);
        signed.closeLid(null);
        plain.closeLid(null);
        test.succeedWhen(() -> {
            test.assertTrue(signed.isBrewing() && plain.isBrewing(), "barrels have not started brewing");
            var recipes = test.getLevel().getServer().getResourceManager();
            test.assertTrue(BuiltinBrewing.isUnmodified(ResourceLocation.fromNamespaceAndPath(
                    "kaleidoscope_tavern", "barrel/wine"), recipes), "bundled wine recipe mismatch");
            test.assertFalse(BuiltinBrewing.isUnmodified(ResourceLocation.fromNamespaceAndPath(
                    "kaleidoscope_tavern", "barrel/absent"), recipes), "non-bundled recipe accepted");
            test.assertValueEqual(signed.getOutput().getStackInSlot(0).get(JuiceData.component()), expected, "brewed provenance");
            test.assertTrue(!plain.getOutput().getStackInSlot(0).has(JuiceData.component()), "unsigned wine was signed");

            if (ModList.get().isLoaded("creategearsandtavern")) {
                var barrelPort = java.util.Arrays.stream(Direction.values())
                        .map(side -> test.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                                signed.getBlockPos(), side))
                        .filter(handler -> handler != null && !handler.drain(100, SIMULATE).isEmpty())
                        .findFirst().orElseThrow();
                var sample = barrelPort.drain(100, SIMULATE);
                test.assertValueEqual(JuiceData.makers(sample), expected,
                        "barrel virtual wine preserves makers");
            }

            signed.getOutput().getStackInSlot(0).setCount(2);
            int brewLevel = signed.getBrewLevel();
            BlockPos bottle = signedPos.below(2);
            BlockPos tap = bottle.above();
            test.setBlock(bottle, Blocks.STONE);
            // A carrier item under the outlet with the space occupied takes the dropped-item path.
            ItemEntity carrier = test.spawnItem(ModItems.EMPTY_BOTTLE.get(), bottle.getX() + 0.5f,
                    bottle.getY() + 0.5f, bottle.getZ() + 0.5f);
            signed.doTapExtract(test.getLevel(), test.absolutePos(tap));
            test.assertTrue(carrier.isRemoved(), "item carrier not consumed");
            var origin = test.absolutePos(bottle);
            var drops = test.getLevel().getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(origin).inflate(1));
            test.assertTrue(drops.stream().anyMatch(item -> expected.equals(item.getItem().get(JuiceData.component()))),
                    "dropped bottle lost provenance");
            test.setBlock(bottle, ModBlocks.EMPTY_BOTTLE.get());
            signed.doTapExtract(test.getLevel(), test.absolutePos(tap));
            DrinkBlockEntity drink = test.getBlockEntity(bottle);
            var filled = drink.removeItem();
            test.assertValueEqual(filled.get(JuiceData.component()), expected, "last placed bottle provenance");
            test.assertValueEqual(BottleBlockItem.getBrewLevel(filled), brewLevel, "placed bottle quality");
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 130)
    public static void thirdPartyBrewing(GameTestHelper test) {
        BlockPos addedPos = new BlockPos(1, 3, 2);
        BlockPos changedPos = new BlockPos(4, 3, 2);
        test.setBlock(addedPos, ModBlocks.BARREL.get());
        test.setBlock(changedPos, ModBlocks.BARREL.get());
        BarrelBlockEntity added = test.getBlockEntity(addedPos);
        BarrelBlockEntity changed = test.getBlockEntity(changedPos);
        added.getFluid().fill(juice(4000, FIRST), EXECUTE);
        added.getIngredient().setStackInSlot(0, new ItemStack(Items.DIAMOND));
        FluidStack ice = new FluidStack(ModFluids.ICE_GRAPE_JUICE.get(), 4000);
        ice.set(JuiceData.component(), FIRST);
        changed.getFluid().fill(ice, EXECUTE);
        added.closeLid(null);
        changed.closeLid(null);
        test.succeedWhen(() -> {
            test.assertTrue(added.isBrewing() && changed.isBrewing(), "third-party barrels have not started brewing");
            test.assertValueEqual(added.getRecipeId(), ResourceLocation.fromNamespaceAndPath(
                    "tavern_juice_provenance", "third_party_barrel"), "added recipe selected");
            test.assertValueEqual(changed.getRecipeId(), ResourceLocation.fromNamespaceAndPath(
                    "kaleidoscope_tavern", "barrel/ice_wine"), "overridden recipe selected");
            test.assertTrue(added.getOutput().getStackInSlot(0).is(Items.EMERALD), "added recipe product");
            test.assertTrue(changed.getOutput().getStackInSlot(0).is(Items.GOLD_INGOT), "overridden recipe product");
            test.assertTrue(!added.getOutput().getStackInSlot(0).has(JuiceData.component()), "added recipe inherited provenance");
            test.assertTrue(!changed.getOutput().getStackInSlot(0).has(JuiceData.component()), "overridden recipe inherited provenance");
        });
    }

    @GameTest(template = "test_empty", timeoutTicks = 1000)
    public static void createPipeBranches(GameTestHelper test) {
        if (!ModList.get().isLoaded("create")) {
            test.assertFalse(Boolean.getBoolean("tavern_juice_provenance.testCreate"), "Create test JAR was not loaded");
            test.succeed();
            return;
        }
        BlockPos mixer = new BlockPos(3, 2, 3);
        test.setBlock(mixer, TavernJuice.MIXER.get());
        BlockPos left = mixer.west(3);
        BlockPos right = mixer.east(3);
        test.setBlock(left, ModBlocks.PRESSING_TUB.get());
        test.setBlock(right, ModBlocks.PRESSING_TUB.get());
        PressingTubBlockEntity leftTub = test.getBlockEntity(left);
        PressingTubBlockEntity rightTub = test.getBlockEntity(right);
        var half = Shares.combine(FIRST, 1000, SECOND, 1000, 16);
        var result = test.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,
                test.absolutePos(mixer), Direction.NORTH);
        BlockPos barrelPos = mixer.north(2);
        test.setBlock(barrelPos, ModBlocks.BARREL.get());
        BarrelBlockEntity barrel = test.getBlockEntity(barrelPos);

        leftTub.getFluid().setFluid(juice(1000, FIRST));
        rightTub.getFluid().setFluid(juice(1000, SECOND));
        installBranch(test, left.east(), Direction.EAST);
        installBranch(test, right.west(), Direction.WEST);

        test.startSequence()
                .thenWaitUntil(() -> test.assertValueEqual(result.getFluidInTank(0).getAmount(), 2000, "first pumped batch"))
                .thenExecute(() -> {
                    transferBatch(test, result, barrel, half);
                    leftTub.getFluid().fill(juice(1000, FIRST), EXECUTE);
                    rightTub.getFluid().fill(juice(1000, SECOND), EXECUTE);
                })
                .thenWaitUntil(() -> test.assertValueEqual(result.getFluidInTank(0).getAmount(), 2000, "second pumped batch"))
                .thenExecute(() -> {
                    transferBatch(test, result, barrel, half);
                    test.assertValueEqual(barrel.getFluid().getFluidAmount(), 4000, "barrel filled by two batches");
                    barrel.closeLid(null);
                })
                .thenWaitUntil(() -> test.assertTrue(barrel.isBrewing(), "pumped juice did not brew, open=" + barrel.isOpen()
                        + ", removed=" + barrel.isRemoved() + ", volume=" + barrel.getFluid().getFluidAmount()))
                .thenExecute(() -> test.assertValueEqual(
                        barrel.getOutput().getStackInSlot(0).get(JuiceData.component()), half, "pumped wine provenance"))
                .thenSucceed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 300)
    public static void createMakerMixing(GameTestHelper test) {
        if (!ModList.get().isLoaded("create")) {
            test.succeed();
            return;
        }
        testCreateMakerMixing(test);
    }

    private static void testCreateMakerMixing(GameTestHelper test) {
        var mixerPos = MACHINE.above(2);
        test.setBlock(MACHINE, createBlock("basin"));
        test.setBlock(mixerPos, createBlock("mechanical_mixer"));
        var tank = test.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, test.absolutePos(MACHINE), null);
        var name = Component.literal("Test batch");
        var first = juice(500, Shares.combine(FIRST, 250, null, 250, 16));
        first.set(DataComponents.CUSTOM_NAME, name);
        var second = juice(750, FIRST);
        test.assertValueEqual(tank.fill(first.copy(), EXECUTE), 500, "first basin batch");
        test.assertValueEqual(tank.fill(second.copy(), EXECUTE), 750, "second basin batch");
        test.setBlock(mixerPos.east(), createBlock("cogwheel").defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
        var motorPos = mixerPos.east().above();
        test.setBlock(motorPos, createBlock("creative_motor").defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.DOWN));
        var motor = test.getBlockEntity(motorPos);
        var registries = test.getLevel().registryAccess();
        var settings = motor.saveWithoutMetadata(registries);
        settings.putInt("ScrollValue", 64);
        motor.loadWithComponents(settings, registries);

        var expected = new Shares(List.of(new Shares.Maker(new UUID(0, 1), "Player", 750_000)));
        test.startSequence()
                .thenExecuteAfter(40, () -> {
                    test.assertTrue(tank.getFluidInTank(0).isEmpty(), "different non-maker components must not match");
                    test.assertValueEqual(tank.getFluidInTank(3).getAmount(), 750, "incompatible input preserved");
                    test.assertValueEqual(tank.drain(second, EXECUTE).getAmount(), 750, "withdraw incompatible input");
                    second.set(DataComponents.CUSTOM_NAME, name);
                    test.assertValueEqual(tank.fill(second.copy(), EXECUTE), 750, "matching component batch");
                })
                .thenWaitUntil(() -> {
                    var product = tank.getFluidInTank(0);
                    float speed = test.getBlockEntity(mixerPos).saveWithoutMetadata(registries).getFloat("Speed");
                    test.assertValueEqual(product.getAmount(), 1000, "two powered batches at " + speed + " RPM");
                    test.assertValueEqual(JuiceData.makers(product), expected, "75% share");
                    test.assertValueEqual(product.getComponents().get(DataComponents.CUSTOM_NAME), name,
                            "other components preserved");
                    test.assertValueEqual(tank.getFluidInTank(3).getAmount(), 250, "unmatched remainder kept");
                })
                .thenSucceed();
    }

    private static void installBranch(GameTestHelper test, BlockPos pump, Direction flow) {
        Block pipe = createBlock("fluid_pipe");
        var straight = pipe.defaultBlockState();
        for (Direction direction : Direction.values()) {
            BooleanProperty connection = (BooleanProperty) pipe.getStateDefinition().getProperty(direction.getName());
            if (connection != null) straight = straight.setValue(connection, flow.getAxis() == direction.getAxis());
        }
        test.setBlock(pump.relative(flow), straight);
        test.setBlock(pump, createBlock("mechanical_pump").defaultBlockState()
                .setValue(BlockStateProperties.FACING, flow));
        // An adjacent small cogwheel drives the pump gear, with an in-line motor driving the cogwheel.
        test.setBlock(pump.above(), createBlock("cogwheel").defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.X));
        test.setBlock(pump.above().relative(flow.getOpposite()), createBlock("creative_motor").defaultBlockState()
                .setValue(BlockStateProperties.FACING, flow));
    }

    private static Block createBlock(String path) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", path));
    }

    private static void transferBatch(GameTestHelper test, IFluidHandler output, BarrelBlockEntity barrel, Shares shares) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        for (int i = 0; i < 2; i++) {
            var filled = FluidUtil.tryFillContainer(new ItemStack(Items.BUCKET), output, 1000, null, true);
            test.assertTrue(filled.isSuccess(), "mixed juice did not fill a bucket");
            test.assertValueEqual(filled.getResult().get(JuiceData.component()), shares, "pumped bucket provenance");
            test.assertTrue(barrel.addFluid(player, filled.getResult()), "Tavern refused mixed juice bucket");
        }
    }

    @GameTest(template = "test_empty")
    public static void maidPressing(GameTestHelper test) {
        if (!ModList.get().isLoaded("touhou_little_maid")) {
            test.succeed();
            return;
        }
        var maidId = ResourceLocation.fromNamespaceAndPath("touhou_little_maid", "maid");
        var maidType = BuiltInRegistries.ENTITY_TYPE.getOptional(maidId).orElseThrow();
        var first = (net.minecraft.world.entity.LivingEntity) test.spawn(maidType, 3, 2, 3);
        var second = (net.minecraft.world.entity.LivingEntity) test.spawn(maidType, 4, 2, 3);
        first.setCustomName(Component.literal("Reimu"));
        second.setCustomName(Component.literal("Marisa"));

        test.setBlock(MACHINE, ModBlocks.PRESSING_TUB.get());
        PressingTubBlockEntity tub = test.getBlockEntity(MACHINE);
        tub.addIngredient(new ItemStack(ModItems.GRAPE.get(), 3));
        test.assertTrue(tub.press(first, 1) && tub.press(second, 1) && tub.press(first, 1),
                "named maids can press grapes");
        var makers = JuiceData.makers(tub.getFluid().getFluid()).makers();
        test.assertValueEqual(makers.size(), 2, "one maker per maid");
        test.assertTrue(makers.contains(new Shares.Maker(first.getUUID(), "touhou_little_maid:maid", "Reimu", 666_667)), "first maid");
        test.assertTrue(makers.contains(new Shares.Maker(second.getUUID(), "touhou_little_maid:maid", "Marisa", 333_333)), "second maid");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void makerListCrafting(GameTestHelper test) {
        var level = test.getLevel();
        var registries = level.registryAccess();
        String title = "item.tavern_juice_provenance.maker_list";
        String juiceId = "kaleidoscope_tavern:grape_bucket";
        String wineId = "kaleidoscope_tavern:wine";
        UUID alice = new UUID(0, 1);
        FoodSafetyScripts.API.makerEffect(List.of(juiceId), alice.toString(), 0.10, "minecraft:speed", 4000, 0);
        FoodSafetyScripts.API.makerEffect(List.of(juiceId), alice.toString(), 0.05, "minecraft:speed", 1300, 1);
        FoodSafetyScripts.API.makerEffect(List.of(juiceId), alice.toString(), 0.10, "minecraft:speed", 1200, 1);
        FoodSafetyScripts.API.makerEffect(List.of(juiceId), alice.toString(), 0.10, "minecraft:night_vision", 72140, 0);
        FoodSafetyScripts.API.makerEffect(List.of(juiceId), alice.toString(), 0.11, "minecraft:haste", 100, 0);
        FoodSafetyScripts.API.makerEffect(List.of(wineId), "minecraft:player", 0.125, "minecraft:regeneration", 100, 0);
        var shares = new Shares(List.of(
                new Shares.Maker(alice, "minecraft:player", "Alice", 100_000),
                new Shares.Maker(new UUID(0, 2), "Bob", 390_000),
                new Shares.Maker(new UUID(0, 3), "Carol", 200_000),
                new Shares.Maker(new UUID(0, 4), "Diana", 150_000),
                new Shares.Maker(new UUID(0, 5), "Eve", 75_000),
                new Shares.Maker(new UUID(0, 6), "Frank", 50_000),
                new Shares.Maker(new UUID(0, 7), "minecraft:player", "Grace", 25_000),
                new Shares.Maker(new UUID(0, 8), "Helen", 10_000)));
        var wine = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("kaleidoscope_tavern", "wine"));
        for (var item : List.of(ModItems.GRAPE_BUCKET.get(), wine)) {
            var drink = new ItemStack(item, 2);
            var effectNames = item == wine
                    ? Component.translatable("effect.minecraft.regeneration").append(" 00:05")
                    : ComponentUtils.formatList(List.of(
                            Component.translatable("potion.withAmplifier",
                                    Component.translatable("effect.minecraft.speed"),
                                    Component.translatableWithFallback("potion.potency.1", "2")).append(" 01:05"),
                            Component.translatable("effect.minecraft.night_vision").append(" 60:07")),
                            Component.translatable(title + ".effect_separator"));
            var withEffects = Component.translatable(title + ".effects", effectNames);
            var noEffects = Component.translatable(title + ".no_effects");
            var expectedRows = List.of(
                    Component.translatable(title + ".maker", Component.literal("Bob"), "39"), noEffects,
                    Component.translatable(title + ".maker", Component.literal("Carol"), "20"), noEffects,
                    Component.translatable(title + ".maker", Component.literal("Diana"), "15"), noEffects,
                    Component.translatable(title + ".maker", Component.literal("Alice"), "10"), withEffects,
                    Component.translatable(title + ".maker", Component.literal("Eve"), "7.5"), noEffects,
                    Component.translatable(title + ".maker", Component.literal("Frank"), "5"), noEffects,
                    Component.translatable(title + ".maker", Component.literal("Grace"), "2.5"),
                    item == wine ? withEffects : noEffects,
                    Component.translatable(title + ".maker", Component.literal("Helen"), "1"), noEffects);
            drink.set(JuiceData.component(), shares);
            drink.set(DataComponents.CUSTOM_NAME, Component.literal("Keep this name"));
            var input = CraftingInput.of(2, 1, List.of(drink, new ItemStack(Items.BOOK)));
            var recipe = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                    .map(holder -> holder.value()).orElse(null);
            test.assertTrue(recipe instanceof MakerListRecipe, "book matches the custom shapeless recipe");
            var result = recipe.assemble(input, registries);
            test.assertTrue(result.is(Items.WRITTEN_BOOK), "crafting creates a readable book");
            var pages = result.get(DataComponents.WRITTEN_BOOK_CONTENT).getPages(false);
            test.assertValueEqual(pages.size(), 2, "book has two pages");
            for (int page = 0; page < pages.size(); page++) {
                var rows = pages.get(page).getSiblings();
                var expected = expectedRows.subList(page * 8, (page + 1) * 8);
                test.assertValueEqual(rows.size(), 15, "book page has eight rows with line breaks");
                for (int row = 0; row < expected.size(); row++) {
                    test.assertValueEqual(rows.get(row * 2), expected.get(row),
                            "book shows maker and effect rows in share order");
                }
                test.assertValueEqual(rows.get(7).getContents(), Component.literal("\n").getContents(),
                        "maker and effect are on separate lines");
            }
            test.assertTrue(ItemStack.matches(recipe.getRemainingItems(input).getFirst(), drink.copyWithCount(1)),
                    "returns full original container");
            var penInput = CraftingInput.of(2, 1, List.of(new ItemStack(Items.WRITABLE_BOOK), drink));
            test.assertFalse(recipe.matches(penInput, level), "book and quill does not match");
            var unsigned = CraftingInput.of(2, 1, List.of(new ItemStack(Items.BOOK), new ItemStack(item)));
            test.assertFalse(recipe.matches(unsigned, level), "unsigned drink does not match");

            if (ModList.get().isLoaded("create")) {
                var clipboard = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("create", "clipboard"));
                var clipInput = CraftingInput.of(2, 1, List.of(new ItemStack(clipboard), drink));
                test.assertTrue(recipe.matches(clipInput, level), "clipboard matches");
                var written = recipe.assemble(clipInput, registries);
                test.assertTrue(written.is(clipboard), "clipboard is written with Create's codec");
                var encoded = (net.minecraft.nbt.CompoundTag) written.save(registries);
                var clipPages = encoded.getCompound("components")
                        .getCompound("create:clipboard_content").getList("pages", net.minecraft.nbt.Tag.TAG_LIST);
                test.assertValueEqual(clipPages.size(), 3, "clipboard paginates after three makers");
                var ops = registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE);
                for (int page = 0; page < clipPages.size(); page++) {
                    var rows = clipPages.getList(page);
                    var expected = expectedRows.subList(page * 6, Math.min(page * 6 + 6, expectedRows.size()));
                    test.assertValueEqual(rows.size(), expected.size(), "clipboard keeps both rows for each maker together");
                    for (int row = 0; row < rows.size(); row++) {
                        var expectedText = ComponentSerialization.CODEC.encodeStart(ops, expected.get(row)).getOrThrow();
                        test.assertValueEqual(rows.getCompound(row).get("text"), expectedText,
                                "clipboard shows the same rows as the book");
                    }
                }
                test.assertTrue(ItemStack.matches(recipe.getRemainingItems(clipInput).get(1), drink.copyWithCount(1)),
                        "clipboard returns full original container");
                test.assertFalse(recipe.matches(CraftingInput.of(2, 1, List.of(written, drink)), level),
                        "written clipboard cannot be overwritten");
            }
        }
        test.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 140)
    public static void fluidMachineTaps(GameTestHelper test) {
        BlockPos mixerPos = new BlockPos(3, 3, 4);
        BlockPos tapPos = mixerPos.north();
        BlockPos below = tapPos.below();
        BlockPos power = tapPos.east();
        test.setBlock(mixerPos, TavernJuice.MIXER.get());
        test.setBlock(below, TavernJuice.FILTER.get());
        test.setBlock(tapPos, ModBlocks.TAP.get().defaultBlockState().setValue(TapBlock.FACING, Direction.NORTH));

        FluidMachineBlockEntity mixer = test.getBlockEntity(mixerPos);
        FluidMachineBlockEntity filter = test.getBlockEntity(below);
        var input = mixer.handler(Direction.SOUTH);
        var output = mixer.handler(Direction.NORTH);
        var firstWater = new FluidStack(Fluids.WATER, 1000);
        firstWater.set(JuiceData.component(), FIRST);
        input.fill(firstWater, EXECUTE);
        input.fill(new FluidStack(Fluids.WATER, 1000), EXECUTE);
        mixer.process();
        test.assertValueEqual(output.getFluidInTank(0).getAmount(), 2000, "initial machine output");
        test.setBlock(power, Blocks.REDSTONE_BLOCK);

        test.startSequence()
                .thenExecuteAfter(45, () -> {
                    test.assertTrue(filter.handler(Direction.NORTH).getFluidInTank(0).isEmpty(),
                            "tank under the tap receives nothing");
                    test.assertValueEqual(output.getFluidInTank(0).getAmount(), 2000, "no liquid consumed");
                    test.setBlock(power, Blocks.AIR);
                    test.setBlock(below, ModBlocks.EMPTY_BOTTLE.get());
                })
                .thenExecuteAfter(2, () -> test.setBlock(power, Blocks.REDSTONE_BLOCK))
                .thenWaitUntil(() -> test.assertTrue(test.getBlockState(below).is(ModBlocks.WATER_BOTTLE.get()),
                        "tap uses Tavern's bottle filling"))
                .thenExecute(() -> test.assertValueEqual(output.getFluidInTank(0).getAmount(), 1750,
                        "one bottle drawn from the machine output"))
                .thenSucceed();
    }

    @GameTest(template = "test_empty")
    public static void unsignedJuiceFiltering(GameTestHelper test) {
        test.setBlock(MACHINE, TavernJuice.FILTER.get());
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var bucket = new ItemStack(ModItems.GRAPE_BUCKET.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, bucket);
        var pos = test.absolutePos(MACHINE);
        test.getBlockState(MACHINE).useItemOn(bucket, test.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
        test.assertTrue(player.getMainHandItem().is(ModItems.GRAPE_BUCKET.get()), "front rejects a full bucket");
        test.getBlockState(MACHINE).useItemOn(bucket, test.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        test.assertTrue(player.getMainHandItem().is(Items.BUCKET), "filter takes a bucket of unsigned juice");
        FluidMachineBlockEntity filter = test.getBlockEntity(MACHINE);
        var emptyBucket = player.getMainHandItem();
        test.getBlockState(MACHINE).useItemOn(emptyBucket, test.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        test.assertTrue(player.getMainHandItem().is(ModItems.GRAPE_BUCKET.get()), "filter returns input through the top");
        var returnedBucket = player.getMainHandItem();
        test.getBlockState(MACHINE).useItemOn(returnedBucket, test.getLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        test.succeedWhen(() -> {
            var output = filter.handler(Direction.NORTH).getFluidInTank(0);
            test.assertValueEqual(output.getAmount(), 1000, "unsigned juice reaches the output");
            test.assertTrue(JuiceData.makers(output) == null, "filtered juice has no makers");
            test.getBlockState(MACHINE).useItemOn(player.getMainHandItem(), test.getLevel(), player,
                    InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), Direction.NORTH, pos, false));
            test.assertTrue(player.getMainHandItem().is(Items.BUCKET)
                    && filter.handler(Direction.NORTH).getFluidInTank(0).getAmount() == 1000,
                    "front rejects drawing the processed juice by bucket");
        });
    }

    @GameTest(template = "test_empty")
    public static void machineTapJuiceDestinations(GameTestHelper test) {
        BlockPos machinePos = new BlockPos(3, 3, 4);
        BlockPos tapPos = machinePos.north();
        BlockPos below = tapPos.below();
        test.setBlock(machinePos, TavernJuice.MIXER.get());
        test.setBlock(tapPos, ModBlocks.TAP.get().defaultBlockState().setValue(TapBlock.FACING, Direction.NORTH));
        test.setBlock(below, ModBlocks.PRESSING_TUB.get());
        FluidMachineBlockEntity mixer = test.getBlockEntity(machinePos);
        var input = mixer.handler(Direction.UP);
        var output = mixer.handler(Direction.NORTH);
        input.fill(juice(1000, FIRST), EXECUTE);
        input.fill(juice(1000, SECOND), EXECUTE);
        mixer.process();

        PressingTubBlockEntity tub = test.getBlockEntity(below);
        tub.getFluid().fill(juice(500, FIRST), EXECUTE);
        var level = test.getLevel();
        var tapState = test.getBlockState(tapPos);
        var machineState = test.getBlockState(machinePos);
        var tap = new dev.tavernjuice.block.FluidMachineTapBehavior();
        tap.onEndExtract(level, test.absolutePos(tapPos), tapState, machineState, test.getBlockState(below));
        test.assertValueEqual(tub.getFluidAmount(), 1000, "tap only fills the remaining space in the tub");
        assertParts(test, tub.getFluid().getFluid(), List.of(750_000, 250_000));
        test.assertValueEqual(output.getFluidInTank(0).getAmount(), 1500, "tap only drains the transferred juice");

        BlockPos barrelOrigin = below.below();
        var barrelState = ModBlocks.BARREL.get().defaultBlockState().setValue(BarrelBlock.INDEX, 4);
        test.setBlock(barrelOrigin, barrelState.setValue(BarrelBlock.LAYER, AttachFace.FLOOR));
        test.setBlock(below, barrelState.setValue(BarrelBlock.LAYER, AttachFace.WALL));
        BarrelBlockEntity barrel = test.getBlockEntity(barrelOrigin);
        barrel.setOpen(false);
        tap.onEndExtract(level, test.absolutePos(tapPos), tapState, machineState, test.getBlockState(below));
        test.assertTrue(barrel.getFluid().isEmpty(), "closed barrel rejects juice");
        barrel.setOpen(true);
        tap.onEndExtract(level, test.absolutePos(tapPos), tapState, machineState, test.getBlockState(below));
        test.assertValueEqual(barrel.getFluid().getFluidAmount(), 1000, "tap fills an open barrel");
        assertParts(test, barrel.getFluid().getFluid(), List.of(500_000, 500_000));
        test.assertValueEqual(output.getFluidInTank(0).getAmount(), 500, "tap transfers at most one bucket");
        test.succeed();
    }

    @GameTest(template = "test_empty", timeoutTicks = 100)
    public static void gearsAndTavernWineBottling(GameTestHelper test) {
        if (!ModList.get().isLoaded("creategearsandtavern")) {
            test.succeed();
            return;
        }
        var fluidId = ResourceLocation.fromNamespaceAndPath("creategearsandtavern", "wine");
        var variantId = fluidId.withPath("kaleidoscope_drink_variant");
        var wine = new FluidStack(BuiltInRegistries.FLUID.get(fluidId), 1000);
        setWineVariant(wine, BuiltInRegistries.DATA_COMPONENT_TYPE.get(variantId));
        var itemId = ResourceLocation.fromNamespaceAndPath("kaleidoscope_tavern", "wine");
        var bottleItem = BuiltInRegistries.ITEM.get(itemId);
        var bottleBlock = Block.byItem(bottleItem);
        var level = test.getLevel();

        var original = new ItemStack(bottleItem);
        BottleBlockItem.setBrewLevel(original, 6);
        original.set(JuiceData.component(), FIRST);
        FluidStack bottledFluid = FluidUtil.getFluidHandler(original).orElseThrow().drain(250, SIMULATE);
        test.assertTrue(FluidStack.isSameFluidSameComponents(JuiceData.unsignedCopy(bottledFluid), wine),
                "wine bottle conversion preserves fluid and quality");
        test.assertValueEqual(JuiceData.makers(bottledFluid), FIRST, "wine bottle capability preserves makers");
        wine = bottledFluid.copyWithAmount(1000);
        try {
            var emptying = Class.forName("com.simibubi.create.content.fluids.transfer.GenericItemEmptying");
            var emptied = emptying.getMethod("emptyItem", net.minecraft.world.level.Level.class, ItemStack.class,
                    boolean.class).invoke(null, level, original.copy(), false);
            var drained = (FluidStack) emptied.getClass().getMethod("getFirst").invoke(emptied);
            var tank = new net.neoforged.neoforge.fluids.capability.templates.FluidTank(1000);
            test.assertValueEqual(tank.fill(drained, EXECUTE), 250, "emptying recipe fills a tank");
            test.assertValueEqual(JuiceData.makers(tank.getFluid()), FIRST, "emptying recipe preserves makers");
            var filling = Class.forName("com.simibubi.create.content.fluids.spout.FillingBySpout");
            var carrier = new ItemStack(ModItems.EMPTY_BOTTLE.get());
            var fluid = tank.drain(250, EXECUTE);
            int amount = (int) filling.getMethod("getRequiredAmountForItem", net.minecraft.world.level.Level.class,
                    ItemStack.class, FluidStack.class).invoke(null, level, carrier, fluid);
            test.assertValueEqual(amount, 250, "spout accepts signed wine");
            var refilled = (ItemStack) filling.getMethod("fillItem", net.minecraft.world.level.Level.class,
                    int.class, ItemStack.class, FluidStack.class).invoke(null, level, amount, carrier, fluid);
            test.assertValueEqual(refilled.get(JuiceData.component()), FIRST, "spout preserves makers");
            test.assertValueEqual(BottleBlockItem.getBrewLevel(refilled), 6, "spout preserves reserve quality");
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not exercise Create's optional filling and emptying APIs", exception);
        }
        var checks = new java.util.ArrayList<Runnable>();
        for (boolean mixer : List.of(false, true)) {
            BlockPos machinePos = mixer ? MACHINE.east(3) : MACHINE;
            BlockPos tap = machinePos.north();
            test.setBlock(machinePos, mixer ? TavernJuice.MIXER.get() : TavernJuice.FILTER.get());
            FluidMachineBlockEntity machine = test.getBlockEntity(machinePos);
            var input = machine.handler(Direction.SOUTH);
            input.fill(wine.copy(), EXECUTE);
            if (mixer) {
                var otherWine = wine.copy();
                otherWine.set(JuiceData.component(), Shares.combine(FIRST, 250, null, 250, 16));
                test.assertValueEqual(input.fill(otherWine, EXECUTE), 1000, "wine with different makers uses second tank");
            }
            machine.process();
            var output = machine.handler(Direction.NORTH);
            test.assertValueEqual(output.getFluidInTank(0).getAmount(), mixer ? 2000 : 1000, "initial wine output");
            test.setBlock(tap.below(), ModBlocks.EMPTY_BOTTLE.get());
            test.setBlock(tap, ModBlocks.TAP.get().defaultBlockState().setValue(TapBlock.FACING, Direction.NORTH));
            test.setBlock(tap.east(), Blocks.REDSTONE_BLOCK);
            checks.add(() -> {
                var state = test.getBlockState(tap.below());
                test.assertTrue(state.is(bottleBlock), "tap places the original wine bottle");
                var pos = test.absolutePos(tap.below());
                var drops = Block.getDrops(state, level, pos, level.getBlockEntity(pos));
                test.assertValueEqual(drops.size(), 1, "one bottle of wine");
                var bottled = drops.getFirst();
                test.assertValueEqual(BottleBlockItem.getBrewLevel(bottled), 6, "reserve wine quality");
                var makers = bottled.get(JuiceData.component());
                if (mixer) {
                    var expected = new Shares(List.of(new Shares.Maker(new UUID(0, 1), "Player", 750_000)));
                    test.assertValueEqual(makers, expected, "equal mixing and bottling preserve exact 75%");
                    var drained = FluidUtil.getFluidHandler(bottled).orElseThrow().drain(250, SIMULATE);
                    test.assertValueEqual(JuiceData.makers(drained), expected, "pouring the bottle back preserves 75%");
                    var encoded = com.google.gson.JsonParser.parseString(
                            "{\"makers\":[{\"uuid\":[0,0,0,1],\"name\":\"Player\",\"parts\":3}],\"reference_mb\":4}");
                    test.assertValueEqual(JuiceData.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE, encoded)
                            .getOrThrow(), expected, "old volume-based data migrates to the same ratio");
                } else {
                    test.assertTrue(makers == null, "filter clears maker shares");
                }
                test.assertValueEqual(output.getFluidInTank(0).getAmount(), mixer ? 1750 : 750, "exact wine volume");
            });
        }
        test.succeedWhen(() -> checks.forEach(Runnable::run));
    }

    private static <T> void setWineVariant(FluidStack wine, net.minecraft.core.component.DataComponentType<T> type) {
        var encoded = new com.google.gson.JsonObject();
        encoded.addProperty("drink_id", "kaleidoscope_tavern:wine");
        encoded.addProperty("brew_level", 6);
        wine.set(type, type.codecOrThrow().parse(com.mojang.serialization.JsonOps.INSTANCE, encoded).getOrThrow());
    }

    @GameTest(template = "test_empty")
    public static void kubejsIntegration(GameTestHelper test) {
        if (!ModList.get().isLoaded("kubejs")) {
            test.succeed();
            return;
        }

        test.setBlock(MACHINE, TavernJuice.MIXER.get());
        FluidMachineBlockEntity mixer = test.getBlockEntity(MACHINE);
        var input = mixer.handler(Direction.SOUTH);
        var output = mixer.handler(Direction.NORTH);
        input.fill(new FluidStack(Fluids.LAVA, 250), EXECUTE);
        input.fill(new FluidStack(Fluids.WATER, 250), EXECUTE);
        mixer.process();
        test.assertValueEqual(output.getFluidInTank(0).getAmount(), 250, "KubeJS mix callback changes yield");
        test.assertTrue(output.getFluidInTank(0).is(Fluids.WATER), "KubeJS mixed product");

        BlockPos filterPos = MACHINE.east();
        test.setBlock(filterPos, TavernJuice.FILTER.get());
        FluidMachineBlockEntity filter = test.getBlockEntity(filterPos);
        filter.handler(Direction.SOUTH).fill(new FluidStack(Fluids.LAVA, 250), EXECUTE);
        filter.process();
        var filtered = filter.handler(Direction.NORTH).getFluidInTank(0);
        test.assertValueEqual(filtered.getAmount(), 125, "KubeJS filter callback changes yield");
        test.assertTrue(filtered.is(Fluids.WATER), "KubeJS filtered product");

        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var juice = new ItemStack(ModItems.GRAPE_BUCKET.get());
        var wine = new ItemStack(BuiltInRegistries.ITEM.get(
                ResourceLocation.fromNamespaceAndPath("kaleidoscope_tavern", "wine")));
        var signer = Shares.entity("minecraft:villager");
        juice.set(JuiceData.component(), signer);
        wine.set(JuiceData.component(), signer);
        var bus = net.neoforged.neoforge.common.NeoForge.EVENT_BUS;
        bus.post(new net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Finish(
                player, juice, 0, new ItemStack(Items.BUCKET)));
        test.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED), "juice applies speed");
        bus.post(new net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Finish(
                player, wine, 0, ItemStack.EMPTY));
        test.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION), "wine applies regeneration");
        test.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.JUMP),
                "declarative maker effect applies above its threshold");

        var exactThreshold = new ItemStack(ModItems.GRAPE_BUCKET.get());
        exactThreshold.set(JuiceData.component(), new Shares(List.of(
                new Shares.Maker(null, "minecraft:villager", null, 250_000),
                new Shares.Maker(null, "minecraft:rabbit", null, 750_000))));
        player.removeEffect(net.minecraft.world.effect.MobEffects.JUMP);
        bus.post(new net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Finish(
                player, exactThreshold, 0, new ItemStack(Items.BUCKET)));
        test.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.JUMP),
                "scripted maker effect applies at the exact threshold");

        var uuid = UUID.fromString("50bf8146-9a63-4de6-84c6-4c46b9d020aa");
        var playerRule = FoodSafetyScripts.API.makerEffects().stream()
                .filter(rule -> rule.makerId().equals("minecraft:player/" + uuid)).findFirst().orElseThrow();
        test.assertTrue(playerRule.isSpecificPlayerRule() && uuid.equals(playerRule.makerUuid()),
                "JEI can resolve the typed player selector");
        test.assertFalse(playerRule.matchesMaker(new Shares.Maker(uuid, JuiceData.MAID_TYPE, "Maid", 500_000)),
                "the typed player selector rejects a maid with the same UUID");
        var sample = new ItemStack(ModItems.GRAPE_BUCKET.get());
        sample.set(JuiceData.component(), Shares.individual(new UUID(0, 99), "Other", "minecraft:player"));
        bus.post(new net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Finish(
                player, sample, 0, new ItemStack(Items.BUCKET)));
        test.assertFalse(player.hasEffect(MobEffects.POISON),
                "player example only targets the specified UUID");
        sample.set(JuiceData.component(), new Shares(List.of(
                new Shares.Maker(uuid, "minecraft:player", "Example", 499_999))));
        bus.post(new net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Finish(
                player, sample, 0, new ItemStack(Items.BUCKET)));
        test.assertFalse(player.hasEffect(MobEffects.POISON), "player example requires at least 50 percent");
        sample.set(JuiceData.component(), new Shares(List.of(
                new Shares.Maker(uuid, "minecraft:player", "Example", 500_000))));
        bus.post(new net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Finish(
                player, sample, 0, new ItemStack(Items.BUCKET)));
        var poison = player.getEffect(MobEffects.POISON);
        test.assertTrue(poison != null && poison.getAmplifier() == 0 && poison.getDuration() == 200,
                "example player grants Poison for ten seconds at 50 percent");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void declarativeMakerEffect(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var itemId = ResourceLocation.fromNamespaceAndPath("kaleidoscope_tavern", "grape_bucket");
        FoodSafetyScripts.API.makerEffect(List.of(itemId.toString()), "minecraft:villager", 0.25,
                "minecraft:jump_boost", 600, 1);

        FoodSafetyScripts.API.makerEffect(List.of(itemId.toString()), "minecraft:cod", 0,
                "minecraft:night_vision", 600, 0);
        var drink = new ItemStack(BuiltInRegistries.ITEM.get(itemId));
        for (int share : new int[]{249_999, 250_000, 250_001}) {
            drink.set(JuiceData.component(), new Shares(List.of(
                    new Shares.Maker(null, "minecraft:villager", null, share))));
            player.removeEffect(net.minecraft.world.effect.MobEffects.JUMP);
            NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Finish(
                    player, drink, 0, new ItemStack(Items.BUCKET)));
            test.assertValueEqual(player.hasEffect(net.minecraft.world.effect.MobEffects.JUMP), share >= 250_000,
                    "maker effect at " + share + " millionths");
            test.assertFalse(player.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION),
                    "zero threshold still requires the specified maker");
        }
        drink.set(JuiceData.component(), new Shares(List.of(new Shares.Maker(null, "minecraft:cod", null, 1))));
        NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Finish(
                player, drink, 0, new ItemStack(Items.BUCKET)));
        test.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.NIGHT_VISION),
                "zero threshold accepts a positive share");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void replaceMakerEffect(GameTestHelper test) {
        var api = FoodSafetyScripts.API;
        var ruleId = "tavern_juice_provenance:mode_switch_test";
        var maker = UUID.fromString("1b86941a-40bb-474b-83fa-2a37e254319a");
        var juice = new ItemStack(ModItems.GRAPE_BUCKET.get());
        var drinks = List.of(BuiltInRegistries.ITEM.getKey(juice.getItem()).toString());
        var shares = new Shares(List.of(new Shares.Maker(maker, "minecraft:player", "Maker", 500_000)));

        try {
            test.assertFalse(api.updateMakerEffect(ruleId, drinks, maker.toString(), 0.50, "minecraft:poison", 200, 0),
                    "update does not create a missing rule");
            test.assertTrue(api.addMakerEffect(ruleId, drinks, maker.toString(), 0.50, "minecraft:poison", 200, 0),
                    "add creates a rule");
            test.assertFalse(api.addMakerEffect(ruleId, drinks, maker.toString(), 0.50, "minecraft:health_boost", 200, 0),
                    "add does not replace an existing rule");
            var initial = api.listMakerEffects();
            for (String effect : List.of("minecraft:health_boost", "minecraft:poison")) {
                test.assertTrue(api.updateMakerEffect(ruleId, drinks, maker.toString(), 0.50, effect, 200, 0),
                        "update finds the existing rule");
                test.assertValueEqual(api.getMakerEffect(ruleId).effectId(), effect, "get returns the active rule");
                var current = FoodSafetyScripts.applicableMakerEffects(juice, shares).stream()
                        .filter(rule -> maker.toString().equals(rule.makerId()))
                        .map(FoodSafetyScripts.MakerEffect::effectId).toList();
                test.assertValueEqual(current, List.of(effect), "only the current mode effect applies");
            }
            test.assertValueEqual(initial.get(ruleId).effectId(), "minecraft:poison", "list returns a snapshot");
        } finally {
            api.removeMakerEffect(ruleId);
        }
        test.assertTrue(api.getMakerEffect(ruleId) == null && !api.listMakerEffects().containsKey(ruleId),
                "removed rule is absent from both queries");
        test.assertFalse(api.removeMakerEffect(ruleId), "removing an absent rule returns false");
        test.assertFalse(api.makerEffects().stream().anyMatch(rule -> maker.toString().equals(rule.makerId())),
                "removed rule is absent from the snapshot sent to JEI");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void declarativePlayerCategoryEffect(GameTestHelper test) {
        var player = test.makeMockPlayer(GameType.SURVIVAL);
        var itemId = ResourceLocation.fromNamespaceAndPath("kaleidoscope_tavern", "grape_bucket");
        FoodSafetyScripts.API.makerEffect(List.of(itemId.toString()), "minecraft:player", 0.25,
                "minecraft:water_breathing", 600, 0);

        var drink = new ItemStack(BuiltInRegistries.ITEM.get(itemId));
        drink.set(JuiceData.component(), new Shares(List.of(
                new Shares.Maker(player.getUUID(), "minecraft:player", "Test Player", 300_000),
                new Shares.Maker(null, "minecraft:rabbit", null, 700_000))));
        NeoForge.EVENT_BUS.post(new net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent.Finish(
                player, drink, 0, new ItemStack(Items.BUCKET)));
        test.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.WATER_BREATHING),
                "player category includes individual UUID maker records");
        test.succeed();
    }

    @GameTest(template = "test_empty")
    public static void individualMaidMakerEffect(GameTestHelper test) {
        var id = UUID.fromString("4a7c0000-0000-4000-8000-000000000001");
        var maid = new Shares.Maker(id, JuiceData.MAID_TYPE, "Test Maid", 500_000);
        var otherMaid = new Shares.Maker(new UUID(0, 2), JuiceData.MAID_TYPE, "Test Maid", 500_000);
        var player = new Shares.Maker(id, "minecraft:player", "Test Player", 500_000);
        var drink = new ItemStack(ModItems.GRAPE_BUCKET.get());
        var drinkId = BuiltInRegistries.ITEM.getKey(drink.getItem()).toString();
        var selector = JuiceData.MAID_TYPE + "/" + id;
        if (ModList.get().isLoaded("touhou_little_maid") && ModList.get().isLoaded("kubejs")) {
            test.assertTrue(FoodSafetyScripts.API.makerEffects().stream()
                            .anyMatch(rule -> selector.equals(rule.makerId()) && rule.drinkItemIds().contains(drinkId)),
                    "KubeJS registered the individual maid rule");
        } else {
            FoodSafetyScripts.API.makerEffect(List.of(drinkId), selector, 0.5, "minecraft:haste", 400, 1);
        }

        var rules = FoodSafetyScripts.applicableMakerEffects(drink, new Shares(List.of(maid)));
        var rule = rules.stream().filter(effect -> effect.makerId().equals(selector)).findFirst().orElseThrow();
        test.assertTrue(rule.isMaidRule() && id.equals(rule.makerUuid()), "JEI can resolve the typed maker selector");
        test.assertTrue(rule.matchesMaker(maid), "the specified maid matches");
        test.assertFalse(rule.matchesMaker(otherMaid), "a different maid does not match");
        test.assertFalse(rule.matchesMaker(player), "a player with the same UUID does not match");
        test.assertValueEqual(JuiceData.makerName(maid).getString(), "Test Maid4a7c", "maid name suffix");
        test.assertValueEqual(JuiceData.makerName(player).getString(), "Test Player", "player name");
        test.succeed();
    }

    private static void assertParts(GameTestHelper test, FluidStack fluid, List<Integer> expected) {
        var shares = JuiceData.makers(fluid);
        test.assertTrue(shares != null, "pressed juice has no makers");
        test.assertValueEqual(shares.makers().stream().map(Shares.Maker::parts).toList(), expected, "pressed proportions");
    }

    private static FluidStack juice(int amount, Shares makers) {
        FluidStack fluid = new FluidStack(ModFluids.GRAPE_JUICE.get(), amount);
        if (makers != null) fluid.set(JuiceData.component(), makers);
        return fluid;
    }

    private static IFluidHandler port(GameTestHelper test, Direction side) {
        return test.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, test.absolutePos(MACHINE), side);
    }
}
