package com.hoz.ds_quickemotes.client.screen;

import by.dragonsurvivalteam.dragonsurvival.registry.dragon.body.emotes.DragonEmote;
import com.hoz.ds_quickemotes.bridge.DSEmoteBridge;
import com.hoz.ds_quickemotes.client.anim.WheelAnim;
import com.hoz.ds_quickemotes.client.preview.DragonPreview;
import com.hoz.ds_quickemotes.client.util.EmoteAttributeLines;
import com.hoz.ds_quickemotes.client.widget.FadingWidget;
import com.hoz.ds_quickemotes.client.widget.SimpleButton;
import com.hoz.ds_quickemotes.client.widget.SimpleRow;
import com.hoz.ds_quickemotes.client.widget.WheelStyle;
import com.hoz.ds_quickemotes.combo.EmoteCombo;
import com.hoz.ds_quickemotes.combo.EmoteComboStore;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 组合编辑器：单屏三栏（组合列表 / 当前成员 / 全部表情），按当前龙种分文件存储。
 */
public class ComboEditorScreen extends Screen {
    private static final int COLUMN_WIDTH = 150;
    private static final int COLUMN_GAP = 10;
    private static final int ROW_HEIGHT = 18;
    private static final int PANEL_PADDING = 6;
    private static final int HEADER_HEIGHT = 15;
    private static final int MAX_MEMBERS = 4;
    private static final int BOTTOM_BUTTON_WIDTH = 72;
    private static final int BOTTOM_BUTTON_GAP = 6;
    private static final int NAME_ROW_HEIGHT = 18;
    /** 名称框与预览框、预览框与成员计数之间的间距 */
    private static final int PREVIEW_GAP = 4;
    private static final int MEMBER_COUNT_HEIGHT = 12;
    private static final int PREVIEW_MIN_HEIGHT = 58;
    /** 中栏预留（含预览框最小高度之外的全部固定行高）；预览高 = 中栏总高 - 该值 */
    private static final int MEMBER_LAYOUT_BASE = HEADER_HEIGHT + 2 + NAME_ROW_HEIGHT + PREVIEW_GAP
            + PREVIEW_GAP + MEMBER_COUNT_HEIGHT + MAX_MEMBERS * ROW_HEIGHT + PANEL_PADDING;

    private final long openedAt = Util.getMillis();
    private long lastFrameMs;

    private ResourceLocation speciesId;
    private List<EmoteCombo> combos = new ArrayList<>();
    private List<DragonEmote> bodyEmotes = List.of();
    private int selected = -1;

    private final int[] columnLeft = new int[3];
    private int panelTop;
    private int panelBottom;
    private int bottomY;
    /** 中栏内部纵向布局：名称行 → 预览框 → 成员计数 → 4 行成员 */
    private int nameY;
    private int previewTop;
    private int previewBottom;
    private int memberCountY;
    private int memberRowsTop;
    private boolean previewVisible;

    private final List<SimpleRow> comboRows = new ArrayList<>();
    private final List<SimpleRow> memberRows = new ArrayList<>();
    private final List<SimpleRow> libraryRows = new ArrayList<>();
    /** 与 libraryRows 同序：悬停行对应的表情 */
    private final List<DragonEmote> libraryEmotes = new ArrayList<>();
    private final List<FadingWidget> hudWidgets = new ArrayList<>();
    /** 预览目标（下一帧生效；悬停组合/表情时更新，移出为站桩） */
    private List<DragonEmote> previewTarget = List.of();
    private SimpleButton deleteButton;
    private EditBox nameBox;
    private boolean syncingName;
    /** 本帧悬停行的提示行（原版硬跟随 tooltip；每个 Component 一行） */
    private List<Component> tooltipHint;
    /** 首次 init 从磁盘加载；resize 重跑 init 时保留未提交的内存编辑 */
    private boolean loaded;
    private float scrollGoal;
    private float scroll;
    private float libraryScrollGoal;
    private float libraryScroll;

    public ComboEditorScreen() {
        super(Component.translatable("ds_quickemotes.editor.title"));
    }

