package com.mscs.forge;

import com.mojang.logging.LogUtils;
import com.mscs.client.ClientProtocol;
import com.mscs.client.EasterEgg;
import com.mscs.client.MusicClient;
import com.mscs.client.SeasonalEgg;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.resources.Identifier;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.network.CustomPayloadEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.ForgePayload;
import org.slf4j.Logger;

@Mod(MscsForge.MODID)
public final class MscsForge {
    public static final String MODID = "mscs";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Identifier CHANNEL = Identifier.parse(ClientProtocol.CHANNEL);

    public MscsForge() {
        // 注册通道：让 Forge 用 ForgePayload 解码 mscs:main，而不是 DiscardedPayload 丢弃
        ChannelBuilder.named(CHANNEL).optionalServer().eventNetworkChannel();

        MusicClient client = new MusicClient(FMLPaths.GAMEDIR.get().toFile(), new MusicClient.Sender() {
            @Override
            public void sendToServer(byte[] payload) {
                ClientPacketListener listener = Minecraft.getInstance().getConnection();
                if (listener != null) {
                    // 连纯插件服不走 FML 握手，直接发原版 CustomPayload
                    listener.send(new ServerboundCustomPayloadPacket(
                            ForgePayload.create(CHANNEL, buf -> buf.writeBytes(payload))));
                }
            }

            @Override
            public void log(String message) {
                LOGGER.warn("[MSCS] {}", message);
            }

            @Override
            public void chat(String message) {
                LocalPlayer player = Minecraft.getInstance().player;
                if (player != null) player.sendSystemMessage(Component.literal(message));
            }

            @Override
            public void runOnClientThread(Runnable task) {
                Minecraft.getInstance().execute(task);
            }
        });

        CustomPayloadEvent.BUS.addListener(event -> {
            if (!event.getSource().isClientSide() || !CHANNEL.equals(event.getChannel())) return;
            FriendlyByteBuf buf = event.getPayload();
            if (buf == null) return;
            byte[] data = new byte[buf.readableBytes()];
            buf.readBytes(data);
            event.getSource().setPacketHandled(true);
            client.onServerPacket(data);
        });

        ClientPlayerNetworkEvent.LoggingIn.BUS.addListener(event -> {
            client.sendHello();
            // 应季彩蛋：进入服务器时按日期自动播放
            seasonalEgg.onJoin();
        });
        ClientPlayerNetworkEvent.LoggingOut.BUS.addListener(event -> {
            client.onDisconnect();
            easterEgg.reset();
        });

        // 内置彩蛋：在完整水源中持续停留达到阈值后触发
        easterEgg = new EasterEgg(client);
        seasonalEgg = new SeasonalEgg(client);
        ClientTickEvent.Post.BUS.addListener(event -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.level != null) {
                easterEgg.tick(mc.player.isAlive(), mc.player.isUnderWater(), mc.player.isSpectator());
            } else {
                easterEgg.reset();
            }
            easterEgg.tryDispatch();
        });
    }

    private static EasterEgg easterEgg;
    private static SeasonalEgg seasonalEgg;
}
