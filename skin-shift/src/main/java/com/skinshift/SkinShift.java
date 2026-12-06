package com.skinshift;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;

public class SkinShift implements ModInitializer {
    public static final String MOD_ID = "skinshift";

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.serverboundPlay().register(SelectPayload.TYPE, SelectPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(DisguisePayload.TYPE, DisguisePayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(SelectPayload.TYPE,
                (payload, context) -> ShiftManager.handleSelect(context.player(), payload.entityId()));

        ServerTickEvents.END_SERVER_TICK.register(ShiftManager::tick);

        ServerPlayConnectionEvents.DISCONNECT.register(
                (handler, server) -> ShiftManager.revert(handler.getPlayer(), false));

        ServerLifecycleEvents.SERVER_STOPPING.register(server -> ShiftManager.clearAll());

        // Diskten yuklenen sahipsiz kilik varliklarini sil.
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (ShiftManager.isOrphan(entity)) {
                world.getServer().execute(entity::discard);
            }
        });

        // Kilik varligina vurulursa darbe asil oyuncuya gitsin.
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hitResult) -> {
            if (!level.isClientSide() && ShiftManager.isDisguise(entity)) {
                ServerPlayer owner = ShiftManager.ownerOf(entity);
                if (owner != null && owner != player) {
                    player.attack(owner);
                }
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        });
    }
}
