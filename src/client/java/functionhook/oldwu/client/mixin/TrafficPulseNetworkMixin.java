package functionhook.oldwu.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import functionhook.oldwu.client.traffic.TrafficPulseCapture;
import functionhook.oldwu.client.traffic.TrafficPulseHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "heishan.traffic.TrafficNetwork", remap = false)
abstract class TrafficPulseNetworkMixin {
    @Inject(method = TrafficPulseHooks.LEGACY_VEHICLES, at = @At(value = "INVOKE", target = TrafficPulseHooks.LEGACY_STREAM),
        require = 1, allow = 1)
    private void oldwu_nextStream(CallbackInfo ci) {
        TrafficPulseCapture.nextStream(this);
    }

    @Inject(method = TrafficPulseHooks.LEGACY_VEHICLES,
        at = @At(value = "INVOKE", target = TrafficPulseHooks.LEGACY_EMIT), require = 1)
    private void oldwu_tagVehicle(CallbackInfo ci, @Local(argsOnly = true, index = 1) double seconds,
                                  @Local(index = TrafficPulseHooks.LEGACY_ROUTE_TIME) double routeTime,
                                  @Local(index = TrafficPulseHooks.LEGACY_SEED) long seed) {
        TrafficPulseCapture.tagVehicle(seconds, routeTime, seed);
    }
}
