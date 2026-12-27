package dev.tavernjuice;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Set;

public final class JuiceData {
    private static final Codec<Shares.Maker> MAKER_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("uuid").forGetter(Shares.Maker::id),
            Codec.string(0, 256).fieldOf("name").forGetter(Shares.Maker::name),
            Codec.intRange(1, Shares.SCALE).fieldOf("parts").forGetter(Shares.Maker::parts)
    ).apply(instance, Shares.Maker::new));

    public static final Codec<Shares> CODEC = MAKER_CODEC.listOf(1, Shares.MAX_MAKERS)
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
        if (first.isEmpty()) return second.copy();
        if (second.isEmpty()) return first.copy();
        FluidStack result = unsignedCopy(first);
        result.setAmount(first.getAmount() + second.getAmount());
        Shares shares = Shares.combine(makers(first), first.getAmount(), makers(second), second.getAmount());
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
