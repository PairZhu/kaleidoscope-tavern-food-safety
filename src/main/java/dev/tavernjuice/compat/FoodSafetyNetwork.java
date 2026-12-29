package dev.tavernjuice.compat;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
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

    public static void syncAll() {
        if (ServerLifecycleHooks.getCurrentServer() == null) return;
        PacketDistributor.sendToAllPlayers(new MakerEffectsPayload(FoodSafetyScripts.API.makerEffects()));
    }

    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PacketDistributor.sendToPlayer(player, new MakerEffectsPayload(FoodSafetyScripts.API.makerEffects()));
        }
    }
}
