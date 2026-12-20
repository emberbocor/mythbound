package io.github.emberbocor.mythbound.core.client.render.appearance;

import java.util.Set;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.model.geom.ModelPart;

/** One side of the shared torso rig. The vanilla two-sided pipelines light both faces. */
final class WingMembrane extends ModelPart.Cube {
    private final WingRig rig;
    private final int side;
    private final Vector3f normal = new Vector3f();
    private final Vector3f position = new Vector3f();
    private boolean glow;
    private boolean boost;
    private int veinColor;
    private float pivotZ;

    WingMembrane(WingRig rig, int side) {
        super(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, false, 128, 128, Set.of());
        this.rig = rig;
        this.side = side;
    }

    void prepare(ModelPart part, DragonWings.Draw draw) {
        var motion = draw.motion();
        var avatar = draw.avatar();
        var flight = motion.flight();
        rig.update(side > 0 ? flight.left() : flight.right(), draw.armored());
        float lift = motion.lift() - (avatar.isCrouching ? 1.42F : 0);
        pivotZ = (float) rig.arm[0].z;
        part.setPos(side * (float) WingRig.ROOT_X, (float) WingRig.ROOT_Y - lift, pivotZ);
        part.setRotation(0, -side * (0.057F * motion.tuck()), motion.bank());
        glow = draw.glow();
        boost = draw.boost();
        if (glow) {
            veinColor = flight.tint(boost, false);
        }
    }

    @Override
    public void compile(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color) {
        for (int i = 0; i < WingRig.TRIANGLES; i++) {
            WingRig.Part part = rig.parts[i];
            if (glow && part != WingRig.Part.WEB && (boost || part != WingRig.Part.CLAW)) {
                continue;
            }
            var n = rig.normals[i];
            int outward = part == WingRig.Part.SCALE ? -1 : 1;
            normal.set((float) n.x * side, (float) n.y, (float) n.z).mul(outward);
            pose.transformNormal(normal, normal);
            int tint = glow && part == WingRig.Part.WEB ? veinColor : color;
            for (int k = 0; k < 4; k++) {
                int corner = Math.min(k, 2);
                int index = 3 * i + (side * outward < 0 ? 2 - corner : corner);
                var v = rig.vertex(index);
                position.set((float) (side * (v.x - WingRig.ROOT_X)), (float) (v.y - WingRig.ROOT_Y),
                        (float) (v.z - pivotZ)).mul(1 / 16F);
                pose.pose().transformPosition(position);
                buffer.addVertex(position.x, position.y, position.z, tint, (float) rig.uv(index, side, 0),
                        (float) rig.uv(index, side, 1), overlay, light, normal.x, normal.y, normal.z);
            }
        }
    }
}
