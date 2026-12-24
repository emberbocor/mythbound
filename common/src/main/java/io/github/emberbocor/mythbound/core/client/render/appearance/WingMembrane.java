package io.github.emberbocor.mythbound.core.client.render.appearance;

import java.util.Set;

import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.model.geom.ModelPart;

/** One side of the shared torso rig. Base color uses opposing culled faces. Glow uses the two-sided web only. */
final class WingMembrane extends ModelPart.Cube {
    private final WingRig rig;
    private final int side;
    private final Vector3f normal = new Vector3f();
    private final Vector3f position = new Vector3f();
    private boolean[] selected;
    private boolean glow;
    private float pivotZ;
    private WingMotion.Pose prepared;
    private boolean armored;

    WingMembrane(WingRig rig, int side) {
        super(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, false, 128, 128, Set.of());
        this.rig = rig;
        this.side = side;
    }

    void prepare(ModelPart part, DragonWings.Draw draw) {
        var motion = draw.motion();
        var flight = motion.flight();
        var ground = side > 0 ? motion.ground().left() : motion.ground().right();
        // The two passes share the exact pose object. An interleaved draw invalidates this hit.
        if (prepared != motion || armored != draw.armored()) {
            rig.select(side > 0 ? motion.mesh().left() : motion.mesh().right());
            rig.update(side > 0 ? flight.left() : flight.right(), draw.armored(), ground);
            prepared = motion;
            armored = draw.armored();
        }
        pivotZ = (float) rig.pivotZ();
        part.setPos(side * (float) WingRig.ROOT_X, (float) (WingRig.ROOT_Y - ground.lift()),
                pivotZ + (float) ground.depth());
        part.setRotation((float) Math.toRadians(ground.pitch()), (float) Math.toRadians(ground.yaw()),
                (float) Math.toRadians(ground.roll()));
        glow = draw.glow();
        selected = glow && draw.mask() != null ? draw.mask().selection(rig.mesh, side) : null;
    }

    @Override
    public void compile(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color) {
        for (int i = 0; i < (glow ? rig.mesh.web : rig.mesh.reverse.length); i++) {
            boolean web = i < rig.mesh.web;
            if (glow && selected != null && !selected[i]) {
                continue;
            }
            emit(pose, buffer, light, overlay, glow ? 0xFFFFFFFF : color, i, 1);
            if (!glow && (web || rig.mesh.reverse[i])) {
                emit(pose, buffer, light, overlay, web ? innerColor(color) : color, i, -1);
            }
        }
    }

    private static int innerColor(int color) {
        return (color & 0xFF000000)
                | Math.round(((color >>> 16) & 255) * .92F) << 16
                | Math.round(((color >>> 8) & 255) * .92F) << 8
                | Math.round((color & 255) * .92F);
    }

    private void emit(PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int tint, int i, int direction) {
        var n = rig.normals[i];
        normal.set((float) n.x * side, (float) n.y, (float) n.z).mul(direction);
        pose.transformNormal(normal, normal);
        for (int k = 0; k < 4; k++) {
            int corner = Math.min(k, 2);
            int index = 3 * i + (side * direction < 0 ? 2 - corner : corner);
            var v = rig.vertex(index);
            position.set((float) (side * (v.x - WingRig.ROOT_X)), (float) (v.y - WingRig.ROOT_Y),
                    (float) (v.z - pivotZ)).mul(1 / 16F);
            pose.pose().transformPosition(position);
            buffer.addVertex(position.x, position.y, position.z, tint, rig.uv(index, side, 0),
                    rig.uv(index, side, 1), overlay, light, normal.x, normal.y, normal.z);
        }
    }
}
