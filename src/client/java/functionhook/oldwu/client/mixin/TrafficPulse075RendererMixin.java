package functionhook.oldwu.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import functionhook.oldwu.client.traffic.TrafficPulse075Access;
import functionhook.oldwu.client.traffic.TrafficPulseCapture;
import functionhook.oldwu.client.traffic.TrafficPulseHooks;
import net.minecraft.core.BlockPos;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "heishan.traffic.WorldVehicleRenderer", remap = false)
abstract class TrafficPulse075RendererMixin {
    @Inject(method = TrafficPulseHooks.SIMULATED_DRAW, at = @At("HEAD"), require = 0)
    private void oldwu_beginFrame(@Coerce Object context, @Coerce Object network, @Coerce Object camera,
                                  double near, double far, boolean occupants, CallbackInfo ci) {
        TrafficPulseCapture.begin();
        TrafficPulseCapture.nextStream(network);
    }

    @Inject(method = TrafficPulseHooks.SIMULATED_DRAW_WITH_PARKING, at = @At("HEAD"), require = 0)
    private void oldwu_beginFrameWithParking(@Coerce Object context, @Coerce Object network, @Coerce Object camera,
                                            double boundary, double vanillaRange, boolean lightsOn, boolean parking,
                                            boolean traffic, CallbackInfo ci) {
        TrafficPulseCapture.begin();
        TrafficPulseCapture.nextStream(network);
    }

    @Inject(method = TrafficPulseHooks.SIMULATED_DRAW_WITH_LOD, at = @At("HEAD"), require = 0)
    private void oldwu_beginFrameWithLod(@Coerce Object context, @Coerce Object network, @Coerce Object camera,
                                        double boundary, double vanillaRange, boolean lightsOn, boolean parking,
                                        boolean traffic, double lodRange, Matrix4f projection,
                                        @Coerce Object lodVehicles, CallbackInfo ci) {
        TrafficPulseCapture.begin();
        TrafficPulseCapture.nextStream(network);
    }

    @Inject(method = {TrafficPulseHooks.SIMULATED_DRAW, TrafficPulseHooks.SIMULATED_DRAW_WITH_PARKING,
        TrafficPulseHooks.SIMULATED_DRAW_WITH_LOD}, at = @At("RETURN"))
    private void oldwu_endFrame(CallbackInfo ci) {
        TrafficPulseCapture.end();
    }

    // Keep the renderer's range, strength and chunk checks, but sample cars behind the camera too.
    @Inject(method = TrafficPulseHooks.SIMULATED_CAR,
        at = @At(value = "INVOKE", ordinal = 0, target = TrafficPulseHooks.FRUSTUM), require = 0)
    private void oldwu_captureCar(@Coerce Object camera, double boundary, @Coerce Object context,
                                  BlockPos.MutableBlockPos lightPos, PoseStack matrices, @Coerce Object car,
                                  double distance, CallbackInfo ci) {
        if (TrafficPulseCapture.isCapturing()) {
            TrafficPulse075Access.capture(car);
        }
    }

    @Inject(method = TrafficPulseHooks.SIMULATED_CAR_WITH_PARKING,
        at = @At(value = "INVOKE", ordinal = 0, target = TrafficPulseHooks.FRUSTUM), require = 0)
    private void oldwu_captureCarWithParking(boolean traffic, @Coerce Object camera, double boundary,
                                            @Coerce Object context, BlockPos.MutableBlockPos lightPos,
                                            PoseStack matrices, @Coerce Object car, double distance, CallbackInfo ci) {
        if (TrafficPulseCapture.isCapturing()) {
            TrafficPulse075Access.capture(car);
        }
    }

    @Inject(method = TrafficPulseHooks.SIMULATED_CAR_WITH_LOD,
        at = @At(value = "INVOKE", ordinal = 0, target = TrafficPulseHooks.FRUSTUM), require = 0)
    private void oldwu_captureCarWithLod(boolean traffic, @Coerce Object camera, double boundary,
                                        double vanillaRange, @Coerce Object context, BlockPos.MutableBlockPos lightPos,
                                        @Coerce Object network, double lodRange, @Coerce Object lodVehicles,
                                        PoseStack matrices, @Coerce Object car, double distance, CallbackInfo ci) {
        if (TrafficPulseCapture.isCapturing()) {
            TrafficPulse075Access.capture(car);
        }
    }
}
