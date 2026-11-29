package me.aidan.sydney.commands.suggestions;

import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.context.ParsedCommandNode;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.tree.CommandNode;
import net.minecraft.command.CommandSource;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class CommandPreview {
    private CommandPreview() {
    }

    public static String build(String input, int cursor, List<Suggestion> suggestions, int selection, String typedText, ParseResults<CommandSource> parse, boolean windowOpen) {
        StringBuilder preview = new StringBuilder();

        if (selection >= 0 && selection < suggestions.size()) {
            String completed = suggestions.get(selection).apply(typedText);
            if (completed.startsWith(input)) preview.append(completed.substring(input.length()));
        }

        if (cursor > 0 && input.charAt(cursor - 1) != ' ' || !preview.isEmpty()) preview.append(' ');

        List<String> placeholders = placeholders(parse, input, cursor);

        if (!placeholders.isEmpty() && parse != null && parse.getReader().canRead()
                && (parse.getReader().peek() != ' ' || windowOpen)) {
            placeholders.remove(0);
        }

        return preview + String.join(" ", placeholders);
    }

    private static List<String> placeholders(ParseResults<CommandSource> parse, String input, int cursor) {
        if (parse == null || cursor != input.length()) return new ArrayList<>();

        List<ParsedCommandNode<CommandSource>> nodes = parse.getContext().getNodes();
        if (nodes.isEmpty()) return new ArrayList<>();

        return placeholders(nodes.get(nodes.size() - 1).getNode().getChildren());
    }

    private static List<String> placeholders(Collection<? extends CommandNode<CommandSource>> children) {
        List<String> placeholders = new ArrayList<>();

        while (!children.isEmpty()) {
            StringBuilder group = new StringBuilder("<");
            int index = 0;

            for (CommandNode<CommandSource> child : children) {
                group.append(index++ == 0 ? "" : ", ").append(child.getName());
            }

            placeholders.add(group.append('>').toString());

            if (children.size() != 1) return placeholders;
            children = children.iterator().next().getChildren();
        }

        return placeholders;
    }
}
