package dev.tavernjuice.compat;

import dev.tavernjuice.TavernJuice;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public record MakerEffectsPayload(List<FoodSafetyScripts.MakerEffect> rules) implements CustomPacketPayload {
    public static final Type<MakerEffectsPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(TavernJuice.ID, "maker_effect_rules"));
    private static final StreamCodec<RegistryFriendlyByteBuf, FoodSafetyScripts.MakerEffect> RULE_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.collection(ArrayList::new, ByteBufCodecs.STRING_UTF8), FoodSafetyScripts.MakerEffect::drinkItemIds,
                    ByteBufCodecs.STRING_UTF8, FoodSafetyScripts.MakerEffect::makerId,
                    ByteBufCodecs.DOUBLE, FoodSafetyScripts.MakerEffect::minimumShare,
                    ByteBufCodecs.STRING_UTF8, FoodSafetyScripts.MakerEffect::effectId,
                    ByteBufCodecs.VAR_INT, FoodSafetyScripts.MakerEffect::ticks,
                    ByteBufCodecs.VAR_INT, FoodSafetyScripts.MakerEffect::amplifier,
                    FoodSafetyScripts.MakerEffect::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, MakerEffectsPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.collection(ArrayList::new, RULE_CODEC),
                    MakerEffectsPayload::rules, MakerEffectsPayload::new);

    public MakerEffectsPayload {
        rules = List.copyOf(rules);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
