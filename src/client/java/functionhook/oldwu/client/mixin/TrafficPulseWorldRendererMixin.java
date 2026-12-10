package functionhook.oldwu.client.mixin;

import functionhook.oldwu.client.traffic.TrafficPulseCapture;
import functionhook.oldwu.client.traffic.TrafficPulseHooks;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "heishan.traffic.WorldVehicleRenderer", remap = false)
abstract class TrafficPulseWorldRendererMixin {
    @Inject(method = TrafficPulseHooks.LEGACY_DRAW, at = @At("HEAD"), require = 1)
    private void oldwu_beginTrafficFrame(CallbackInfo ci) {
        TrafficPulseCapture.begin();
    }

    @Inject(method = TrafficPulseHooks.LEGACY_DRAW, at = @At("RETURN"), require = 1)
    private void oldwu_endTrafficFrame(CallbackInfo ci) {
        TrafficPulseCapture.end();
    }

    @Inject(method = TrafficPulseHooks.LEGACY_CAR, at = @At("HEAD"), require = 1)
    private void oldwu_captureVehicle(@Coerce Object camera, double boundary, @Coerce Object context,
                                     BlockPos.MutableBlockPos lightPos, double x, double y, double z,
                                     double forwardX, double forwardZ, double slope, double distance,
                                     float strength, @Coerce Object vehicle, boolean warm, CallbackInfo ci) {
        TrafficPulseCapture.capture(x, y, z, forwardX, forwardZ, slope, distance, boundary,
            strength, (Enum<?>) vehicle);
    }
}
