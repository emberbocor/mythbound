package io.github.emberbocor.mythbound.core.client.render.appearance;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.util.Mth;

/** Horns on the head and a three-part tail on the body; the tail sways faster and wider with walking speed. */
public final class DraconianModel extends PlayerModel {
    private final ModelPart tail;
    private final ModelPart mid;
    private final ModelPart end;

    public DraconianModel(ModelPart root) {
        super(root, false);
        tail = body.getChild("tail");
        mid = tail.getChild("mid");
        end = mid.getChild("end");
    }

    @Override
    public void setupAnim(AvatarRenderState state) {
        super.setupAnim(state);
        float speed = Mth.clamp(state.walkAnimationSpeed, 0.0F, 1.0F);
        float time = state.ageInTicks * (0.08F + speed * 0.35F) + state.walkAnimationPos * 0.4F;
        float amplitude = 0.12F + speed * 0.28F;
        tail.yRot = Mth.sin(time) * amplitude;
        mid.yRot = Mth.sin(time - 0.8F) * amplitude * 1.2F;
        end.yRot = Mth.sin(time - 1.6F) * amplitude * 1.4F;
        tail.xRot = -0.75F + speed * 0.25F + Mth.sin(time * 0.5F) * 0.04F;
        tail.z = armored(state) ? 2.4F : 1.5F;
    }

    static boolean armored(AvatarRenderState state) {
        return !state.chestEquipment.isEmpty() || !state.legsEquipment.isEmpty();
    }
}
