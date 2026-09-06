package functionhook.oldwu.mixin;

import java.util.Set;

import functionhook.oldwu.accessor.AiGoalsHolder;
import functionhook.oldwu.cat.CatLeveling;
import functionhook.oldwu.cat.CatMatingLogic;
import functionhook.oldwu.cat.CatPartners;
import functionhook.oldwu.cat.CatState;
import functionhook.oldwu.cat.GoodCatLogic;
import functionhook.oldwu.item.CatFoodItem;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Cat.class)
public abstract class CatMixin implements AiGoalsHolder {
    /** 驯服交互前是否已驯服（用于判断本次交互是否完成驯服）。 */
    @Unique
    private boolean oldwuWasTameBeforeInteract;

    /** 变身为 maodie 时暂存的原版 AI 目标（改名恢复时重新添加）。 */
    @Unique
    private Set<WrappedGoal> oldwuSavedAiGoals;
    @Unique
    private Set<WrappedGoal> oldwuSavedAiTargetGoals;

    @Override
    public Set<WrappedGoal> oldwu_getSavedAiGoals() {
        return this.oldwuSavedAiGoals;
    }

    @Override
    public void oldwu_setSavedAiGoals(Set<WrappedGoal> goals) {
        this.oldwuSavedAiGoals = goals;
    }

    @Override
    public Set<WrappedGoal> oldwu_getSavedAiTargetGoals() {
        return this.oldwuSavedAiTargetGoals;
    }

    @Override
    public void oldwu_setSavedAiTargetGoals(Set<WrappedGoal> goals) {
        this.oldwuSavedAiTargetGoals = goals;
    }

    @Inject(method = "<init>", at = @At("HEAD"))
    private static void oldwu_initAccessors(CallbackInfo ci) {
        CatPartners.initAccessors();
    }

    @Inject(method = "defineSynchedData", at = @At("TAIL"))
    private void oldwu_definePartner(SynchedEntityData.Builder entityData, CallbackInfo ci) {
        entityData.define(CatPartners.PARTNER_UUID, CatPartners.NO_PARTNER);
        entityData.define(CatPartners.STATE, CatState.COMMON.ordinal());
        entityData.define(CatPartners.ATTACK_COOLDOWN, 0);
        entityData.define(CatPartners.FLAT_TIMER, 0);
        entityData.define(CatPartners.PAIRING_TIMER, 0);
        entityData.define(CatPartners.DANCE_MODEL_INDEX, 0);
        entityData.define(CatPartners.DANCE_TIMER, 0);
        entityData.define(CatPartners.MAODIE_HAQI_TIMER, 0);
        entityData.define(CatPartners.MAODIE_RAGE_COOLDOWN, 0);
        entityData.define(CatPartners.MAODIE_ANIM_TICK, 0);
        entityData.define(CatPartners.MAODIE_NORMAL_FIRE_COOLDOWN, 0);
        entityData.define(CatPartners.GROOMING_TIMER, 0);
        entityData.define(CatPartners.BATTLE_PEACE_TIMER, 0);
        entityData.define(CatPartners.MIRROR_TICKS, 0);
        entityData.define(CatPartners.GOOD_VALUE, GoodCatLogic.UNASSIGNED);
        entityData.define(CatPartners.HITGROUND_TIMER, 0);
        entityData.define(CatPartners.HITGROUND_COOLDOWN, 0);
        entityData.define(CatPartners.HITGROUND_ANIM_TICK, 0);
        entityData.define(CatPartners.WAS_MAODIE, false);
        entityData.define(CatPartners.LEVEL, CatLeveling.BASE_LEVEL);
        entityData.define(CatPartners.EXP, 0);
    }

