package com.mscs.forge.server;

import com.mojang.logging.LogUtils;
import com.mscs.server.Actor;
import com.mscs.server.CommandCore;
import com.mscs.server.MscsServer;
import com.mscs.server.Protocol;
import com.mscs.server.ServerAdapter;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Util;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.network.CustomPayloadEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.ForgePayload;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * MSCS 音乐共享系统 —— Forge 专用服模组。
 * 曲库目录 config/mscs/songs/，OP / 控制台拥有 4 级权限，等级开关见 config/mscs/permissions.yml。
 */
@Mod(MscsForgeServer.MODID)
public final class MscsForgeServer {
    public static final String MODID = "mscs_server";
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Identifier CHANNEL = Identifier.parse(Protocol.CHANNEL);
    private static MinecraftServer currentServer;

    public MscsForgeServer() {
        ChannelBuilder.named(CHANNEL).optionalClient().eventNetworkChannel();

        MscsServer server = new MscsServer(new ForgeAdapter(), FMLPaths.CONFIGDIR.get().resolve("mscs").toFile());
        CommandCore commands = new CommandCore(server);

        ServerStartingEvent.BUS.addListener(event -> {
            currentServer = event.getServer();
            server.init();
        });
        ServerStoppingEvent.BUS.addListener(event -> {
            server.shutdown();
            currentServer = null;
        });
        TickEvent.ServerTickEvent.Post.BUS.addListener(event -> server.tick());
        RegisterCommandsEvent.BUS.addListener(event -> MscsCommand.register(event.getDispatcher(), commands));

        CustomPayloadEvent.BUS.addListener(event -> {
            if (!event.getSource().isServerSide() || !CHANNEL.equals(event.getChannel())) return;
            FriendlyByteBuf buf = event.getPayload();
            if (buf == null) return;
            byte[] data = new byte[buf.readableBytes()];
            buf.readBytes(data);
            event.getSource().setPacketHandled(true);
            ServerPlayer sender = event.getSource().getSender();
            server.handle(sender.getUUID(), sender.getName().getString(), data);
        });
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

    private static final class ForgeAdapter implements ServerAdapter {
        private MinecraftServer mc() { return currentServer; }

        @Override
        public void send(UUID player, byte[] payload) {
            MinecraftServer s = mc();
            if (s == null) return;
            ServerPlayer p = s.getPlayerList().getPlayer(player);
            if (p != null) {
                p.connection.send(new ClientboundCustomPayloadPacket(
                        ForgePayload.create(CHANNEL, buf -> buf.writeBytes(payload))));
            }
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
                        .withColor(ChatFormatting.valueOf(b.color().toUpperCase(Locale.ROOT)))
                        .withClickEvent(new ClickEvent.RunCommand(b.command()))
                        .withHoverEvent(new HoverEvent.ShowText(Component.literal("点击执行 " + b.command())));
                bar.append(Component.literal(b.label()).withStyle(style));
            }
            p.sendSystemMessage(bar);
        }

        @Override public void log(String message) { LOGGER.info("{}", message); }
        @Override public void warn(String message) { LOGGER.warn("{}", message); }
    }
}