    @Override
    protected void init() {
        // 编辑器打开期间同样挂起 DS 全局表情快捷键（其监听在任意非 DS 界面都会触发绑定表情）
        DSEmoteBridge.suspendEmoteKeybinds();

        Player player = minecraft.player;
        speciesId = player != null ? DSEmoteBridge.speciesIdOf(player) : null;
        if (!loaded) {
            combos = speciesId != null ? new ArrayList<>(EmoteComboStore.getCombos(speciesId)) : new ArrayList<>();
            loaded = true;
        }
        bodyEmotes = player != null ? DSEmoteBridge.emotesOf(player) : List.of();
        selected = combos.isEmpty() ? -1 : Mth.clamp(selected, 0, combos.size() - 1);

        int total = COLUMN_WIDTH * 3 + COLUMN_GAP * 2;
        int left = width / 2 - total / 2;
        for (int i = 0; i < 3; i++) {
            columnLeft[i] = left + i * (COLUMN_WIDTH + COLUMN_GAP);
        }
        panelTop = 44;
        panelBottom = panelTop + Math.max(90, Math.min(220, height - panelTop - 72));
        // 窗口过矮时底栏上提，保证按钮始终可点
        bottomY = Math.max(panelTop + 20, Math.min(panelBottom + 14, height - 22));

        // 中栏：名称框上移，名称下方先放预览框，再排成员计数 + 4 行成员。
        // 预览高度吃掉中栏的剩余空间；窗口过矮时隐藏预览，成员仍完整显示。
        DragonPreview.resetPan();
        nameY = panelTop + HEADER_HEIGHT + 2;
        int previewHeight = (panelBottom - panelTop) - MEMBER_LAYOUT_BASE;
        previewVisible = previewHeight >= PREVIEW_MIN_HEIGHT;
        if (previewVisible) {
            previewTop = nameY + NAME_ROW_HEIGHT + PREVIEW_GAP;
            previewBottom = previewTop + previewHeight;
            memberCountY = previewBottom + PREVIEW_GAP;
        } else {
            previewTop = 0;
            previewBottom = 0;
            memberCountY = nameY + NAME_ROW_HEIGHT + PANEL_PADDING;
        }
        memberRowsTop = memberCountY + MEMBER_COUNT_HEIGHT;

        SimpleButton create = new SimpleButton(0, 0, BOTTOM_BUTTON_WIDTH, 18,
                Component.translatable("ds_quickemotes.editor.new"), this::createCombo);
        create.setPosition(columnLeft[0], bottomY);
        deleteButton = new SimpleButton(0, 0, BOTTOM_BUTTON_WIDTH, 18,
                Component.translatable("ds_quickemotes.editor.delete"), this::deleteCombo);
        deleteButton.setPosition(columnLeft[0] + COLUMN_WIDTH - BOTTOM_BUTTON_WIDTH, bottomY);
        SimpleButton cancel = new SimpleButton(0, 0, BOTTOM_BUTTON_WIDTH, 18,
                Component.translatable("ds_quickemotes.editor.cancel"), this::onClose);
        cancel.setPosition(columnLeft[2], bottomY);
        SimpleButton done = new SimpleButton(0, 0, BOTTOM_BUTTON_WIDTH, 18,
                Component.translatable("ds_quickemotes.editor.done"), this::commitAndClose);
        done.setPosition(columnLeft[2] + COLUMN_WIDTH - BOTTOM_BUTTON_WIDTH, bottomY);

        // 组合名输入框：EditBox 无边框时文字绘于控件原点（无内边距、无垂直居中），
        // 因此把控件本体挪到名称行文字应有的位置（水平内边距 4、垂直居中）
        nameBox = new EditBox(font, columnLeft[1] + PANEL_PADDING + 4, nameY + 5,
                COLUMN_WIDTH - PANEL_PADDING * 2 - 8, 13, Component.empty());
        nameBox.setBordered(false);
        nameBox.setMaxLength(48);
        nameBox.setTextColor(0xFFFFFF);
        nameBox.setTextColorUneditable(0x8A9098);
        nameBox.setResponder(this::onNameChanged);

        addRenderableWidget(create);
        addRenderableWidget(deleteButton);
        addRenderableWidget(cancel);
        addRenderableWidget(done);
        addRenderableWidget(nameBox);

        hudWidgets.clear();
        hudWidgets.add(create);
        hudWidgets.add(deleteButton);
        hudWidgets.add(cancel);
        hudWidgets.add(done);

        rebuildRows();
    }

