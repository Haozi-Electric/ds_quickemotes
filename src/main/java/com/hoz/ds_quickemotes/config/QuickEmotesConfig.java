package com.hoz.ds_quickemotes.config;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.TranslatableEnum;

public final class QuickEmotesConfig {
    public enum LabelStyle implements TranslatableEnum {
        /** 文字沿扇区径向书写（默认） */
        RADIAL,
        /** 横版悬浮：标签水平浮在轮盘外侧（取消扇区仍用径向文字） */
        FLOATING;

        @Override
        public Component getTranslatedName() {
            return Component.translatable("ds_quickemotes.configuration.labelStyle." + name());
        }
    }

    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue MAX_WHEEL_RADIUS;
    public static final ModConfigSpec.DoubleValue WHEEL_SIZE_MULTIPLIER;
    public static final ModConfigSpec.IntValue PAGE_SIZE;
    public static final ModConfigSpec.EnumValue<LabelStyle> LABEL_STYLE;
    public static final ModConfigSpec.BooleanValue PREVIEW_LOCK;
    /** 组合编辑器预览锁定（与轮盘的 PREVIEW_LOCK 独立） */
    public static final ModConfigSpec.BooleanValue EDITOR_PREVIEW_LOCK;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.comment("轮盘布局").translation("ds_quickemotes.configuration.wheel").push("wheel");
        MAX_WHEEL_RADIUS = builder
                .comment("轮盘最大半径（GUI 像素）")
                .translation("ds_quickemotes.configuration.wheel.maxRadius")
                .defineInRange("maxRadius", 100, 48, 160);
        WHEEL_SIZE_MULTIPLIER = builder
                .comment("大小倍率：实际半径 = min(可用半屏空间 × 倍率, 最大半径)")
                .translation("ds_quickemotes.configuration.wheel.sizeMultiplier")
                .defineInRange("sizeMultiplier", 1.0, 0.5, 1.5);
        PAGE_SIZE = builder
                .comment("每页表情数量（1~9），不含固定的「取消所有表情」扇区")
                .translation("ds_quickemotes.configuration.wheel.pageSize")
                .defineInRange("pageSize", 9, 1, 9);
        LABEL_STYLE = builder
                .comment("轮盘文字排布：RADIAL = 沿扇区径向；FLOATING = 横版悬浮于轮盘外侧")
                .translation("ds_quickemotes.configuration.wheel.labelStyle")
                .defineEnum("labelStyle", LabelStyle.RADIAL);
        PREVIEW_LOCK = builder
                .comment("预览锁定：开启后鼠标移出扇区仍保持最后的预览表情（悬停「取消所有表情」扇区可复位）")
                .translation("ds_quickemotes.configuration.wheel.previewLock")
                .define("previewLock", false);
        builder.pop();

        builder.comment("组合编辑器").translation("ds_quickemotes.configuration.editor").push("editor");
        EDITOR_PREVIEW_LOCK = builder
                .comment("编辑器预览锁定：开启后鼠标离开表情/组合仍保持最后的预览")
                .translation("ds_quickemotes.configuration.editor.previewLock")
                .define("previewLock", false);
        builder.pop();

        SPEC = builder.build();
    }

    private QuickEmotesConfig() { }
}
