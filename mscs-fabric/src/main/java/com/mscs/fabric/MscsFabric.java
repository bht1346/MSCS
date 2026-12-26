package com.mscs.fabric;

import com.mscs.client.EasterEgg;
import com.mscs.client.MusicClient;
import com.mscs.client.SeasonalEgg;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MscsFabric implements ClientModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("mscs");
    private static MusicClient client;
    private static EasterEgg easterEgg;
    private static SeasonalEgg seasonalEgg;

    @Override
    public void onInitializeClient() {
        client = new MusicClient(FabricLoader.getInstance().getGameDir().toFile(), new MusicClient.Sender() {
            @Override
            public void sendToServer(byte[] payload) {
                // 连纯插件服不走 FML/通道声明握手，直接发原版 CustomPayload
                ClientPlayNetworking.send(new MscsPayload(payload));
            }

            @Override
            public void log(String message) {
                LOGGER.warn("[MSCS] {}", message);
            }

            @Override
            public void chat(String message) {
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null) {
                    mc.player.sendSystemMessage(Component.literal(message));
                }
            }

            @Override
            public void runOnClientThread(Runnable task) {
                Minecraft.getInstance().execute(task);
            }
        });

        // 26.4 / 26.4.1 沿用 ClientLevelEvents 替代旧的 ClientPlayConnectionEvents
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((mc, level) -> {
            client.onDisconnect();
            easterEgg.reset();
            client.sendHello();
            // 应季彩蛋：进入服务器时按日期自动播放
            seasonalEgg.onJoin();
        });
        ClientPlayNetworking.registerGlobalReceiver(MscsPayload.TYPE,
                (payload, context) -> context.client().execute(() -> client.onServerPacket(payload.data())));

        // 内置彩蛋：在完整水源中持续停留达到阈值后触发
        easterEgg = new EasterEgg(client);
        seasonalEgg = new SeasonalEgg(client);
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player != null && mc.level != null) {
                easterEgg.tick(mc.player.isAlive(), mc.player.isUnderWater(), mc.player.isSpectator());
            } else {
                easterEgg.reset();
            }
            easterEgg.tryDispatch();
        });
    }
}
