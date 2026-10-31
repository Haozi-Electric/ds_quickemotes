package com.hoz.ds_quickemotes.combo;

import java.util.List;
import java.util.Objects;

public record EmoteCombo(String name, List<String> emotes) {
    public EmoteCombo {
        name = name == null ? "" : name;

        emotes = emotes == null ? List.of() : emotes.stream().filter(Objects::nonNull).toList();
    }

    public List<String> emoteKeys() {
        return emotes;
    }
}