    @Override
    public void removed() {
        // 未点击「完成」的编辑一律丢弃（取消 / Esc 同语义）
        DSEmoteBridge.restoreEmoteKeybinds();
        super.removed();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(null);
    }

    // ------------------------------------------------------------ 数据（即时保存）

    /** 只有点击「完成」才写回磁盘并更新缓存；取消 / Esc 一律丢弃 */
    private void persist() {
        if (speciesId != null) {
            EmoteComboStore.setCombos(speciesId, combos);
            EmoteComboStore.save(speciesId);
        }
    }

    private void commitAndClose() {
        persist();
        onClose();
    }

    private void createCombo() {
        if (speciesId == null) {
            return;
        }
        // 新组合默认留空名：单表情组合会自动以该表情命名（组合列表与轮盘同一套兜底规则）
        combos.add(new EmoteCombo("", List.of()));
        selected = combos.size() - 1;
        rebuildRows();
        scrollGoal = Math.max(0f, combos.size() * ROW_HEIGHT - contentHeight());   // 新行滚入视野
    }

    private void deleteCombo() {
        if (speciesId == null || selected < 0 || selected >= combos.size()) {
            return;
        }
        combos.remove(selected);
        selected = Math.min(selected, combos.size() - 1);
        rebuildRows();
    }

    private void selectCombo(final int index) {
        selected = index;
        rebuildRows();
    }

    /** 名字输入：只改内存，点击「完成」才落盘 */
    private void onNameChanged(final String text) {
        if (syncingName || selected < 0 || selected >= combos.size()) {
            return;
        }
        EmoteCombo current = combos.get(selected);
        combos.set(selected, new EmoteCombo(text, current.emoteKeys()));
        if (selected < comboRows.size()) {
            comboRows.get(selected).setMessage(comboLabel(combos.get(selected)));
        }
    }

    private void addMember(final String key) {
        if (selected < 0 || selected >= combos.size()) {
            return;
        }
        EmoteCombo combo = combos.get(selected);
        if (combo.emoteKeys().size() >= MAX_MEMBERS || combo.emoteKeys().contains(key)) {
            return;
        }
        DragonEmote target = DSEmoteBridge.findEmote(bodyEmotes, key);
        boolean hasNonBlend = combo.emoteKeys().stream()
                .map(member -> DSEmoteBridge.findEmote(bodyEmotes, member))
                .anyMatch(member -> member != null && !member.blend());
        if (target != null && !target.blend() && hasNonBlend) {
            return;
        }

        List<String> keys = new ArrayList<>(combo.emoteKeys());
        keys.add(key);
        combos.set(selected, new EmoteCombo(combo.name(), keys));
        rebuildRows();
    }

    private void removeMember(final String key) {
        if (selected < 0 || selected >= combos.size()) {
            return;
        }
        EmoteCombo combo = combos.get(selected);
        List<String> keys = new ArrayList<>(combo.emoteKeys());
        if (!keys.remove(key)) {
            return;
        }
        combos.set(selected, new EmoteCombo(combo.name(), keys));
        rebuildRows();
    }

