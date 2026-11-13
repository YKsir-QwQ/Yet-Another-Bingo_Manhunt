package dev.yksir.bingomanhunt.mixin;

import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.*;

public final class OptionalClientMixinPlugin implements IMixinConfigPlugin {
    public void onLoad(String mixinPackage) {}
    public String getRefMapperConfig() { return null; }
    public boolean shouldApplyMixin(String targetClass, String mixinClass) {
        if (mixinClass.endsWith("CoordsHudMixin")) return FabricLoader.getInstance().isModLoaded("coords-hud");
        return !mixinClass.endsWith("YaclIntegrationMixin") || FabricLoader.getInstance().isModLoaded("yet_another_config_lib_v3");
    }
    public void acceptTargets(Set<String> mine, Set<String> others) {}
    public List<String> getMixins() { return null; }
    public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
