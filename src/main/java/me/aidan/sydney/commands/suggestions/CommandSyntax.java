package me.aidan.sydney.commands.suggestions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class CommandSyntax {
    private CommandSyntax() {
    }

    public record Token(String name, List<String> literals) {
        public static Token literal(String value) {
            return new Token(null, List.of(value));
        }
    }

    public static List<List<Token>> parse(String syntax) {
        if (syntax == null || syntax.isBlank()) return Collections.emptyList();

        List<List<Token>> paths = new ArrayList<>();

        for (String path : split(syntax, '|')) {
            List<Token> tokens = new ArrayList<>();

            for (String value : split(path, ' ')) {
                if (value.isEmpty() || value.equals("empty")) continue;
                tokens.add(parseToken(value));
            }

            if (!tokens.isEmpty()) paths.add(tokens);
        }

        return paths;
    }

    private static Token parseToken(String value) {
        if (value.length() < 2 || value.charAt(0) != '<' || value.charAt(value.length() - 1) != '>') {
            return Token.literal(value);
        }

        List<String> literals = new ArrayList<>();
        String name = null;

        for (String part : split(value.substring(1, value.length() - 1), '|')) {
            if (part.isEmpty()) continue;

            if (part.startsWith("[") && part.endsWith("]")) {
                if (name == null) name = part.substring(1, part.length() - 1).trim();
            } else {
                literals.add(part);
            }
        }

        return new Token(name, literals);
    }

    private static List<String> split(String text, char delimiter) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int depth = 0;

        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);

            if (character == '<') depth++;
            if (character == '>') depth = Math.max(0, depth - 1);

            if (depth == 0 && character == delimiter) {
                parts.add(current.toString().trim());
                current.setLength(0);
            } else {
                current.append(character);
            }
        }

        parts.add(current.toString().trim());
        return parts;
    }
}