    private void rebuildRows() {
        // 左：组合列表
        comboRows.clear();
        for (int i = 0; i < combos.size(); i++) {
            int index = i;
            SimpleRow row = new SimpleRow(0, 0, COLUMN_WIDTH - PANEL_PADDING * 2, ROW_HEIGHT,
                    comboLabel(combos.get(i)), () -> selectCombo(index));
            row.setSelected(i == selected);
            comboRows.add(row);
        }

        // 中：成员行（点击整行 = 移回右栏，悬停显示 → 箭头）；右：表情库行（驱赶式：已加入项隐藏）
        memberRows.clear();
        libraryRows.clear();
        libraryEmotes.clear();

        if (selected >= 0 && selected < combos.size()) {
            EmoteCombo combo = combos.get(selected);
            List<String> keys = combo.emoteKeys();

            for (String key : keys) {
                DragonEmote emote = DSEmoteBridge.findEmote(bodyEmotes, key);
                String label = "· " + (emote != null ? emote.name().getString() : key);
                SimpleRow row = new SimpleRow(0, 0, COLUMN_WIDTH - PANEL_PADDING * 2, ROW_HEIGHT,
                        Component.literal(label), () -> removeMember(key));
                row.setHoverArrow("→");
                if (emote == null) {
                    row.setTextColorOverride(0xFFFF6B6B);
                    row.setHoverHint(Component.translatable("ds_quickemotes.editor.invalid_member"));
                }
                memberRows.add(row);
            }

            boolean hasNonBlend = keys.stream()
                    .map(member -> DSEmoteBridge.findEmote(bodyEmotes, member))
                    .anyMatch(member -> member != null && !member.blend());
            boolean full = keys.size() >= MAX_MEMBERS;

            for (DragonEmote emote : bodyEmotes) {
                if (keys.contains(emote.key())) {
                    continue;   // 驱赶式：已在组合中的表情从右栏隐藏，而非置灰
                }
                SimpleRow row = new SimpleRow(0, 0, COLUMN_WIDTH - PANEL_PADDING * 2, ROW_HEIGHT,
                        emote.name(), () -> addMember(emote.key()));
                row.setHoverArrow("←");
                if (full) {
                    row.active = false;
                    row.setHoverHint(Component.translatable("ds_quickemotes.editor.reason_full", MAX_MEMBERS));
                } else if (!emote.blend() && hasNonBlend) {
                    row.active = false;
                    row.setTextColorOverride(0xFFFF6B6B);
                    row.setHoverHint(Component.translatable("ds_quickemotes.editor.reason_nonblend"));
                } else {
                    // 可添加时：悬停显示该表情的属性列表（不含使用中/强制循环状态行）
                    row.setHoverLines(attributeLines(emote));
                }
                libraryRows.add(row);
                libraryEmotes.add(emote);
            }
        }

        if (deleteButton != null) {
            deleteButton.active = selected >= 0 && selected < combos.size();
        }
        if (nameBox != null) {
            syncingName = true;
            boolean hasSelection = selected >= 0 && selected < combos.size();
            nameBox.setVisible(hasSelection);
            nameBox.setValue(hasSelection ? combos.get(selected).name() : "");
            syncingName = false;
        }

        float maxScroll = Math.max(0f, combos.size() * ROW_HEIGHT - contentHeight());
        scrollGoal = Mth.clamp(scrollGoal, 0f, maxScroll);
        scroll = Mth.clamp(scroll, 0f, maxScroll);
        float maxLibraryScroll = Math.max(0f, libraryRows.size() * ROW_HEIGHT - contentHeight());
        libraryScrollGoal = Mth.clamp(libraryScrollGoal, 0f, maxLibraryScroll);
        libraryScroll = Mth.clamp(libraryScroll, 0f, maxLibraryScroll);
    }

    /** 悬停属性行：与轮盘属性面板同源（不含使用中/强制循环状态行），每个元素一行 */
    private List<Component> attributeLines(final DragonEmote emote) {
        return EmoteAttributeLines.of(minecraft.player, emote);
    }

    /** 未命名组合的展示名与轮盘一致：单表情用表情名，多表情用兜底名 */
    private Component comboLabel(final EmoteCombo combo) {
        if (!combo.name().isBlank()) {
            return Component.literal(combo.name());
        }
        List<String> keys = combo.emoteKeys();
        if (keys.size() == 1) {
            DragonEmote emote = DSEmoteBridge.findEmote(bodyEmotes, keys.get(0));
            return Component.literal(emote != null ? emote.name().getString() : keys.get(0));
        }
        return Component.translatable("ds_quickemotes.combo.default_name");
    }

    // ------------------------------------------------------------ 几何

    private int contentTop() {
        return panelTop + HEADER_HEIGHT + 2;
    }

    private int contentBottom() {
        return panelBottom - PANEL_PADDING;
    }

    private int contentHeight() {
        return contentBottom() - contentTop();
    }

    private boolean overColumn(final int column, final double mouseX, final double mouseY) {
        return mouseX >= columnLeft[column] && mouseX < columnLeft[column] + COLUMN_WIDTH
                && mouseY >= contentTop() && mouseY < contentBottom();
    }

    // ------------------------------------------------------------ 渲染

    @Override
    public void renderBackground(final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick) {
        // 暗色底由 render() 手动绘制：super.render 的调用顺序在 UI 之后，背景放这里会盖住界面
    }

