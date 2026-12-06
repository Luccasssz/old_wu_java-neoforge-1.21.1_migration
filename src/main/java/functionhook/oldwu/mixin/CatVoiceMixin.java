package functionhook.oldwu.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import functionhook.oldwu.audio.CatAudio;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Cat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
abstract class CatVoiceMixin {
    @ModifyVariable(method = "playSound(Lnet/minecraft/sounds/SoundEvent;FF)V", at = @At("HEAD"),
        argsOnly = true, index = 3)
    private float oldwu_catVoicePitch(float pitch, @Local(argsOnly = true) SoundEvent sound) {
        if ((Object) this instanceof Cat cat
            && (sound == SoundEvents.CAT_AMBIENT || sound == SoundEvents.CAT_STRAY_AMBIENT
                || sound == SoundEvents.CAT_PURR || sound == SoundEvents.CAT_PURREOW
                || sound == SoundEvents.CAT_BEG_FOR_FOOD || sound == SoundEvents.CAT_HISS
                || sound == SoundEvents.CAT_HURT || sound == SoundEvents.CAT_DEATH)) {
            return CatAudio.voicePitch(cat);
        }
        return pitch;
    }
}
