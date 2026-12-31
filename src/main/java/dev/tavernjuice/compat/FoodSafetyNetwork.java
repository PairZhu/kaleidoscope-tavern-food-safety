package dev.tavernjuice.compat;

import dev.tavernjuice.compat.FoodSafetyScripts.MakerEffect;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.ArrayList;
import java.util.List;

public final class FoodSafetyNetwork {
    private FoodSafetyNetwork() {}

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(MakerEffectsPayload.TYPE, MakerEffectsPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() ->
                        FoodSafetyScripts.API.setMakerEffectPreview(payload.rules())));
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        var rules = FoodSafetyScripts.API.takePendingMakerEffects();
        if (rules != null && !event.getServer().getPlayerList().getPlayers().isEmpty()) {
            PacketDistributor.sendToAllPlayers(preview(rules));
        }
    }

    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, preview(FoodSafetyScripts.API.makerEffects()));
        }
    }

    public static void onTagsUpdated(TagsUpdatedEvent event) {
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) {
            FoodSafetyScripts.API.resyncMakerEffects();
        }
    }

    private static MakerEffectsPayload preview(List<MakerEffect> rules) {
        List<MakerEffect> resolved = new ArrayList<>();
        for (MakerEffect rule : rules) {
            if (rule.drinkItemIds().stream().noneMatch(id -> id.startsWith("#") || id.contains("*"))) {
                resolved.add(rule);
                continue;
            }
            var drinks = BuiltInRegistries.ITEM.stream().filter(rule::matchesDrink)
                    .map(item -> BuiltInRegistries.ITEM.getKey(item).toString()).sorted().toList();
            if (!drinks.isEmpty()) {
                resolved.add(new MakerEffect(drinks, rule.makerId(), rule.minimumShare(), rule.effectId(),
                        rule.ticks(), rule.amplifier()));
            }
        }
        return new MakerEffectsPayload(resolved);
    }
}