    @Inject(method = "customServerAiStep", at = @At("TAIL"))
    private void oldwu_mateLogic(CallbackInfo ci) {
        Cat self = (Cat) (Object) this;
        if (self.level() instanceof ServerLevel level) {
            CatMatingLogic.tick(level, self);
        }
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void oldwu_savePartner(CompoundTag compound, CallbackInfo ci) {
        Cat self = (Cat) (Object) this;
        CatPartners.getPartner(self).ifPresent(uuid -> compound.putUUID("oldwu_partner", uuid));
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void oldwu_loadPartner(CompoundTag compound, CallbackInfo ci) {
        Cat self = (Cat) (Object) this;
        if (compound.hasUUID("oldwu_partner")) {
            CatPartners.setPartner(self, compound.getUUID("oldwu_partner"));
        }
    }

    // 好猫值持久化（-1 未分配不存储，加载后保持 -1 由首次 tick 随机分配）
    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void oldwu_saveGoodValue(CompoundTag compound, CallbackInfo ci) {
        Cat self = (Cat) (Object) this;
        int value = CatPartners.getGoodValue(self);
        if (value >= 0) {
            compound.putInt("oldwu_good_value", value);
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void oldwu_loadGoodValue(CompoundTag compound, CallbackInfo ci) {
        Cat self = (Cat) (Object) this;
        if (compound.contains("oldwu_good_value")) {
            CatPartners.setGoodValue(self, compound.getInt("oldwu_good_value"));
        }
    }

    // 曾是 maodie 标记持久化：改名后保留 325 血量
    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void oldwu_saveWasMaodie(CompoundTag compound, CallbackInfo ci) {
        Cat self = (Cat) (Object) this;
        if (CatPartners.getWasMaodie(self)) {
            compound.putBoolean("oldwu_was_maodie", true);
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void oldwu_loadWasMaodie(CompoundTag compound, CallbackInfo ci) {
        Cat self = (Cat) (Object) this;
        if (compound.getBoolean("oldwu_was_maodie")) {
            CatPartners.setWasMaodie(self, true);
        }
    }

    // 等级持久化（未升级即 Lv1 时仍存储，保证数值稳定）
    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void oldwu_saveLevel(CompoundTag compound, CallbackInfo ci) {
        Cat self = (Cat) (Object) this;
        compound.putInt("oldwu_level", CatPartners.getLevel(self));
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void oldwu_loadLevel(CompoundTag compound, CallbackInfo ci) {
        Cat self = (Cat) (Object) this;
        int level = compound.contains("oldwu_level") ? compound.getInt("oldwu_level") : CatLeveling.BASE_LEVEL;
        CatLeveling.setLevel(self, level);
    }

    // 经验持久化
    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void oldwu_saveExp(CompoundTag compound, CallbackInfo ci) {
        Cat self = (Cat) (Object) this;
        compound.putInt("oldwu_exp", CatPartners.getExp(self));
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void oldwu_loadExp(CompoundTag compound, CallbackInfo ci) {
        Cat self = (Cat) (Object) this;
        CatLeveling.setExp(self, compound.getInt("oldwu_exp"));
    }

    /**
     * 驯服拦截、喂鱼经验与猫粮喂养：
     * <ul>
     *   <li>猫粮：仅已驯服猫可喂（回血 + 大量经验），未驯服猫返回 PASS（不消耗、不挥臂）。</li>
     *   <li>已驯服猫喂生/熟鳕鱼与鲑鱼：获得对应经验（仅服务端结算，客户端返回 SUCCESS 触发挥臂）。</li>
     *   <li>好猫值 &lt; 40（坏猫/键帽）无法被驯服——喂鱼时直接返回 PASS（不消耗、不挥臂）。</li>
     *   <li>本次交互完成驯服时好猫值 +10（见 {@link #oldwu_applyTameBoost}）。</li>
     * </ul>
     */
    @Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true)
    private void oldwu_interceptTame(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        Cat self = (Cat) (Object) this;
        this.oldwuWasTameBeforeInteract = self.isTame();
        ItemStack stack = player.getItemInHand(hand);

        // 猫粮：仅已驯服猫可喂（回血 + 大量经验）；未驯服/键帽/坏猫无法喂食而放行
        if (stack.getItem() instanceof CatFoodItem catFood) {
            if (!self.isTame()) {
                cir.setReturnValue(InteractionResult.PASS);
                return;
            }
            if (self.level().isClientSide()) {
                cir.setReturnValue(InteractionResult.SUCCESS);
                return;
            }
            catFood.feed(self);
            consumeFish(player, stack);
            playEatSound(self);
            cir.setReturnValue(InteractionResult.SUCCESS);
            return;
        }

        int fishExp = fishExp(stack);
        if (fishExp <= 0) {
            // 不是鱼（鳕鱼/鲑鱼），走原版逻辑
            return;
        }

        // 已驯服猫：喂鱼获得经验（仅服务端处理；客户端返回 SUCCESS 触发挥臂）
        if (self.isTame()) {
            if (self.level().isClientSide()) {
                cir.setReturnValue(InteractionResult.SUCCESS);
                return;
            }
            CatLeveling.addExp(self, fishExp);
            consumeFish(player, stack);
            playEatSound(self);
            cir.setReturnValue(InteractionResult.SUCCESS);
            return;
        }

        // 未驯服猫：好猫值 <40（坏猫/键帽）无法驯服 → 不加经验，直接放行不消耗
        if (GoodCatLogic.getGoodValue(self) < GoodCatLogic.BAD_THRESHOLD) {
            cir.setReturnValue(InteractionResult.PASS);
        }
    }

    /** 判断手持物品是否为可投喂的鱼，并返回对应经验值（非鱼返回 0）。 */
    @Unique
    private static int fishExp(ItemStack stack) {
        if (stack.is(Items.COD) || stack.is(Items.SALMON)) {
            return CatLeveling.RAW_FISH_EXP;
        }
        if (stack.is(Items.COOKED_COD) || stack.is(Items.COOKED_SALMON)) {
            return CatLeveling.COOKED_FISH_EXP;
        }
        return 0;
    }

    /** 消耗一条鱼（创造模式不消耗）。 */
    @Unique
    private static void consumeFish(Player player, ItemStack stack) {
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
    }

    /** 播放吃鱼音效。 */
    @Unique
    private static void playEatSound(Cat cat) {
        cat.level().playSound(null, cat, SoundEvents.GENERIC_EAT, cat.getSoundSource(), 1.0F, 1.0F);
    }

    @Inject(method = "mobInteract", at = @At("TAIL"))
    private void oldwu_applyTameBoost(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        Cat self = (Cat) (Object) this;
        if (!this.oldwuWasTameBeforeInteract && self.isTame()) {
            GoodCatLogic.setGoodValue(self, GoodCatLogic.getGoodValue(self) + GoodCatLogic.TAME_BOOST);
        }
    }

    /**
     * 繁殖后代好猫值 = min(100, max(父母好猫值) + 5)。
     */
    @Inject(method = "getBreedOffspring", at = @At("RETURN"))
    private void oldwu_breedGoodValue(ServerLevel level, AgeableMob otherParent, CallbackInfoReturnable<Cat> cir) {
        Cat baby = cir.getReturnValue();
        if (baby != null && otherParent instanceof Cat other) {
            Cat self = (Cat) (Object) this;
            int value = Math.max(GoodCatLogic.getGoodValue(self), GoodCatLogic.getGoodValue(other)) + GoodCatLogic.BREED_BOOST;
            GoodCatLogic.setGoodValue(baby, value);
        }
    }

    private boolean oldwu_isSilent() {
        Cat self = (Cat) (Object) this;
        return CatPartners.getState(self) != CatState.COMMON || CatMatingLogic.isMaodie(self);
    }

    @Inject(method = "getAmbientSound", at = @At("HEAD"), cancellable = true)
    private void oldwu_silentAmbient(CallbackInfoReturnable<SoundEvent> cir) {
        if (oldwu_isSilent()) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "getHurtSound", at = @At("HEAD"), cancellable = true)
    private void oldwu_silentHurt(DamageSource source, CallbackInfoReturnable<SoundEvent> cir) {
        if (oldwu_isSilent()) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "getDeathSound", at = @At("HEAD"), cancellable = true)
    private void oldwu_silentDeath(CallbackInfoReturnable<SoundEvent> cir) {
        if (oldwu_isSilent()) {
            cir.setReturnValue(null);
        }
    }
}
