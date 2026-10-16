package com.hoz.ds_quickemotes.combo;

import java.util.List;

/**
 * 一个自定义表情组合：名称 + 组内表情 key 列表。
 * key 引用 DragonEmote.key()（translationOverride 优先、回退 animationKey），
 * 使用时对照当前身体的表情集解析，解析不到的项会被忽略。
 */
public record EmoteCombo(String name, List<String> emotes) {
    public EmoteCombo {
        name = name == null ? "" : name;
        emotes = emotes == null ? List.of() : List.copyOf(emotes);
    }

    public List<String> emoteKeys() {
        return emotes;
    }
}