    @Override
    public void render(final GuiGraphics graphics, final int mouseX, final int mouseY, final float partialTick) {
        long now = Util.getMillis();
        float dt = lastFrameMs == 0L ? 0f : Mth.clamp(now - lastFrameMs, 0L, (long) WheelAnim.MAX_FRAME_MS);
        lastFrameMs = now;
        float openAlpha = WheelAnim.easeOutCubic(Mth.clamp((now - openedAt) / WheelAnim.OPEN_MS, 0f, 1f));
        scroll = WheelAnim.smooth(scroll, scrollGoal, 60f, dt);
        libraryScroll = WheelAnim.smooth(libraryScroll, libraryScrollGoal, 60f, dt);

        // 程序化暗色底：世界隐约可见，与轮盘的简约风格一致
        graphics.fill(0, 0, width, height, 0xD0090A0E);

        for (FadingWidget widget : hudWidgets) {
            widget.setAlpha(openAlpha);
        }

        if (openAlpha > 0.004f) {
            graphics.drawCenteredString(font, title, width / 2, panelTop - 20,
                    WheelAnim.mulAlpha(0xFFFFFF, openAlpha));
        }

        tooltipHint = null;
        drawPanels(graphics, openAlpha);

        // 预览龙：用上一帧的悬停目标（本帧绘制列表时更新，供下一帧使用）；裁剪在中栏预览框内
        renderPreview(graphics, minecraft.player, partialTick, openAlpha);
        previewTarget = List.of();

        drawComboList(graphics, mouseX, mouseY, partialTick, openAlpha);
        drawMembers(graphics, mouseX, mouseY, partialTick, openAlpha);
        drawLibrary(graphics, mouseX, mouseY, partialTick, openAlpha);

        // 名字输入框底板（EditBox 无边框，文字由 widget 渲染层绘制）
        if (selected >= 0 && selected < combos.size() && openAlpha > 0.004f) {
            int nameLeft = columnLeft[1] + PANEL_PADDING;
            int nameRight = columnLeft[1] + COLUMN_WIDTH - PANEL_PADDING;
            WheelStyle.panel(graphics, nameLeft, nameY, nameRight, nameY + NAME_ROW_HEIGHT,
                    WheelAnim.mulAlpha(WheelStyle.FILL, openAlpha), WheelAnim.mulAlpha(WheelStyle.BORDER, openAlpha));
        }

        super.render(graphics, mouseX, mouseY, partialTick);

        // 原版硬跟随 tooltip（直接按鼠标位置绘制，无延迟/滑动动画；多行用 List）
        if (tooltipHint != null) {
            graphics.renderTooltip(font, tooltipHint, Optional.empty(), mouseX, mouseY);
        }
    }

    /** 中栏名称框下方预览框内的龙（复用轮盘的 DragonPreview；空间不足时整块隐藏） */
    private void renderPreview(final GuiGraphics graphics, final Player player,
                               final float partialTick, final float openAlpha) {
        if (player == null || !previewVisible) {
            return;
        }

        int left = columnLeft[1] + PANEL_PADDING + 1;
        int right = columnLeft[1] + COLUMN_WIDTH - PANEL_PADDING - 1;
        int top = previewTop + 1;
        int bottom = previewBottom - 1;
        int areaHeight = bottom - top;
        if (areaHeight < 20) {
            return;
        }

        // 与轮盘预览同款缩放策略：按可用高度收敛，开屏时轻微放大过渡
        float scale = Mth.clamp(areaHeight / 3.4f, 16f, 40f) * (0.9f + 0.1f * openAlpha);
        int centerX = columnLeft[1] + COLUMN_WIDTH / 2;
        DragonPreview.setTarget(player, previewTarget);
        graphics.enableScissor(left, top, right, bottom);
        DragonPreview.render(graphics, player, partialTick, centerX, bottom - 4, scale);
        graphics.disableScissor();
    }

    /** 组合 → 预览用的表情列表（跳过当前 body 已不存在的成员） */
    private List<DragonEmote> emotesOfCombo(final EmoteCombo combo) {
        List<DragonEmote> emotes = new ArrayList<>(combo.emoteKeys().size());
        for (String key : combo.emoteKeys()) {
            DragonEmote emote = DSEmoteBridge.findEmote(bodyEmotes, key);
            if (emote != null) {
                emotes.add(emote);
            }
        }
        return emotes;
    }

