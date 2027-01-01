package dev.sadecebar.drills.mixin;

import dev.sadecebar.drills.nucleus.stage.StagePose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Gives the figure on the stage its pose. Every other figure in the game is left alone. */
@Mixin(HumanoidModel.class)
abstract class StagePoseMixin {
    @Shadow @Final public ModelPart head;
    @Shadow @Final public ModelPart body;
    @Shadow @Final public ModelPart rightArm;
    @Shadow @Final public ModelPart leftArm;
    @Shadow @Final public ModelPart rightLeg;
    @Shadow @Final public ModelPart leftLeg;

    @Inject(method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/HumanoidRenderState;)V", at = @At("TAIL"), require = 0)
    private void sadecebar$pose(HumanoidRenderState state, CallbackInfo ci) {
        if (StagePose.state == null || state != StagePose.state) return;
        StagePose.put(head, 0); StagePose.put(body, 1); StagePose.put(rightArm, 2); StagePose.put(leftArm, 3); StagePose.put(rightLeg, 4); StagePose.put(leftLeg, 5);
    }
}
