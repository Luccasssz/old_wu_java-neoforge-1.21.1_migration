package functionhook.oldwu.client.model;

import net.minecraft.client.model.CatModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.animal.Cat;

/** Uses the vanilla 1.21.1 kitten proportions with the upstream grooming head pose. */
public class GroomingCatBabyModel extends CatModel<Cat> {
    public GroomingCatBabyModel(ModelPart root) {
        super(root);
    }

    @Override
    public void setupAnim(Cat cat, float limbSwing, float limbSwingAmount, float ageInTicks,
                          float netHeadYaw, float headPitch) {
        this.head.zRot = 0.0F;
        super.setupAnim(cat, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
        // Upstream pitch peaks at tick 5, returns at tick 10 and holds through tick 16.
        float phase = ageInTicks % 16.0F;
        float lick = Math.max(0.0F, 1.0F - Math.abs(phase - 5.0F) / 5.0F);
        this.head.xRot += Mth.lerp(lick, 35.0F, 50.0F) * Mth.DEG_TO_RAD;
        this.head.yRot -= 20.0F * Mth.DEG_TO_RAD;
        this.head.zRot -= 45.0F * Mth.DEG_TO_RAD;
    }
}
