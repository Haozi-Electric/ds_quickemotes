package com.hoz.ds_quickemotes.client.preview;

import by.dragonsurvivalteam.dragonsurvival.client.DragonSurvivalClient;
import by.dragonsurvivalteam.dragonsurvival.client.render.ClientDragonRenderer;
import by.dragonsurvivalteam.dragonsurvival.client.util.FakeClientPlayer;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.dragonsurvivalteam.dragonsurvival.common.entity.DragonEntity;
import by.dragonsurvivalteam.dragonsurvival.registry.DSEntities;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.body.emotes.DragonEmote;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;
import org.lwjgl.opengl.GL11;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class DragonPreview {
    private static final int FAKE_PLAYER_NUMBER = 20;

    private static final float DEFAULT_YAW = 4.4701557f;
    private static final float DEFAULT_PITCH = -2.737381f;

    private static final RawAnimation IDLE_RAW = RawAnimation.begin().thenLoop("idle");

    private static final int EMOTE_SLOTS = 4;

    private static FakeClientPlayer fakePlayer;
    private static DragonEntity dragon;
    private static Player boundPlayer;
    private static List<DragonEmote> currentTarget = List.of();

    private static ResourceLocation lastAnimationResource;

    private static float yaw = DEFAULT_YAW;
    private static float pitch = DEFAULT_PITCH;
    private static double panX;
    private static double panY;

    private static double realtimeAnimationClock;

    private DragonPreview() { }

    public static void addRotation(final float deltaYaw, final float deltaPitch) {
        yaw += deltaYaw;
        pitch += deltaPitch;
    }

    public static void addPan(final double deltaX, final double deltaY) {
        panX += deltaX;
        panY += deltaY;
    }

    public static void resetView() {
        yaw = DEFAULT_YAW;
        pitch = DEFAULT_PITCH;
        panX = 0;
        panY = 0;
    }

    
    public static void setTarget(final Player player, final List<DragonEmote> realEmotes) {
        ensure(player);

        if (dragon == null) {
            return;
        }

        List<DragonEmote> desired = new ArrayList<>(realEmotes.size());
        for (DragonEmote emote : realEmotes) {
            desired.add(silentCopy(emote));
        }

        if (!desired.equals(currentTarget)) {
            for (DragonEmote playing : currentTarget) {
                dragon.stopEmote(playing);
            }

            currentTarget = desired;
            for (DragonEmote emote : currentTarget) {
                dragon.beginPlayingEmote(emote);
            }
            armEmoteControllers();
        }
    }

    public static void render(final GuiGraphics graphics, final Player player, final float partialTick,
                              final int centerX, final int bottomY, final float scale) {
        ensure(player);

        if (dragon == null) {
            return;
        }

        realtimeAnimationClock += Minecraft.getInstance().getTimer().getRealtimeDeltaTicks();

        ClientDragonRenderer.partialTick = partialTick;

        Quaternionf rotation = Axis.ZP.rotationDegrees(180);
        rotation.mul(Axis.XP.rotationDegrees(pitch * 10));
        rotation.rotateY((float) Math.toRadians(180 - yaw * 10));

        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(0, 0, -200);

        pose.translate(centerX + panX, bottomY + panY, 50.0);
        pose.scale(scale, scale, -scale);
        pose.mulPose(rotation);

        ResourceLocation animationResource = DragonSurvivalClient.DRAGON_MODEL.getAnimationResource(dragon);
        if (!Objects.equals(lastAnimationResource, animationResource)) {
            if (!currentTarget.isEmpty()) {
                reapplyTarget();
            } else if (dragon.mainAnimationController != null) {
                dragon.mainAnimationController.forceAnimationReset();
            }
        }
        lastAnimationResource = animationResource;

        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, false);

        Lighting.setupForEntityInInventory();
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
        dispatcher.setRenderShadow(false);
        RenderSystem.runAsFancy(() -> dispatcher.render(dragon, 0.0, 0.0, 0.0, 0.0F, partialTick, graphics.pose(), graphics.bufferSource(), 15728880));
        graphics.flush();
        dispatcher.setRenderShadow(true);
        pose.popPose();
        Lighting.setupFor3DItems();

        guardStuckEmoteControllers();

        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, false);
    }

    private static void ensure(final Player player) {
        if (player == null || player.level() == null) {
            return;
        }

        if (dragon != null && boundPlayer == player && dragon.level() == player.level()) {
            return;
        }

        DragonStateHandler handler = DragonStateProvider.getData(player);

        fakePlayer = new FakeClientPlayer(FAKE_PLAYER_NUMBER) {
            @Override
            public boolean onGround() {
                return true;
            }
        };
        fakePlayer.handler = handler;

        fakePlayer.useVisualScale = true;
        fakePlayer.scale = 1.0D;

        dragon = new DragonEntity(DSEntities.DRAGON.get(), fakePlayer.level()) {
            @Override
            public Player getPlayer() {
                return fakePlayer;
            }

            @Override
            public double getTick(final Object obj) {
                return realtimeAnimationClock + 200;
            }

            @Override
            public void registerControllers(final AnimatableManager.ControllerRegistrar controllers) {
                super.registerControllers(controllers);

                controllers.remove("main");
                AnimationController<DragonEntity> idleMain = new AnimationController<>(this, "main", 2, state -> {
                    Player previewPlayer = getPlayer();
                    if (previewPlayer != null && DragonStateProvider.getData(previewPlayer).refreshBody) {
                        state.getController().forceAnimationReset();
                    }

                    boolean lockHead = false;
                    boolean lockTail = false;
                    boolean nonBlend = false;
                    for (DragonEmote emote : getCurrentlyPlayingEmotes()) {
                        if (emote != null && !emote.blend()) {
                            nonBlend = true;
                            lockHead |= emote.locksHead();
                            lockTail |= emote.locksTail();
                        }
                    }
                    neckLocked = lockHead;
                    tailLocked = lockTail;

                    if (nonBlend) {
                        state.getController().stop();
                        return PlayState.STOP;
                    }

                    // 动画资源未就绪时 GeckoLib 会保留同一 raw 动画，导致之后 setAndContinue 被跳过
                    if (state.getController().getCurrentAnimation() == null) {
                        state.resetCurrentAnimation();
                    }
                    return state.setAndContinue(IDLE_RAW);
                });
                mainAnimationController = idleMain;
                controllers.controllers().add(0, idleMain);
            }
        };

        dragon.playerId = player.getId();
        dragon.isInInventory = true;

        dragon.overrideUUIDWithLocalPlayerForTextureFetch = true;

        boundPlayer = player;
        currentTarget = List.of();
        lastAnimationResource = null;
        panX = 0;
        panY = 0;
    }

    private static DragonEmote silentCopy(final DragonEmote emote) {
        return new DragonEmote(emote.animationKey(), emote.translationOverride(), emote.speed(), emote.duration(),
                true, emote.blend(), emote.locksHead(), emote.locksTail(), emote.thirdPerson(),
                emote.canMove(), Optional.empty());
    }

    private static void reapplyTarget() {
        for (DragonEmote emote : currentTarget) {
            dragon.stopEmote(emote);
        }
        for (DragonEmote emote : currentTarget) {
            dragon.beginPlayingEmote(emote);
        }
        if (dragon.mainAnimationController != null) {
            dragon.mainAnimationController.forceAnimationReset();
        }
        armEmoteControllers();
    }

    private static void armEmoteControllers() {
        AnimatableManager<DragonEntity> manager = dragon.getAnimatableInstanceCache().getManagerForId(dragon.getId());
        if (manager == null) {
            return;
        }
        for (int slot = 0; slot < EMOTE_SLOTS; slot++) {
            AnimationController<DragonEntity> controller = manager.getAnimationControllers().get("emote_" + slot);
            if (controller != null) {
                controller.forceAnimationReset();
            }
        }
    }

    private static void guardStuckEmoteControllers() {
        DragonEmote[] slots = dragon.getCurrentlyPlayingEmotes();
        AnimatableManager<DragonEntity> manager = dragon.getAnimatableInstanceCache().getManagerForId(dragon.getId());
        if (manager == null) {
            return;
        }
        for (int slot = 0; slot < EMOTE_SLOTS; slot++) {
            if (slots[slot] == null) {
                continue;
            }
            AnimationController<DragonEntity> controller = manager.getAnimationControllers().get("emote_" + slot);
            if (controller != null && controller.getCurrentAnimation() == null) {
                controller.forceAnimationReset();
            }
        }
    }
}
