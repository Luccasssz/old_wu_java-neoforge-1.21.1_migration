package functionhook.oldwu.mixin;

import functionhook.oldwu.cat.CatMatingLogic;
import functionhook.oldwu.cat.CatPartners;
import functionhook.oldwu.cat.CatState;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Starts the water-powered grooming/peace state on nearby cats. */
@Mixin(ThrownPotion.class)
public abstract class ThrownPotionMixin {
    @Inject(method = "applyWater", at = @At("HEAD"))
    private void oldwu_triggerGrooming(CallbackInfo ci) {
        ThrownPotion potion = (ThrownPotion) (Object) this;
        if (!(potion.level() instanceof ServerLevel level)) {
            return;
        }

        AABB splashArea = potion.getBoundingBox().inflate(4.0, 2.0, 4.0);
        for (Cat cat : level.getEntitiesOfClass(Cat.class, splashArea)) {
            if (potion.distanceToSqr(cat) >= 16.0) {
                continue;
            }

            // maodie 使用专属 Boss 逻辑，不应被水瓶的舔毛状态覆盖；
            // 否则其会卡在 GROOMING 而无法退出（maodie 的 tick 分支直接返回）。
            if (CatMatingLogic.isMaodie(cat)) {
                continue;
            }

            CatPartners.setGroomingTimer(cat, 100);
            CatPartners.setBattlePeaceTimer(cat, 600);
            CatPartners.setState(cat, CatState.GROOMING);
            CatPartners.setPartner(cat, null);
            // 进入舔毛状态应取消坐下，否则坐下猫会被 tick 早期坐下分支拦截而卡在 GROOMING。
            cat.setOrderedToSit(false);
            cat.getNavigation().stop();
        }
    }
}
