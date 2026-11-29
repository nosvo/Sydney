package me.aidan.sydney.utils.animations;

import me.aidan.sydney.Sydney;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class HUDAnimator {
    private static final char SECTION = '\u00a7';
    private static final float SPEED = 14.0f;

    private final Map<String, SmoothValue> values = new HashMap<>();

    public float smooth(String group, String id, String channel, float target) {
        return smooth(group, id, channel, target, target);
    }

    public float smooth(String group, String id, String channel, float target, float initial) {
        return values.computeIfAbsent(key(group, id, channel), k -> new SmoothValue(initial)).get(target);
    }

    public float presence(String group, String id, boolean present) {
        return smooth(group, id, "p", present ? 1.0f : 0.0f, 0.0f);
    }

    public boolean visible(String group, String id, boolean present) {
        return present || peek(group, id, "p") > 0.01f;
    }

    public float peek(String group, String id, String channel) {
        SmoothValue value = values.get(key(group, id, channel));
        return value == null ? 0.0f : value.value;
    }

    public void prune(String group, Set<String> alive) {
        String prefix = group + ":";

        values.keySet().removeIf(key -> {
            if (!key.startsWith(prefix)) return false;

            int end = key.indexOf('|', prefix.length());
            return end == -1 || !alive.contains(key.substring(prefix.length(), end));
        });
    }

    public void clear() {
        values.clear();
    }

    public List<Segment> segments(String group, String id, String text) {
        List<String> tokens = splitTokens(text);
        List<Segment> segments = new ArrayList<>();

        float cursor = 0;
        for (int i = 0; i < tokens.size(); i++) {
            String token = tokens.get(i);

            segments.add(new Segment(token, smooth(group, id, "t" + i, cursor)));
            cursor += Sydney.FONT_MANAGER.getWidth(token);
        }

        for (int i = tokens.size(); values.remove(key(group, id, "t" + i)) != null; i++);

        return segments;
    }

    private static String key(String group, String id, String channel) {
        return group + ":" + id + "|" + channel;
    }

    private static List<String> splitTokens(String text) {
        List<String> tokens = new ArrayList<>();
        StringBuilder active = new StringBuilder();
        StringBuilder current = new StringBuilder();

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);

            if (c == SECTION && i + 1 < text.length()) {
                char code = Character.toLowerCase(text.charAt(i + 1));
                current.append(c).append(text.charAt(i + 1));

                if (code == 'r') {
                    active.setLength(0);
                } else if ("0123456789abcdef".indexOf(code) >= 0) {
                    active.setLength(0);
                    active.append(SECTION).append(code);
                } else if ("klmno".indexOf(code) >= 0) {
                    active.append(SECTION).append(code);
                }

                i++;
                continue;
            }

            current.append(c);

            if (c == ' ') {
                tokens.add(current.toString());
                current = new StringBuilder(active);
            }
        }

        if (current.length() > 0) tokens.add(current.toString());

        return tokens;
    }

    public record Segment(String text, float offset) {}

    private static class SmoothValue {
        private float value;
        private long last;

        private SmoothValue(float initial) {
            this.value = initial;
            this.last = System.nanoTime();
        }

        private float get(float target) {
            long now = System.nanoTime();
            float delta = Math.min((now - last) / 1_000_000_000.0f, 0.1f);
            last = now;

            value += (target - value) * (1.0f - (float) Math.exp(-delta * SPEED));
            if (Math.abs(target - value) < 0.01f) value = target;

            return value;
        }
    }
}