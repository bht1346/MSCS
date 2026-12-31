package com.mscs.server;

import java.util.Collection;
import java.util.UUID;

/**
 * 模组服平台适配接口：网络收发、在线玩家查询、异步读文件与日志。
 * 每 tick 由平台主动调用 MscsServer.tick() 驱动分块下发。
 */
public interface ServerAdapter {
    void send(UUID player, byte[] payload);
    boolean isOnline(UUID player);
    Collection<PlayerInfo> onlinePlayers();
    void runAsync(Runnable task);
    void log(String message);
    void warn(String message);

    /** 发送聊天快捷条；平台可渲染为带 ClickEvent 的组件，默认纯文本 */
    default void sendChat(UUID player, String text) {
        log("[MSCS] " + text);
    }

    record PlayerInfo(UUID uuid, String name) {}
}
