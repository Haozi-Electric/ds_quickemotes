package com.hoz.ds_quickemotes.client.screen;

import by.dragonsurvivalteam.dragonsurvival.registry.dragon.body.emotes.DragonEmote;
import com.hoz.ds_quickemotes.bridge.DSEmoteBridge;
import com.hoz.ds_quickemotes.client.anim.SlideTween;
import com.hoz.ds_quickemotes.client.anim.WheelAnim;
import com.hoz.ds_quickemotes.client.preview.DragonPreview;
import com.hoz.ds_quickemotes.client.util.EmoteAttributeLines;
import com.hoz.ds_quickemotes.client.widget.FadingWidget;
import com.hoz.ds_quickemotes.client.widget.Hairline;
import com.hoz.ds_quickemotes.client.widget.SimpleButton;
import com.hoz.ds_quickemotes.client.widget.SimpleRow;
import com.hoz.ds_quickemotes.client.widget.SimpleToggle;
import com.hoz.ds_quickemotes.client.widget.VectorIcons;
import com.hoz.ds_quickemotes.client.widget.WheelStyle;
import com.hoz.ds_quickemotes.combo.EmoteCombo;
import com.hoz.ds_quickemotes.combo.EmoteComboStore;
import com.hoz.ds_quickemotes.config.QuickEmotesConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Util;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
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
    /** 输入框右侧的锁定按钮：宽度取中栏 1/3，与输入框的间隙同下方按钮组 */
    private static final int LOCK_BUTTON_WIDTH = COLUMN_WIDTH / 3;
    private static final int NAME_BOX_WIDTH = COLUMN_WIDTH - BOTTOM_BUTTON_GAP - LOCK_BUTTON_WIDTH;
    /** 成员面板 / 输入框 / 预览框之间的竖向间距 */
    private static final int STACK_GAP = 4;
    private static final int MEMBER_COUNT_HEIGHT = 12;
    private static final int SCROLLBAR_WIDTH = 3;
    private static final int SCROLLBAR_MIN_HEIGHT = 12;
    private static final int SCROLLBAR_THUMB = 0x80A0AEBC;
    private static final int SCROLLBAR_THUMB_ACTIVE = 0xD0D0DCE8;
    private static final int HOVER_HIGHLIGHT = 0x802A3440;
    private static final int SELECTED_HIGHLIGHT = 0xC02E4E68;
    /** 成员面板固定高度：标题 + 计数 + 4 行成员 + 内边距（保证 4 成员完整可见） */
    private static final int MEMBER_PANEL_HEIGHT = HEADER_HEIGHT + 2 + MEMBER_COUNT_HEIGHT
            + MAX_MEMBERS * ROW_HEIGHT + PANEL_PADDING;

    private static final int COLLAPSE_BUTTON_WIDTH = 10;
    private static final int COLLAPSE_BUTTON_HEIGHT = 24;
    private static final int THREE_COLUMNS_WIDTH = COLUMN_WIDTH * 3 + COLUMN_GAP * 2;
    private static final int TWO_COLUMNS_WIDTH = COLUMN_WIDTH * 2 + COLUMN_GAP;

    private final long openedAt = Util.getMillis();
    private long lastFrameMs;

    private Identifier speciesId;
    private List<EmoteCombo> combos = new ArrayList<>();
    private List<DragonEmote> bodyEmotes = List.of();
    private int selected = -1;

    private final int[] columnLeft = new int[3];
    private int panelTop;
    private int panelBottom;
    private int bottomY;
    /** 中栏纵向布局：成员面板（缩短）→ 名称输入框 → 龙模型预览框，底边与左右栏对齐 */
    private int memberPanelBottom;
    private int inputY;
    private int inputBottom;
    private int dragonTop;
    private int dragonBottom;
    private boolean previewVisible;
    private boolean leftCollapsed;
    private boolean rightCollapsed;
    private boolean columnsInitialized;
    
    private final List<SimpleRow> comboRows = new ArrayList<>();
    private final List<SimpleRow> memberRows = new ArrayList<>();
    private final List<SimpleRow> libraryRows = new ArrayList<>();
    /** 与 libraryRows 同序：悬停行对应的表情 */
    private final List<DragonEmote> libraryEmotes = new ArrayList<>();
    private final List<FadingWidget> hudWidgets = new ArrayList<>();
    /** 预览目标（下一帧生效；悬停组合/表情时更新，移出为站桩） */
    private List<DragonEmote> previewTarget = List.of();
    /** 预览区拖拽：左键旋转、右键平移（与轮盘同款） */
    private boolean draggingRotate;
    private boolean draggingPan;
    /** 预览区滚轮缩放（仅编辑器内、仅预览区内生效） */
    private float previewZoom = 1f;
    private SimpleButton createButton;
    private SimpleButton deleteButton;
    private SimpleButton cancelButton;
    private SimpleButton doneButton;
    private SimpleToggle previewLockToggle;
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
    private float frameDt;
    private final SlidingHighlight comboHover = new SlidingHighlight();
    private final SlidingHighlight comboSelected = new SlidingHighlight();
    private final SlidingHighlight memberHover = new SlidingHighlight();
    private final SlidingHighlight libraryHover = new SlidingHighlight();
    private boolean draggingComboScrollbar;
    private boolean draggingLibraryScrollbar;
    private int comboScrollbarGrab;
    private int libraryScrollbarGrab;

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

        panelTop = 44;
        panelBottom = panelTop + Math.max(90, Math.min(220, height - panelTop - 72));
        // 窗口过矮时底栏上提，保证按钮始终可点
        bottomY = Math.max(panelTop + 20, Math.min(panelBottom + 14, height - 22));

        // 中栏：成员面板缩短（仍完整容纳 4 成员），输入框随底边上移，空出的下方整块留给预览龙。
        // 成员面板 + 输入框 + 预览框的底边与左右栏对齐，整体组成一个矩形。
        memberPanelBottom = panelTop + MEMBER_PANEL_HEIGHT;
        inputY = memberPanelBottom + STACK_GAP;
        inputBottom = inputY + NAME_ROW_HEIGHT;
        dragonTop = inputBottom + STACK_GAP;
        dragonBottom = panelBottom;
        previewVisible = dragonBottom - dragonTop >= 20;

        if (!columnsInitialized) {
            columnsInitialized = true;
            if (QuickEmotesConfig.AUTO_COLLAPSE_COLUMNS.get()) {
                if (width < TWO_COLUMNS_WIDTH) {
                    leftCollapsed = true;
                    rightCollapsed = true;
                } else if (width < THREE_COLUMNS_WIDTH) {
                    rightCollapsed = true;
                }
            }
        }
        layoutColumns();

        createButton = new SimpleButton(0, 0, BOTTOM_BUTTON_WIDTH, 18,
                Component.translatable("ds_quickemotes.editor.new"), this::createCombo);
        deleteButton = new SimpleButton(0, 0, BOTTOM_BUTTON_WIDTH, 18,
                Component.translatable("ds_quickemotes.editor.delete"), this::deleteCombo);
        cancelButton = new SimpleButton(0, 0, BOTTOM_BUTTON_WIDTH, 18,
                Component.translatable("ds_quickemotes.editor.cancel"), this::onClose);
        doneButton = new SimpleButton(0, 0, BOTTOM_BUTTON_WIDTH, 18,
                Component.translatable("ds_quickemotes.editor.done"), this::commitAndClose);

        // 组合名输入框：EditBox 无边框时文字绘于控件原点（无内边距、无垂直居中），
        // 因此把控件本体挪到名称行文字应有的位置（水平内边距 6、垂直居中）
        nameBox = new EditBox(font, columnLeft[1] + 6, inputY + 5,
                NAME_BOX_WIDTH - 12, 13, Component.empty());
        nameBox.setBordered(false);
        nameBox.setMaxLength(48);
        nameBox.setTextColor(0xFFFFFFFF);
        nameBox.setTextColorUneditable(0xFF8A9098);
        nameBox.setResponder(this::onNameChanged);

        // 右侧 1/3：编辑器预览锁定（独立配置项，不影响轮盘预览）
        previewLockToggle = new SimpleToggle(
                columnLeft[1] + NAME_BOX_WIDTH + BOTTOM_BUTTON_GAP, inputY, LOCK_BUTTON_WIDTH,
                Component.translatable("ds_quickemotes.editor.lock_preview"),
                QuickEmotesConfig.EDITOR_PREVIEW_LOCK.get(),
                checked -> {
                    QuickEmotesConfig.EDITOR_PREVIEW_LOCK.set(checked);
                    QuickEmotesConfig.SPEC.save();
                });
        previewLockToggle.setTooltip(Tooltip.create(
                Component.translatable("ds_quickemotes.editor.lock_preview_tooltip")));

        addRenderableWidget(createButton);
        addRenderableWidget(deleteButton);
        addRenderableWidget(cancelButton);
        addRenderableWidget(doneButton);
        addRenderableWidget(nameBox);
        addRenderableWidget(previewLockToggle);

        hudWidgets.clear();
        hudWidgets.add(createButton);
        hudWidgets.add(deleteButton);
        hudWidgets.add(cancelButton);
        hudWidgets.add(doneButton);
        hudWidgets.add(previewLockToggle);

        layoutColumnWidgets();
        rebuildRows();
    }

    @Override
    public void removed() {
        // 未点击「完成」的编辑一律丢弃（取消 / Esc 同语义）
        DSEmoteBridge.restoreEmoteKeybinds();

        // 每次关闭界面都把预览的朝向/位置恢复默认，避免模型被拖到屏幕外后找不回来
        DragonPreview.resetView();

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
                row.setHoverArrow(SimpleRow.Arrow.RIGHT);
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
                row.setHoverArrow(SimpleRow.Arrow.LEFT);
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
        if ((column == 0 && leftCollapsed) || (column == 2 && rightCollapsed)) {
            return false;
        }
        // 中栏只到缩短后的成员面板底部（输入框与预览框不是列表区）
        int bottom = column == 1 ? Math.min(contentBottom(), memberPanelBottom - PANEL_PADDING) : contentBottom();
        return mouseX >= columnLeft[column] && mouseX < columnLeft[column] + COLUMN_WIDTH
                && mouseY >= contentTop() && mouseY < bottom;
    }

    /** 三栏面板区（含中栏成员列表与名称行，不含预览区）：龙模型交互在栏内一律不生效。 */
    private boolean inColumns(final double mouseX, final double mouseY) {
        for (int i = 0; i < 3; i++) {
            if ((i == 0 && leftCollapsed) || (i == 2 && rightCollapsed)) {
                continue;
            }
            int bottom = i == 1 ? inputBottom : panelBottom;
            if (mouseX >= columnLeft[i] && mouseX < columnLeft[i] + COLUMN_WIDTH
                    && mouseY >= panelTop && mouseY < bottom) {
                return true;
            }
        }
        return false;
    }

    /** 按折叠状态重新居中剩余栏位；折叠的栏位移出屏幕外，避免命中判定误触。 */
    private void layoutColumns() {
        int visible = 1 + (leftCollapsed ? 0 : 1) + (rightCollapsed ? 0 : 1);
        int group = visible * COLUMN_WIDTH + (visible - 1) * COLUMN_GAP;
        int x = (width - group) / 2;
        if (leftCollapsed) {
            columnLeft[0] = -10_000;
        } else {
            columnLeft[0] = x;
            x += COLUMN_WIDTH + COLUMN_GAP;
        }
        columnLeft[1] = x;
        x += COLUMN_WIDTH + COLUMN_GAP;
        columnLeft[2] = rightCollapsed ? -10_000 : x;
    }

    private void layoutColumnWidgets() {
        nameBox.setPosition(columnLeft[1] + 6, inputY + 5);
        previewLockToggle.setPosition(columnLeft[1] + NAME_BOX_WIDTH + BOTTOM_BUTTON_GAP, inputY);

        createButton.visible = !leftCollapsed;
        deleteButton.visible = !leftCollapsed;
        if (!leftCollapsed) {
            createButton.setPosition(columnLeft[0], bottomY);
            deleteButton.setPosition(columnLeft[0] + COLUMN_WIDTH - BOTTOM_BUTTON_WIDTH, bottomY);
        }

        int rightAnchor = rightCollapsed ? columnLeft[1] : columnLeft[2];
        cancelButton.setPosition(rightAnchor, bottomY);
        doneButton.setPosition(rightAnchor + COLUMN_WIDTH - BOTTOM_BUTTON_WIDTH, bottomY);
    }

    private boolean collapsible() {
        return width < THREE_COLUMNS_WIDTH;
    }

    private boolean showColumnToggles() {
        return collapsible() || leftCollapsed || rightCollapsed;
    }

    private int toggleTop() {
        return panelTop + (panelBottom - panelTop - COLLAPSE_BUTTON_HEIGHT) / 2;
    }

    private int leftToggleX() {
        return Mth.clamp(columnLeft[1] - COLLAPSE_BUTTON_WIDTH, 0, width - COLLAPSE_BUTTON_WIDTH);
    }

    private int rightToggleX() {
        return Mth.clamp(columnLeft[1] + COLUMN_WIDTH, 0, width - COLLAPSE_BUTTON_WIDTH);
    }

    private boolean insideToggle(final int x, final int y, final double mouseX, final double mouseY) {
        return mouseX >= x && mouseX < x + COLLAPSE_BUTTON_WIDTH
                && mouseY >= y && mouseY < y + COLLAPSE_BUTTON_HEIGHT;
    }

    private void drawColumnToggles(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY,
                                   final float openAlpha) {
        if (!showColumnToggles()) {
            return;
        }
        int top = toggleTop();
        int leftX = leftToggleX();
        int rightX = rightToggleX();
        boolean leftHover = insideToggle(leftX, top, mouseX, mouseY);
        boolean rightHover = insideToggle(rightX, top, mouseX, mouseY);

        if (leftHover) {
            graphics.fill(leftX, top, leftX + COLLAPSE_BUTTON_WIDTH, top + COLLAPSE_BUTTON_HEIGHT,
                    WheelAnim.mulAlpha(HOVER_HIGHLIGHT, openAlpha));
        }
        if (rightHover) {
            graphics.fill(rightX, top, rightX + COLLAPSE_BUTTON_WIDTH, top + COLLAPSE_BUTTON_HEIGHT,
                    WheelAnim.mulAlpha(HOVER_HIGHLIGHT, openAlpha));
        }

        int arrowY = top + (COLLAPSE_BUTTON_HEIGHT - 8) / 2;
        VectorIcons.triangle(graphics, leftX + (COLLAPSE_BUTTON_WIDTH - 4) / 2, arrowY, 4, 8,
                !leftCollapsed, WheelAnim.mulAlpha(leftHover ? 0xFFFFFFFF : 0xFFB8C4CE, openAlpha));
        VectorIcons.triangle(graphics, rightX + (COLLAPSE_BUTTON_WIDTH - 4) / 2, arrowY, 4, 8,
                rightCollapsed, WheelAnim.mulAlpha(rightHover ? 0xFFFFFFFF : 0xFFB8C4CE, openAlpha));
    }

    private int rowWidth() {
        return COLUMN_WIDTH - PANEL_PADDING * 2;
    }

    private int hoverIndex(final int top, final int bottom, final int count, final float scroll,
                           final double mouseX, final double mouseY, final int left) {
        if (mouseX < left || mouseX >= left + rowWidth() || mouseY < top || mouseY >= bottom) {
            return -1;
        }
        int index = (int) ((mouseY - top + (int) scroll) / ROW_HEIGHT);
        return index >= 0 && index < count ? index : -1;
    }

    private int scrollbarHitLeft(final int column) {
        return columnLeft[column] + COLUMN_WIDTH - PANEL_PADDING;
    }

    private int scrollbarX(final int column) {
        return scrollbarHitLeft(column) + 1;
    }

    private int scrollbarCount(final int column) {
        return column == 0 ? combos.size() : libraryRows.size();
    }

    private boolean inScrollbar(final int column, final double mouseX, final double mouseY) {
        return mouseX >= scrollbarHitLeft(column) && mouseX < scrollbarHitLeft(column) + PANEL_PADDING - 1
                && mouseY >= contentTop() && mouseY < contentBottom();
    }

    private int scrollbarThumbHeight(final int content) {
        int view = contentHeight();
        return content <= view ? 0 : Math.max(SCROLLBAR_MIN_HEIGHT, Math.round(view * (float) view / content));
    }

    private int scrollbarThumbY(final int top, final int thumbHeight, final int content, final float scroll) {
        return Math.round(scrollbarThumbYFloat(top, thumbHeight, content, scroll));
    }

    private float scrollbarThumbYFloat(final int top, final int thumbHeight, final int content, final float scroll) {
        int view = contentHeight();
        float max = Math.max(1f, content - view);
        return top + (view - thumbHeight) * Mth.clamp(scroll / max, 0f, 1f);
    }

    private void drawScrollbar(final GuiGraphicsExtractor graphics, final int column, final int count,
                               final float scroll, final int mouseX, final int mouseY, final float openAlpha) {
        int content = count * ROW_HEIGHT;
        int thumbHeight = scrollbarThumbHeight(content);
        if (thumbHeight <= 0) {
            return;
        }
        int x = scrollbarX(column);
        float thumbY = scrollbarThumbYFloat(contentTop(), thumbHeight, content, scroll);
        boolean active = inScrollbar(column, mouseX, mouseY)
                || (column == 0 ? draggingComboScrollbar : draggingLibraryScrollbar);
        Hairline.fill(graphics, x, thumbY, SCROLLBAR_WIDTH, thumbHeight,
                WheelAnim.mulAlpha(active ? SCROLLBAR_THUMB_ACTIVE : SCROLLBAR_THUMB, openAlpha));
        if (active) {
            Hairline.border(graphics, x, Math.round(thumbY), SCROLLBAR_WIDTH, thumbHeight,
                    WheelAnim.mulAlpha(WheelStyle.BORDER, openAlpha));
        }
    }

    private boolean handleScrollbarClick(final int column, final double mouseX, final double mouseY) {
        if ((column == 0 && leftCollapsed) || (column == 2 && rightCollapsed)) {
            return false;
        }
        if (!inScrollbar(column, mouseX, mouseY)) {
            return false;
        }
        int count = scrollbarCount(column);
        int content = count * ROW_HEIGHT;
        int thumbHeight = scrollbarThumbHeight(content);
        if (thumbHeight <= 0) {
            return false;
        }
        float current = column == 0 ? scroll : libraryScroll;
        int thumbY = scrollbarThumbY(contentTop(), thumbHeight, content, current);
        if (mouseY >= thumbY && mouseY < thumbY + thumbHeight) {
            if (column == 0) {
                draggingComboScrollbar = true;
                comboScrollbarGrab = (int) mouseY - thumbY;
            } else {
                draggingLibraryScrollbar = true;
                libraryScrollbarGrab = (int) mouseY - thumbY;
            }
            return true;
        }
        float max = Math.max(0f, content - contentHeight());
        float next = mouseY < thumbY
                ? Mth.clamp(current - contentHeight(), 0f, max)
                : Mth.clamp(current + contentHeight(), 0f, max);
        if (column == 0) {
            scrollGoal = next;
        } else {
            libraryScrollGoal = next;
        }
        return true;
    }

    private void dragScrollbar(final int column, final double mouseY) {
        int count = scrollbarCount(column);
        int content = count * ROW_HEIGHT;
        int thumbHeight = scrollbarThumbHeight(content);
        if (thumbHeight <= 0) {
            return;
        }
        int view = contentHeight();
        int grab = column == 0 ? comboScrollbarGrab : libraryScrollbarGrab;
        int thumbY = (int) mouseY - grab;
        int span = view - thumbHeight;
        float progress = span <= 0 ? 0f : Mth.clamp((thumbY - contentTop()) / (float) span, 0f, 1f);
        float next = progress * Math.max(0f, content - view);
        if (column == 0) {
            scroll = next;
            scrollGoal = next;
        } else {
            libraryScroll = next;
            libraryScrollGoal = next;
        }
    }

    private static final class SlidingHighlight {
        private final SlideTween slide = new SlideTween();
        private boolean positioned;
        private float alpha;
        private float targetAlpha;

        private void setTarget(final int index, final boolean visible) {
            if (index >= 0) {
                if (positioned) {
                    slide.to(index, 200f);
                } else {
                    slide.snap(index);
                    positioned = true;
                }
            }
            targetAlpha = visible && index >= 0 ? 1f : 0f;
        }

        private void reset() {
            slide.snap(0f);
            positioned = false;
            alpha = 0f;
            targetAlpha = 0f;
        }

        private void update(final float dt) {
            slide.update(dt);
            alpha = WheelAnim.smooth(alpha, targetAlpha, 90f, dt);
        }

        private void draw(final GuiGraphicsExtractor graphics, final int x, final int top, final float scroll,
                          final int rowHeight, final int width, final int fillColor, final boolean bar,
                          final float openAlpha) {
            if (alpha <= 0.004f || !positioned) {
                return;
            }
            float y = top + slide.value() * rowHeight - scroll;
            Hairline.fill(graphics, x, y, width, rowHeight,
                    WheelAnim.mulAlpha(fillColor, openAlpha * alpha));
            if (bar) {
                Hairline.fill(graphics, x, y, 2, rowHeight,
                        WheelAnim.mulAlpha(WheelStyle.ACCENT, openAlpha * alpha));
            }
        }
    }

    // ------------------------------------------------------------ 渲染

    @Override
    public void extractBackground(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float partialTick) {
        // 程序化暗色底：世界隐约可见，与轮盘的简约风格一致
        graphics.fill(0, 0, width, height, 0xD0090A0E);
    }

    @Override
    public void extractRenderState(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY, final float partialTick) {
        long now = Util.getMillis();
        float dt = lastFrameMs == 0L ? 0f : Mth.clamp(now - lastFrameMs, 0L, (long) WheelAnim.MAX_FRAME_MS);
        lastFrameMs = now;
        frameDt = dt;
        float openAlpha = WheelAnim.easeOutCubic(Mth.clamp((now - openedAt) / WheelAnim.OPEN_MS, 0f, 1f));
        scroll = WheelAnim.smooth(scroll, scrollGoal, 60f, dt);
        libraryScroll = WheelAnim.smooth(libraryScroll, libraryScrollGoal, 60f, dt);

        // 开放式预览：先画龙（DragonPreview 内部做深度清理），之后再画的 UI 全部覆盖在模型之上
        renderPreview(graphics, minecraft.player, partialTick, openAlpha);
        List<DragonEmote> previousPreview = previewTarget;
        previewTarget = List.of();

        for (FadingWidget widget : hudWidgets) {
            widget.setAlpha(openAlpha);
        }

        if (openAlpha > 0.004f) {
            graphics.centeredText(font, title, width / 2, panelTop - 20,
                    WheelAnim.mulAlpha(0xFFFFFF, openAlpha));
        }

        tooltipHint = null;
        drawPanels(graphics, openAlpha);
        drawComboList(graphics, mouseX, mouseY, partialTick, openAlpha);
        drawMembers(graphics, mouseX, mouseY, partialTick, openAlpha);
        drawLibrary(graphics, mouseX, mouseY, partialTick, openAlpha);

        // 编辑器预览锁定：没有悬停行时沿用上一帧的目标；关闭时回到站桩
        if (previewTarget.isEmpty() && QuickEmotesConfig.EDITOR_PREVIEW_LOCK.get()) {
            previewTarget = previousPreview;
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        drawColumnToggles(graphics, mouseX, mouseY, openAlpha);

        // 原版硬跟随 tooltip（直接按鼠标位置绘制，无延迟/滑动动画；多行用 List）
        if (tooltipHint != null) {
            graphics.setTooltipForNextFrame(font, tooltipHint, Optional.empty(), mouseX, mouseY);
        }
    }

    /** 中栏名称框下方预览框内的龙（复用轮盘的 DragonPreview；空间不足时整块隐藏） */
    private void renderPreview(final GuiGraphicsExtractor graphics, final Player player,
                               final float partialTick, final float openAlpha) {
        if (player == null || !previewVisible) {
            return;
        }

        int top = dragonTop;
        int bottom = dragonBottom;
        int areaHeight = bottom - top;
        if (areaHeight < 20) {
            return;
        }

        // 与轮盘预览同款：1.21.1 的尺寸公式，再乘区域内的滚轮缩放系数
        float scale = Mth.clamp(areaHeight / 3.4f, 12f, 40f) * previewZoom * (0.9f + 0.1f * openAlpha);
        int anchorY = bottom - 4;
        DragonPreview.setTarget(player, previewTarget);
        DragonPreview.render(graphics, player, partialTick,
                columnLeft[1], top, columnLeft[1] + COLUMN_WIDTH, bottom,
                anchorY, scale);
    }

    /** 组合 → 预览用的表情列表（跳过失效/重复项，顺序与轮盘实际应用一致：组合成员自上而下） */
    private List<DragonEmote> emotesOfCombo(final EmoteCombo combo) {
        List<DragonEmote> emotes = new ArrayList<>(combo.emoteKeys().size());
        for (String key : combo.emoteKeys()) {
            DragonEmote emote = DSEmoteBridge.findEmote(bodyEmotes, key);
            if (emote != null && !emotes.contains(emote)) {
                emotes.add(emote);
            }
        }
        return emotes;
    }

    private void drawPanels(final GuiGraphicsExtractor graphics, final float openAlpha) {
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
            if ((i == 0 && leftCollapsed) || (i == 2 && rightCollapsed)) {
                continue;
            }
            int left = columnLeft[i];
            int right = left + COLUMN_WIDTH;
            // 中栏成员面板缩短：输入框与预览框占用其下方空间
            int columnBottom = i == 1 ? memberPanelBottom : panelBottom;
            WheelStyle.panel(graphics, left, panelTop, right, columnBottom, fill, border);
            graphics.text(font, headers[i], left + PANEL_PADDING, panelTop + 5, headerColor, false);
            Hairline.hLine(graphics, left + PANEL_PADDING, panelTop + HEADER_HEIGHT, right - PANEL_PADDING,
                    WheelAnim.mulAlpha(WheelStyle.BORDER, openAlpha));
        }

        if (selected >= 0 && selected < combos.size()) {
            // 输入框占中栏左侧 2/3，右侧 1/3 是锁定按钮
            WheelStyle.panel(graphics, columnLeft[1], inputY, columnLeft[1] + NAME_BOX_WIDTH, inputBottom, fill, border);
        }
        // 预览龙为开放式：不画边框、不裁剪，UI 在其后绘制覆盖模型
    }

    private void drawComboList(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY,
                               final float partialTick, final float openAlpha) {
        if (openAlpha <= 0.004f) {
            return;
        }
        if (leftCollapsed) {
            comboHover.reset();
            comboSelected.reset();
            return;
        }
        int left = columnLeft[0] + PANEL_PADDING;
        int top = contentTop();
        int bottom = contentBottom();

        if (combos.isEmpty()) {
            comboHover.reset();
            comboSelected.reset();
            graphics.text(font, Component.translatable("ds_quickemotes.editor.empty_list"),
                    left, top + 2, WheelAnim.mulAlpha(WheelStyle.TEXT_DIM, openAlpha), false);
            return;
        }

        boolean inside = overColumn(0, mouseX, mouseY);
        int hovered = hoverIndex(top, bottom, comboRows.size(), scroll, mouseX, mouseY, left);
        comboHover.setTarget(hovered, hovered >= 0);
        comboHover.update(frameDt);
        comboSelected.setTarget(selected, selected >= 0);
        comboSelected.update(frameDt);

        int rowY = top - (int) scroll;
        graphics.enableScissor(columnLeft[0] + 1, top, columnLeft[0] + COLUMN_WIDTH - 1, bottom);
        comboHover.draw(graphics, left, top, scroll, ROW_HEIGHT, rowWidth(), HOVER_HIGHLIGHT, false, openAlpha);
        comboSelected.draw(graphics, left, top, scroll, ROW_HEIGHT, rowWidth(), SELECTED_HIGHLIGHT, true, openAlpha);
        for (int i = 0; i < comboRows.size(); i++) {
            SimpleRow row = comboRows.get(i);
            row.setX(left);
            row.setY(rowY);
            row.setAlpha(openAlpha);
            row.extractRenderState(graphics, inside ? mouseX : -1, inside ? mouseY : -1, partialTick);
            if (inside && row.isHovered()) {
                previewTarget = emotesOfCombo(combos.get(i));
            }
            rowY += ROW_HEIGHT;
        }
        graphics.disableScissor();
        drawScrollbar(graphics, 0, combos.size(), scroll, mouseX, mouseY, openAlpha);
    }

    private void drawMembers(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY,
                             final float partialTick, final float openAlpha) {
        if (openAlpha <= 0.004f) {
            return;
        }
        int left = columnLeft[1] + PANEL_PADDING;
        int dim = WheelAnim.mulAlpha(WheelStyle.TEXT_DIM, openAlpha);
        int countY = contentTop();
        int rowsTop = countY + MEMBER_COUNT_HEIGHT;

        if (selected < 0 || selected >= combos.size()) {
            memberHover.reset();
            graphics.text(font, Component.translatable("ds_quickemotes.editor.select_hint"),
                    left, rowsTop, dim, false);
            return;
        }

        EmoteCombo combo = combos.get(selected);
        graphics.text(font, Component.translatable("ds_quickemotes.editor.member_count",
                        combo.emoteKeys().size(), MAX_MEMBERS),
                left, countY, WheelAnim.mulAlpha(WheelStyle.TEXT, openAlpha), false);

        if (memberRows.isEmpty()) {
            memberHover.reset();
            graphics.text(font, Component.translatable("ds_quickemotes.editor.empty_members"),
                    left, rowsTop, dim, false);
            return;
        }

        boolean inside = overColumn(1, mouseX, mouseY);
        int bottom = memberPanelBottom - PANEL_PADDING;
        int hovered = hoverIndex(rowsTop, bottom, memberRows.size(), 0f, mouseX, mouseY, left);
        memberHover.setTarget(hovered, hovered >= 0);
        memberHover.update(frameDt);

        graphics.enableScissor(columnLeft[1] + 1, rowsTop,
                columnLeft[1] + COLUMN_WIDTH - 1, bottom);
        memberHover.draw(graphics, left, rowsTop, 0f, ROW_HEIGHT, rowWidth(), HOVER_HIGHLIGHT, false, openAlpha);
        int rowY = rowsTop;
        for (int i = 0; i < memberRows.size(); i++) {
            SimpleRow row = memberRows.get(i);
            row.setX(left);
            row.setY(rowY);
            row.setAlpha(openAlpha);
            row.extractRenderState(graphics, inside ? mouseX : -1, inside ? mouseY : -1, partialTick);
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

    private void drawLibrary(final GuiGraphicsExtractor graphics, final int mouseX, final int mouseY,
                             final float partialTick, final float openAlpha) {
        if (openAlpha <= 0.004f) {
            return;
        }
        if (rightCollapsed) {
            libraryHover.reset();
            return;
        }
        int left = columnLeft[2] + PANEL_PADDING;
        int top = contentTop();
        int bottom = contentBottom();

        if (bodyEmotes.isEmpty()) {
            libraryHover.reset();
            graphics.text(font, Component.translatable("ds_quickemotes.editor.no_body"),
                    left, top + 2, WheelAnim.mulAlpha(WheelStyle.TEXT_DIM, openAlpha), false);
            return;
        }
        if (libraryRows.isEmpty()) {
            libraryHover.reset();
            graphics.text(font, Component.translatable("ds_quickemotes.editor.select_hint"),
                    left, top + 2, WheelAnim.mulAlpha(WheelStyle.TEXT_DIM, openAlpha), false);
            return;
        }

        boolean inside = overColumn(2, mouseX, mouseY);
        int hovered = hoverIndex(top, bottom, libraryRows.size(), libraryScroll, mouseX, mouseY, left);
        libraryHover.setTarget(hovered, hovered >= 0);
        libraryHover.update(frameDt);

        graphics.enableScissor(columnLeft[2] + 1, top, columnLeft[2] + COLUMN_WIDTH - 1, bottom);
        libraryHover.draw(graphics, left, top, libraryScroll, ROW_HEIGHT, rowWidth(), HOVER_HIGHLIGHT, false, openAlpha);
        int rowY = top - (int) libraryScroll;
        for (int i = 0; i < libraryRows.size(); i++) {
            SimpleRow row = libraryRows.get(i);
            row.setX(left);
            row.setY(rowY);
            row.setAlpha(openAlpha);
            row.extractRenderState(graphics, inside ? mouseX : -1, inside ? mouseY : -1, partialTick);
            if (inside && row.isHovered()) {
                if (row.getHoverHint() != null) {
                    tooltipHint = row.getHoverHint();
                }
                previewTarget = List.of(libraryEmotes.get(i));
            }
            rowY += ROW_HEIGHT;
        }
        graphics.disableScissor();
        drawScrollbar(graphics, 2, libraryRows.size(), libraryScroll, mouseX, mouseY, openAlpha);
    }

    // ------------------------------------------------------------ 输入

    @Override
    public boolean mouseClicked(final MouseButtonEvent event, final boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        // 点击输入框以外的地方 = 失去焦点（必须清屏幕级焦点：容器对"同一对象"重复 setFocused 会直接跳过）
        if (nameBox != null && getFocused() == nameBox && !nameBox.isMouseOver(mouseX, mouseY)) {
            setFocused(null);
        }

        // 折叠/展开按钮（栏间空隙处；极窄时可能压在控件上，优先响应）
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && showColumnToggles()) {
            int top = toggleTop();
            if (insideToggle(leftToggleX(), top, mouseX, mouseY)) {
                leftCollapsed = !leftCollapsed;
                layoutColumns();
                layoutColumnWidgets();
                return true;
            }
            if (insideToggle(rightToggleX(), top, mouseX, mouseY)) {
                rightCollapsed = !rightCollapsed;
                layoutColumns();
                layoutColumnWidgets();
                return true;
            }
        }

        // 底部按钮优先
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }

        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (handleScrollbarClick(0, mouseX, mouseY) || handleScrollbarClick(2, mouseX, mouseY)) {
                return true;
            }
            if (overColumn(0, mouseX, mouseY)) {
                for (SimpleRow row : comboRows) {
                    if (row.mouseClicked(event, doubleClick)) {
                        return true;
                    }
                }
            } else if (overColumn(1, mouseX, mouseY)) {
                for (SimpleRow row : memberRows) {
                    if (row.mouseClicked(event, doubleClick)) {
                        return true;
                    }
                }
            } else if (overColumn(2, mouseX, mouseY)) {
                for (SimpleRow row : libraryRows) {
                    if (row.mouseClicked(event, doubleClick)) {
                        return true;
                    }
                }
            }
        }

        // 最低优先级：栏外按下时左键旋转、右键平移；拖拽过程中可经过三栏
        if (previewVisible
                && (button == GLFW.GLFW_MOUSE_BUTTON_LEFT || button == GLFW.GLFW_MOUSE_BUTTON_RIGHT)
                && !inColumns(mouseX, mouseY)) {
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
    public boolean mouseDragged(final MouseButtonEvent event, final double dragX, final double dragY) {
        int button = event.button();
        if (draggingComboScrollbar) {
            dragScrollbar(0, event.y());
            return true;
        }
        if (draggingLibraryScrollbar) {
            dragScrollbar(2, event.y());
            return true;
        }
        if (draggingRotate && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            // 预览区内左键拖拽 = 旋转（与轮盘相同灵敏度）
            DragonPreview.addRotation((float) (-dragX / 5.0), (float) (-dragY / 5.0));
            return true;
        }
        if (draggingPan && button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            // 右键拖拽 = 平移（不限制边界，可拖到屏幕任意位置）
            DragonPreview.addPan(dragX, dragY);
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(final MouseButtonEvent event) {
        int button = event.button();
        if (draggingComboScrollbar || draggingLibraryScrollbar) {
            draggingComboScrollbar = false;
            draggingLibraryScrollbar = false;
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
        return super.mouseReleased(event);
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
        // 滚轮按位置生效：栏外缩放预览；栏内不碰龙模型
        if (previewVisible && !inColumns(mouseX, mouseY)) {
            previewZoom = Mth.clamp((float) (previewZoom * Math.pow(1.1, scrollY)), 0.5f, 2.5f);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }
}
