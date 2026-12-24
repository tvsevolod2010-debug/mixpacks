package mixpacks;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;

/** Читает все паки из папки resourcepacks. */
public final class PackLibrary {
    public record Pack(String name, long modified, Map<String, Path> files) {}

    private static final int FORMAT = 46; // 1.21.4
    private static final Map<String, Pack> PACKS = new TreeMap<>();
    // Общие модели не трогаем, иначе один пак изменит все предметы
    private static final Set<String> SHARED = Set.of(
            "minecraft/models/item/generated.json",
            "minecraft/models/item/handheld.json",
            "minecraft/models/item/handheld_rod.json",
            "minecraft/models/item/handheld_mace.json");

    private PackLibrary() {}

    public static Path folder() {
        return FabricLoader.getInstance().getGameDir().resolve("resourcepacks");
    }

    public static synchronized List<Pack> all() {
        return new ArrayList<>(PACKS.values());
    }

    public static synchronized Pack get(String name) {
        return PACKS.get(name);
    }

    public static synchronized void scan() {
        if (!Files.isDirectory(folder())) return;
        List<Path> found;
        try (Stream<Path> s = Files.list(folder())) {
            found = s.toList();
        } catch (IOException e) {
            MixPacksClient.LOG.error("Не удалось прочитать resourcepacks", e);
            return;
        }
        Set<String> names = new HashSet<>();
        for (Path path : found) {
            String name = path.getFileName().toString();
            boolean dir = Files.isDirectory(path);
            if (!dir && !name.toLowerCase(Locale.ROOT).endsWith(".zip")) continue;
            names.add(name);
            try {
                long modified = Files.getLastModifiedTime(path).toMillis();
                Pack old = PACKS.get(name);
                if (old != null && old.modified() == modified) continue;
                Path root = dir ? path
                        : FileSystems.newFileSystem(path, (ClassLoader) null).getPath("/");
                PACKS.put(name, new Pack(name, modified, index(findRoot(root))));
            } catch (Exception e) {
                MixPacksClient.LOG.warn("Пак {} пропущен: {}", name, e.toString());
            }
        }
        PACKS.keySet().retainAll(names);
    }

    // Иногда пак лежит в архиве внутри ещё одной папки
    private static Path findRoot(Path root) throws IOException {
        if (Files.isDirectory(root.resolve("assets"))) return root;
        try (Stream<Path> s = Files.list(root)) {
            return s.filter(p -> Files.isDirectory(p.resolve("assets"))).findFirst().orElse(root);
        }
    }

    private static Map<String, Path> index(Path root) throws IOException {
        Map<String, Path> files = new HashMap<>();
        addAssets(root.resolve("assets"), files);
        for (String overlay : overlays(root)) {
            addAssets(root.resolve(overlay).resolve("assets"), files);
        }
        // Старый путь брони (до 1.21.2) -> новый
        String oldDir = "minecraft/textures/models/armor/";
        String newDir = "minecraft/textures/entity/equipment/";
        for (Map.Entry<String, Path> e : new ArrayList<>(files.entrySet())) {
            String key = e.getKey();
            if (!key.startsWith(oldDir)) continue;
            String file = key.substring(oldDir.length());
            if (file.endsWith("_layer_1.png")) {
                files.putIfAbsent(newDir + "humanoid/" + file.replace("_layer_1", ""), e.getValue());
            } else if (file.endsWith("_layer_2.png")) {
                files.putIfAbsent(newDir + "humanoid_leggings/" + file.replace("_layer_2", ""), e.getValue());
            }
        }
        return files;
    }

    private static void addAssets(Path assets, Map<String, Path> files) throws IOException {
        if (!Files.isDirectory(assets)) return;
        try (Stream<Path> s = Files.walk(assets)) {
            s.filter(Files::isRegularFile).forEach(p ->
                    files.put(assets.relativize(p).toString().replace('\\', '/'), p));
        }
    }

