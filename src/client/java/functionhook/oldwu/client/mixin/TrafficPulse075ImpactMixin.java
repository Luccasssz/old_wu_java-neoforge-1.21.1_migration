package functionhook.oldwu.client.mixin;

import functionhook.oldwu.cat.traffic.TrafficPulseTraffic;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "heishan.traffic.NearTraffic", remap = false)
abstract class TrafficPulse075ImpactMixin {
    @Inject(method = "lambda$applyImpacts$8", at = @At("HEAD"), cancellable = true)
    private void oldwu_useCatImpact(@Coerce Object impact, LivingEntity target,
                                    CallbackInfoReturnable<Boolean> result) {
        if (target instanceof Cat cat && TrafficPulseTraffic.canHandleImpact(cat)) {
            result.setReturnValue(false);
        }
    }
}
