package com.mscs.fabric.server;

import com.mscs.server.Actor;
import com.mscs.server.CommandCore;
import com.mscs.server.MscsServer;
import com.mscs.server.Protocol;
import com.mscs.server.ServerAdapter;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Util;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * MSCS 音乐共享系统 —— Fabric 专用服模组。
 * 曲库目录 config/mscs/songs/，OP / 控制台拥有 4 级权限，等级开关见 config/mscs/permissions.yml。
 */
public final class MscsFabricServer implements ModInitializer {
    private static final Logger LOGGER = LoggerFactory.getLogger("mscs");
    private static MscsServer server;
    private static CommandCore commands;

    @Override
    public void onInitialize() {
        ServerAdapter adapter = new FabricAdapter();
        server = new MscsServer(adapter, FabricLoader.getInstance().getConfigDir().resolve("mscs").toFile());
        commands = new CommandCore(server);

        ServerLifecycleEvents.SERVER_STARTING.register(mc -> {
            currentServer = mc;
            server.init();
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(mc -> {
            server.shutdown();
            currentServer = null;
        });
        ServerTickEvents.END_SERVER_TICK.register(mc -> server.tick());

        ServerPlayNetworking.registerGlobalReceiver(MscsPayload.TYPE, (payload, context) -> {
            ServerPlayer player = context.player();
            server.handle(player.getUUID(), player.getName().getString(), payload.data());
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                MscsCommand.register(dispatcher, commands));
    }

    public static Actor actorOf(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        boolean op = player == null
                || source.getServer().getPlayerList().isOp(new NameAndId(player.getGameProfile()));
        return new Actor() {
            @Override public UUID uuid() { return player == null ? null : player.getUUID(); }
            @Override public String name() { return source.getTextName(); }
            @Override public boolean isOp() { return op; }
            @Override public void message(String text) { source.sendSystemMessage(Component.literal(text)); }
        };
    }

    private static final class FabricAdapter implements ServerAdapter {
        private MinecraftServer mc() {
            return MscsFabricServer.currentServer;
        }

        @Override
        public void send(UUID player, byte[] payload) {
            MinecraftServer s = mc();
            if (s == null) return;
            ServerPlayer p = s.getPlayerList().getPlayer(player);
            if (p != null) ServerPlayNetworking.send(p, new MscsPayload(payload));
        }

        @Override
        public boolean isOnline(UUID player) {
            MinecraftServer s = mc();
            return s != null && s.getPlayerList().getPlayer(player) != null;
        }

        @Override
        public Collection<PlayerInfo> onlinePlayers() {
            MinecraftServer s = mc();
            List<PlayerInfo> out = new ArrayList<>();
            if (s != null) {
                for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                    out.add(new PlayerInfo(p.getUUID(), p.getName().getString()));
                }
            }
            return out;
        }

        @Override
        public void runAsync(Runnable task) {
            CompletableFuture.runAsync(task, Util.backgroundExecutor());
        }

        @Override
        public void sendChat(UUID player, String text) {
            MinecraftServer s = mc();
            if (s == null) return;
            ServerPlayer p = s.getPlayerList().getPlayer(player);
            if (p == null) return;
            MutableComponent bar = Component.literal("");
            for (MscsServer.Button b : MscsServer.barButtons()) {
                Style style = Style.EMPTY
                        .withColor(ChatFormatting.valueOf(b.color().toUpperCase(java.util.Locale.ROOT)))
                        .withClickEvent(new ClickEvent.RunCommand(b.command()))
                        .withHoverEvent(new net.minecraft.network.chat.HoverEvent.ShowText(
                                Component.literal("点击执行 " + b.command())));
                bar.append(Component.literal(b.label()).withStyle(style));
            }
            p.sendSystemMessage(bar);
        }

        @Override public void log(String message) { LOGGER.info("{}", message); }
        @Override public void warn(String message) { LOGGER.warn("{}", message); }
    }

    static MinecraftServer currentServer;
}
