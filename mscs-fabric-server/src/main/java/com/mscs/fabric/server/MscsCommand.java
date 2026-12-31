package com.mscs.fabric.server;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mscs.server.CommandCore;
import com.mscs.server.MscsServer;
import net.minecraft.commands.CommandSourceStack;

import java.util.concurrent.CompletableFuture;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** 把 /ms 指令与 Tab 补全桥接到 Brigadier */
public final class MscsCommand {
    private MscsCommand() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandCore commands) {
        dispatcher.register(literal("ms")
                .executes(ctx -> {
                    commands.execute(MscsFabricServer.actorOf(ctx.getSource()), new String[0]);
                    return 1;
                })
                .then(argument("args", StringArgumentType.greedyString())
                        .suggests((ctx, builder) -> suggest(commands, ctx.getSource(), builder))
                        .executes(ctx -> {
                            String raw = StringArgumentType.getString(ctx, "args");
                            commands.execute(MscsFabricServer.actorOf(ctx.getSource()), raw.trim().split(" +"));
                            return 1;
                        })));
    }

    private static CompletableFuture<Suggestions> suggest(CommandCore commands, CommandSourceStack source,
                                                          SuggestionsBuilder builder) {
        String[] args = builder.getRemaining().split(" ", -1);
        for (String candidate : commands.suggest(MscsFabricServer.actorOf(source), args)) {
            builder.suggest(candidate);
        }
        return builder.buildFuture();
    }
}
