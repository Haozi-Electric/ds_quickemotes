package com.hoz.ds_quickemotes.combo;

import by.dragonsurvivalteam.dragonsurvival.common.entity.DragonEntity;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.body.emotes.DragonEmote;
import com.hoz.ds_quickemotes.bridge.DSEmoteBridge;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class ForceLoop {
    private static final int MAX_EMOTES = 4;

    private static final Map<String, List<DragonEmote>> TARGETS = new HashMap<>();

    private ForceLoop() { }

    public static boolean setForced(final List<DragonEmote> emotes, final boolean forced) {
        if (emotes.isEmpty()) {
            return false;
        }

        if (!forced) {
            TARGETS.remove(keyOf(emotes));
            return true;
        }

        String key = keyOf(emotes);

        if (!isForceable(emotes)) {
            return false;
        }

        int otherMembers = 0;
        for (Map.Entry<String, List<DragonEmote>> entry : TARGETS.entrySet()) {
            if (!entry.getKey().equals(key)) {
                otherMembers += entry.getValue().size();
            }
        }

        if (otherMembers + emotes.size() > MAX_EMOTES) {
            return false;
        }

        TARGETS.put(key, List.copyOf(emotes));
        return true;
    }

    private static boolean isForceable(final List<DragonEmote> emotes) {
        if (emotes.size() > MAX_EMOTES) {
            return false;
        }

        int nonBlend = 0;
        for (DragonEmote emote : emotes) {
            if (!emote.blend() && ++nonBlend > 1) {
                return false;
            }
        }

        return true;
    }

    public static boolean isForced(final List<DragonEmote> emotes) {
        return !emotes.isEmpty() && TARGETS.containsKey(keyOf(emotes));
    }

    public static void removeContaining(final DragonEmote emote) {
        TARGETS.values().removeIf(emotes -> emotes.contains(emote));
    }

    public static void clear() {
        TARGETS.clear();
    }

    public static void tick(final Player player) {
        if (TARGETS.isEmpty()) {
            return;
        }

        DragonEntity dragon = DSEmoteBridge.dragonOf(player);
        if (dragon == null) {
            return;
        }

        Set<DragonEmote> playing = new HashSet<>();
        for (DragonEmote emote : dragon.getCurrentlyPlayingEmotes()) {
            if (emote != null) {
                playing.add(emote);
            }
        }

        Iterator<Map.Entry<String, List<DragonEmote>>> iterator = TARGETS.entrySet().iterator();
        while (iterator.hasNext()) {
            List<DragonEmote> emotes = iterator.next().getValue();

            if (playing.containsAll(emotes)) {
                continue;
            }

            boolean foreignNonBlend = playing.stream().anyMatch(playingEmote -> !emotes.contains(playingEmote) && !playingEmote.blend());
            boolean targetNonBlend = emotes.stream().anyMatch(emote -> !emote.blend());

            if (foreignNonBlend && targetNonBlend) {
                iterator.remove();
                continue;
            }

            DSEmoteBridge.startGroup(player, emotes);
        }
    }

    private static String keyOf(final List<DragonEmote> emotes) {
        return emotes.stream().map(DragonEmote::key).sorted().distinct().collect(Collectors.joining("\u0000"));
    }
}
