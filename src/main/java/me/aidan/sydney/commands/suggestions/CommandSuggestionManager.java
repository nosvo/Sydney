package me.aidan.sydney.commands.suggestions;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import me.aidan.sydney.Sydney;
import me.aidan.sydney.commands.Command;
import me.aidan.sydney.modules.Module;
import me.aidan.sydney.utils.IMinecraft;
import net.minecraft.command.CommandSource;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

public final class CommandSuggestionManager implements IMinecraft {
    private static final CommandDispatcher<CommandSource> DISPATCHER = new CommandDispatcher<>();

    private CommandSuggestionManager() {
    }

    public static void rebuild(Collection<Command> commands) {
        DISPATCHER.getRoot().getChildren().clear();
        commands.forEach(CommandSuggestionManager::register);
    }

    public static CompletableFuture<Suggestions> suggest(String input, int cursor, int prefixLength) {
        if (cursor < prefixLength) return Suggestions.empty();

        StringReader reader = new StringReader(input);
        reader.setCursor(prefixLength);

        ParseResults<CommandSource> results = DISPATCHER.parse(reader, source());
        return DISPATCHER.getCompletionSuggestions(results, cursor);
    }

    private static CommandSource source() {
        return mc.getNetworkHandler() == null ? null : mc.getNetworkHandler().getCommandSource();
    }

    private static void register(Command command) {
        List<List<CommandSyntax.Token>> paths = CommandSyntax.parse(command.getSyntax());
        if (paths.isEmpty()) paths = List.of(List.of());

        List<String> names = new ArrayList<>();
        names.add(command.getName());
        names.addAll(command.getAliases());

        for (String name : names) {
            for (List<CommandSyntax.Token> path : paths) {
                LiteralArgumentBuilder<CommandSource> root = LiteralArgumentBuilder.literal(name);
                append(root, path, 0);
                DISPATCHER.register(root);
            }
        }
    }

    private static void append(ArgumentBuilder<CommandSource, ?> parent, List<CommandSyntax.Token> path, int index) {
        if (index >= path.size()) return;

        CommandSyntax.Token token = path.get(index);

        if (token.name() == null) {
            for (String literal : token.literals()) {
                LiteralArgumentBuilder<CommandSource> child = LiteralArgumentBuilder.literal(literal);
                append(child, path, index + 1);
                parent.then(child);
            }
            return;
        }

        RequiredArgumentBuilder<CommandSource, String> child = RequiredArgumentBuilder.argument(token.name(), StringArgumentType.word());
        child.suggests((context, builder) -> CommandSource.suggestMatching(values(token, context), builder));

        append(child, path, index + 1);
        parent.then(child);
    }

    private static List<String> values(CommandSyntax.Token token, CommandContext<CommandSource> context) {
        List<String> values = new ArrayList<>(token.literals());

        switch (token.name().toLowerCase(Locale.ROOT)) {
            case "module" -> {
                if (Sydney.MODULE_MANAGER != null) {
                    Sydney.MODULE_MANAGER.getModules().forEach(module -> values.add(module.getName()));
                }
            }
            case "setting" -> {
                Module module = module(context);
                if (module != null) module.getSettings().forEach(setting -> values.add(setting.getName()));
            }
            case "command" -> {
                if (Sydney.COMMAND_MANAGER != null) {
                    Sydney.COMMAND_MANAGER.getCommands().forEach(command -> values.add(command.getName()));
                }
            }
            case "config" -> {
                if (Sydney.CONFIG_MANAGER != null) values.addAll(Sydney.CONFIG_MANAGER.getConfigs());
            }
            case "player" -> {
                if (mc.getNetworkHandler() != null) {
                    mc.getNetworkHandler().getPlayerList().forEach(entry -> values.add(entry.getProfile().getName()));
                }
            }
            default -> {
            }
        }

        return values;
    }

    private static Module module(CommandContext<CommandSource> context) {
        if (Sydney.MODULE_MANAGER == null) return null;

        try {
            return Sydney.MODULE_MANAGER.getModule(context.getArgument("module", String.class));
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
