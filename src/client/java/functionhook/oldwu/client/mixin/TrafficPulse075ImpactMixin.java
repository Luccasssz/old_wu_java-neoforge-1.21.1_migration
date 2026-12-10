package functionhook.oldwu.client.mixin;

import functionhook.oldwu.cat.traffic.TrafficPulseTraffic;
import functionhook.oldwu.client.traffic.TrafficPulseHooks;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Cat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Pseudo
@Mixin(targets = "heishan.traffic.NearTraffic", remap = false)
abstract class TrafficPulse075ImpactMixin {
    @ModifyArg(method = TrafficPulseHooks.APPLY_IMPACTS,
        at = @At(value = "INVOKE", target = TrafficPulseHooks.IMPACT_ENTITIES), index = 2)
    private Predicate<Entity> oldwu_filterCatImpacts(Predicate<Entity> filter) {
        return target -> (!(target instanceof Cat cat) || !TrafficPulseTraffic.canHandleImpact(cat))
            && filter.test(target);
    }
}
