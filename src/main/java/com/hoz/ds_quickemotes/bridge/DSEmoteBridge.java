package com.hoz.ds_quickemotes.bridge;

import by.dragonsurvivalteam.dragonsurvival.client.DragonSurvivalClient;
import by.dragonsurvivalteam.dragonsurvival.client.emotes.EmoteKeybinds;
import by.dragonsurvivalteam.dragonsurvival.client.render.ClientDragonRenderer;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.dragonsurvivalteam.dragonsurvival.common.entity.DragonEntity;
import by.dragonsurvivalteam.dragonsurvival.network.emotes.StopAllEmotes;
import by.dragonsurvivalteam.dragonsurvival.network.emotes.SyncEmote;
import by.dragonsurvivalteam.dragonsurvival.registry.DSEmoteKeybindings;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.body.emotes.DragonEmote;
import by.dragonsurvivalteam.dragonsurvival.util.AnimationUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class DSEmoteBridge {
    private DSEmoteBridge() { }

    public static boolean isDragon(final Player player) {
        return DragonStateProvider.isDragon(player);
    }

    public static List<DragonEmote> emotesOf(final Player player) {
        if (!isDragon(player)) {
            return List.of();
        }
        DragonStateHandler handler = DragonStateProvider.getData(player);
        return handler.body().value().emotes().value().emotes();
    }

    public static @Nullable ResourceLocation bodyIdOf(final Player player) {
        return DragonStateProvider.getData(player).body().unwrapKey().map(ResourceKey::location).orElse(null);
    }

    public static double animationLengthTicks(final Player player, final DragonEmote emote) {
        DragonEntity dragon = dragonOf(player);
        if (dragon == null) {
            return 0;
        }
        return AnimationUtils.animationDuration(DragonSurvivalClient.DRAGON_MODEL, dragon, emote.animationKey());
    }

    private static @Nullable EmoteKeybinds suspendedKeybinds;

    public static void suspendEmoteKeybinds() {
        if (suspendedKeybinds == null) {
            suspendedKeybinds = DSEmoteKeybindings.EMOTE_KEYBINDS;
            DSEmoteKeybindings.EMOTE_KEYBINDS = new EmoteKeybinds();
        }
    }

    public static void restoreEmoteKeybinds() {
        if (suspendedKeybinds != null) {
            DSEmoteKeybindings.EMOTE_KEYBINDS = suspendedKeybinds;
            suspendedKeybinds = null;
        }
    }

    public static @Nullable ResourceLocation speciesIdOf(final Player player) {
        ResourceKey<?> key = DragonStateProvider.getData(player).speciesKey();
        return key != null ? key.location() : null;
    }

    public static @Nullable DragonEmote findEmote(final List<DragonEmote> emotes, final String key) {
        for (DragonEmote emote : emotes) {
            if (emote.key().equals(key) || emote.animationKey().equals(key)) {
                return emote;
            }
        }
        return null;
    }

    public static @Nullable DragonEntity dragonOf(final Player player) {
        return ClientDragonRenderer.getDragon(player);
    }

    public static boolean isPlaying(final Player player, final DragonEmote emote) {
        DragonEntity dragon = dragonOf(player);
        return dragon != null && dragon.isPlayingEmote(emote);
    }

    public static List<DragonEmote> activeEmotes(final Player player) {
        DragonEntity dragon = dragonOf(player);
        if (dragon == null) {
            return List.of();
        }

        DragonEmote[] slots = dragon.getCurrentlyPlayingEmotes();
        List<DragonEmote> active = new ArrayList<>(slots.length);
        for (DragonEmote emote : slots) {
            if (emote != null) {
                active.add(emote);
            }
        }
        return active;
    }

    public static void startGroup(final Player player, final List<DragonEmote> emotes) {
        DragonEntity dragon = dragonOf(player);
        if (dragon == null) {
            return;
        }

        for (DragonEmote emote : emotes) {
            if (!dragon.isPlayingEmote(emote)) {
                dragon.beginPlayingEmote(emote);
                PacketDistributor.sendToServer(new SyncEmote(player.getId(), emote, false));
            }
        }
    }

    public static void stopGroup(final Player player, final List<DragonEmote> emotes) {
        DragonEntity dragon = dragonOf(player);
        if (dragon == null) {
            return;
        }

        for (DragonEmote emote : emotes) {
            if (dragon.isPlayingEmote(emote)) {
                dragon.stopEmote(emote);
                PacketDistributor.sendToServer(new SyncEmote(player.getId(), emote, true));
            }
        }
    }

    public static void toggleGroup(final Player player, final List<DragonEmote> emotes) {
        DragonEntity dragon = dragonOf(player);
        if (dragon == null || emotes.isEmpty()) {
            return;
        }

        boolean allPlaying = true;
        for (DragonEmote emote : emotes) {
            if (!dragon.isPlayingEmote(emote)) {
                allPlaying = false;
                break;
            }
        }

        if (allPlaying) {
            stopGroup(player, emotes);
        } else {
            startGroup(player, emotes);
        }
    }

    public static void stopAll(final Player player) {
        DragonEntity dragon = dragonOf(player);
        if (dragon == null) {
            return;
        }
        dragon.stopAllEmotes();
        PacketDistributor.sendToServer(new StopAllEmotes(player.getId()));
    }
}
