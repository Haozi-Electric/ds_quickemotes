package com.hoz.ds_quickemotes.client.screen;

import by.dragonsurvivalteam.dragonsurvival.registry.dragon.body.emotes.DragonEmote;
import com.hoz.ds_quickemotes.bridge.DSEmoteBridge;
import com.hoz.ds_quickemotes.client.QuickEmoteKeybinds;
import com.hoz.ds_quickemotes.client.WheelMode;
import com.hoz.ds_quickemotes.client.anim.SlideTween;
import com.hoz.ds_quickemotes.client.anim.WheelAnim;
import com.hoz.ds_quickemotes.client.preview.DragonPreview;
import com.hoz.ds_quickemotes.client.util.EmoteAttributeLines;
import com.hoz.ds_quickemotes.client.wheel.WheelLayout;
import com.hoz.ds_quickemotes.client.wheel.WheelMemory;
import com.hoz.ds_quickemotes.client.wheel.WheelRenderer;
import com.hoz.ds_quickemotes.combo.ComboActivation;
import com.hoz.ds_quickemotes.combo.EmoteCombo;
import com.hoz.ds_quickemotes.combo.EmoteComboStore;
import com.hoz.ds_quickemotes.combo.ForceLoop;
import com.hoz.ds_quickemotes.client.widget.FadingWidget;
import com.hoz.ds_quickemotes.client.widget.Hairline;
import com.hoz.ds_quickemotes.client.widget.SimpleButton;
import com.hoz.ds_quickemotes.client.widget.SimpleToggle;
import com.hoz.ds_quickemotes.client.widget.WheelStyle;
import com.hoz.ds_quickemotes.config.QuickEmotesConfig;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class EmoteWheelScreen extends Screen {
    private static final int TOP_RESERVE = 42;

    private static final int BOTTOM_RESERVE = 88;
    private static final int PAGE_BAR_ACTIVE = 0xC8101010;

    private static final int EDIT_BUTTON_WIDTH = 120;

    private static final long TAP_MS = 250L;

    private WheelMode mode;

    private WheelMode latestTrigger;
    private boolean quickHeld;
    private boolean fullHeld;
    private boolean universalHeld;
    private boolean modifierHeld;
    private long triggerPressMs;
    private boolean stayMode;
    private final boolean openedByUniversal;
    private TriggerKey latestKey;
    private int page;
    private float pageAnim;
    private final SlideTween pageTween = new SlideTween();
    private int pageTextTop;
    private int pageBarX;
    private int pageBarY;
    private int pageBarWidth;
    private int pageBarThumbWidth;
    private boolean pageBarVisible;
    private boolean draggingPageBar;
    private int pageBarGrab;
    private float pageDragProgress;
    private double wheelRadius = 80;
    private boolean clickedThisSession;
    private SimpleButton styleButton;
    private SimpleButton modeButton;

    private SimpleButton saveComboButton;


    private enum Phase { OPENING, OPEN, CLOSING }

    private enum TriggerKey { QUICK, FULL, UNIVERSAL }

    private Phase phase = Phase.OPENING;
    private long phaseStartMs = Util.getMillis();
    private float openScale;
    private float openAlpha;
    private float closeStartA;
    private float closeStartS;

    private boolean finishingClose;

    private boolean triggerHeld = true;
    private final List<FadingWidget> hudWidgets = new ArrayList<>();
    private long lastFrameMs;

    private int hoveredSector = -1;
    private int lastHovered = -1;
    private float hoverPosDeg;
    private float hoverTargetDeg;
    private float hoverAlpha;
    private float redness;
    private float redTarget;

    private static final long NO_TARGET_SINCE = -1_000_000_000L;
    private long noTargetSince = NO_TARGET_SINCE;

    private final float[] indicatorAlphaArr = new float[WheelLayout.MAX_SECTORS];
    private final float[] indicatorR = new float[WheelLayout.MAX_SECTORS];
    private final float[] indicatorG = new float[WheelLayout.MAX_SECTORS];
    private final float[] indicatorB = new float[WheelLayout.MAX_SECTORS];

    private boolean indicatorsInitialized;

    private float titleAlpha;
    private float panelAlpha;

    private String lastHeaderText = "";
    private WheelEntry lastPanelEntry;

    private final float[] labelGrowArr = new float[WheelLayout.MAX_SECTORS];

    private static final long PAGE_NONE = -1_000_000_000L;
    private long pageT0 = PAGE_NONE;
    private WheelLayout prevPageLayout;

    private float prevPageScale = 1f;
    private List<WheelRenderer.Slot> prevPageSlots;

    private boolean snapWedge;

    private boolean previewVisible;

    private boolean draggingRotate;
    private boolean draggingPan;

    public EmoteWheelScreen(final WheelMode initialTrigger, final boolean modifierHeld, final boolean openedByUniversal) {
        super(Component.empty());
        this.openedByUniversal = openedByUniversal;
        this.latestTrigger = initialTrigger;
        this.latestKey = openedByUniversal ? TriggerKey.UNIVERSAL
                : initialTrigger == WheelMode.FULL ? TriggerKey.FULL : TriggerKey.QUICK;
        this.triggerPressMs = Util.getMillis();
        this.quickHeld = !openedByUniversal && initialTrigger == WheelMode.QUICK;
        this.fullHeld = !openedByUniversal && initialTrigger == WheelMode.FULL;
        this.universalHeld = openedByUniversal;
        this.modifierHeld = modifierHeld;
        this.mode = desiredMode();
    }

    @Override
    protected void init() {
        Window window = minecraft.getWindow();
        double centerX = width / 2.0 * window.getScreenWidth() / window.getGuiScaledWidth();
        double centerY = height / 2.0 * window.getScreenHeight() / window.getGuiScaledHeight();
        InputConstants.grabOrReleaseMouse(window.getWindow(), GLFW.GLFW_CURSOR_NORMAL, centerX, centerY);

        wheelRadius = computeRadius();
        page = Mth.clamp(WheelMemory.get(memoryKey()), 0, pageCount() - 1);
        pageAnim = page;
        pageTween.snap(page);

        DSEmoteBridge.suspendEmoteKeybinds();

        rebuildToolWidgets();
    }

    private void rebuildToolWidgets() {
        setFocused(null);
        clearWidgets();
        hudWidgets.clear();
        saveComboButton = null;

        int bottomY = height / 2 + (int) wheelRadius;

        int gap = 3;
        int itemHeight = 18;

        SimpleButton info = new SimpleButton(0, 0, itemHeight, itemHeight, Component.literal("ⓘ"), () -> { });
        info.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable(
                mode == WheelMode.QUICK ? "ds_quickemotes.wheel.info_tooltip_quick" : "ds_quickemotes.wheel.info_tooltip_full")));

        int buttonTextInset = 8;
        int styleWidth = Math.max(font.width(styleLabel(QuickEmotesConfig.LabelStyle.RADIAL)),
                font.width(styleLabel(QuickEmotesConfig.LabelStyle.FLOATING))) + buttonTextInset;
        int modeWidth = Math.max(font.width(modeLabel(WheelMode.QUICK)),
                font.width(modeLabel(WheelMode.FULL))) + buttonTextInset;

        styleButton = new SimpleButton(0, 0, styleWidth, itemHeight, styleLabel(QuickEmotesConfig.LABEL_STYLE.get()), this::toggleLabelStyle);
        styleButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("ds_quickemotes.wheel.style_tooltip")));

        modeButton = new SimpleButton(0, 0, modeWidth, itemHeight, modeLabel(mode), this::toggleWheelMode);
        modeButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("ds_quickemotes.wheel.mode_tooltip")));

        SimpleToggle previewLock = new SimpleToggle(0, 0, Component.translatable("ds_quickemotes.wheel.lock_preview"), QuickEmotesConfig.PREVIEW_LOCK.get(), checked -> {
            QuickEmotesConfig.PREVIEW_LOCK.set(checked);
            QuickEmotesConfig.SPEC.save();
        });
        previewLock.setTooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("ds_quickemotes.wheel.lock_preview_tooltip")));

        int rowWidth = info.getWidth() + gap + modeButton.getWidth() + gap + styleButton.getWidth()
                + gap + previewLock.getWidth();
        int rowX = width / 2 - rowWidth / 2;

        int groupGap = 3;
        int pageTextHeight = font.lineHeight;
        int barHeight = 3;
        int groupHeight = pageTextHeight + groupGap + barHeight + groupGap + itemHeight + groupGap + itemHeight;
        int groupTop = Math.max(4, Math.min(bottomY + 4, height - groupHeight - 4));
        pageTextTop = groupTop;
        pageBarX = rowX;
        pageBarY = groupTop + pageTextHeight + groupGap;
        pageBarWidth = rowWidth;
        int rowY = pageBarY + barHeight + groupGap;

        info.setPosition(rowX, rowY);
        rowX += info.getWidth() + gap;
        modeButton.setPosition(rowX, rowY);
        rowX += modeButton.getWidth() + gap;
        styleButton.setPosition(rowX, rowY);
        rowX += styleButton.getWidth() + gap;
        previewLock.setPosition(rowX, rowY);

        boolean splitEdit = mode == WheelMode.FULL;
        int saveGap = gap;
        int editWidth = splitEdit ? (rowWidth - saveGap) / 2 : rowWidth;
        int secondRowX = width / 2 - rowWidth / 2;
        int secondRowY = rowY + itemHeight + groupGap;
        SimpleButton editCombos = new SimpleButton(secondRowX, secondRowY, editWidth, itemHeight,
                Component.translatable("ds_quickemotes.wheel.edit_combos"), () -> minecraft.setScreen(new ComboEditorScreen()));

        addRenderableWidget(info);
        addRenderableWidget(modeButton);
        addRenderableWidget(styleButton);
        addRenderableWidget(previewLock);
        addRenderableWidget(editCombos);

        hudWidgets.add(info);
        hudWidgets.add(modeButton);
        hudWidgets.add(styleButton);
        hudWidgets.add(previewLock);
        hudWidgets.add(editCombos);

        if (splitEdit) {
            saveComboButton = new SimpleButton(secondRowX + editWidth + saveGap, secondRowY,
                    rowWidth - editWidth - saveGap, itemHeight,
                    Component.translatable("ds_quickemotes.wheel.save_combo"), this::saveActiveAsCombo);
            saveComboButton.setTooltip(net.minecraft.client.gui.components.Tooltip.create(
                    Component.translatable("ds_quickemotes.wheel.save_combo_tooltip")));
            addRenderableWidget(saveComboButton);
            hudWidgets.add(saveComboButton);
        }
    }

    private WheelMode desiredMode() {
        if (latestTrigger == WheelMode.FULL) {
            return WheelMode.FULL;
        }
        return modifierHeld ? WheelMode.FULL : WheelMode.QUICK;
    }

    private void syncMode() {
        WheelMode next = desiredMode();
        if (next != mode) {
            switchMode(next);
        }
    }

    private boolean latestTriggerHeld() {
        return switch (latestKey) {
            case UNIVERSAL -> universalHeld;
            case QUICK -> quickHeld;
            case FULL -> fullHeld;
        };
    }

    private void switchMode(final WheelMode next) {
        if (next == mode || phase == Phase.CLOSING) {
            return;
        }

        prevPageLayout = visualLayout();
        prevPageScale = openScale;
        prevPageSlots = buildSlots(currentLayout(), currentEntries());
        pageT0 = Util.getMillis();
        snapWedge = true;

        WheelMemory.set(memoryKey(), page);
        mode = next;
        page = Mth.clamp(WheelMemory.get(memoryKey()), 0, pageCount() - 1);
        pageAnim = page;
        pageTween.snap(page);
        rebuildToolWidgets();

        hoveredSector = -1;
        lastHovered = -1;
        noTargetSince = NO_TARGET_SINCE;
    }

    private void saveActiveAsCombo() {
        Player player = minecraft.player;
        if (player == null) {
            return;
        }

        List<DragonEmote> active = DSEmoteBridge.activeEmotes(player);
        if (active.isEmpty()) {
            return;
        }
        ResourceLocation speciesId = DSEmoteBridge.speciesIdOf(player);
        if (speciesId == null) {
            return;
        }

        List<String> keys = active.stream().map(DragonEmote::key).distinct().toList();
        String fingerprint = ComboActivation.keyOf(new EmoteCombo("", keys));
        List<EmoteCombo> existing = EmoteComboStore.getCombos(speciesId);
        for (EmoteCombo combo : existing) {
            if (ComboActivation.keyOf(combo).equals(fingerprint)) {
                ComboActivation.activate(fingerprint);
                return;
            }
        }

        List<EmoteCombo> combos = new ArrayList<>(existing);
        combos.add(new EmoteCombo("", keys));
        EmoteComboStore.setCombos(speciesId, combos);
        EmoteComboStore.save(speciesId);
        ComboActivation.activate(fingerprint);
    }

    private void toggleLabelStyle() {
        QuickEmotesConfig.LabelStyle next = QuickEmotesConfig.LABEL_STYLE.get() == QuickEmotesConfig.LabelStyle.RADIAL
                ? QuickEmotesConfig.LabelStyle.FLOATING
                : QuickEmotesConfig.LabelStyle.RADIAL;
        QuickEmotesConfig.LABEL_STYLE.set(next);
        QuickEmotesConfig.SPEC.save();

        if (styleButton != null) {
            styleButton.setMessage(styleLabel(next));
        }
    }

    private static Component styleLabel(final QuickEmotesConfig.LabelStyle style) {
        return Component.translatable(style == QuickEmotesConfig.LabelStyle.FLOATING
                ? "ds_quickemotes.wheel.style_floating"
                : "ds_quickemotes.wheel.style_radial");
    }

    private void toggleWheelMode() {
        WheelMode next = mode == WheelMode.QUICK ? WheelMode.FULL : WheelMode.QUICK;
        if (openedByUniversal) {
            QuickEmotesConfig.UNIVERSAL_MODE.set(next);
            QuickEmotesConfig.SPEC.save();
            latestTrigger = next;
        }
        switchMode(next);
    }

    private static Component modeLabel(final WheelMode mode) {
        return Component.translatable(mode == WheelMode.FULL
                ? "ds_quickemotes.wheel.mode_full"
                : "ds_quickemotes.wheel.mode_quick");
    }

    @Override
    public void removed() {
        WheelMemory.set(memoryKey(), page);

        DSEmoteBridge.restoreEmoteKeybinds();

        DragonPreview.resetView();

        super.removed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private void updatePhase(final long now) {
        float elapsed = now - phaseStartMs;

        switch (phase) {
            case OPENING -> {
                float p = Mth.clamp(elapsed / WheelAnim.OPEN_MS, 0f, 1f);
                openScale = WheelAnim.easeOutCubic(p);
                openAlpha = Mth.clamp(elapsed / WheelAnim.OPEN_ALPHA_MS, 0f, 1f);
                if (p >= 1f) {
                    phase = Phase.OPEN;
                }
            }
            case OPEN -> {
                openScale = 1f;
                openAlpha = 1f;
            }
            case CLOSING -> {
                float e = WheelAnim.easeOutCubic(Mth.clamp(elapsed / WheelAnim.CLOSE_MS, 0f, 1f));
                openAlpha = closeStartA * (1f - e);
                openScale = closeStartS * (1f - WheelAnim.CLOSE_SHRINK * e);

                if (elapsed >= WheelAnim.CLOSE_MS) {
                    if (triggerHeld) {
                        phase = Phase.OPENING;
                        phaseStartMs = now;
                        syncMode();
                    } else {
                        finishingClose = true;
                    }
                }
            }
        }
    }

    private void startClosing() {
        if (phase == Phase.CLOSING) {
            return;
        }
        phaseStartMs = Util.getMillis();
        closeStartA = openAlpha;
        closeStartS = openScale;
        phase = Phase.CLOSING;
    }

    private WheelLayout visualLayout() {
        boolean narrowRing = QuickEmotesConfig.LABEL_STYLE.get() == QuickEmotesConfig.LabelStyle.FLOATING;
        return new WheelLayout(wheelRadius * openScale, 1 + entriesOnPage(page), narrowRing);
    }

    private boolean isOpenish() {
        return phase != Phase.CLOSING;
    }

    private int displaySector(final long now) {
        if (!isOpenish()) {
            return -1;
        }
        if (hoveredSector >= 0) {
            return hoveredSector;
        }
        return now - noTargetSince < WheelAnim.HOVER_HOLD_MS ? lastHovered : -1;
    }

    private void updateAnimations(final long now, final float dt, final WheelLayout layout,
                                  final List<WheelEntry> entries, final double dx, final double dy) {
        int prevHover = hoveredSector;
        hoveredSector = isOpenish() ? layout.sectorAt(dx, dy) : -1;

        if (hoveredSector >= 0) {
            noTargetSince = NO_TARGET_SINCE;
            hoverTargetDeg = (float) (hoveredSector * layout.sectorDegrees());
            redTarget = hoveredSector == WheelLayout.CANCEL_SECTOR ? 1f : 0f;
            if (snapWedge || hoverAlpha < 0.05f) {
                hoverPosDeg = hoverTargetDeg;
                redness = redTarget;
                snapWedge = false;
            }
            lastHovered = hoveredSector;
        } else if (prevHover >= 0) {
            noTargetSince = now;
        }

        float diff = Mth.wrapDegrees(hoverTargetDeg - hoverPosDeg);
        hoverPosDeg += diff * (1f - (float) Math.exp(-dt / WheelAnim.HOVER_SLIDE_TAU));
        if (Math.abs(diff) < 0.05f) {
            hoverPosDeg = hoverTargetDeg;
        }

        float hoverTargetA = 0f;
        if (isOpenish()) {
            if (hoveredSector >= 0) {
                hoverTargetA = 1f;
            } else if (now - noTargetSince < WheelAnim.HOVER_HOLD_MS) {
                hoverTargetA = 1f;
            }
        }
        hoverAlpha = WheelAnim.smooth(hoverAlpha, hoverTargetA, WheelAnim.HOVER_FADE_TAU, dt);

        redness = WheelAnim.smooth(redness, redTarget, WheelAnim.HOVER_COLOR_TAU, dt);

        for (int sector = 1; sector < layout.sectorCount(); sector++) {
            int index = sector - 1;
            WheelRenderer.IndicatorState state = index < entries.size()
                    ? indicatorState(entries.get(index)) : WheelRenderer.IndicatorState.OFF;

            if (!indicatorsInitialized) {
                indicatorAlphaArr[sector] = state == WheelRenderer.IndicatorState.OFF ? 0f : 1f;
                setIndicatorColor(sector, state);
                continue;
            }

            float visibilityBefore = indicatorAlphaArr[sector];
            indicatorAlphaArr[sector] = WheelAnim.smooth(indicatorAlphaArr[sector],
                    state == WheelRenderer.IndicatorState.OFF ? 0f : 1f, WheelAnim.INDICATOR_TAU, dt);

            if (state != WheelRenderer.IndicatorState.OFF) {
                if (visibilityBefore < 0.05f) {
                    setIndicatorColor(sector, state);
                } else {
                    int color = indicatorRgb(state);
                    indicatorR[sector] = WheelAnim.smooth(indicatorR[sector], (color >> 16) & 0xFF, WheelAnim.INDICATOR_TAU, dt);
                    indicatorG[sector] = WheelAnim.smooth(indicatorG[sector], (color >> 8) & 0xFF, WheelAnim.INDICATOR_TAU, dt);
                    indicatorB[sector] = WheelAnim.smooth(indicatorB[sector], color & 0xFF, WheelAnim.INDICATOR_TAU, dt);
                }
            }
        }
        indicatorsInitialized = true;

        int display = displaySector(now);
        titleAlpha = WheelAnim.smooth(titleAlpha, display >= 0 ? 1f : 0f, WheelAnim.TITLE_TAU, dt);
        panelAlpha = WheelAnim.smooth(panelAlpha, display > 0 ? 1f : 0f, WheelAnim.TITLE_TAU, dt);

        for (int sector = 0; sector < WheelLayout.MAX_SECTORS; sector++) {
            labelGrowArr[sector] = WheelAnim.smooth(labelGrowArr[sector],
                    display == sector ? 1f : 0f, WheelAnim.LABEL_GROW_TAU, dt);
        }
    }

    private static int indicatorRgb(final WheelRenderer.IndicatorState state) {
        return switch (state) {
            case FULL -> WheelRenderer.COLOR_INDICATOR;
            case PARTIAL -> WheelRenderer.COLOR_INDICATOR_PARTIAL;
            case FORCED -> WheelRenderer.COLOR_INDICATOR_FORCED;
            case OFF -> 0;
        };
    }

    private void setIndicatorColor(final int sector, final WheelRenderer.IndicatorState state) {
        int color = indicatorRgb(state);
        indicatorR[sector] = (color >> 16) & 0xFF;
        indicatorG[sector] = (color >> 8) & 0xFF;
        indicatorB[sector] = color & 0xFF;
    }

    @Override
    public void renderBackground(final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick) {
    }

    @Override
    public void render(final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick) {
        long now = Util.getMillis();
        float dt = lastFrameMs == 0L ? 0f : Mth.clamp(now - lastFrameMs, 0L, (long) WheelAnim.MAX_FRAME_MS);
        lastFrameMs = now;
        if (!draggingPageBar) {
            pageTween.to(page, 500f);
            pageTween.update(dt);
            pageAnim = pageTween.value();
        }
        updatePhase(now);
        if (finishingClose) {
            finishingClose = false;
            minecraft.setScreen(null);
            return;
        }

        for (FadingWidget widget : hudWidgets) {
            widget.setAlpha(openAlpha);
        }

        Player player = minecraft.player;

        if (saveComboButton != null) {
            saveComboButton.active = player != null && !DSEmoteBridge.activeEmotes(player).isEmpty();
        }
        int centerX = width / 2;
        int centerY = height / 2;
        WheelLayout layout = currentLayout();
        List<WheelEntry> entries = currentEntries();

        updateAnimations(now, dt, layout, entries, mouseX - centerX, mouseY - centerY);

        List<WheelRenderer.Slot> slots = buildSlots(layout, entries);
        int display = displaySector(now);
        WheelEntry displayEntry = display > 0 && display - 1 < entries.size() ? entries.get(display - 1) : null;

        QuickEmotesConfig.LabelStyle labelStyle = QuickEmotesConfig.LABEL_STYLE.get();
        boolean floating = labelStyle == QuickEmotesConfig.LabelStyle.FLOATING;
        int outer = (int) layout.outerRadius();
        int sideHeight = Mth.clamp((int) (layout.outerRadius() * 1.5), 80, Math.max(80, height - 24));
        int sideTop = Mth.clamp(centerY - sideHeight / 2, 4, Math.max(4, height - sideHeight - 4));
        int sideElementWidth = Mth.clamp((int) (layout.outerRadius() * 1.3), 100, 140);

        int leftPanelLeft;
        int leftPanelRight;
        int rightPanelLeft;
        int rightPanelRight;

        int standardGap = floating ? EDIT_BUTTON_WIDTH : 12;
        int leftBorderMargin = 4;
        int rightBorderMargin = 8;
        int minWheelGap = 2;

        leftPanelRight = centerX - outer - standardGap;
        leftPanelLeft = leftPanelRight - sideElementWidth;
        if (leftPanelLeft < leftBorderMargin) {
            leftPanelLeft = leftBorderMargin;
            leftPanelRight = leftPanelLeft + sideElementWidth;
        }

        rightPanelLeft = centerX + outer + standardGap;
        rightPanelRight = rightPanelLeft + sideElementWidth;
        if (rightPanelRight > width - rightBorderMargin) {
            rightPanelRight = width - rightBorderMargin;
            rightPanelLeft = rightPanelRight - sideElementWidth;
        }

        boolean infoPanelSpace = leftPanelRight <= centerX - outer - minWheelGap;
        boolean showPreview = rightPanelLeft >= centerX + outer + minWheelGap && player != null;

        int labelLeftBound = infoPanelSpace ? leftPanelRight + 6 : 4;
        int labelRightBound = showPreview ? rightPanelLeft - 6 : width - 4;
        if (labelRightBound - labelLeftBound < 60) {
            labelLeftBound = 4;
            labelRightBound = width - 4;
        }

        previewVisible = showPreview;

        if (showPreview) {
            List<DragonEmote> previewTarget;
            if (!isOpenish()) {
                previewTarget = null;
            } else if (display == WheelLayout.CANCEL_SECTOR) {
                previewTarget = List.of();
            } else if (displayEntry != null) {
                previewTarget = displayEntry.emotes();
            } else {
                previewTarget = QuickEmotesConfig.PREVIEW_LOCK.get() ? null : List.of();
            }

            if (previewTarget != null) {
                DragonPreview.setTarget(player, previewTarget);
            }

            int anchorX = (rightPanelLeft + rightPanelRight) / 2;
            int anchorY = sideTop + sideHeight - 18;
            float scale = Mth.clamp((rightPanelRight - rightPanelLeft) * 0.4f, 20f, 45f);

            scale *= 0.9f + 0.1f * openAlpha;
            DragonPreview.render(graphics, player, partialTick, anchorX, anchorY, scale);
        }

        float pageBlend = WheelAnim.easeOutCubic(Mth.clamp((now - pageT0) / WheelAnim.PAGE_MS, 0f, 1f));
        if (prevPageSlots != null && pageBlend < 0.999f) {
            WheelRenderer.render(graphics, prevPageLayout, centerX, centerY, prevPageSlots, labelStyle,
                    labelLeftBound, labelRightBound, openAlpha * (1f - pageBlend), prevPageScale, 0f, 0f, 0f);
        }
        WheelRenderer.render(graphics, visualLayout(), centerX, centerY, slots, labelStyle,
                labelLeftBound, labelRightBound, openAlpha * pageBlend, openScale, hoverPosDeg, hoverAlpha, redness);

        if (display >= 0 && display < slots.size()) {
            lastHeaderText = slots.get(display).label();
        }

        drawHeaderLabel(graphics, lastHeaderText, centerX, Math.max(4, centerY - outer - 25));

        if (displayEntry != null) {
            lastPanelEntry = displayEntry;
        }
        if (infoPanelSpace) {
            renderInfoPanel(graphics, leftPanelRight, leftPanelRight - leftPanelLeft, lastPanelEntry);
        }

        pageBarVisible = false;
        if (openAlpha > 0.004f) {
            if (mode == WheelMode.QUICK && totalEntryCount() == 0) {
                graphics.drawCenteredString(font, Component.translatable("ds_quickemotes.wheel.quick_empty_hint"),
                        centerX, pageTextTop, WheelAnim.mulAlpha(WheelStyle.TEXT_DIM, openAlpha));
            } else {
                int pages = pageCount();
                graphics.drawCenteredString(font, (page + 1) + "/" + pages, centerX, pageTextTop,
                        WheelAnim.mulAlpha(0xFFFFFF, openAlpha));
                if (pages > 1) {
                    int thumbWidth = Math.max(24, Math.round(pageBarWidth / (float) pages));
                    float progress = draggingPageBar
                            ? pageDragProgress
                            : Mth.clamp(pageAnim / (pages - 1), 0f, 1f);
                    float thumbX = pageBarX + (pageBarWidth - thumbWidth) * progress;
                    boolean hover = draggingPageBar
                            || (mouseX >= pageBarX && mouseX < pageBarX + pageBarWidth
                            && mouseY >= pageBarY - 2 && mouseY < pageBarY + 5);

                    graphics.fill(pageBarX, pageBarY, pageBarX + pageBarWidth, pageBarY + 3,
                            WheelAnim.mulAlpha(0x30FFFFFF, openAlpha));
                    Hairline.fill(graphics, thumbX, pageBarY, thumbWidth, 3,
                            WheelAnim.mulAlpha(hover ? PAGE_BAR_ACTIVE : WheelStyle.FILL, openAlpha));

                    pageBarThumbWidth = thumbWidth;
                    pageBarVisible = true;
                }
            }
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawHeaderLabel(final GuiGraphics graphics, final String text, final int centerX, final int topY) {
        float visibility = openAlpha * titleAlpha;
        if (text.isEmpty() || visibility <= 0.004f) {
            return;
        }

        float scale = 1.5f;
        int scaledWidth = (int) (font.width(text) * scale);
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(centerX - scaledWidth / 2.0, topY, 0);
        pose.scale(scale, scale, 1);
        graphics.drawString(font, text, 0, 0, WheelAnim.mulAlpha(0xFFFFFF, visibility), true);
        pose.popPose();
    }

    private void renderInfoPanel(final GuiGraphics graphics, final int right, final int maxWidth, final WheelEntry entry) {
        float visibility = openAlpha * panelAlpha;
        if (entry == null || visibility <= 0.004f) {
            return;
        }

        List<AttrLine> lines = new ArrayList<>();
        int widest = 0;

        for (AttrLine line : attributeLines(entry)) {
            String text = line.text();
            String truncated = font.plainSubstrByWidth(text, maxWidth - 14);
            if (!truncated.equals(text)) {
                truncated += "…";
            }
            lines.add(new AttrLine(truncated, line.color()));
            widest = Math.max(widest, font.width(truncated));
        }

        int panelWidth = Mth.clamp(widest + 12, 60, maxWidth);
        int panelHeight = lines.size() * 10 + 8;
        int left = right - panelWidth;
        int top = Mth.clamp(height / 2 - panelHeight / 2, 4, Math.max(4, height - 4 - panelHeight));

        WheelStyle.panel(graphics, left, top, right, top + panelHeight,
                WheelAnim.mulAlpha(WheelStyle.FILL, visibility), WheelAnim.mulAlpha(WheelStyle.BORDER, visibility));

        int lineY = top + 5;
        for (AttrLine line : lines) {
            graphics.drawString(font, line.text(), left + 6, lineY, WheelAnim.mulAlpha(line.color(), visibility), true);
            lineY += 10;
        }
    }

    private record AttrLine(String text, int color) { }

    private List<AttrLine> attributeLines(final WheelEntry entry) {
        List<AttrLine> lines = new ArrayList<>();

        if (entry.emotes().isEmpty()) {
            Component text = entry.comboKey() != null && entry.declaredMembers() == 0
                    ? Component.translatable("ds_quickemotes.attr.combo_empty")
                    : Component.translatable("ds_quickemotes.attr.unavailable");
            lines.add(new AttrLine(text.getString(), WheelStyle.TEXT_DIM));
            return lines;
        }

        if (entry.comboKey() != null) {
            lines.add(new AttrLine(Component.translatable("ds_quickemotes.attr.combo_count", entry.emotes().size()).getString(), WheelStyle.TEXT));
            for (DragonEmote emote : entry.emotes()) {
                lines.add(new AttrLine("· " + emote.name().getString(), WheelStyle.TEXT));
            }
        } else {
            for (Component line : EmoteAttributeLines.of(minecraft.player, entry.emotes().get(0))) {
                lines.add(new AttrLine(line.getString(), WheelStyle.TEXT));
            }
        }

        Player player = minecraft.player;
        if (ForceLoop.isForced(entry.emotes())) {
            lines.add(new AttrLine(Component.translatable("ds_quickemotes.attr.status_forced").getString(), WheelRenderer.COLOR_INDICATOR_FORCED));
        } else if (player != null) {
            boolean inUse = entry.comboKey() != null
                    ? ComboActivation.isActive(entry.comboKey())
                    : entry.emotes().stream().anyMatch(emote -> DSEmoteBridge.isPlaying(player, emote));
            if (inUse) {
                lines.add(new AttrLine(Component.translatable("ds_quickemotes.attr.status_active").getString(), WheelRenderer.COLOR_INDICATOR));
            }
        }

        return lines;
    }

    @Override
    public boolean keyPressed(final int keyCode, final int scanCode, final int modifiers) {
        boolean quick = QuickEmoteKeybinds.QUICK_WHEEL.matches(keyCode, scanCode);
        boolean full = QuickEmoteKeybinds.FULL_WHEEL.matches(keyCode, scanCode);
        boolean universal = QuickEmoteKeybinds.UNIVERSAL_WHEEL.matches(keyCode, scanCode);
        boolean modifier = QuickEmoteKeybinds.MODIFIER.matches(keyCode, scanCode);

        if (phase == Phase.CLOSING) {
            if (quick || full || universal) {
                if (universal) {
                    if (!universalHeld) {
                        universalHeld = true;
                        latestKey = TriggerKey.UNIVERSAL;
                        noteTriggerPress(QuickEmotesConfig.UNIVERSAL_MODE.get());
                        triggerHeld = true;
                    }
                } else if (quick && !quickHeld) {
                    quickHeld = true;
                    latestKey = TriggerKey.QUICK;
                    noteTriggerPress(WheelMode.QUICK);
                    triggerHeld = true;
                } else if (full && !fullHeld) {
                    fullHeld = true;
                    latestKey = TriggerKey.FULL;
                    noteTriggerPress(WheelMode.FULL);
                    triggerHeld = true;
                }
                return true;
            }
            if (modifier) {
                modifierHeld = true;
                return true;
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }

        if (handleStayModePress(quick, full, universal)) {
            return true;
        }

        if (quick || full || universal) {
            if (universal) {
                if (!universalHeld) {
                    universalHeld = true;
                    latestKey = TriggerKey.UNIVERSAL;
                    noteTriggerPress(QuickEmotesConfig.UNIVERSAL_MODE.get());
                    syncMode();
                }
            } else if (quick) {
                if (!quickHeld) {
                    quickHeld = true;
                    latestKey = TriggerKey.QUICK;
                    noteTriggerPress(WheelMode.QUICK);
                    syncMode();
                }
            } else if (!fullHeld) {
                fullHeld = true;
                latestKey = TriggerKey.FULL;
                noteTriggerPress(WheelMode.FULL);
                syncMode();
            }
            return true;
        }

        if (modifier) {
            if (!modifierHeld) {
                modifierHeld = true;
                syncMode();
            }
            return true;
        }

        if (stayMode && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            closeStayMode();
            return true;
        }

        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean keyReleased(final int keyCode, final int scanCode, final int modifiers) {
        boolean quick = QuickEmoteKeybinds.QUICK_WHEEL.matches(keyCode, scanCode);
        boolean full = QuickEmoteKeybinds.FULL_WHEEL.matches(keyCode, scanCode);
        boolean universal = QuickEmoteKeybinds.UNIVERSAL_WHEEL.matches(keyCode, scanCode);
        boolean modifier = QuickEmoteKeybinds.MODIFIER.matches(keyCode, scanCode);

        if (quick || full || universal) {
            boolean wasLatest = universal ? latestKey == TriggerKey.UNIVERSAL
                    : quick ? latestKey == TriggerKey.QUICK : latestKey == TriggerKey.FULL;

            if (universal) {
                universalHeld = false;
            } else if (quick) {
                quickHeld = false;
            } else {
                fullHeld = false;
            }

            if (phase == Phase.CLOSING) {
                triggerHeld = latestTriggerHeld();
                return true;
            }

            if (stayMode) {
                return true;
            }

            if (wasLatest) {
                triggerHeld = false;
                handleLatestTriggerRelease();
            }
            return true;
        }

        if (phase == Phase.CLOSING) {
            if (modifier) {
                modifierHeld = false;
            }
            return true;
        }

        if (modifier) {
            if (modifierHeld) {
                modifierHeld = false;
                syncMode();
            }
            return true;
        }

        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseReleased(final double mouseX, final double mouseY, final int button) {
        if (draggingPageBar && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            int pages = pageCount();
            if (pages > 1) {
                int nearest = Mth.clamp(Math.round(pageDragProgress * (pages - 1)), 0, pages - 1);
                float visual = Mth.clamp(pageDragProgress * (pages - 1), 0f, pages - 1);
                if (nearest != page) {
                    switchPage(nearest);
                }
                pageTween.snap(visual);
                pageTween.to(page, 100f);
                pageAnim = visual;
            }
            draggingPageBar = false;
            return true;
        }
        if (draggingRotate && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            draggingRotate = false;
            return true;
        }
        if (draggingPan && button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            draggingPan = false;
            return true;
        }
        boolean quick = QuickEmoteKeybinds.QUICK_WHEEL.matchesMouse(button);
        boolean full = QuickEmoteKeybinds.FULL_WHEEL.matchesMouse(button);
        boolean universal = QuickEmoteKeybinds.UNIVERSAL_WHEEL.matchesMouse(button);
        boolean modifier = QuickEmoteKeybinds.MODIFIER.matchesMouse(button);

        if (quick || full || universal) {
            boolean wasLatest = universal ? latestKey == TriggerKey.UNIVERSAL
                    : quick ? latestKey == TriggerKey.QUICK : latestKey == TriggerKey.FULL;

            if (universal) {
                universalHeld = false;
            } else if (quick) {
                quickHeld = false;
            } else {
                fullHeld = false;
            }

            if (phase == Phase.CLOSING) {
                triggerHeld = latestTriggerHeld();
                return true;
            }

            if (stayMode) {
                return true;
            }

            if (wasLatest) {
                triggerHeld = false;
                handleLatestTriggerRelease();
            }
            return true;
        }

        if (phase == Phase.CLOSING) {
            if (modifier) {
                modifierHeld = false;
            }
            return true;
        }

        if (modifier) {
            if (modifierHeld) {
                modifierHeld = false;
                syncMode();
            }
            return true;
        }

        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(final double mouseX, final double mouseY, final int button, final double dragX, final double dragY) {
        if (phase == Phase.CLOSING) {
            return true;
        }
        if (draggingPageBar && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            int pages = pageCount();
            int span = pageBarWidth - pageBarThumbWidth;
            if (pages > 1 && span > 0) {
                pageDragProgress = Mth.clamp((float) ((mouseX - pageBarGrab - pageBarX) / span), 0f, 1f);
                float target = pageDragProgress * (pages - 1);
                int nearest = Mth.clamp(Math.round(target), 0, pages - 1);
                if (nearest != page && Math.abs(target - page) > 0.55f) {
                    switchPage(nearest);
                }
            }
            return true;
        }
        if (draggingRotate && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            DragonPreview.addRotation((float) (-dragX / 5.0), (float) (-dragY / 5.0));
            return true;
        }
        if (draggingPan && button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            DragonPreview.addPan(dragX, dragY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseClicked(final double mouseX, final double mouseY, final int button) {
        boolean quick = QuickEmoteKeybinds.QUICK_WHEEL.matchesMouse(button);
        boolean full = QuickEmoteKeybinds.FULL_WHEEL.matchesMouse(button);
        boolean universal = QuickEmoteKeybinds.UNIVERSAL_WHEEL.matchesMouse(button);
        boolean modifier = QuickEmoteKeybinds.MODIFIER.matchesMouse(button);

        if (phase == Phase.CLOSING) {
            if (universal && !universalHeld) {
                universalHeld = true;
                latestKey = TriggerKey.UNIVERSAL;
                noteTriggerPress(QuickEmotesConfig.UNIVERSAL_MODE.get());
                triggerHeld = true;
            } else if (quick && !quickHeld) {
                quickHeld = true;
                latestKey = TriggerKey.QUICK;
                noteTriggerPress(WheelMode.QUICK);
                triggerHeld = true;
            } else if (full && !fullHeld) {
                fullHeld = true;
                latestKey = TriggerKey.FULL;
                noteTriggerPress(WheelMode.FULL);
                triggerHeld = true;
            } else if (modifier) {
                modifierHeld = true;
            }
            return true;
        }

        if (handleStayModePress(quick, full, universal)) {
            return true;
        }

        if (quick || full || universal) {
            if (universal) {
                if (!universalHeld) {
                    universalHeld = true;
                    latestKey = TriggerKey.UNIVERSAL;
                    noteTriggerPress(QuickEmotesConfig.UNIVERSAL_MODE.get());
                    syncMode();
                }
            } else if (quick) {
                if (!quickHeld) {
                    quickHeld = true;
                    latestKey = TriggerKey.QUICK;
                    noteTriggerPress(WheelMode.QUICK);
                    syncMode();
                }
            } else if (!fullHeld) {
                fullHeld = true;
                latestKey = TriggerKey.FULL;
                noteTriggerPress(WheelMode.FULL);
                syncMode();
            }
            return true;
        }

        if (modifier) {
            if (!modifierHeld) {
                modifierHeld = true;
                syncMode();
            }
            return true;
        }

        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && pageBarVisible
                && mouseX >= pageBarX && mouseX < pageBarX + pageBarWidth
                && mouseY >= pageBarY - 2 && mouseY < pageBarY + 5) {
            int pages = pageCount();
            if (pages > 1) {
                float progress = Mth.clamp(pageAnim / (pages - 1), 0f, 1f);
                int thumbX = pageBarX + Math.round((pageBarWidth - pageBarThumbWidth) * progress);
                if (mouseX >= thumbX && mouseX < thumbX + pageBarThumbWidth) {
                    draggingPageBar = true;
                    pageBarGrab = (int) mouseX - thumbX;
                    pageDragProgress = Mth.clamp(pageAnim / (pages - 1), 0f, 1f);
                } else {
                    int span = pageBarWidth - pageBarThumbWidth;
                    float ratio = span <= 0 ? 0f
                            : Mth.clamp((float) ((mouseX - pageBarX - pageBarThumbWidth / 2.0) / span), 0f, 1f);
                    switchPage(Mth.clamp(Math.round(ratio * (pages - 1)), 0, pages - 1));
                    minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                }
            }
            return true;
        }

        if ((button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT)
                && !QuickEmoteKeybinds.QUICK_WHEEL.matchesMouse(button)
                && !QuickEmoteKeybinds.FULL_WHEEL.matchesMouse(button)) {
            WheelLayout layout = currentLayout();
            int sector = layout.sectorAt(mouseX - width / 2.0, mouseY - height / 2.0);

            if (sector >= 0) {
                applySector(sector, button == GLFW.GLFW_MOUSE_BUTTON_RIGHT);
                clickedThisSession = true;

                minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
        }

        if (previewVisible
                && (button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT)
                && !QuickEmoteKeybinds.QUICK_WHEEL.matchesMouse(button)
                && !QuickEmoteKeybinds.FULL_WHEEL.matchesMouse(button)) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                draggingRotate = true;
            } else {
                draggingPan = true;
            }
            return true;
        }

        return false;
    }

    @Override
    public boolean mouseScrolled(final double mouseX, final double mouseY, final double scrollX, final double scrollY) {
        if (phase == Phase.CLOSING || draggingPageBar) {
            return true;
        }
        if (scrollY != 0 && pageCount() > 1) {
            switchPage(Mth.clamp(page + (scrollY < 0 ? 1 : -1), 0, pageCount() - 1));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void switchPage(final int next) {
        if (next == page) {
            return;
        }
        prevPageLayout = visualLayout();
        prevPageScale = openScale;
        prevPageSlots = buildSlots(currentLayout(), currentEntries());
        pageT0 = Util.getMillis();
        snapWedge = true;
        page = next;
    }

    private void handleLatestTriggerRelease() {
        if (QuickEmotesConfig.CLICK_TO_STAY.get()
                && Util.getMillis() - triggerPressMs < TAP_MS
                && hoveredSectorAtCursor() < 0) {
            stayMode = true;
            return;
        }
        applyHoveredAndClose();
    }

    private boolean handleStayModePress(final boolean quick, final boolean full, final boolean universal) {
        if (!stayMode || (!quick && !full && !universal)) {
            return false;
        }

        WheelMode pressed = universal ? QuickEmotesConfig.UNIVERSAL_MODE.get()
                : quick ? WheelMode.QUICK : WheelMode.FULL;
        if (pressed == mode) {
            closeStayMode();
            return true;
        }

        if (universal) {
            universalHeld = true;
            latestKey = TriggerKey.UNIVERSAL;
        } else if (quick) {
            quickHeld = true;
            latestKey = TriggerKey.QUICK;
        } else {
            fullHeld = true;
            latestKey = TriggerKey.FULL;
        }
        noteTriggerPress(pressed);
        syncMode();
        return true;
    }

    private void closeStayMode() {
        stayMode = false;
        triggerHeld = false;
        startClosing();
    }

    private void noteTriggerPress(final WheelMode trigger) {
        latestTrigger = trigger;
        triggerPressMs = Util.getMillis();
    }

    private int hoveredSectorAtCursor() {
        return currentLayout().sectorAt(mouseGuiX() - width / 2.0, mouseGuiY() - height / 2.0);
    }

    private void applyHoveredAndClose() {
        if (phase == Phase.CLOSING) {
            return;
        }

        if (!clickedThisSession) {
            applySector(hoveredSectorAtCursor(), false);
        }

        clickedThisSession = false;

        startClosing();
    }

    private void applySector(final int sector, final boolean forceToggle) {
        Player player = minecraft.player;
        if (player == null || sector < 0) {
            return;
        }

        if (sector == WheelLayout.CANCEL_SECTOR) {
            ComboActivation.clear();
            ForceLoop.clear();
            DSEmoteBridge.stopAll(player);
            return;
        }

        List<WheelEntry> entries = currentEntries();
        int index = sector - 1;
        if (index >= entries.size()) {
            return;
        }

        WheelEntry entry = entries.get(index);
        List<DragonEmote> emotes = entry.emotes();

        if (forceToggle) {
            if (ForceLoop.isForced(emotes)) {
                DSEmoteBridge.stopGroup(player, emotes);
                ForceLoop.setForced(emotes, false);
                if (entry.comboKey() != null) {
                    ComboActivation.deactivate(entry.comboKey());
                }
            } else if (ForceLoop.setForced(emotes, true)) {
                DSEmoteBridge.startGroup(player, emotes);
                if (entry.comboKey() != null) {
                    ComboActivation.activate(entry.comboKey());
                }
            }
            return;
        }

        if (entry.comboKey() == null) {
            DSEmoteBridge.toggleGroup(player, emotes);
            for (DragonEmote emote : emotes) {
                ForceLoop.removeContaining(emote);
            }
            return;
        }

        if (ComboActivation.isActive(entry.comboKey())) {
            DSEmoteBridge.stopGroup(player, emotes);
            ComboActivation.deactivate(entry.comboKey());
        } else {
            DSEmoteBridge.startGroup(player, emotes);
            ComboActivation.activate(entry.comboKey());
        }
        ForceLoop.setForced(emotes, false);
    }

    private double mouseGuiX() {
        Window window = minecraft.getWindow();
        return minecraft.mouseHandler.xpos() * window.getGuiScaledWidth() / window.getScreenWidth();
    }

    private double mouseGuiY() {
        Window window = minecraft.getWindow();
        return minecraft.mouseHandler.ypos() * window.getGuiScaledHeight() / window.getScreenHeight();
    }

    private WheelLayout currentLayout() {
        boolean narrowRing = QuickEmotesConfig.LABEL_STYLE.get() == QuickEmotesConfig.LabelStyle.FLOATING;
        return new WheelLayout(wheelRadius, 1 + entriesOnPage(page), narrowRing);
    }

    private double computeRadius() {
        double heightLimited = (height - TOP_RESERVE - BOTTOM_RESERVE) / 2.0;
        double widthLimited = width / 2.0 - 12.0;
        double base = Math.min(heightLimited, widthLimited);
        return Mth.clamp(base * QuickEmotesConfig.WHEEL_SIZE_MULTIPLIER.get(), 40, (double) QuickEmotesConfig.MAX_WHEEL_RADIUS.get());
    }

    private record WheelEntry(String label, List<DragonEmote> emotes, String comboKey, int declaredMembers) { }

    private List<WheelEntry> currentEntries() {
        Player player = minecraft.player;
        if (player == null || !DSEmoteBridge.isDragon(player)) {
            return List.of();
        }

        int pageSize = pageSize();
        int from = page * pageSize;
        List<WheelEntry> entries = new ArrayList<>();

        if (mode == WheelMode.FULL) {
            List<DragonEmote> emotes = DSEmoteBridge.emotesOf(player);
            int to = Math.min(from + pageSize, emotes.size());

            for (int i = from; i < to; i++) {
                DragonEmote emote = emotes.get(i);
                entries.add(new WheelEntry(emote.name().getString(), List.of(emote), null, 1));
            }
            return entries;
        }

        ResourceLocation speciesId = DSEmoteBridge.speciesIdOf(player);
        if (speciesId == null) {
            return entries;
        }

        List<EmoteCombo> combos = EmoteComboStore.getCombos(speciesId);
        List<DragonEmote> bodyEmotes = DSEmoteBridge.emotesOf(player);
        int to = Math.min(from + pageSize, combos.size());

        for (int i = from; i < to; i++) {
            EmoteCombo combo = combos.get(i);
            List<DragonEmote> resolved = new ArrayList<>();

            for (String key : combo.emoteKeys()) {
                DragonEmote emote = DSEmoteBridge.findEmote(bodyEmotes, key);
                if (emote != null && !resolved.contains(emote)) {
                    resolved.add(emote);
                }
            }

            entries.add(new WheelEntry(entryLabel(combo, resolved), List.copyOf(resolved),
                    ComboActivation.keyOf(combo), combo.emoteKeys().size()));
        }

        return entries;
    }

    private static String entryLabel(final EmoteCombo combo, final List<DragonEmote> resolved) {
        if (!combo.name().isBlank()) {
            return combo.name();
        }
        if (resolved.size() == 1) {
            return resolved.get(0).name().getString();
        }
        return Component.translatable("ds_quickemotes.combo.default_name").getString();
    }

    private List<WheelRenderer.Slot> buildSlots(final WheelLayout layout, final List<WheelEntry> entries) {
        List<WheelRenderer.Slot> slots = new ArrayList<>(layout.sectorCount());
        slots.add(new WheelRenderer.Slot(Component.translatable("ds_quickemotes.wheel.cancel_all").getString(),
                0, 0f, labelGrowArr[WheelLayout.CANCEL_SECTOR]));

        for (int sector = 1; sector < layout.sectorCount(); sector++) {
            int index = sector - 1;

            if (index >= entries.size()) {
                slots.add(new WheelRenderer.Slot("", 0, 0f, 0f));
                continue;
            }

            float intensity = indicatorAlphaArr[sector];
            int color = (Mth.clamp((int) (intensity * 255f), 0, 255) << 24)
                    | ((int) indicatorR[sector] << 16)
                    | ((int) indicatorG[sector] << 8)
                    | (int) indicatorB[sector];
            slots.add(new WheelRenderer.Slot(entries.get(index).label(), color, intensity, labelGrowArr[sector]));
        }

        return slots;
    }

    private WheelRenderer.IndicatorState indicatorState(final WheelEntry entry) {
        Player player = minecraft.player;
        if (player == null || entry.emotes().isEmpty()) {
            return WheelRenderer.IndicatorState.OFF;
        }

        if (ForceLoop.isForced(entry.emotes())) {
            return WheelRenderer.IndicatorState.FORCED;
        }

        int playing = 0;
        for (DragonEmote emote : entry.emotes()) {
            if (DSEmoteBridge.isPlaying(player, emote)) {
                playing++;
            }
        }

        if (entry.comboKey() != null) {
            if (!ComboActivation.isActive(entry.comboKey())) {
                return WheelRenderer.IndicatorState.OFF;
            }
            if (playing == 0) {
                ComboActivation.deactivate(entry.comboKey());
                return WheelRenderer.IndicatorState.OFF;
            }
        } else if (playing == 0) {
            return WheelRenderer.IndicatorState.OFF;
        }

        return playing == entry.emotes().size() ? WheelRenderer.IndicatorState.FULL : WheelRenderer.IndicatorState.PARTIAL;
    }

    private int pageSize() {
        return QuickEmotesConfig.PAGE_SIZE.get();
    }

    private int pageCount() {
        return Math.max(1, (int) Math.ceil(totalEntryCount() / (double) pageSize()));
    }

    private int entriesOnPage(final int targetPage) {
        return Mth.clamp(totalEntryCount() - targetPage * pageSize(), 0, pageSize());
    }

    private int totalEntryCount() {
        Player player = minecraft.player;
        if (player == null || !DSEmoteBridge.isDragon(player)) {
            return 0;
        }

        if (mode == WheelMode.FULL) {
            return DSEmoteBridge.emotesOf(player).size();
        }

        ResourceLocation speciesId = DSEmoteBridge.speciesIdOf(player);
        return speciesId != null ? EmoteComboStore.getCombos(speciesId).size() : 0;
    }

    private String memoryKey() {
        Player player = minecraft.player;
        ResourceLocation body = player != null ? DSEmoteBridge.bodyIdOf(player) : null;
        return mode.name() + "|" + (body != null ? body : "none");
    }
}
