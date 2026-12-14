package io.github.emberbocor.mythbound.core.client.render.appearance;

import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.util.Mth;

/**
 * Wings on the body. The opening comes from the vanilla elytra animation state (eased every tick and interpolated
 * by partial tick on every client), so they open while fall-flying and fold again on landing without a jump.
 */
public final class DraconianWingsModel extends PlayerModel {
    private static final float FOLDED_Z = (float) (Math.PI / 12);
    private static final float OPEN_Z = (float) (Math.PI / 2);
    private final ModelPart leftWing;
    private final ModelPart rightWing;

    public DraconianWingsModel(ModelPart root) {
        super(root, false);
        leftWing = body.getChild("left_wing");
        rightWing = body.getChild("right_wing");
    }

    /** 0 folded .. 1 fully open; the crouch part of the elytra state is taken out. */
    public static float spread(HumanoidRenderState state) {
        float crouch = Mth.clamp(state.elytraRotY / 0.08726646F, 0.0F, 1.0F);
        float open = -state.elytraRotZ - FOLDED_Z - crouch * (float) (Math.PI / 6);
        return Mth.clamp(open / (OPEN_Z - FOLDED_Z), 0.0F, 1.0F);
    }

    @Override
    public void setupAnim(AvatarRenderState state) {
        super.setupAnim(state);
        float s = spread(state);
        float eased = s * s * (3.0F - 2.0F * s);
        float z = 2.4F + (DraconianModel.armored(state) ? 1.0F : 0.0F)
                + (AppearanceClient.capeMode == AppearanceClient.CapeMode.SHIFT_WINGS && state.showCape && state.skin.cape() != null ? 1.6F : 0.0F);
        float flap = eased > 0.9F ? Mth.sin(state.ageInTicks * 0.25F) * 0.06F : 0.0F;
        pose(leftWing, eased, z, flap);
        pose(rightWing, eased, z, flap);
        rightWing.zRot = -rightWing.zRot;
        rightWing.yRot = -rightWing.yRot;
        rightWing.x = -leftWing.x;
    }

    private static void pose(ModelPart wing, float s, float z, float flap) {
        wing.x = 5.0F - s * 1.5F;
        wing.y = 1.0F;
        wing.z = z;
        wing.xRot = Mth.lerp(s, 0.18F, 0.3F);
        wing.yRot = Mth.lerp(s, 0.0F, 0.2F);
        wing.zRot = -Mth.lerp(s, 0.0F, 1.42F) - flap;
        wing.xScale = Mth.lerp(s, 0.25F, 1.0F);
        wing.yScale = Mth.lerp(s, 0.55F, 1.0F);
    }
}
