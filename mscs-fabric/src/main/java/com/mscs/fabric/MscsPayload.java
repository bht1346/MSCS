package com.mscs.fabric;

import com.mscs.client.ClientProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 26.4 / 26.4.1 原版 CustomPayload 载荷：直接透传协议 byte[]，不额外加长度前缀，
 * 与 Bukkit 服务端收到的 byte[] 逐字节一致。
 */
public record MscsPayload(byte[] data) implements CustomPacketPayload {
    public static final Type<MscsPayload> TYPE = CustomPacketPayload.createType(ClientProtocol.CHANNEL);

    public static final StreamCodec<FriendlyByteBuf, MscsPayload> STREAM_CODEC =
            CustomPacketPayload.codec(
                    (MscsPayload payload, FriendlyByteBuf buf) -> buf.writeBytes(payload.data()),
                    (FriendlyByteBuf buf) -> {
                        byte[] data = new byte[buf.readableBytes()];
                        buf.readBytes(data);
                        return new MscsPayload(data);
                    }
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
