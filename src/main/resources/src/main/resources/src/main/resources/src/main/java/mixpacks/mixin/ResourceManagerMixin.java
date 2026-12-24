package mixpacks.mixin;

import java.util.ArrayList;
import java.util.List;
import mixpacks.MixConfig;
import net.minecraft.resource.ReloadableResourceManagerImpl;
import net.minecraft.resource.ResourcePack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ReloadableResourceManagerImpl.class)
public class ResourceManagerMixin {
    // Добавляем выбранные категории поверх всех обычных паков
    @ModifyVariable(method = "reload", at = @At("HEAD"), argsOnly = true)
    private List<ResourcePack> mixpacks$addPacks(List<ResourcePack> packs) {
        List<ResourcePack> result = new ArrayList<>(packs);
        result.addAll(MixConfig.buildPacks());
        return result;
    }
}
