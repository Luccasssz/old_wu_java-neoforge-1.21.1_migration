package functionhook.oldwu.client.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import functionhook.oldwu.client.traffic.TrafficPulseCapture;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "heishan.traffic.TrafficNetwork", remap = false)
abstract class TrafficPulseNetworkMixin {
    @Inject(method = "vehicles", at = @At(value = "INVOKE", target = "Ljava/util/Iterator;next()Ljava/lang/Object;"),
        require = 1, allow = 1)
    private void oldwu_nextStream(CallbackInfo ci) {
        TrafficPulseCapture.nextStream(this);
    }

    // TrafficPulse 0.5.6 keeps route time and the vehicle seed in slots 39 and 89.
    @Inject(method = "vehicles", at = @At(value = "INVOKE", target =
        "Lheishan/traffic/TrafficNetwork$Vehicles;car(DDDDDDDFLheishan/traffic/TrafficVehicle;Z)V"), require = 1)
    private void oldwu_tagVehicle(CallbackInfo ci, @Local(argsOnly = true, index = 1) double seconds,
                                  @Local(index = 39) double routeTime, @Local(index = 89) long seed) {
        TrafficPulseCapture.tagVehicle(seconds, routeTime, seed);
    }
}
