package dev.tavernjuice;

import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.github.ysbbbbbb.kaleidoscopetavern.item.JuiceBucketItem;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class JuiceData {
    private static final Codec<StoredMaker> STORED_MAKER = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.optionalFieldOf("uuid").forGetter(StoredMaker::uuid),
            ResourceLocation.CODEC.optionalFieldOf("entity_type").forGetter(StoredMaker::entityType),
            Codec.string(0, 256).optionalFieldOf("name").forGetter(StoredMaker::name),
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("parts").forGetter(StoredMaker::parts)
    ).apply(instance, StoredMaker::new));
    private static final Codec<Shares.Maker> MAKER_CODEC =
            STORED_MAKER.comapFlatMap(StoredMaker::decode, StoredMaker::encode);

    private record StoredMaker(Optional<UUID> uuid, Optional<ResourceLocation> entityType,
                               Optional<String> name, int parts) {
        private DataResult<Shares.Maker> decode() {
            try {
                return DataResult.success(new Shares.Maker(uuid.orElse(null),
                        entityType.map(ResourceLocation::toString).orElse(null), name.orElse(null), parts));
            } catch (IllegalArgumentException exception) {
                return DataResult.error(exception::getMessage);
            }
        }

        private static StoredMaker encode(Shares.Maker maker) {
            return new StoredMaker(Optional.ofNullable(maker.id()),
                    Optional.ofNullable(maker.entityType()).map(ResourceLocation::parse),
                    Optional.ofNullable(maker.name()), maker.parts());
        }
    }

    public static Stream<Shares.Maker> sortedMakers(Shares shares) {
        return shares.makers().stream()
                .sorted(Comparator.comparingInt(Shares.Maker::parts).reversed().thenComparing(Shares.Maker::key));
    }

    public static MutableComponent makerLine(Shares.Maker maker, int referenceMb) {
        return Component.translatable("tooltip.tavern_juice_provenance.share", makerName(maker),
                BigDecimal.valueOf(maker.parts() * 100L).divide(BigDecimal.valueOf(referenceMb), 2,
                        RoundingMode.HALF_UP).stripTrailingZeros().toPlainString());
    }

    public static Component makerName(Shares.Maker maker) {
        if (maker.id() != null) return Component.literal(maker.name());
        ResourceLocation type = ResourceLocation.parse(maker.entityType());
        return Component.translatableWithFallback(type.toLanguageKey("entity"), type.toString());
    }

    private static final Codec<List<Shares.Maker>> MAKERS = MAKER_CODEC.listOf(1, Shares.MAX_STORED_MAKERS);
    private static final Codec<Shares> VOLUME_CODEC = RecordCodecBuilder.<StoredShares>create(instance -> instance.group(
            MAKERS.fieldOf("makers").forGetter(StoredShares::makers),
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("reference_mb").forGetter(StoredShares::referenceMb)
    ).apply(instance, StoredShares::new)).comapFlatMap(
            stored -> decode(stored.makers(), stored.referenceMb()),
            shares -> new StoredShares(shares.makers(), shares.referenceMb()));
    private static final Codec<Shares> LEGACY_CODEC = MAKERS.comapFlatMap(
            makers -> makers.stream().mapToLong(Shares.Maker::parts).sum() <= Shares.LEGACY_SCALE
                    ? decode(makers, Shares.LEGACY_SCALE) : DataResult.error(() -> "Invalid legacy maker shares"),
            Shares::makers);
    public static final Codec<Shares> CODEC = Codec.either(VOLUME_CODEC, LEGACY_CODEC)
            .xmap(value -> value.map(shares -> shares, shares -> shares), Either::left);

    private record StoredShares(List<Shares.Maker> makers, int referenceMb) {}

    private static final Set<String> GRAPE_JUICES = Set.of(
            "grape_juice", "ice_grape_juice", "gold_grape_juice", "green_grape_juice");

    private JuiceData() {}

    private static DataResult<Shares> decode(List<Shares.Maker> makers, int referenceMb) {
        try {
            return DataResult.success(new Shares(makers, referenceMb));
        } catch (IllegalArgumentException exception) {
            return DataResult.error(exception::getMessage);
        }
    }

    public static DataComponentType<Shares> component() {
        return TavernJuice.MAKERS.get();
    }

    public static boolean isGrapeJuice(FluidStack stack) {
        if (stack.isEmpty()) return false;
        ResourceLocation id = BuiltInRegistries.FLUID.getKey(stack.getFluid());
        return id.getNamespace().equals("kaleidoscope_tavern") && GRAPE_JUICES.contains(id.getPath());
    }

    public static Shares makers(FluidStack stack) {
        return stack.getComponents().get(component());
    }

    public static FluidStack unsignedCopy(FluidStack stack) {
        FluidStack copy = stack.copy();
        if (!copy.isEmpty()) copy.remove(component());
        return copy;
    }

    public static boolean canMix(FluidStack first, FluidStack second) {
        return FluidStack.isSameFluid(first, second)
                && FluidStack.isSameFluidSameComponents(unsignedCopy(first), unsignedCopy(second));
    }

    public static FluidStack mix(FluidStack first, FluidStack second) {
        FluidStack result = unsignedCopy(first.isEmpty() ? second : first);
        if (result.isEmpty()) return result;
        result.setAmount(first.getAmount() + second.getAmount());
        Shares shares = Shares.combine(makers(first), first.getAmount(), makers(second), second.getAmount(),
                FoodSafetyConfig.MAX_MAKERS.get());
        if (shares != null) result.set(component(), shares);
        return result;
    }

    public static void copyMakers(FluidStack source, ItemStack result) {
        if (!result.isEmpty() && isGrapeJuice(source)) {
            copyMakers(source, result, servingMb(result));
        }
    }

    public static void copyMakers(FluidStack source, ItemStack result, int amount) {
        Shares shares = makers(source);
        if (shares != null && !result.isEmpty()) {
            result.set(component(), shares.atVolume(amount));
        }
    }

    public static FluidStack withMakers(FluidStack fluid, Shares shares, int servingMb) {
        if (fluid.isEmpty() || shares == null) return fluid;
        Shares portion = shares.atVolume(servingMb);
        if (portion == null) return fluid;
        FluidStack result = fluid.copy();
        result.set(component(), portion.reduced());
        return result;
    }

    public static int servingMb(ItemStack item) {
        return item.getItem() instanceof JuiceBucketItem ? Shares.BUCKET_MB : Shares.BOTTLE_MB;
    }

    public static Shares itemMakers(ItemStack item) {
        Shares shares = item.get(component());
        return shares == null || shares.referenceMb() != Shares.LEGACY_SCALE
                ? shares : shares.atVolume(servingMb(item));
    }

}
