package dev.tavernjuice;

import com.mojang.serialization.Codec;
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
            Codec.intRange(1, Shares.SCALE).fieldOf("parts").forGetter(StoredMaker::parts)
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

    public static MutableComponent makerLine(Shares.Maker maker) {
        return Component.translatable("tooltip.tavern_juice_provenance.share", makerName(maker),
                BigDecimal.valueOf(maker.parts(), 4).stripTrailingZeros().toPlainString());
    }

    public static Component makerName(Shares.Maker maker) {
        if (maker.entityType() == null) return Component.literal(maker.name());
        ResourceLocation type = ResourceLocation.parse(maker.entityType());
        return Component.translatableWithFallback(type.toLanguageKey("entity"), type.toString());
    }

    public static final Codec<Shares> CODEC = MAKER_CODEC.listOf(1, Shares.MAX_STORED_MAKERS)
            .comapFlatMap(JuiceData::decode, Shares::makers);

    private static final Set<String> GRAPE_JUICES = Set.of(
            "grape_juice", "ice_grape_juice", "gold_grape_juice", "green_grape_juice");

    private JuiceData() {}

    private static DataResult<Shares> decode(List<Shares.Maker> makers) {
        try {
            return DataResult.success(new Shares(makers));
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
            Shares shares = makers(source);
            if (shares != null) result.set(component(), shares);
        }
    }
}