    private static List<String> overlays(Path root) {
        List<String> result = new ArrayList<>();
        Path meta = root.resolve("pack.mcmeta");
        if (!Files.exists(meta)) return result;
        try {
            JsonObject json = JsonParser.parseString(Files.readString(meta)).getAsJsonObject();
            if (!json.has("overlays")) return result;
            for (JsonElement el : json.getAsJsonObject("overlays").getAsJsonArray("entries")) {
                JsonObject o = el.getAsJsonObject();
                if (supports(o.get("formats"))) result.add(o.get("directory").getAsString());
            }
        } catch (Exception e) {
            MixPacksClient.LOG.warn("Ошибка в pack.mcmeta: {}", e.toString());
        }
        return result;
    }

    private static boolean supports(JsonElement f) {
        if (f == null) return false;
        if (f.isJsonPrimitive()) return f.getAsInt() == FORMAT;
        if (f.isJsonArray()) {
            JsonArray a = f.getAsJsonArray();
            return a.get(0).getAsInt() <= FORMAT && a.get(1).getAsInt() >= FORMAT;
        }
        JsonObject o = f.getAsJsonObject();
        return o.get("min_inclusive").getAsInt() <= FORMAT
                && o.get("max_inclusive").getAsInt() >= FORMAT;
    }

    public static boolean has(Category category, Pack pack) {
        return pack.files().keySet().stream().anyMatch(category::matches);
    }

    /** Файлы категории и всё, на что ссылаются их модели. */
    public static Map<String, Path> collect(Category category, Pack pack) {
        Map<String, Path> result = new HashMap<>();
        Deque<String> queue = new ArrayDeque<>();
        pack.files().forEach((key, path) -> {
            if (category.matches(key)) {
                result.put(key, path);
                queue.add(key);
            }
        });
        boolean[] extra = {false};
        while (!queue.isEmpty()) {
            String key = queue.poll();
            if (!key.endsWith(".json")) continue;
            try {
                JsonElement json = JsonParser.parseString(Files.readString(result.get(key)));
                strings(json, value -> {
                    for (String dep : candidates(value)) {
                        Path path = pack.files().get(dep);
                        if (path == null || SHARED.contains(dep)) continue;
                        if (result.putIfAbsent(dep, path) == null) {
                            extra[0] = true;
                            queue.add(dep);
                        }
                    }
                });
            } catch (Exception e) {
                MixPacksClient.LOG.warn("{}: не удалось прочитать {}", pack.name(), key);
            }
        }
        String atlas = "minecraft/atlases/blocks.json";
        if (extra[0] && pack.files().containsKey(atlas)) {
            result.put(atlas, pack.files().get(atlas));
        }
        return result;
    }

    private static void strings(JsonElement el, Consumer<String> out) {
        if (el.isJsonObject()) {
            el.getAsJsonObject().entrySet().forEach(e -> strings(e.getValue(), out));
        } else if (el.isJsonArray()) {
            el.getAsJsonArray().forEach(e -> strings(e, out));
        } else if (el.isJsonPrimitive() && el.getAsJsonPrimitive().isString()) {
            out.accept(el.getAsString());
        }
    }

    private static List<String> candidates(String value) {
        int colon = value.indexOf(':');
        String ns = colon > 0 ? value.substring(0, colon) : "minecraft";
        String path = value.substring(colon + 1);
        if (path.isEmpty()) return List.of();
        String tex = ns + "/textures/";
        return List.of(
                ns + "/models/" + path + ".json",
                tex + path + ".png",
                tex + path + ".png.mcmeta",
                tex + path,
                ns + "/font/" + path,
                tex + "particle/" + path + ".png",
                tex + "entity/equipment/humanoid/" + path + ".png",
                tex + "entity/equipment/humanoid_leggings/" + path + ".png",
                tex + "entity/equipment/wings/" + path + ".png");
    }
}
