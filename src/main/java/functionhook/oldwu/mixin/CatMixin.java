package functionhook.oldwu.mixin;

import java.util.Set;

import functionhook.oldwu.accessor.AiGoalsHolder;
import functionhook.oldwu.accessor.MobAiAccessor;
import functionhook.oldwu.cat.CatLeveling;
import functionhook.oldwu.cat.CatMatingLogic;
import functionhook.oldwu.cat.CatPartners;
import functionhook.oldwu.cat.CatState;
import functionhook.oldwu.cat.GoodCatLogic;
import functionhook.oldwu.cat.traffic.TrafficChaseGoal;
import functionhook.oldwu.cat.traffic.TrafficPulseTraffic.ContactOwner;
import functionhook.oldwu.cat.traffic.TrafficPulseTraffic.Contacts;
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
import net.neoforged.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Cat.class)
public abstract class CatMixin implements AiGoalsHolder, ContactOwner {
    /** 驯服交互前是否已驯服（用于判断本次交互是否完成驯服）。 */
    @Unique
    private boolean oldwuWasTameBeforeInteract;

    /** 变身为 maodie 时暂存的原版 AI 目标（改名恢复时重新添加）。 */
    @Unique
    private Set<WrappedGoal> oldwuSavedAiGoals;
    @Unique
    private Set<WrappedGoal> oldwuSavedAiTargetGoals;

    @Unique
    private Contacts oldwuTrafficContacts;

    @Override
    public Contacts oldwu_trafficContacts() {
        if (oldwuTrafficContacts == null) {
            oldwuTrafficContacts = new Contacts();
        }
        return oldwuTrafficContacts;
    }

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
        entityData.define(CatPartners.PHONE_INCITED, false);
        entityData.define(CatPartners.PHONE_STANDOFF_TIMER, 0);
    }

    @Inject(method = "customServerAiStep", at = @At("TAIL"))
    private void oldwu_mateLogic(CallbackInfo ci) {
        Cat self = (Cat) (Object) this;
        if (self.level() instanceof ServerLevel level) {
            CatMatingLogic.tick(level, self);
        }
    }

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void oldwu_registerTrafficGoal(CallbackInfo ci) {
        if (ModList.get().isLoaded("heishan_traffic")) {
            Cat cat = (Cat) (Object) this;
            ((MobAiAccessor) (Object) cat).oldwu_getGoalSelector().addGoal(3, new TrafficChaseGoal(cat));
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
     * 驯服拦截：
     * <ul>
     *   <li>好猫值 &lt; 40（坏猫/键帽）无法被驯服——喂生鳕鱼/生鲑鱼时直接返回 PASS（不消耗、不挥臂）。</li>
     *   <li>猫粮：仅已驯服猫可喂（回血 + 大量经验）。</li>
     *   <li>鱼对猫保持原版交互（喂食回血 / 繁殖 / 驯服），不再产生任何经验。</li>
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

        if (!isFish(stack)) {
            // 不是鱼（鳕鱼/鲑鱼），走原版逻辑
            return;
        }

        // 未驯服猫：好猫值 <40（坏猫/键帽）无法驯服 → 放行不消耗（维持“坏猫不可驯服”规则）
        if (!self.isTame() && GoodCatLogic.getGoodValue(self) < GoodCatLogic.BAD_THRESHOLD) {
            cir.setReturnValue(InteractionResult.PASS);
            return;
        }

        // 其余情况（未驯服可驯服的猫 / 已驯服的猫）完全交给原版 mobInteract 处理喂食/驯服/繁殖，
        // 鱼不再提供任何经验。
    }

    /** 判断手持物品是否为可投喂的鱼（鳕鱼/鲑鱼）。 */
    @Unique
    private static boolean isFish(ItemStack stack) {
        return stack.is(Items.COD) || stack.is(Items.SALMON)
                || stack.is(Items.COOKED_COD) || stack.is(Items.COOKED_SALMON);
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

    /**
     * 在原版 mobInteract 的每个返回点补上驯服完成的好猫值 +10
     * （原 TAIL 只能命中最后的 return，驯服早退路径漏触发）。
     * <p>鱼不再提供经验——喂食回血 / 繁殖等均由原版逻辑处理。
     */
    @Inject(method = "mobInteract", at = @At("RETURN"))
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
