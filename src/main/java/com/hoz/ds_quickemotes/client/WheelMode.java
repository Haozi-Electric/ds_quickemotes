package com.hoz.ds_quickemotes.client;

import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.TranslatableEnum;

public enum WheelMode implements TranslatableEnum {
    QUICK,

    FULL;

    @Override
    public Component getTranslatedName() {
        return Component.translatable("ds_quickemotes.configuration.wheelMode." + name());
    }
}