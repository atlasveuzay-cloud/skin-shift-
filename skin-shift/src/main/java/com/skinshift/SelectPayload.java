package com.skinshift;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Istemci -> sunucu: hangi canliya donusulecegi. Bos metin = normale don. */
public record SelectPayload(String entityId) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SelectPayload> TYPE =
            new CustomPacketPayload.Type<>(SkinShift.id("select"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SelectPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, SelectPayload::entityId, SelectPayload::new);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