    private void drawPanels(final GuiGraphics graphics, final float openAlpha) {
        if (openAlpha <= 0.004f) {
            return;
        }
        Component[] headers = {
                Component.translatable("ds_quickemotes.editor.combo_list"),
                Component.translatable("ds_quickemotes.editor.members"),
                Component.translatable("ds_quickemotes.editor.emotes")
        };
        int fill = WheelAnim.mulAlpha(WheelStyle.FILL, openAlpha);
        int border = WheelAnim.mulAlpha(WheelStyle.BORDER, openAlpha);
        int headerColor = WheelAnim.mulAlpha(WheelStyle.TEXT_DIM, openAlpha);

        for (int i = 0; i < 3; i++) {
            int left = columnLeft[i];
            int right = left + COLUMN_WIDTH;
            WheelStyle.panel(graphics, left, panelTop, right, panelBottom, fill, border);
            graphics.drawString(font, headers[i], left + PANEL_PADDING, panelTop + 5, headerColor, false);
            graphics.fill(left + PANEL_PADDING, panelTop + HEADER_HEIGHT, right - PANEL_PADDING, panelTop + HEADER_HEIGHT + 1,
                    WheelAnim.mulAlpha(WheelStyle.BORDER, openAlpha * 0.6f));
        }

        // 中栏预览框：名称行与成员区之间的矩形空缺
        if (previewVisible) {
            WheelStyle.panel(graphics, columnLeft[1] + PANEL_PADDING, previewTop,
                    columnLeft[1] + COLUMN_WIDTH - PANEL_PADDING, previewBottom, fill, border);
        }
    }

    private void drawComboList(final GuiGraphics graphics, final int mouseX, final int mouseY,
                               final float partialTick, final float openAlpha) {
        if (openAlpha <= 0.004f) {
            return;
        }
        int left = columnLeft[0] + PANEL_PADDING;
        int top = contentTop();
        int bottom = contentBottom();

        if (combos.isEmpty()) {
            graphics.drawString(font, Component.translatable("ds_quickemotes.editor.empty_list"),
                    left, top + 2, WheelAnim.mulAlpha(WheelStyle.TEXT_DIM, openAlpha), false);
            return;
        }

        boolean inside = overColumn(0, mouseX, mouseY);
        int rowY = top - (int) scroll;
        graphics.enableScissor(columnLeft[0] + 1, top, columnLeft[0] + COLUMN_WIDTH - 1, bottom);
        for (int i = 0; i < comboRows.size(); i++) {
            SimpleRow row = comboRows.get(i);
            row.setX(left);
            row.setY(rowY);
            row.setAlpha(openAlpha);
            row.render(graphics, inside ? mouseX : -1, inside ? mouseY : -1, partialTick);
            if (inside && row.isHovered()) {
                previewTarget = emotesOfCombo(combos.get(i));
            }
            rowY += ROW_HEIGHT;
        }
        graphics.disableScissor();
    }

    private void drawMembers(final GuiGraphics graphics, final int mouseX, final int mouseY,
                             final float partialTick, final float openAlpha) {
        if (openAlpha <= 0.004f) {
            return;
        }
        int left = columnLeft[1] + PANEL_PADDING;
        int dim = WheelAnim.mulAlpha(WheelStyle.TEXT_DIM, openAlpha);

        if (selected < 0 || selected >= combos.size()) {
            graphics.drawString(font, Component.translatable("ds_quickemotes.editor.select_hint"),
                    left, memberRowsTop, dim, false);
            return;
        }

        EmoteCombo combo = combos.get(selected);
        graphics.drawString(font, Component.translatable("ds_quickemotes.editor.member_count",
                        combo.emoteKeys().size(), MAX_MEMBERS),
                left, memberCountY, WheelAnim.mulAlpha(WheelStyle.TEXT, openAlpha), false);

        if (memberRows.isEmpty()) {
            graphics.drawString(font, Component.translatable("ds_quickemotes.editor.empty_members"),
                    left, memberRowsTop, dim, false);
            return;
        }

        boolean inside = overColumn(1, mouseX, mouseY);
        graphics.enableScissor(columnLeft[1] + 1, memberRowsTop,
                columnLeft[1] + COLUMN_WIDTH - 1, panelBottom - PANEL_PADDING);
        int rowY = memberRowsTop;
        for (int i = 0; i < memberRows.size(); i++) {
            SimpleRow row = memberRows.get(i);
            row.setX(left);
            row.setY(rowY);
            row.setAlpha(openAlpha);
            row.render(graphics, inside ? mouseX : -1, inside ? mouseY : -1, partialTick);
            if (inside && row.isHovered()) {
                if (row.getHoverHint() != null) {
                    tooltipHint = row.getHoverHint();
                }
                DragonEmote emote = DSEmoteBridge.findEmote(bodyEmotes, combo.emoteKeys().get(i));
                previewTarget = emote != null ? List.of(emote) : List.of();
            }
            rowY += ROW_HEIGHT;
        }
        graphics.disableScissor();
    }

