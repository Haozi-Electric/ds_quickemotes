package com.hoz.ds_quickemotes.combo;

import java.util.HashSet;
import java.util.Set;

public final class ComboActivation {
    private static final Set<String> ACTIVE = new HashSet<>();

    private ComboActivation() { }

    public static String keyOf(final EmoteCombo combo) {
        if (combo.emoteKeys().isEmpty()) {
            return "";
        }
        return String.join("\u0000", combo.emoteKeys().stream().sorted().distinct().toList());
    }

    public static boolean isActive(final String key) {
        return !key.isEmpty() && ACTIVE.contains(key);
    }

    public static void activate(final String key) {
        if (!key.isEmpty()) {
            ACTIVE.add(key);
        }
    }

    public static void deactivate(final String key) {
        ACTIVE.remove(key);
    }

    public static void clear() {
        ACTIVE.clear();
    }
}
