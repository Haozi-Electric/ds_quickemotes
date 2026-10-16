package com.hoz.ds_quickemotes.combo;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;
import com.hoz.ds_quickemotes.DragonSurvivalQuickEmotes;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 自定义组合的本地存储：按龙种（speciesId）分文件，
 * 位于 &lt;gamedir&gt;/ds_quickemotes/emote_combos/&lt;namespace&gt;/&lt;path&gt;.json。
 * 读取失败或文件缺失时回退为空列表。
 */
public final class EmoteComboStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String ROOT = "ds_quickemotes/emote_combos";
    private static final Map<ResourceLocation, List<EmoteCombo>> CACHE = new HashMap<>();

    private EmoteComboStore() { }

    /** 当前缓存的组合列表（首次访问从磁盘加载）；返回的列表可变，改完后调用 {@link #save} */
    public static List<EmoteCombo> getCombos(final ResourceLocation speciesId) {
        return CACHE.computeIfAbsent(speciesId, EmoteComboStore::load);
    }

    /** 替换缓存（M5 编辑器保存时使用），随后调用 {@link #save} 落盘 */
    public static void setCombos(final ResourceLocation speciesId, final List<EmoteCombo> combos) {
        CACHE.put(speciesId, new ArrayList<>(combos));
    }

    public static void save(final ResourceLocation speciesId) {
        List<EmoteCombo> combos = CACHE.get(speciesId);
        if (combos == null) {
            return;
        }

        Path file = fileFor(speciesId);
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(file)) {
                GSON.toJson(new ComboFile(combos), writer);
            }
        } catch (IOException exception) {
            DragonSurvivalQuickEmotes.LOGGER.error("无法写入表情组合文件 [{}]", file, exception);
        }
    }

    private static List<EmoteCombo> load(final ResourceLocation speciesId) {
        Path file = fileFor(speciesId);

        if (!Files.exists(file)) {
            return new ArrayList<>();
        }

        try (Reader reader = Files.newBufferedReader(file)) {
            ComboFile parsed = GSON.fromJson(reader, ComboFile.class);
            return parsed != null && parsed.combos != null ? new ArrayList<>(parsed.combos) : new ArrayList<>();
        } catch (IOException | JsonSyntaxException exception) {
            DragonSurvivalQuickEmotes.LOGGER.warn("表情组合文件读取失败 [{}]，按空列表处理", file, exception);
            return new ArrayList<>();
        }
    }

    private static Path fileFor(final ResourceLocation speciesId) {
        return FMLPaths.GAMEDIR.get().resolve(ROOT)
                .resolve(speciesId.getNamespace())
                .resolve(speciesId.getPath() + ".json");
    }

    private record ComboFile(List<EmoteCombo> combos) { }
}
