package com.hoz.ds_quickemotes.client.preview;

import by.dragonsurvivalteam.dragonsurvival.client.render.ClientDragonRenderer;
import by.dragonsurvivalteam.dragonsurvival.client.util.FakeClientPlayer;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateHandler;
import by.dragonsurvivalteam.dragonsurvival.common.capability.DragonStateProvider;
import by.dragonsurvivalteam.dragonsurvival.common.entity.DragonEntity;
import by.dragonsurvivalteam.dragonsurvival.registry.DSEntities;
import by.dragonsurvivalteam.dragonsurvival.registry.dragon.body.emotes.DragonEmote;
import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 右侧龙模型预览（M4）。
 * 隔离方案（以 DS 皮肤界面为基准）：
 * - 自建 FakeClientPlayer（onGround 覆写为 true → 基础姿态走 idle 而非坠落），
 *   持真玩家的 DragonStateHandler；移动数据为假玩家默认值 → 不受摄像机/姿态污染；
 * - useVisualScale + scale=1.0 → 固定基础体型；
 * - overrideUUIDWithLocalPlayerForTextureFetch=true → 贴图解析走真玩家（保留自定义皮肤）；
 * - 标准控制器栈照常运行（getPlayer() 返回假玩家）；悬停目标以静音副本应用。
 * 交互：预览区内左键拖拽旋转（俯仰无死区）、右键拖拽平移（滚轮留给翻页，不做缩放）；
 * 初始朝向为固定常量（用户调校值，会话内拖拽可覆盖，不做持久化）。
 */
public final class DragonPreview {
    private static final int FAKE_PLAYER_NUMBER = 20;
    /** 初始朝向（用户调校后固化；单位与拖拽一致，1 单位 = 10°） */
    private static final float DEFAULT_YAW = 4.4701557f;
    private static final float DEFAULT_PITCH = -2.737381f;

    private static FakeClientPlayer fakePlayer;
    private static DragonEntity dragon;
    private static Player boundPlayer;
    private static List<DragonEmote> currentTarget = List.of();

    /** 视角（拖拽角度，1 单位 = 10°）与平移（屏幕像素） */
    private static float yaw = DEFAULT_YAW;
    private static float pitch = DEFAULT_PITCH;
    private static double panX;
    private static double panY;

    private DragonPreview() { }

    /** 左键拖拽：旋转（按用户要求去掉俯仰死区） */
    public static void addRotation(final float deltaYaw, final float deltaPitch) {
        yaw += deltaYaw;
        pitch += deltaPitch;
    }

    /** 右键拖拽：平移（限制在预览框内，与编辑器一致：滚轮不做缩放） */
    public static void addPan(final double deltaX, final double deltaY, final double maxX, final double maxY) {
        panX = Mth.clamp(panX + deltaX, -maxX, maxX);
        panY = Mth.clamp(panY + deltaY, -maxY, maxY);
    }

    /** 悬停目标变化时调用（emotes 为空 = 基础姿态）；内部按内容去重 + 一次性动画自动重播 */
    public static void setTarget(final Player player, final List<DragonEmote> realEmotes) {
        ensure(player);

        if (dragon == null) {
            return;
        }

        List<DragonEmote> silent = new ArrayList<>(realEmotes.size());
        for (DragonEmote emote : realEmotes) {
            silent.add(silentCopy(emote));
        }

        if (!silent.equals(currentTarget)) {
            for (DragonEmote playing : currentTarget) {
                dragon.stopEmote(playing);
            }

            currentTarget = silent;
            for (DragonEmote emote : currentTarget) {
                dragon.beginPlayingEmote(emote);
            }
        }
    }

    /** 渲染预览龙：负 z 后移 → 完全位于 UI 背后（DS 编辑器同款约定） */
    public static void render(final GuiGraphics graphics, final Player player, final float partialTick,
                              final int centerX, final int bottomY, final float scale) {
        ensure(player);

        if (dragon == null) {
            return;
        }

        // 目标未变且一次性预览动画已播完 → 重播（预览锁定期间鼠标移出轮盘也会持续循环；此处每帧检查）
        if (!currentTarget.isEmpty() && nonePlaying()) {
            for (DragonEmote emote : currentTarget) {
                dragon.beginPlayingEmote(emote);
            }
        }

        ClientDragonRenderer.partialTick = partialTick;

        Quaternionf rotation = Axis.ZP.rotationDegrees(180);
        rotation.mul(Axis.XP.rotationDegrees(pitch * 10));
        rotation.rotateY((float) Math.toRadians(180 - yaw * 10));

        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, -200); // 位于 UI 背后（DS 编辑器同款约定）
        InventoryScreen.renderEntityInInventory(graphics, (float) (centerX + panX), (float) (bottomY + panY), scale,
                new Vector3f(), rotation, null, dragon);
        graphics.pose().popPose();
    }

    private static boolean nonePlaying() {
        for (DragonEmote emote : currentTarget) {
            if (dragon.isPlayingEmote(emote)) {
                return false;
            }
        }
        return true;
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
                // 让基础姿态落到 idle 分支（否则假玩家 onGround=false → 坠落动画）
                return true;
            }
        };
        fakePlayer.handler = handler;
        // 固定基础体型（皮肤界面同款：不随玩家成长缩放）
        fakePlayer.useVisualScale = true;
        fakePlayer.scale = 1.0D;

        dragon = new DragonEntity(DSEntities.DRAGON.get(), fakePlayer.level()) {
            @Override
            public Player getPlayer() {
                return fakePlayer;
            }
        };
        // 必须设置：标准 predicate 会做 DRAGONS_JUMPING.getOrDefault(playerId, ...)，
        // ConcurrentHashMap 不接受 null 键（DS 自家假龙因覆盖控制器而不受影响）。
        dragon.playerId = player.getId();
        dragon.isInInventory = true;
        // 贴图解析改用真玩家（保留自定义皮肤；姿势仍用假玩家的隔离数据）
        dragon.overrideUUIDWithLocalPlayerForTextureFetch = true;

        boundPlayer = player;
        currentTarget = List.of();
        panX = 0;
        panY = 0;
    }

    /** 静音副本：预览不播放表情音效 */
    private static DragonEmote silentCopy(final DragonEmote emote) {
        return new DragonEmote(emote.animationKey(), emote.translationOverride(), emote.speed(), emote.duration(),
                emote.loops(), emote.blend(), emote.locksHead(), emote.locksTail(), emote.thirdPerson(),
                emote.canMove(), Optional.empty());
    }
}
