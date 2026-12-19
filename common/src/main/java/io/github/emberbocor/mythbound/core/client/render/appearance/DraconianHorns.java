package io.github.emberbocor.mythbound.core.client.render.appearance;

import io.github.emberbocor.mythbound.Mythbound;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;

/** Only the horn segments have cubes. The empty player rig supplies vanilla head animation. */
public final class DraconianHorns extends PlayerModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Mythbound.id("draconian_horns"), "main");

    private static final float HELMET_OFFSET = 0.38F;
    private static final Point ROOT = new Point(3.44F, 6.22F, -0.38F);

    // Control points in head pixels, measured outward, upward and back from the head pivot.
    private record Point(float out, float up, float back) {
    }

    private record Segment(Point end, float width, float overlap, int u, int v, int span, int rows) {
    }

    private static final Segment[] CURVE = {
            new Segment(new Point(4.37F, 7.54F, 1.06F), 2.14F, 0.32F, 0, 0, 4, 5),
            new Segment(new Point(4.88F, 8.96F, 2.22F), 1.78F, 0.32F, 16, 0, 4, 5),
            new Segment(new Point(4.58F, 10.22F, 2.71F), 1.43F, 0.32F, 0, 10, 3, 4),
            new Segment(new Point(3.07F, 11.23F, 2.50F), 1.10F, 0.30F, 13, 10, 2, 4),
            new Segment(new Point(2.28F, 12.13F, 1.96F), 0.72F, 0.22F, 22, 10, 2, 3),
            new Segment(new Point(2.44F, 13.13F, 2.08F), 0.34F, 0.12F, 0, 18, 1, 2)
    };

    private final ModelPart left;
    private final ModelPart right;

    DraconianHorns(ModelPart root) {
        super(root, false);
        left = head.getChild("left_horn");
        right = head.getChild("right_horn");
    }

    public static LayerDefinition createLayer() {
        var mesh = PlayerModel.createMesh(CubeDeformation.NONE, false);
        var head = mesh.getRoot().clearRecursively().getChild("head");
        addHorn(head, "left_horn", 1);
        addHorn(head, "right_horn", -1);
        return LayerDefinition.create(mesh, 32, 32);
    }

    private static void addHorn(PartDefinition head, String name, int side) {
        var horn = head.addOrReplaceChild(name, CubeListBuilder.create(), PartPose.ZERO);
        Point start = ROOT;
        for (int i = 0; i < CURVE.length; i++) {
            Segment segment = CURVE[i];
            Point end = segment.end;
            float dx = side * (end.out - start.out);
            float dy = end.up - start.up;
            float dz = end.back - start.back;
            double rise = Math.hypot(dx, dy);
            float length = (float) Math.hypot(rise, dz) + segment.overlap;
            var pose = PartPose.offsetAndRotation(side * (start.out + end.out) / 2, -(start.up + end.up) / 2,
                    (start.back + end.back) / 2, (float) -Math.atan2(dz, rise), 0, (float) Math.atan2(dx, dy));

            // Keep UV edges on whole texels while tapering the actual cross section.
            float grow = (segment.width - segment.span) / 2;
            var size = new CubeDeformation(grow, (length - segment.rows) / 2, grow);
            float edge = -segment.span / 2.0F;
            var cube = CubeListBuilder.create().texOffs(segment.u, segment.v).mirror(side < 0)
                    .addBox(edge, -segment.rows / 2.0F, edge, segment.span, segment.rows, segment.span, size);
            horn.addOrReplaceChild("segment_" + i, cube, pose);
            start = end;
        }
    }

    @Override
    public void setupAnim(AvatarRenderState state) {
        super.setupAnim(state);
        float offset = state.headEquipment.isEmpty() ? 0 : HELMET_OFFSET;
        left.x = offset;
        right.x = -offset;
    }
}