    private void drawLibrary(final GuiGraphics graphics, final int mouseX, final int mouseY,
                             final float partialTick, final float openAlpha) {
        if (openAlpha <= 0.004f) {
            return;
        }
        int left = columnLeft[2] + PANEL_PADDING;
        int top = contentTop();
        int bottom = contentBottom();

        if (bodyEmotes.isEmpty()) {
            graphics.drawString(font, Component.translatable("ds_quickemotes.editor.no_body"),
                    left, top + 2, WheelAnim.mulAlpha(WheelStyle.TEXT_DIM, openAlpha), false);
            return;
        }
        if (libraryRows.isEmpty()) {
            graphics.drawString(font, Component.translatable("ds_quickemotes.editor.select_hint"),
                    left, top + 2, WheelAnim.mulAlpha(WheelStyle.TEXT_DIM, openAlpha), false);
            return;
        }

        boolean inside = overColumn(2, mouseX, mouseY);
        graphics.enableScissor(columnLeft[2] + 1, top, columnLeft[2] + COLUMN_WIDTH - 1, bottom);
        int rowY = top - (int) libraryScroll;
        for (int i = 0; i < libraryRows.size(); i++) {
            SimpleRow row = libraryRows.get(i);
            row.setX(left);
            row.setY(rowY);
            row.setAlpha(openAlpha);
            row.render(graphics, inside ? mouseX : -1, inside ? mouseY : -1, partialTick);
            if (inside && row.isHovered()) {
                if (row.getHoverHint() != null) {
                    tooltipHint = row.getHoverHint();
                }
                previewTarget = List.of(libraryEmotes.get(i));
            }
            rowY += ROW_HEIGHT;
        }
        graphics.disableScissor();
    }

    // ------------------------------------------------------------ 输入

    @Override
    public boolean mouseClicked(final double mouseX, final double mouseY, final int button) {
        // 点击输入框以外的地方 = 失去焦点
        if (nameBox != null && nameBox.isFocused() && !nameBox.isMouseOver(mouseX, mouseY)) {
            nameBox.setFocused(false);
        }

        // 底部按钮优先
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            // 点击会触发 rebuildRows 重建列表，命中后必须立即返回，避免并发修改
            if (overColumn(0, mouseX, mouseY)) {
                for (SimpleRow row : comboRows) {
                    if (row.mouseClicked(mouseX, mouseY, button)) {
                        return true;
                    }
                }
            } else if (overColumn(1, mouseX, mouseY)) {
                for (SimpleRow row : memberRows) {
                    if (row.mouseClicked(mouseX, mouseY, button)) {
                        return true;
                    }
                }
            } else if (overColumn(2, mouseX, mouseY)) {
                for (SimpleRow row : libraryRows) {
                    if (row.mouseClicked(mouseX, mouseY, button)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(final double mouseX, final double mouseY, final double scrollX, final double scrollY) {
        if (scrollY == 0) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        if (overColumn(0, mouseX, mouseY)) {
            float maxScroll = Math.max(0f, combos.size() * ROW_HEIGHT - contentHeight());
            scrollGoal = Mth.clamp(scrollGoal - (float) scrollY * 14f, 0f, maxScroll);
            return true;
        }
        if (overColumn(2, mouseX, mouseY)) {
            float maxScroll = Math.max(0f, libraryRows.size() * ROW_HEIGHT - contentHeight());
            libraryScrollGoal = Mth.clamp(libraryScrollGoal - (float) scrollY * 14f, 0f, maxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}
