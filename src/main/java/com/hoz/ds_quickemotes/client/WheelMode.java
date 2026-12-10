package com.hoz.ds_quickemotes.client;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.TranslatableEnum;

public enum WheelMode implements TranslatableEnum {
    /** 快捷轮盘：自定义表情组合 */
    QUICK,
    /** 完整轮盘：龙生原版全部表情 */
    FULL;

    @Override
    public Component getTranslatedName() {
        return Component.translatable("ds_quickemotes.configuration.wheelMode." + name());
    }
}
