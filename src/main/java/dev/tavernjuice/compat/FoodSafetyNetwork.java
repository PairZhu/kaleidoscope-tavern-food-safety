package dev.tavernjuice.compat;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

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
            PacketDistributor.sendToAllPlayers(new MakerEffectsPayload(rules));
        }
    }

    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new MakerEffectsPayload(FoodSafetyScripts.API.makerEffects()));
        }
    }

    public static void onTagsUpdated(TagsUpdatedEvent event) {
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) {
            FoodSafetyScripts.API.resyncMakerEffects();
        } else {
            FoodSafetyScripts.API.refreshMakerEffectPreview();
        }
    }
}
