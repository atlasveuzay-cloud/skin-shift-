package com.skinshift;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Sunucu -> istemci: oyuncunun kendi kiligi olan varligin id'si (-1 = yok). */
public record DisguisePayload(int entityId) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<DisguisePayload> TYPE =
            new CustomPacketPayload.Type<>(SkinShift.id("disguise"));

    public static final StreamCodec<RegistryFriendlyByteBuf, DisguisePayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, DisguisePayload::entityId, DisguisePayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
