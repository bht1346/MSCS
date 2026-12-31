package com.mscs.fabric.server;

import com.mscs.server.Protocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * 26.4 / 26.4.1 原版 CustomPayload 载荷：透传协议 byte[]，
 * 与客户端 MscsPayload / Bukkit 服务端收到的字节逐字节一致。
 */
public record MscsPayload(byte[] data) implements CustomPacketPayload {
    public static final Type<MscsPayload> TYPE = CustomPacketPayload.createType(Protocol.CHANNEL);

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
