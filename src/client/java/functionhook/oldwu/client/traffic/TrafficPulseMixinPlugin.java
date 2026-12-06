package functionhook.oldwu.client.traffic;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class TrafficPulseMixinPlugin implements IMixinConfigPlugin {
    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!targetClassName.startsWith("heishan.traffic.")) {
            return true;
        }
        var mods = FMLLoader.getLoadingModList();
        String version = mixinClassName.startsWith("functionhook.oldwu.client.mixin.TrafficPulse075")
            ? "0.7.5" : "0.5.6";
        return mods != null && mods.getMods().stream().anyMatch(mod ->
            mod.getModId().equals("heishan_traffic") && mod.getVersion().toString().equals(version));
    }

    @Override
    public void onLoad(String mixinPackage) {}

    @Override
    public String getRefMapperConfig() { return null; }

    @Override
    public void acceptTargets(Set<String> ownTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() { return null; }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
