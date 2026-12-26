package com.mscs.plugin;

import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.ComponentBuilder;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;

/**
 * 唯一控制界面：聊天栏可点击快捷条。
 * 26.3 起告示牌不再自动执行点击事件（26.4 / 26.4.1 同样），故必须使用聊天组件。
 */
public final class ChatBar {
    private ChatBar() {}

    public static void send(Player player) {
        TextComponent bar = new TextComponent();
        bar.addExtra(button("[暂停]", ChatColor.YELLOW, "/ms pause"));
        bar.addExtra(button(" [+10s]", ChatColor.GREEN, "/ms seek +10"));
        bar.addExtra(button(" [-10s]", ChatColor.GREEN, "/ms seek -10"));
        bar.addExtra(button(" [停止]", ChatColor.RED, "/ms stop"));
        player.spigot().sendMessage(bar);
    }

    private static TextComponent button(String label, ChatColor color, String command) {
        TextComponent c = new TextComponent(label);
        c.setColor(color.asBungee());
        c.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command));
        c.setHoverEvent(new net.md_5.bungee.api.chat.HoverEvent(
                net.md_5.bungee.api.chat.HoverEvent.Action.SHOW_TEXT,
                new ComponentBuilder("点击执行 " + command).create()));
        return c;
    }
}
