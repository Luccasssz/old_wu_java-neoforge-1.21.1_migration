package functionhook.oldwu.client.traffic;

import com.mojang.logging.LogUtils;
import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.FMLLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class TrafficPulseMixinPlugin implements IMixinConfigPlugin {
    private TrafficPulseHooks hooks;

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!targetClassName.startsWith("heishan.traffic.")) {
            return true;
        }
        if (hooks == null) {
            var mods = FMLLoader.getLoadingModList();
            var traffic = mods == null ? null : mods.getModFileById("heishan_traffic");
            hooks = traffic == null ? TrafficPulseHooks.NONE : TrafficPulseHooks.detect(traffic.getFile());
            if (traffic != null) {
                if (hooks.legacy() || hooks.simulated()) {
                    LogUtils.getLogger().info("TrafficPulse integration enabled: {} vehicle sampling, native impact filter {}",
                        hooks.simulated() ? "simulation" : "legacy", hooks.impacts() ? "enabled" : "unavailable");
                } else {
                    LogUtils.getLogger().warn("TrafficPulse vehicle sampling hooks were not recognized");
                }
            }
        }
        return switch (mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1)) {
            case "TrafficPulseNetworkMixin", "TrafficPulseWorldRendererMixin" -> hooks.legacy();
            case "TrafficPulse075RendererMixin" -> hooks.simulated();
            case "TrafficPulse075ImpactMixin" -> hooks.impacts();
            default -> false;
        };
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
