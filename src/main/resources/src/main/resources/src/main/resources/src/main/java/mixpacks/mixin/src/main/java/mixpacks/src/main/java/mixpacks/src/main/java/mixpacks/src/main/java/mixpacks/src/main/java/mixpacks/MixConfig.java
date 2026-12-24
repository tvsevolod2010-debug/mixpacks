package mixpacks;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resource.ResourcePack;

/** Выбор игрока: категория -> имя пака. */
public final class MixConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE =
            FabricLoader.getInstance().getConfigDir().resolve("mixpacks.json");
    private static Map<String, String> selected;

    private MixConfig() {}

    public static synchronized Map<String, String> get() {
        if (selected == null) {
            selected = new HashMap<>();
            if (Files.exists(FILE)) {
                try {
                    Map<String, String> loaded = GSON.fromJson(Files.readString(FILE),
                            new TypeToken<Map<String, String>>() {}.getType());
                    if (loaded != null) selected.putAll(loaded);
                } catch (Exception e) {
                    MixPacksClient.LOG.error("Не удалось прочитать настройки", e);
                }
            }
        }
        return new HashMap<>(selected);
    }

    public static synchronized void save(Map<String, String> value) {
        selected = new HashMap<>(value);
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(selected));
        } catch (Exception e) {
            MixPacksClient.LOG.error("Не удалось сохранить настройки", e);
        }
    }

    public static List<ResourcePack> buildPacks() {
        List<ResourcePack> result = new ArrayList<>();
        try {
            PackLibrary.scan();
            Map<String, String> choice = get();
            for (Category category : Category.ALL) {
                String name = choice.get(category.id());
                PackLibrary.Pack pack = name == null ? null : PackLibrary.get(name);
                if (pack != null) {
                    result.add(new MixPack(category.id(), PackLibrary.collect(category, pack)));
                }
            }
        } catch (Exception e) {
            MixPacksClient.LOG.error("Не удалось собрать паки", e);
        }
        return result;
    }
}
