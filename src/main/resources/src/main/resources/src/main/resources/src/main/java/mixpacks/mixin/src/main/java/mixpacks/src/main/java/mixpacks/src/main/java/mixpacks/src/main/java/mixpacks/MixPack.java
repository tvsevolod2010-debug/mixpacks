package mixpacks;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resource.AbstractFileResourcePack;
import net.minecraft.resource.InputSupplier;
import net.minecraft.resource.ResourcePackInfo;
import net.minecraft.resource.ResourcePackSource;
import net.minecraft.resource.ResourceType;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/** Виртуальный пак: отдаёт только файлы одной категории. */
public class MixPack extends AbstractFileResourcePack {
    private final Map<String, Path> files;

    public MixPack(String id, Map<String, Path> files) {
        super(new ResourcePackInfo("mixpacks/" + id, Text.literal("MixPacks: " + id),
                ResourcePackSource.BUILTIN, Optional.empty()));
        this.files = files;
    }

    @Override
    public InputSupplier<InputStream> openRoot(String... segments) {
        return null;
    }

    @Override
    public InputSupplier<InputStream> open(ResourceType type, Identifier id) {
        if (type != ResourceType.CLIENT_RESOURCES) return null;
        Path path = files.get(id.getNamespace() + "/" + id.getPath());
        return path == null ? null : () -> Files.newInputStream(path);
    }

    @Override
    public void findResources(ResourceType type, String namespace, String prefix, ResultConsumer consumer) {
        if (type != ResourceType.CLIENT_RESOURCES) return;
        String start = namespace + "/" + prefix + "/";
        files.forEach((key, path) -> {
            if (!key.startsWith(start)) return;
            Identifier id = Identifier.tryParse(namespace, key.substring(namespace.length() + 1));
            if (id != null) consumer.accept(id, () -> Files.newInputStream(path));
        });
    }

    @Override
    public Set<String> getNamespaces(ResourceType type) {
        Set<String> result = new HashSet<>();
        if (type == ResourceType.CLIENT_RESOURCES) {
            for (String key : files.keySet()) {
                int slash = key.indexOf('/');
                if (slash > 0) result.add(key.substring(0, slash));
            }
        }
        return result;
    }

    @Override
    public void close() {}
}
