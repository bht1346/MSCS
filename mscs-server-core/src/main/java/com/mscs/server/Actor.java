package com.mscs.server;

import java.util.UUID;

/**
 * 指令执行者抽象：屏蔽 Bukkit CommandSender 与模组服 CommandSourceStack 的差异。
 * 控制台的 uuid() 为 null、isOp() 为 true。
 */
public interface Actor {
    UUID uuid();
    String name();
    boolean isOp();
    void message(String text);
}
